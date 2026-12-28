import { createHash, randomBytes, randomUUID, scrypt as scryptCallback, timingSafeEqual } from 'node:crypto';
import { promisify } from 'node:util';
import { SignJWT } from 'jose';

const scrypt = promisify(scryptCallback);
const ACCESS_TTL_SECONDS = 15 * 60;
const REFRESH_TTL_DAYS = 30;
const ISSUER = 'lmline-api';
const AUDIENCE = 'lmline-android';
const EMAIL_RE = /^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$/;
const USERNAME_RE = /^[a-zA-Z0-9_]{3,24}$/;

function hashRefreshToken(token) {
  return createHash('sha256').update(token).digest('hex');
}

async function hashPassword(password) {
  const salt = randomBytes(16);
  const derived = await scrypt(password, salt, 64, { N: 16384, r: 8, p: 1, maxmem: 64 * 1024 * 1024 });
  return `scrypt$16384$8$1$${salt.toString('base64url')}$${Buffer.from(derived).toString('base64url')}`;
}

async function verifyPassword(password, encoded) {
  try {
    const [scheme, n, r, p, saltText, hashText] = encoded.split('$');
    if (scheme !== 'scrypt' || Number(n) !== 16384 || Number(r) !== 8 || Number(p) !== 1) return false;
    const expected = Buffer.from(hashText, 'base64url');
    const actual = Buffer.from(await scrypt(password, Buffer.from(saltText, 'base64url'), expected.length, {
      N: Number(n), r: Number(r), p: Number(p), maxmem: 64 * 1024 * 1024
    }));
    return expected.length === actual.length && timingSafeEqual(expected, actual);
  } catch {
    return false;
  }
}

async function createTokenPair(pool, userId, secret) {
  const sessionId = randomUUID();
  const refreshToken = randomBytes(32).toString('base64url');
  const expiresAt = new Date(Date.now() + REFRESH_TTL_DAYS * 24 * 60 * 60 * 1000);
  await pool.query(
    'INSERT INTO auth_sessions (id, user_id, refresh_token_hash, expires_at) VALUES ($1,$2,$3,$4)',
    [sessionId, userId, hashRefreshToken(refreshToken), expiresAt]
  );
  const accessToken = await new SignJWT({ sid: sessionId })
    .setProtectedHeader({ alg: 'HS256', typ: 'JWT' })
    .setIssuer(ISSUER).setAudience(AUDIENCE).setSubject(userId)
    .setJti(randomUUID()).setIssuedAt().setExpirationTime(`${ACCESS_TTL_SECONDS}s`)
    .sign(new TextEncoder().encode(secret));
  return {
    accessToken,
    refreshToken,
    tokenType: 'Bearer',
    expiresIn: ACCESS_TTL_SECONDS,
    refreshExpiresAt: expiresAt.toISOString()
  };
}

function invalidCredentials(reply) {
  return reply.code(401).send({
    error: { code: 'INVALID_CREDENTIALS', message: 'Email/user ID or password is incorrect' }
  });
}

