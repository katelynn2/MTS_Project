import { Module } from '@nestjs/common';
import { createObserveModule } from '@nestjs/observe';
import { AppController } from './app.controller.js';
import { AppService } from './app.service.js';
import { AuthModule } from './auth/auth.module.js';
import { BorrowingsModule } from './borrowings/borrowings.module.js';
import { ItemsModule } from './items/items.module.js';
import { PointsModule } from './points/points.module.js';
import { PrismaModule } from './prisma/prisma.module.js';
import { RedemptionsModule } from './redemptions/redemptions.module.js';
import { RewardsModule } from './rewards/rewards.module.js';
import { UsersModule } from './users/users.module.js';
import { UploadsModule } from './uploads/uploads.module.js';
import { WalletsModule } from './wallets/wallets.module.js';

export const { ObserveModule, ObserveInstrument } = createObserveModule();

@Module({
  imports: [
    PrismaModule,
    PointsModule,
    AuthModule,
    UsersModule,
    ItemsModule,
    BorrowingsModule,
    WalletsModule,
    RewardsModule,
    RedemptionsModule,
    UploadsModule,

    // Observability only runs when real keys are set in .env.
    ...(process.env.OBSERVE_APP_KEY && process.env.OBSERVE_APP_SECRET
      ? [
          ObserveModule.forRoot({
            appKey: process.env.OBSERVE_APP_KEY,
            appSecret: process.env.OBSERVE_APP_SECRET,
            serviceId: 'pinjambang-backend',
          }),
        ]
      : []),
  ],
  controllers: [AppController],
  providers: [AppService],
})
export class AppModule {}
