import { Module } from '@nestjs/common';
import { PrismaClient } from '../generated/prisma/client.js';
import { db } from './db.js';

const prismaProvider = {
  provide: PrismaClient,
  useValue: db,
};

@Module({
  providers: [prismaProvider],
  exports: [PrismaClient],
})
export class PrismaModule {}