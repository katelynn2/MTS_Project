import { Global, Module } from '@nestjs/common';
import { PrismaClient } from '../generated/prisma/client.js';
import { db } from './db.js';

const prismaProvider = {
  provide: PrismaClient,
  useValue: db,
};

// Global so every feature module can inject PrismaClient without importing this module.
@Global()
@Module({
  providers: [prismaProvider],
  exports: [PrismaClient],
})
export class PrismaModule {}