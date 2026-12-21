import 'dotenv/config';
import fs from 'node:fs';
import path from 'node:path';

import { PrismaMariaDb } from '@prisma/adapter-mariadb';
import { PrismaClient } from '../generated/prisma/client.js';

const databaseUrl = process.env.DATABASE_URL;

if (!databaseUrl) {
  throw new Error('DATABASE_URL is not defined');
}

const url = new URL(databaseUrl);

const adapter = new PrismaMariaDb({
  host: url.hostname,
  port: Number(url.port || 3306),
  user: decodeURIComponent(url.username),
  password: decodeURIComponent(url.password),
  database: decodeURIComponent(url.pathname.replace(/^\//, '')),
  connectionLimit: 5,
  connectTimeout: 10_000,
  // Remote hosts (e.g. TiDB Cloud) set sslmode in the URL; local MySQL/XAMPP does not use SSL.
  ssl: url.searchParams.has('sslmode')
    ? {
        ca: fs.readFileSync(
          path.resolve(process.cwd(), 'certs/isrgrootx1.pem'),
          'utf8',
        ),
      }
    : undefined,
});

export const db = new PrismaClient({
  adapter,
});