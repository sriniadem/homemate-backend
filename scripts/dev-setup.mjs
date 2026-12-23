#!/usr/bin/env node
// Local development setup: creates .env from .env.example if missing, then appends any missing
// development-only keys. Existing values are never changed. .env is git-ignored; never commit it.
//
//   node scripts/dev-setup.mjs
//
// DEV_JWT_PRIVATE_KEY / DEV_JWT_PUBLIC_KEY  RSA-2048 pair of the local token issuer (scripts/mint-dev-token.mjs)
// DEV_CRYPTO_KEK                            local key-encryption key for data keys (ADR-018, local provider only)
// DEV_CRYPTO_BLIND_INDEX_KEY                local HMAC key for blind indexes
import { generateKeyPairSync, randomBytes } from 'node:crypto';
import { existsSync, copyFileSync, readFileSync, appendFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const envFile = join(root, '.env');

if (!existsSync(envFile)) {
  copyFileSync(join(root, '.env.example'), envFile);
  console.log('Created .env from .env.example. Change POSTGRES_PASSWORD before first start.');
}

const existing = new Set(
  readFileSync(envFile, 'utf8')
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter((line) => line && !line.startsWith('#') && line.includes('='))
    .map((line) => line.slice(0, line.indexOf('=')).trim()),
);

const additions = [];
const add = (key, value) => {
  if (!existing.has(key)) additions.push(`${key}=${value}`);
};

if (!existing.has('DEV_JWT_PRIVATE_KEY') || !existing.has('DEV_JWT_PUBLIC_KEY')) {
  if (existing.has('DEV_JWT_PRIVATE_KEY') !== existing.has('DEV_JWT_PUBLIC_KEY')) {
    console.error('Only one of DEV_JWT_PRIVATE_KEY / DEV_JWT_PUBLIC_KEY is set in .env. Remove it and rerun.');
    process.exit(1);
  }
  const { privateKey, publicKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
  add('DEV_JWT_PRIVATE_KEY', privateKey.export({ type: 'pkcs8', format: 'der' }).toString('base64'));
  add('DEV_JWT_PUBLIC_KEY', publicKey.export({ type: 'spki', format: 'der' }).toString('base64'));
}
add('DEV_JWT_ISSUER', 'http://localhost/homemate-dev');
add('DEV_JWT_CLIENT_ID', 'homemate-mobile-dev');
add('DEV_CRYPTO_KEK', randomBytes(32).toString('base64'));
add('DEV_CRYPTO_BLIND_INDEX_KEY', randomBytes(32).toString('base64'));

if (additions.length === 0) {
  console.log('.env already has all development keys; nothing changed.');
} else {
  const current = readFileSync(envFile, 'utf8');
  const prefix = current.endsWith('\n') || current.length === 0 ? '' : '\n';
  appendFileSync(
    envFile,
    `${prefix}\n# Development-only keys added by scripts/dev-setup.mjs. Losing DEV_CRYPTO_KEK makes local\n` +
      `# encrypted data unreadable (reset the local database). Never reuse these outside local development.\n` +
      `${additions.join('\n')}\n`,
  );
  console.log(`Added to .env: ${additions.map((line) => line.split('=')[0]).join(', ')}`);
}
