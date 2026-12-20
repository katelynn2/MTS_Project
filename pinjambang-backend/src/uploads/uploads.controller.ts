import { randomBytes } from 'node:crypto';
import { mkdirSync } from 'node:fs';
import path from 'node:path';
import {
  BadRequestException,
  Controller,
  Post,
  UploadedFile,
  UseInterceptors,
} from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { diskStorage } from 'multer';

export const UPLOAD_DIR = path.resolve(process.cwd(), 'uploads');
mkdirSync(UPLOAD_DIR, { recursive: true });

const EXT_BY_MIME: Record<string, string> = {
  'image/jpeg': '.jpg',
  'image/png': '.png',
  'image/webp': '.webp',
};

@Controller('uploads')
export class UploadsController {
  /**
   * Multipart field `file` (JPEG, PNG or WebP, max 5 MB).
   * Returns a path such as /uploads/abc.jpg to store in items.image_url.
   */
  @Post('image')
  @UseInterceptors(
    FileInterceptor('file', {
      limits: { fileSize: 5 * 1024 * 1024 },
      fileFilter: (_req, file, cb) => {
        if (EXT_BY_MIME[file.mimetype]) cb(null, true);
        else cb(new BadRequestException('Only JPEG, PNG or WebP images'), false);
      },
      storage: diskStorage({
        destination: UPLOAD_DIR,
        filename: (_req, file, cb) =>
          cb(null, randomBytes(16).toString('hex') + EXT_BY_MIME[file.mimetype]),
      }),
    }),
  )
  upload(@UploadedFile() file?: Express.Multer.File) {
    if (!file) throw new BadRequestException('Field "file" is required');
    return { url: `/uploads/${file.filename}` };
  }
}
