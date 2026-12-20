import { Controller, Get, Query } from '@nestjs/common';
import { CurrentUser, type AuthUser } from '../common/current-user.decorator.js';
import { PaginationQueryDto } from '../common/pagination.dto.js';
import { WalletsService } from './wallets.service.js';

@Controller('wallet')
export class WalletsController {
  constructor(private readonly wallets: WalletsService) {}

  @Get()
  mine(@CurrentUser() user: AuthUser) {
    return this.wallets.getMine(user.userId);
  }

  @Get('ledger')
  ledger(@CurrentUser() user: AuthUser, @Query() q: PaginationQueryDto) {
    return this.wallets.ledger(user.userId, q);
  }
}
