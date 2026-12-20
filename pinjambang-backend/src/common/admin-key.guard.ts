import {
  CanActivate,
  ExecutionContext,
  ForbiddenException,
  Injectable,
} from '@nestjs/common';

/**
 * Protects admin-only routes (rewards management, redemption status).
 * The caller must send header `x-admin-key` equal to ADMIN_KEY in .env.
 */
@Injectable()
export class AdminKeyGuard implements CanActivate {
  canActivate(context: ExecutionContext): boolean {
    const expected = process.env.ADMIN_KEY;
    const given = context.switchToHttp().getRequest().headers['x-admin-key'];
    if (!expected || given !== expected) {
      throw new ForbiddenException('Admin key required');
    }
    return true;
  }
}
