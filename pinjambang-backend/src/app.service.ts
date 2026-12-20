import { Injectable } from '@nestjs/common';
import { PrismaClient } from './generated/prisma/client.js';

@Injectable()
export class AppService {
  constructor(private readonly prisma: PrismaClient) {}

  getHello(): string {
    return 'Hello World!';
  }

  async health() {
    await this.prisma.$queryRaw`SELECT 1`;
    return { status: 'ok', database: 'connected' };
  }
}
