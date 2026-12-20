import { Injectable, NotFoundException } from '@nestjs/common';
import { PrismaClient } from '../generated/prisma/client.js';
import { paginate, PaginationQueryDto } from '../common/pagination.dto.js';

@Injectable()
export class WalletsService {
  constructor(private readonly prisma: PrismaClient) {}

  async getMine(userId: number) {
    const wallet = await this.prisma.wallets.findUnique({ where: { user_id: userId } });
    if (!wallet) throw new NotFoundException('Wallet not found');
    return wallet;
  }

  async ledger(userId: number, q: PaginationQueryDto) {
    const where = { user_id: userId };
    const [data, total] = await Promise.all([
      this.prisma.points_ledger.findMany({
        where,
        orderBy: [{ created_at: 'desc' }, { id: 'desc' }],
        skip: (q.page - 1) * q.limit,
        take: q.limit,
      }),
      this.prisma.points_ledger.count({ where }),
    ]);
    return paginate(data, total, q);
  }
}
