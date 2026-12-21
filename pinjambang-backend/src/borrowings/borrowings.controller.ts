import { Body, Controller, Get, Param, ParseIntPipe, Patch, Post, Query } from '@nestjs/common';
import { CurrentUser, type AuthUser } from '../common/current-user.decorator.js';
import { CreateBorrowingDto, ListBorrowingsQueryDto } from './borrowings.dto.js';
import { BorrowingsService } from './borrowings.service.js';

@Controller('borrowings')
export class BorrowingsController {
  constructor(
    private readonly borrowings: BorrowingsService,
  ) {}

  @Post()
  create(
    @CurrentUser() user: AuthUser,
    @Body() dto: CreateBorrowingDto,
  ) {
    return this.borrowings.create(user.userId, dto);
  }

  @Get()
  list(
    @CurrentUser() user: AuthUser,
    @Query() q: ListBorrowingsQueryDto,
  ) {
    return this.borrowings.list(user.userId, q);
  }

  @Get(':id')
  get(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.borrowings.get(user.userId, id);
  }

  @Patch(':id/approve')
  approve(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.borrowings.approve(user.userId, id);
  }

  @Patch(':id/reject')
  reject(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.borrowings.reject(user.userId, id);
  }

  @Patch(':id/cancel')
  cancel(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.borrowings.cancel(user.userId, id);
  }

  @Patch(':id/handed-over')
  markHandedOver(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.borrowings.markHandedOver(user.userId, id);
  }

  @Patch(':id/confirm-received')
  confirmReceived(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.borrowings.confirmReceived(user.userId, id);
  }

  @Patch(':id/mark-returned')
  markReturned(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.borrowings.markReturned(user.userId, id);
  }

  @Patch(':id/complete')
  complete(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.borrowings.complete(user.userId, id);
  }
}