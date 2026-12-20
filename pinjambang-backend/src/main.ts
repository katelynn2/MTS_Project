import 'dotenv/config';
import { ValidationPipe } from '@nestjs/common';
import { NestFactory } from '@nestjs/core';
import type { NestExpressApplication } from '@nestjs/platform-express';
import { AppModule, ObserveInstrument } from './app.module.js';
import { UPLOAD_DIR } from './uploads/uploads.controller.js';

async function bootstrap() {
  const app = await NestFactory.create<NestExpressApplication>(AppModule, {
    instrument: ObserveInstrument,
  });
  app.enableCors();
  app.useGlobalPipes(
    new ValidationPipe({
      whitelist: true,
      forbidNonWhitelisted: true,
      transform: true,
    }),
  );
  app.enableShutdownHooks();
  // Uploaded item photos, public so the app can show them without a token.
  app.useStaticAssets(UPLOAD_DIR, { prefix: '/uploads/' });

  // 0.0.0.0 so the Android emulator (10.0.2.2) and phones on the LAN can reach it.
  await app.listen(process.env.PORT ?? 3001, '0.0.0.0');
}
void bootstrap();
