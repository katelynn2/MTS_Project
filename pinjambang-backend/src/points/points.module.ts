import { Global, Module } from '@nestjs/common';
import { PointsService } from './points.service.js';

@Global()
@Module({
  providers: [PointsService],
  exports: [PointsService],
})
export class PointsModule {}
