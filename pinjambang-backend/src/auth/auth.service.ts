import {
  ConflictException,
  Injectable,
  UnauthorizedException,
} from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';
import bcrypt from 'bcrypt';
import { PrismaClient } from '../generated/prisma/client.js';
import { LedgerType, PointsService } from '../points/points.service.js';
import { toPublicUser } from '../users/user.mapper.js';
import { LoginDto, RegisterDto } from './auth.dto.js';

@Injectable()
export class AuthService {
  constructor(
    private readonly prisma: PrismaClient,
    private readonly jwt: JwtService,
    private readonly points: PointsService,
  ) {}

  async register(dto: RegisterDto) {
    const email = dto.student_email.toLowerCase();
    const existing = await this.prisma.users.findFirst({
      where: { OR: [{ student_email: email }, { student_id: dto.student_id }] },
    });
    if (existing) {
      throw new ConflictException('Student ID or email already registered');
    }

    const hash = await bcrypt.hash(dto.password, 10);
    const bonus = Number(process.env.SIGNUP_BONUS_POINTS ?? 0);

    // User and wallet are created together so every user always has a wallet.
    const user = await this.prisma.$transaction(async (tx) => {
      const created = await tx.users.create({
        data: {
          student_id: dto.student_id,
          student_name: dto.student_name,
          student_email: email,
          password: hash,
        },
      });
      await tx.wallets.create({ data: { user_id: created.user_id } });
      if (bonus > 0) {
        await this.points.credit(
          tx,
          created.user_id,
          bonus,
          LedgerType.SIGNUP_BONUS,
          'Welcome bonus',
        );
      }
      return created;
    });

    return this.issueToken(user);
  }

  async login(dto: LoginDto) {
    const user = await this.prisma.users.findUnique({
      where: { student_email: dto.student_email.toLowerCase() },
    });
    if (!user || !(await bcrypt.compare(dto.password, user.password))) {
      throw new UnauthorizedException('Wrong email or password');
    }
    return this.issueToken(user);
  }

  private async issueToken(user: Parameters<typeof toPublicUser>[0]) {
    const access_token = await this.jwt.signAsync({
      sub: user.user_id,
      email: user.student_email,
    });
    return { access_token, user: toPublicUser(user) };
  }
}