export function registerAuthRoutes(app, { pool, secret }) {
  app.post('/api/v1/auth/register', async (request, reply) => {
    const body = request.body;
    if (!body || typeof body !== 'object' || Array.isArray(body)) {
      return reply.code(400).send({ error: { code: 'INVALID_INPUT', message: 'An account object is required' } });
    }
    const email = typeof body.email === 'string' ? body.email.trim().toLowerCase() : '';
    const username = typeof body.username === 'string' ? body.username.trim().toLowerCase() : '';
    const password = body.password;
    const displayName = typeof body.displayName === 'string' ? body.displayName.trim() : username;
    if (!EMAIL_RE.test(email) || email.length > 254 ||
        !USERNAME_RE.test(username) ||
        typeof password !== 'string' || password.length < 10 || password.length > 128 ||
        displayName.length < 1 || displayName.length > 60 ||
        Object.keys(body).some(key => !['email', 'username', 'password', 'displayName'].includes(key))) {
      return reply.code(400).send({
        error: { code: 'INVALID_REGISTRATION', message: 'Provide a valid email, user ID (3-24 letters, numbers or underscore), password (10-128 characters), and display name (1-60 characters)' }
      });
    }
    const passwordHash = await hashPassword(password);
    const userId = randomUUID();
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const created = await client.query(
        'INSERT INTO app_users (id, email, username, password_hash, display_name) VALUES ($1,$2,$3,$4,$5) RETURNING id, email, username, display_name AS "displayName", about, created_at AS "createdAt", updated_at AS "updatedAt"',
        [userId, email, username, passwordHash, displayName]
      );
      await client.query('COMMIT');
      const tokens = await createTokenPair(pool, userId, secret);
      return reply.code(201).send({ profile: created.rows[0], ...tokens });
    } catch (error) {
      await client.query('ROLLBACK');
      if (error.code === '23505') {
        return reply.code(409).send({ error: { code: 'ACCOUNT_IDENTIFIER_TAKEN', message: 'Email or user ID is already registered' } });
      }
      throw error;
    } finally {
      client.release();
    }
  });

  app.post('/api/v1/auth/login', async (request, reply) => {
    const body = request.body;
    const identifier = typeof body?.identifier === 'string' ? body.identifier.trim().toLowerCase() : '';
    const password = body?.password;
    if (!identifier || identifier.length > 254 || typeof password !== 'string' || password.length < 1 || password.length > 128 ||
        Object.keys(body ?? {}).some(key => !['identifier', 'password'].includes(key))) {
      return reply.code(400).send({ error: { code: 'INVALID_INPUT', message: 'A user ID/email and password are required' } });
    }
    const result = await pool.query(
      'SELECT id, email, username, display_name AS "displayName", about, password_hash FROM app_users WHERE email=$1 OR username=$1 LIMIT 1',
      [identifier]
    );
    const user = result.rows[0];
    if (!user?.password_hash || !(await verifyPassword(password, user.password_hash))) return invalidCredentials(reply);
    const tokens = await createTokenPair(pool, user.id, secret);
    const { password_hash: _passwordHash, ...profile } = user;
    return { profile, ...tokens };
  });

  app.post('/api/v1/auth/refresh', async (request, reply) => {
    const refreshToken = request.body?.refreshToken;
    if (typeof refreshToken !== 'string' || refreshToken.length < 32 || refreshToken.length > 128 ||
        Object.keys(request.body ?? {}).some(key => key !== 'refreshToken')) {
      return reply.code(400).send({ error: { code: 'INVALID_INPUT', message: 'A refresh token is required' } });
    }
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const current = await client.query(
        'SELECT id, user_id FROM auth_sessions WHERE refresh_token_hash=$1 AND revoked_at IS NULL AND expires_at > now() FOR UPDATE',
        [hashRefreshToken(refreshToken)]
      );
      if (!current.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(401).send({ error: { code: 'INVALID_REFRESH_TOKEN', message: 'Refresh token is invalid, expired or already used' } });
      }
      const nextRefresh = randomBytes(32).toString('base64url');
      const expiresAt = new Date(Date.now() + REFRESH_TTL_DAYS * 24 * 60 * 60 * 1000);
      await client.query(
        'UPDATE auth_sessions SET refresh_token_hash=$2, expires_at=$3, updated_at=now() WHERE id=$1',
        [current.rows[0].id, hashRefreshToken(nextRefresh), expiresAt]
      );
      await client.query('COMMIT');
      const accessToken = await new SignJWT({ sid: current.rows[0].id })
        .setProtectedHeader({ alg: 'HS256', typ: 'JWT' })
        .setIssuer(ISSUER).setAudience(AUDIENCE).setSubject(current.rows[0].user_id)
        .setJti(randomUUID()).setIssuedAt().setExpirationTime(`${ACCESS_TTL_SECONDS}s`)
        .sign(new TextEncoder().encode(secret));
      return {
        accessToken, refreshToken: nextRefresh, tokenType: 'Bearer',
        expiresIn: ACCESS_TTL_SECONDS, refreshExpiresAt: expiresAt.toISOString()
      };
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally {
      client.release();
    }
  });

  app.post('/api/v1/auth/logout', async (request, reply) => {
    const refreshToken = request.body?.refreshToken;
    if (typeof refreshToken !== 'string' || refreshToken.length < 32 || refreshToken.length > 128 ||
        Object.keys(request.body ?? {}).some(key => key !== 'refreshToken')) {
      return reply.code(400).send({ error: { code: 'INVALID_INPUT', message: 'A refresh token is required' } });
    }
    await pool.query(
      'UPDATE auth_sessions SET revoked_at=now(), updated_at=now() WHERE refresh_token_hash=$1 AND revoked_at IS NULL',
      [hashRefreshToken(refreshToken)]
    );
    return reply.code(204).send();
  });
}
