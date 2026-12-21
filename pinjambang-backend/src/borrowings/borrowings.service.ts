
import { BadRequestException, ForbiddenException, Injectable, NotFoundException } from '@nestjs/common';
import { Prisma, PrismaClient } from '../generated/prisma/client.js';
import { todayUtc } from '../common/dates.js';
import { paginate } from '../common/pagination.dto.js';
import { ItemStatus } from '../items/items.dto.js';
import { PointsService } from '../points/points.service.js';
import { ACTIVE_BORROW_STATUSES, BorrowStatus, CreateBorrowingDto, ListBorrowingsQueryDto} from './borrowings.dto.js';

type Tx = Prisma.TransactionClient;

const include = {
  items: {
    select: {
      item_id: true,
      name: true,
      image_url: true,
      category: true,
      status: true,
      location: true,
    },
  },
  users_borrowing_transactions_borrower_idTousers: {
    select: {
      user_id: true,
      student_name: true,
    },
  },
  users_borrowing_transactions_owner_idTousers: {
    select: {
      user_id: true,
      student_name: true,
    },
  },
} as const;

type BorrowingRow =
  Prisma.borrowing_transactionsGetPayload<{
    include: typeof include;
  }>;

function toBorrowing({
  items,
  users_borrowing_transactions_borrower_idTousers: borrower,
  users_borrowing_transactions_owner_idTousers: owner,
  ...rest
}: BorrowingRow) {
  return {
    ...rest,
    item: items,
    borrower,
    owner,
  };
}

@Injectable()
export class BorrowingsService {
  constructor(
    private readonly prisma: PrismaClient,
    private readonly points: PointsService,
  ) {}


  async create(borrowerId: number, dto: CreateBorrowingDto) {
    const borrowDate = new Date(dto.borrow_date);
    const returnDate = new Date(dto.return_date);

    if (borrowDate < todayUtc()) {
      throw new BadRequestException(
        'borrow_date cannot be in the past',
      );
    }

    if (returnDate < borrowDate) {
      throw new BadRequestException(
        'return_date must be on or after borrow_date',
      );
    }

    const created = await this.prisma.$transaction(async (tx) => {
      const item = await tx.items.findUnique({
        where: {
          item_id: dto.item_id,
        },
      });

      if (!item || item.status === ItemStatus.ARCHIVED) {
        throw new NotFoundException('Item not found');
      }

      if (item.owner_id === borrowerId) {
        throw new BadRequestException(
          'You cannot borrow your own item',
        );
      }

      if (item.status !== ItemStatus.AVAILABLE) {
        throw new BadRequestException(
          'Item is not available',
        );
      }

      const duplicate = await tx.borrowing_transactions.count({
        where: {
          item_id: item.item_id,
          borrower_id: borrowerId,
          status: {
            in: [...ACTIVE_BORROW_STATUSES],
          },
        },
      });

      if (duplicate > 0) {
        throw new BadRequestException(
          'You already have an open request for this item',
        );
      }

      const trx = await tx.borrowing_transactions.create({
        data: {
          item_id: item.item_id,
          borrower_id: borrowerId,
          owner_id: item.owner_id,
          points: item.points,
          borrow_date: borrowDate,
          return_date: returnDate,
          note: dto.note,
          status: BorrowStatus.PENDING,
        },
      });

      if (item.points > 0) {
        await this.points.hold(
          tx,
          borrowerId,
          item.points,
          trx.borrowing_transactions_id,
        );
      }

      return trx;
    });

    return this.get(
      borrowerId,
      created.borrowing_transactions_id,
    );
  }


  async list(userId: number, q: ListBorrowingsQueryDto) {
    const where: Prisma.borrowing_transactionsWhereInput = {
      status: q.status,
      ...(q.role === 'borrower'
        ? { borrower_id: userId }
        : q.role === 'owner'
          ? { owner_id: userId }
          : {
              OR: [
                { borrower_id: userId },
                { owner_id: userId },
              ],
            }),
    };

    const [rows, total] = await Promise.all([
      this.prisma.borrowing_transactions.findMany({
        where,
        include,
        orderBy: {
          created_at: 'desc',
        },
        skip: (q.page - 1) * q.limit,
        take: q.limit,
      }),

      this.prisma.borrowing_transactions.count({
        where,
      }),
    ]);

    return paginate(
      rows.map(toBorrowing),
      total,
      q,
    );
  }


  async get(userId: number, id: number) {
    const row =
      await this.prisma.borrowing_transactions.findUnique({
        where: {
          borrowing_transactions_id: id,
        },
        include,
      });

    if (
      !row ||
      (row.borrower_id !== userId &&
        row.owner_id !== userId)
    ) {
      throw new NotFoundException(
        'Borrowing not found',
      );
    }

    return toBorrowing(row);
  }

