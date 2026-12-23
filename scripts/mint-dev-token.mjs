#!/usr/bin/env node
// Mints an access token from the local development issuer (keys in .env, see scripts/dev-setup.mjs).
// The token imitates a Cognito access token (token_use=access, client_id). Local development only.
//
//   node scripts/mint-dev-token.mjs [--sub dev-user-1] [--email dev@example.com] [--ttl 3600]
//   curl -H "Authorization: Bearer $(node scripts/mint-dev-token.mjs)" http://localhost:8080/api/v1/...
import { createPrivateKey, randomUUID, sign } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const env = Object.fromEntries(
  readFileSync(join(root, '.env'), 'utf8')
    .split(/\r?\n/)
    .filter((line) => line.trim() && !line.trim().startsWith('#') && line.includes('='))
    .map((line) => [line.slice(0, line.indexOf('=')).trim(), line.slice(line.indexOf('=') + 1).trim()]),
);
if (!env.DEV_JWT_PRIVATE_KEY) {
  console.error('DEV_JWT_PRIVATE_KEY missing in .env. Run: node scripts/dev-setup.mjs');
  process.exit(1);
}

const { values } = parseArgs({
  options: {
    sub: { type: 'string', default: 'dev-user-1' },
    email: { type: 'string' },
    ttl: { type: 'string', default: '3600' },
  },
});
const ttl = Number.parseInt(values.ttl, 10);
if (!Number.isInteger(ttl) || ttl <= 0 || ttl > 86_400) {
  console.error('--ttl must be between 1 and 86400 seconds');
  process.exit(1);
}

const now = Math.floor(Date.now() / 1000);
const claims = {
  iss: env.DEV_JWT_ISSUER || 'http://localhost/homemate-dev',
  sub: values.sub,
  token_use: 'access',
  client_id: env.DEV_JWT_CLIENT_ID || 'homemate-mobile-dev',
  scope: 'openid email',
  jti: randomUUID(),
  iat: now,
  exp: now + ttl,
  ...(values.email ? { email: values.email } : {}),
};

const encode = (value) => Buffer.from(JSON.stringify(value)).toString('base64url');
const signingInput = `${encode({ alg: 'RS256', typ: 'JWT' })}.${encode(claims)}`;
const key = createPrivateKey({ key: Buffer.from(env.DEV_JWT_PRIVATE_KEY, 'base64'), format: 'der', type: 'pkcs8' });
const signature = sign('sha256', Buffer.from(signingInput), key).toString('base64url');
process.stdout.write(`${signingInput}.${signature}\n`);
