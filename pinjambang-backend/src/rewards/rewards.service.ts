import { Injectable, NotFoundException } from '@nestjs/common';
import { PrismaClient } from '../generated/prisma/client.js';
import { CreateRewardDto, UpdateRewardDto } from './rewards.dto.js';

@Injectable()
export class RewardsService {
  constructor(private readonly prisma: PrismaClient) {}

  list(includeInactive = false) {
    return this.prisma.rewards.findMany({
      where: includeInactive ? {} : { is_active: true },
      orderBy: { points_cost: 'asc' },
    });
  }

  async get(id: number) {
    const reward = await this.prisma.rewards.findUnique({ where: { reward_id: id } });
    if (!reward) throw new NotFoundException('Reward not found');
    return reward;
  }

  create(dto: CreateRewardDto) {
    return this.prisma.rewards.create({ data: dto });
  }

  async update(id: number, dto: UpdateRewardDto) {
    await this.get(id);
    return this.prisma.rewards.update({ where: { reward_id: id }, data: dto });
  }
}
