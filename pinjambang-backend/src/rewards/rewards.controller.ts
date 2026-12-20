import {
  Body,
  Controller,
  Get,
  Param,
  ParseIntPipe,
  Patch,
  Post,
  UseGuards,
} from '@nestjs/common';
import { AdminKeyGuard } from '../common/admin-key.guard.js';
import { Public } from '../common/public.decorator.js';
import { CreateRewardDto, UpdateRewardDto } from './rewards.dto.js';
import { RewardsService } from './rewards.service.js';

@Controller('rewards')
export class RewardsController {
  constructor(private readonly rewards: RewardsService) {}

  @Public()
  @Get()
  list() {
    return this.rewards.list();
  }

  @Public()
  @Get(':id')
  get(@Param('id', ParseIntPipe) id: number) {
    return this.rewards.get(id);
  }

  // Admin routes: no user JWT, but header x-admin-key is required.
  @Public()
  @UseGuards(AdminKeyGuard)
  @Post()
  create(@Body() dto: CreateRewardDto) {
    return this.rewards.create(dto);
  }

  @Public()
  @UseGuards(AdminKeyGuard)
  @Patch(':id')
  update(@Param('id', ParseIntPipe) id: number, @Body() dto: UpdateRewardDto) {
    return this.rewards.update(id, dto);
  }
}
