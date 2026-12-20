import { Body, Controller, Get, Param, ParseIntPipe, Patch } from '@nestjs/common';
import { CurrentUser, type AuthUser } from '../common/current-user.decorator.js';
import { ChangePasswordDto, UpdateProfileDto } from './users.dto.js';
import { UsersService } from './users.service.js';

@Controller('users')
export class UsersController {
  constructor(private readonly users: UsersService) {}

  @Get('me')
  me(@CurrentUser() user: AuthUser) {
    return this.users.getMe(user.userId);
  }

  @Patch('me')
  updateMe(@CurrentUser() user: AuthUser, @Body() dto: UpdateProfileDto) {
    return this.users.updateMe(user.userId, dto);
  }

  @Patch('me/password')
  changePassword(@CurrentUser() user: AuthUser, @Body() dto: ChangePasswordDto) {
    return this.users.changePassword(user.userId, dto);
  }

  @Get(':id')
  profile(@Param('id', ParseIntPipe) id: number) {
    return this.users.getPublicProfile(id);
  }
}
