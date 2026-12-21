import {
  IsDateString,
  IsIn,
  IsInt,
  IsOptional,
  IsString,
  MaxLength,
} from 'class-validator';

import { PaginationQueryDto } from '../common/pagination.dto.js';

export const BorrowStatus = {
  PENDING: 'PENDING',
  APPROVED: 'APPROVED',
  HANDED_OVER: 'HANDED_OVER',
  RECEIVED: 'RECEIVED',
  RETURNED: 'RETURNED',
  REJECTED: 'REJECTED',
  CANCELLED: 'CANCELLED',
  COMPLETED: 'COMPLETED',
} as const;

export const ACTIVE_BORROW_STATUSES = [
  BorrowStatus.PENDING,
  BorrowStatus.APPROVED,
  BorrowStatus.HANDED_OVER,
  BorrowStatus.RECEIVED,
  BorrowStatus.RETURNED,
];

export class CreateBorrowingDto {
  @IsInt()
  item_id: number;

  @IsDateString({ strict: true })
  borrow_date: string;

  @IsDateString({ strict: true })
  return_date: string;

  @IsOptional()
  @IsString()
  @MaxLength(1000)
  note?: string;
}

export class ListBorrowingsQueryDto extends PaginationQueryDto {
  @IsOptional()
  @IsIn(['borrower', 'owner'])
  role?: 'borrower' | 'owner';

  @IsOptional()
  @IsIn(Object.values(BorrowStatus))
  status?: string;
}