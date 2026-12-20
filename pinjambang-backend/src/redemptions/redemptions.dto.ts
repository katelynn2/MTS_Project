import { IsIn, IsInt } from 'class-validator';

export const RedemptionStatus = {
  PENDING: 'PENDING',
  CLAIMED: 'CLAIMED',
  CANCELLED: 'CANCELLED',
} as const;

export class CreateRedemptionDto {
  @IsInt()
  reward_id: number;
}

export class UpdateRedemptionStatusDto {
  /** CLAIMED: reward handed over. CANCELLED: points and stock are returned. */
  @IsIn([RedemptionStatus.CLAIMED, RedemptionStatus.CANCELLED])
  status: string;
}
