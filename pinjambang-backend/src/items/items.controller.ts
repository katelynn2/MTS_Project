import {
  Body,
  Controller,
  Delete,
  Get,
  Param,
  ParseIntPipe,
  Patch,
  Post,
  Query,
} from '@nestjs/common';
import { CurrentUser, type AuthUser } from '../common/current-user.decorator.js';
import { Public } from '../common/public.decorator.js';
import { CreateItemDto, ListItemsQueryDto, UpdateItemDto } from './items.dto.js';
import { ItemsService } from './items.service.js';

@Controller('items')
export class ItemsController {
  constructor(private readonly items: ItemsService) {}

  @Public()
  @Get()
  list(@Query() q: ListItemsQueryDto) {
    return this.items.list(q);
  }

  @Public()
  @Get('categories')
  categories() {
    return this.items.categories();
  }

  @Get('mine')
  mine(@CurrentUser() user: AuthUser, @Query() q: ListItemsQueryDto) {
    return this.items.list({ ...q, owner_id: user.userId });
  }

  @Public()
  @Get(':id')
  get(@Param('id', ParseIntPipe) id: number) {
    return this.items.get(id);
  }

  @Post()
  create(@CurrentUser() user: AuthUser, @Body() dto: CreateItemDto) {
    return this.items.create(user.userId, dto);
  }

  @Patch(':id')
  update(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: UpdateItemDto,
  ) {
    return this.items.update(user.userId, id, dto);
  }

  @Delete(':id')
  remove(@CurrentUser() user: AuthUser, @Param('id', ParseIntPipe) id: number) {
    return this.items.remove(user.userId, id);
  }
}