  async approve(ownerId: number, id: number) {
    await this.prisma.$transaction(async (tx) => {
      const trx = await this.transition(
        tx,
        id,
        ownerId,
        'owner',
        BorrowStatus.PENDING,
        BorrowStatus.APPROVED,
      );

      const locked = await tx.items.updateMany({
        where: {
          item_id: trx.item_id,
          status: ItemStatus.AVAILABLE,
        },
        data: {
          status: ItemStatus.BORROWED,
        },
      });

      if (locked.count === 0) {
        throw new BadRequestException(
          'Item is not available',
        );
      }

      const others =
        await tx.borrowing_transactions.findMany({
          where: {
            item_id: trx.item_id,
            status: BorrowStatus.PENDING,
            borrowing_transactions_id: {
              not: id,
            },
          },
        });

      for (const other of others) {
        await this.transition(
          tx,
          other.borrowing_transactions_id,
          ownerId,
          'owner',
          BorrowStatus.PENDING,
          BorrowStatus.REJECTED,
        );

        if (other.points > 0) {
          await this.points.release(
            tx,
            other.borrower_id,
            other.points,
            other.borrowing_transactions_id,
          );
        }
      }
    });

    return this.get(ownerId, id);
  }

  async reject(ownerId: number, id: number) {
    await this.prisma.$transaction(async (tx) => {
      const trx = await this.transition(
        tx,
        id,
        ownerId,
        'owner',
        BorrowStatus.PENDING,
        BorrowStatus.REJECTED,
      );

      if (trx.points > 0) {
        await this.points.release(
          tx,
          trx.borrower_id,
          trx.points,
          id,
        );
      }
    });

    return this.get(ownerId, id);
  }

  async cancel(borrowerId: number, id: number) {
    await this.prisma.$transaction(async (tx) => {
      const trx = await this.transition(
        tx,
        id,
        borrowerId,
        'borrower',
        BorrowStatus.PENDING,
        BorrowStatus.CANCELLED,
      );

      if (trx.points > 0) {
        await this.points.release(
          tx,
          borrowerId,
          trx.points,
          id,
        );
      }
    });

    return this.get(borrowerId, id);
  }

  async markHandedOver(ownerId: number, id: number) {
    await this.prisma.$transaction(async (tx) => {
      await this.transition(
        tx,
        id,
        ownerId,
        'owner',
        BorrowStatus.APPROVED,
        BorrowStatus.HANDED_OVER,
      );
    });

    return this.get(ownerId, id);
  }

  async confirmReceived(borrowerId: number, id: number) {
    await this.prisma.$transaction(async (tx) => {
      await this.transition(
        tx,
        id,
        borrowerId,
        'borrower',
        BorrowStatus.HANDED_OVER,
        BorrowStatus.RECEIVED,
      );
    });

    return this.get(borrowerId, id);
  }

  async markReturned(borrowerId: number, id: number) {
    await this.prisma.$transaction(async (tx) => {
      await this.transition(
        tx,
        id,
        borrowerId,
        'borrower',
        BorrowStatus.RECEIVED,
        BorrowStatus.RETURNED,
      );
    });

    return this.get(borrowerId, id);
  }


  async complete(ownerId: number, id: number) {
    await this.prisma.$transaction(async (tx) => {
      const trx = await this.transition(
        tx,
        id,
        ownerId,
        'owner',
        BorrowStatus.RETURNED,
        BorrowStatus.COMPLETED,
      );

      const released = await tx.items.updateMany({
        where: {
          item_id: trx.item_id,
          status: ItemStatus.BORROWED,
        },
        data: {
          status: ItemStatus.AVAILABLE,
        },
      });

      if (released.count === 0) {
        throw new BadRequestException(
          'Item is not currently borrowed',
        );
      }

      if (trx.points > 0) {
        await this.points.settle(
          tx,
          trx.borrower_id,
          trx.owner_id,
          trx.points,
          id,
        );
      }
    });

    return this.get(ownerId, id);
  }

  private async transition(
    tx: Tx,
    id: number,
    actorId: number,
    role: 'owner' | 'borrower',
    from: string,
    to: string,
  ) {
    const trx =
      await tx.borrowing_transactions.findUnique({
        where: {
          borrowing_transactions_id: id,
        },
      });

    if (
      !trx ||
      (trx.owner_id !== actorId &&
        trx.borrower_id !== actorId)
    ) {
      throw new NotFoundException(
        'Borrowing not found',
      );
    }

    const actorMatches =
      role === 'owner'
        ? trx.owner_id === actorId
        : trx.borrower_id === actorId;

    if (!actorMatches) {
      throw new ForbiddenException(
        `Only the ${role} can do this`,
      );
    }

    const result =
      await tx.borrowing_transactions.updateMany({
        where: {
          borrowing_transactions_id: id,
          status: from,
        },
        data: {
          status: to,
        },
      });

    if (result.count === 0) {
      throw new BadRequestException(
        `Borrowing is ${trx.status}, expected ${from}`,
      );
    }

    return trx;
  }
}