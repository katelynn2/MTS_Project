import {
  Body,
  Controller,
  Get,
  Param,
  ParseIntPipe,
  Patch,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { AdminKeyGuard } from '../common/admin-key.guard.js';
import { CurrentUser, type AuthUser } from '../common/current-user.decorator.js';
import { PaginationQueryDto } from '../common/pagination.dto.js';
import { Public } from '../common/public.decorator.js';
import { CreateRedemptionDto, UpdateRedemptionStatusDto } from './redemptions.dto.js';
import { RedemptionsService } from './redemptions.service.js';

@Controller('redemptions')
export class RedemptionsController {
  constructor(private readonly redemptions: RedemptionsService) {}

  @Post()
  redeem(@CurrentUser() user: AuthUser, @Body() dto: CreateRedemptionDto) {
    return this.redemptions.redeem(user.userId, dto.reward_id);
  }

  @Get()
  mine(@CurrentUser() user: AuthUser, @Query() q: PaginationQueryDto) {
    return this.redemptions.listMine(user.userId, q);
  }

  @Public()
  @UseGuards(AdminKeyGuard)
  @Patch(':id/status')
  setStatus(
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: UpdateRedemptionStatusDto,
  ) {
    return this.redemptions.setStatus(id, dto.status);
  }
}
