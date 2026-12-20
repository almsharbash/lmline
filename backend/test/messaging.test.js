import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import pg from 'pg';
import { SignJWT } from 'jose';
import { randomUUID } from 'node:crypto';
import { buildServer } from '../src/server.js';

const { Pool } = pg;
const secret = 'lm-line-ci-test-secret-which-is-long-enough-32-bytes';
let pool;
let app;
let tokenA;
let tokenB;
let userA;
let userB;

before(async () => {
  assert.ok(process.env.DATABASE_URL, 'DATABASE_URL is required for integration tests');
  pool = new Pool({ connectionString: process.env.DATABASE_URL });
  const migration = await readFile(new URL('../db/migrations/001_initial.sql', import.meta.url), 'utf8');
  await pool.query(migration);
  app = await buildServer({ pool, secret });
  userA = randomUUID();
  userB = randomUUID();
  await pool.query('INSERT INTO app_users (id) VALUES ($1), ($2)', [userA, userB]);
  const makeToken = (sub) => new SignJWT({}).setProtectedHeader({ alg: 'HS256' })
    .setSubject(sub).setIssuedAt().setExpirationTime('5m')
    .sign(new TextEncoder().encode(secret));
  tokenA = await makeToken(userA);
  tokenB = await makeToken(userB);
});

after(async () => {
  if (app) await app.close();
});

test('health is public and readiness checks PostgreSQL', async () => {
  const health = await app.inject({ method: 'GET', url: '/health' });
  assert.equal(health.statusCode, 200);
  const ready = await app.inject({ method: 'GET', url: '/ready' });
  assert.equal(ready.statusCode, 200);
});

test('rejects missing and invalid access tokens', async () => {
  const missing = await app.inject({ method: 'GET', url: '/api/v1/conversations' });
  assert.equal(missing.statusCode, 401);
  const invalid = await app.inject({ method: 'GET', url: '/api/v1/conversations', headers: { authorization: 'Bearer invalid' } });
  assert.equal(invalid.statusCode, 401);
  const malformedSubject = await new SignJWT({}).setProtectedHeader({ alg: 'HS256' })
    .setSubject('not-a-uuid').setExpirationTime('5m').sign(new TextEncoder().encode(secret));
  const malformed = await app.inject({
    method: 'GET', url: '/api/v1/conversations',
    headers: { authorization: `Bearer ${malformedSubject}` }
  });
  assert.equal(malformed.statusCode, 401);
});

test('conversation creation rejects members without an existing account', async () => {
  const response = await app.inject({
    method: 'POST', url: '/api/v1/conversations',
    headers: { authorization: `Bearer ${tokenA}` },
    payload: { id: randomUUID(), kind: 'direct', memberIds: [randomUUID()] }
  });
  assert.equal(response.statusCode, 404);
  assert.equal(response.json().error.code, 'MEMBER_NOT_FOUND');
});

test('direct conversations require exactly two distinct members', async () => {
  const response = await app.inject({
    method: 'POST', url: '/api/v1/conversations',
    headers: { authorization: `Bearer ${tokenA}` },
    payload: { id: randomUUID(), kind: 'direct', memberIds: [userA] }
  });
  assert.equal(response.statusCode, 400);
  assert.equal(response.json().error.code, 'INVALID_MEMBERS');
});

test('two members can exchange persisted messages and retries do not duplicate', async () => {
  const conversationId = randomUUID();
  const created = await app.inject({
    method: 'POST', url: '/api/v1/conversations',
    headers: { authorization: `Bearer ${tokenA}` },
    payload: { id: conversationId, kind: 'direct', memberIds: [userB] }
  });
  assert.equal(created.statusCode, 201);

  const clientMessageId = randomUUID();
  const send = () => app.inject({
    method: 'POST', url: `/api/v1/conversations/${conversationId}/messages`,
    headers: { authorization: `Bearer ${tokenA}` },
    payload: { clientMessageId, body: 'Hello from integration test' }
  });
  const first = await send();
  const retry = await send();
  assert.equal(first.statusCode, 201);
  assert.equal(retry.statusCode, 201);
  assert.equal(first.json().id, retry.json().id);

  const history = await app.inject({
    method: 'GET', url: `/api/v1/conversations/${conversationId}/messages`,
    headers: { authorization: `Bearer ${tokenB}` }
  });
  assert.equal(history.statusCode, 200);
  assert.equal(history.json().items.length, 1);
  assert.equal(history.json().items[0].body, 'Hello from integration test');

  const outsiderToken = await new SignJWT({}).setProtectedHeader({ alg: 'HS256' })
    .setSubject(randomUUID()).setExpirationTime('5m')
    .sign(new TextEncoder().encode(secret));
  const outsider = await app.inject({
    method: 'GET', url: `/api/v1/conversations/${conversationId}/messages`,
    headers: { authorization: `Bearer ${outsiderToken}` }
  });
  assert.equal(outsider.statusCode, 404);
});
