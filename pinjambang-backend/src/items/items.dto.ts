import { PartialType } from '@nestjs/mapped-types';
import { Type } from 'class-transformer';
import {
  IsIn,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsString,
  Matches,
  MaxLength,
  Min,
} from 'class-validator';
import { PaginationQueryDto } from '../common/pagination.dto.js';

export const ItemStatus = {
  AVAILABLE: 'AVAILABLE',
  BORROWED: 'BORROWED',
  UNAVAILABLE: 'UNAVAILABLE',
  ARCHIVED: 'ARCHIVED',
} as const;

export class CreateItemDto {
  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  name: string;

  @IsString()
  @IsNotEmpty()
  @MaxLength(80)
  category: string;

  @IsOptional()
  @IsString()
  description?: string;

  @IsString()
  @IsNotEmpty()
  @MaxLength(50)
  condition: string;

  /** Full http(s) URL, or a path from POST /uploads/image like /uploads/abc.jpg */
  @IsOptional()
  @Matches(/^(https?:\/\/\S+|\/uploads\/[\w.-]+)$/, {
    message: 'image_url must be an http(s) URL or an /uploads/ path',
  })
  @MaxLength(500)
  image_url?: string;

  @IsInt()
  @Min(0)
  points: number;

  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  location: string;
}

export class UpdateItemDto extends PartialType(CreateItemDto) {
  /** Owner may only toggle between AVAILABLE and UNAVAILABLE. */
  @IsOptional()
  @IsIn([ItemStatus.AVAILABLE, ItemStatus.UNAVAILABLE])
  status?: string;
}

export class ListItemsQueryDto extends PaginationQueryDto {
  @IsOptional()
  @IsString()
  search?: string;

  @IsOptional()
  @IsString()
  category?: string;

  @IsOptional()
  @IsIn(Object.values(ItemStatus))
  status?: string;

  @IsOptional()
  @Type(() => Number)
  @IsInt()
  owner_id?: number;
}
