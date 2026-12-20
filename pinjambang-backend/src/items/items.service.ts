import {
  BadRequestException,
  ForbiddenException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { Prisma, PrismaClient } from '../generated/prisma/client.js';
import { paginate } from '../common/pagination.dto.js';
import { BorrowStatus } from '../borrowings/borrowings.dto.js';
import {
  CreateItemDto,
  ItemStatus,
  ListItemsQueryDto,
  UpdateItemDto,
} from './items.dto.js';

const ownerSelect = {
  select: { user_id: true, student_name: true },
} as const;

/** Borrow requests that still lock the item against edits and deletion. */
const OPEN_BORROW_STATUSES = [BorrowStatus.PENDING, BorrowStatus.APPROVED];

@Injectable()
export class ItemsService {
  constructor(private readonly prisma: PrismaClient) {}

  async list(q: ListItemsQueryDto) {
    const where: Prisma.itemsWhereInput = {
      category: q.category,
      owner_id: q.owner_id,
      // Archived items are hidden unless asked for explicitly.
      status: q.status ?? { not: ItemStatus.ARCHIVED },
      ...(q.search && {
        OR: [
          { name: { contains: q.search } },
          { description: { contains: q.search } },
        ],
      }),
    };
    const [data, total] = await Promise.all([
      this.prisma.items.findMany({
        where,
        include: { users: ownerSelect },
        orderBy: { created_at: 'desc' },
        skip: (q.page - 1) * q.limit,
        take: q.limit,
      }),
      this.prisma.items.count({ where }),
    ]);
    return paginate(data.map(toItem), total, q);
  }

  async categories() {
    const rows = await this.prisma.items.findMany({
      where: { status: { not: ItemStatus.ARCHIVED } },
      distinct: ['category'],
      select: { category: true },
      orderBy: { category: 'asc' },
    });
    return rows.map((r) => r.category);
  }

  async get(id: number) {
    const item = await this.prisma.items.findUnique({
      where: { item_id: id },
      include: { users: ownerSelect },
    });
    if (!item) throw new NotFoundException('Item not found');
    return toItem(item);
  }

  async create(ownerId: number, dto: CreateItemDto) {
    const item = await this.prisma.items.create({
      data: { ...dto, owner_id: ownerId },
      include: { users: ownerSelect },
    });
    return toItem(item);
  }

  async update(ownerId: number, id: number, dto: UpdateItemDto) {
    await this.assertEditable(ownerId, id);
    const item = await this.prisma.items.update({
      where: { item_id: id },
      data: dto,
      include: { users: ownerSelect },
    });
    return toItem(item);
  }

  /** Deletes the item, or archives it when borrow history references it. */
  async remove(ownerId: number, id: number) {
    await this.assertEditable(ownerId, id);
    const history = await this.prisma.borrowing_transactions.count({
      where: { item_id: id },
    });
    if (history > 0) {
      await this.prisma.items.update({
        where: { item_id: id },
        data: { status: ItemStatus.ARCHIVED },
      });
      return { message: 'Item archived (it has borrow history)' };
    }
    await this.prisma.items.delete({ where: { item_id: id } });
    return { message: 'Item deleted' };
  }

  private async assertEditable(ownerId: number, id: number) {
    const item = await this.prisma.items.findUnique({ where: { item_id: id } });
    if (!item || item.status === ItemStatus.ARCHIVED) {
      throw new NotFoundException('Item not found');
    }
    if (item.owner_id !== ownerId) {
      throw new ForbiddenException('You do not own this item');
    }
    const open = await this.prisma.borrowing_transactions.count({
      where: { item_id: id, status: { in: OPEN_BORROW_STATUSES } },
    });
    if (open > 0) {
      throw new BadRequestException(
        'Item has a pending or active borrow; finish it first',
      );
    }
  }
}

type ItemWithOwner = Prisma.itemsGetPayload<{ include: { users: typeof ownerSelect } }>;

function toItem({ users, ...item }: ItemWithOwner) {
  return { ...item, owner: users };
}
