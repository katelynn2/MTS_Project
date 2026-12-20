import { IsDateString, IsIn, IsInt, IsOptional, IsString, MaxLength } from 'class-validator';
import { PaginationQueryDto } from '../common/pagination.dto.js';

/**
 * PENDING -> APPROVED -> COMPLETED   (points move borrower -> owner on COMPLETED)
 * PENDING -> REJECTED | CANCELLED    (held points go back to the borrower)
 */
export const BorrowStatus = {
  PENDING: 'PENDING',
  APPROVED: 'APPROVED',
  REJECTED: 'REJECTED',
  CANCELLED: 'CANCELLED',
  COMPLETED: 'COMPLETED',
} as const;

export class CreateBorrowingDto {
  @IsInt()
  item_id: number;

  /** YYYY-MM-DD */
  @IsDateString({ strict: true })
  borrow_date: string;

  /** YYYY-MM-DD */
  @IsDateString({ strict: true })
  return_date: string;

  @IsOptional()
  @IsString()
  @MaxLength(1000)
  note?: string;
}

export class ListBorrowingsQueryDto extends PaginationQueryDto {
  /** borrower: requests I made; owner: requests for my items */
  @IsOptional()
  @IsIn(['borrower', 'owner'])
  role?: 'borrower' | 'owner';

  @IsOptional()
  @IsIn(Object.values(BorrowStatus))
  status?: string;
}
