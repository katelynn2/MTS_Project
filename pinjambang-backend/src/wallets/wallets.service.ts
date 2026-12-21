
import { Injectable, NotFoundException } from '@nestjs/common';
import { PrismaClient } from '../generated/prisma/client.js';
import { paginate, PaginationQueryDto } from '../common/pagination.dto.js';
import { ACTIVE_BORROW_STATUSES } from '../borrowings/borrowings.dto.js';

@Injectable()
export class WalletsService {
  constructor(private readonly prisma: PrismaClient) {}

  async getMine(userId: number) {
    const wallet = await this.prisma.wallets.findUnique({
      where: {
        user_id: userId,
      },
    });

    if (!wallet) {
      throw new NotFoundException('Wallet not found');
    }

    const committed = await this.prisma.borrowing_transactions.aggregate({
      where: {
        borrower_id: userId,
        status: {
          in: [...ACTIVE_BORROW_STATUSES],
        },
      },
      _sum: {
        points: true,
      },
    });

    const committedPoints = committed._sum.points ?? 0;

    const spendablePoints = Math.max(
      0,
      wallet.available_points - committedPoints,
    );

    return {
      ...wallet,
      committed_points: committedPoints,
      spendable_points: spendablePoints,
    };
  }

  async ledger(userId: number, q: PaginationQueryDto) {
    const where = {
      user_id: userId,
    };

    const [data, total] = await Promise.all([
      this.prisma.points_ledger.findMany({
        where,
        orderBy: [
          { created_at: 'desc' },
          { id: 'desc' },
        ],
        skip: (q.page - 1) * q.limit,
        take: q.limit,
      }),

      this.prisma.points_ledger.count({
        where,
      }),
    ]);

    return paginate(data, total, q);
  }
}