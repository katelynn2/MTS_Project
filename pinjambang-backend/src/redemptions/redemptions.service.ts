import { randomBytes } from 'node:crypto';
import {
  BadRequestException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { PrismaClient } from '../generated/prisma/client.js';
import { paginate, PaginationQueryDto } from '../common/pagination.dto.js';
import { LedgerType, PointsService } from '../points/points.service.js';
import { RedemptionStatus } from './redemptions.dto.js';

const include = {
  rewards: { select: { reward_id: true, name: true, image_url: true } },
} as const;

@Injectable()
export class RedemptionsService {
  constructor(
    private readonly prisma: PrismaClient,
    private readonly points: PointsService,
  ) {}

  async redeem(userId: number, rewardId: number) {
    return this.prisma.$transaction(async (tx) => {
      const reward = await tx.rewards.findUnique({ where: { reward_id: rewardId } });
      if (!reward || !reward.is_active) throw new NotFoundException('Reward not found');

      const stock = await tx.rewards.updateMany({
        where: { reward_id: rewardId, stock: { gt: 0 } },
        data: { stock: { decrement: 1 } },
      });
      if (stock.count === 0) throw new BadRequestException('Reward is out of stock');

      await this.points.debit(
        tx,
        userId,
        reward.points_cost,
        LedgerType.REDEMPTION,
        `Redeemed ${reward.name}`,
      );

      return tx.redemptions.create({
        data: {
          user_id: userId,
          reward_id: rewardId,
          points_spent: reward.points_cost,
          redemption_code: `PB-${randomBytes(5).toString('hex').toUpperCase()}`,
          status: RedemptionStatus.PENDING,
        },
        include,
      });
    });
  }

  async listMine(userId: number, q: PaginationQueryDto) {
    const where = { user_id: userId };
    const [data, total] = await Promise.all([
      this.prisma.redemptions.findMany({
        where,
        include,
        orderBy: { created_at: 'desc' },
        skip: (q.page - 1) * q.limit,
        take: q.limit,
      }),
      this.prisma.redemptions.count({ where }),
    ]);
    return paginate(data, total, q);
  }

  /** Admin: mark a pending redemption claimed, or cancel it and refund. */
  async setStatus(id: number, status: string) {
    return this.prisma.$transaction(async (tx) => {
      const r = await tx.redemptions.findUnique({ where: { redemptions_id: id } });
      if (!r) throw new NotFoundException('Redemption not found');
      const res = await tx.redemptions.updateMany({
        where: { redemptions_id: id, status: RedemptionStatus.PENDING },
        data: { status },
      });
      if (res.count === 0) {
        throw new BadRequestException(`Redemption is already ${r.status}`);
      }
      if (status === RedemptionStatus.CANCELLED) {
        await tx.rewards.update({
          where: { reward_id: r.reward_id },
          data: { stock: { increment: 1 } },
        });
        await this.points.credit(
          tx,
          r.user_id,
          r.points_spent,
          LedgerType.REDEMPTION,
          `Refund for cancelled redemption ${r.redemption_code}`,
        );
      }
      return tx.redemptions.findUnique({ where: { redemptions_id: id }, include });
    });
  }
}
