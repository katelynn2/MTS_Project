import {
  BadRequestException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import bcrypt from 'bcrypt';
import { PrismaClient } from '../generated/prisma/client.js';
import { toPublicUser } from './user.mapper.js';
import { ChangePasswordDto, UpdateProfileDto } from './users.dto.js';

@Injectable()
export class UsersService {
  constructor(private readonly prisma: PrismaClient) {}

  async getMe(userId: number) {
    const user = await this.prisma.users.findUnique({
      where: { user_id: userId },
      include: { wallets: true },
    });
    if (!user) throw new NotFoundException('User not found');
    return {
      ...toPublicUser(user),
      wallet: user.wallets && {
        available_points: user.wallets.available_points,
        held_points: user.wallets.held_points,
      },
    };
  }

  async updateMe(userId: number, dto: UpdateProfileDto) {
    const user = await this.prisma.users.update({
      where: { user_id: userId },
      data: { student_name: dto.student_name },
    });
    return toPublicUser(user);
  }

  async changePassword(userId: number, dto: ChangePasswordDto) {
    const user = await this.prisma.users.findUnique({ where: { user_id: userId } });
    if (!user || !(await bcrypt.compare(dto.current_password, user.password))) {
      throw new BadRequestException('Current password is wrong');
    }
    await this.prisma.users.update({
      where: { user_id: userId },
      data: { password: await bcrypt.hash(dto.new_password, 10) },
    });
    return { message: 'Password changed' };
  }

  async getPublicProfile(userId: number) {
    const user = await this.prisma.users.findUnique({ where: { user_id: userId } });
    if (!user) throw new NotFoundException('User not found');
    return {
      user_id: user.user_id,
      student_name: user.student_name,
      created_at: user.created_at,
    };
  }
}
