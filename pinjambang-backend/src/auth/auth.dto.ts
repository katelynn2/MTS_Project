import { IsEmail, IsNotEmpty, IsString, MaxLength, MinLength } from 'class-validator';

export class RegisterDto {
  @IsString()
  @IsNotEmpty()
  @MaxLength(30)
  student_id: string;

  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  student_name: string;

  @IsEmail()
  @MaxLength(150)
  student_email: string;

  @IsString()
  @MinLength(8)
  @MaxLength(72)
  password: string;
}

export class LoginDto {
  @IsEmail()
  student_email: string;

  @IsString()
  @IsNotEmpty()
  password: string;
}
