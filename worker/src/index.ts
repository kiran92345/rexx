import { createRemoteJWKSet, jwtVerify } from 'jose';

export interface Env {
  GEMINI_API_KEY: string;
  FIREBASE_PROJECT_ID: string;
  GEMINI_MODEL: string;
  RATE_LIMIT_PER_MINUTE: string;
  RATE_LIMIT_PER_DAY: string;
  USER_RATE_LIMITER: DurableObjectNamespace;
}

// Globally cached JWKS across warm Worker isolates (keeps CPU well below 10 ms free-tier limit).
const FIREBASE_JWKS = createRemoteJWKSet(
  new URL('https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com')
);

const ALLOWED_ACTIONS = new Set([
  'OPEN_APP',
  'SYSTEM_NAV',
  'CALL_CONTACT',
  'SEND_MESSAGE',
  'PLAY_YOUTUBE',
  'PLAY_MUSIC',
  'SET_ALARM',
  'SET_TIMER',
  'CREATE_CALENDAR_EVENT',
  'SET_FLASHLIGHT',
  'SET_VOLUME',
  'SET_BRIGHTNESS',
  'OPEN_PANEL',
  'MAPS_NAVIGATE',
  'WEB_SEARCH',
  'GET_WEATHER',
  'READ_NOTIFICATIONS',
  'OPEN_CAMERA',
  'TAKE_PHOTO',
  'UNKNOWN',
]);

const SYSTEM_INSTRUCTION = `You are a strict intent classifier for the REXX phone assistant.
Map the user's redacted command text to EXACTLY ONE entry in the JSON schema.
Never invent taps, scripts, or autonomous plans.
If the request involves banking, UPI, payments, passwords, OTPs, unlocking the phone, installing apps, purchases, or anything outside the allowed list, return action="UNKNOWN".
Placeholders like [PHONE], [EMAIL], [OTP], [MESSAGE] must remain untouched.`;

/**
 * SQLite-backed Durable Object providing atomic per-user rate limiting
 * on the Cloudflare Workers Free Tier (avoids KV's 1,000 writes/day limit).
 */
export class UserRateLimiter {
  private state: DurableObjectState;

  constructor(state: DurableObjectState) {
    this.state = state;
    this.state.blockConcurrencyWhile(async () => {
      this.state.storage.sql.exec(`
        CREATE TABLE IF NOT EXISTS quota (
          bucket_key TEXT PRIMARY KEY,
          count INTEGER NOT NULL,
          expires_at INTEGER NOT NULL
        ) WITHOUT ROWID
      `);
    });
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    const perMin = Number(url.searchParams.get('perMin') || '20');
    const perDay = Number(url.searchParams.get('perDay') || '200');
    const now = Date.now();
    const minKey = `m:${Math.floor(now / 60_000)}`;
    const dayKey = `d:${Math.floor(now / 86_400_000)}`;

    this.state.storage.sql.exec('DELETE FROM quota WHERE expires_at < ?', now);

    const checkAndInc = (key: string, limit: number, ttlMs: number): boolean => {
      const rows = this.state.storage.sql
        .exec('SELECT count FROM quota WHERE bucket_key = ?', key)
        .toArray();
      const current = rows.length > 0 ? Number(rows[0].count) : 0;
      if (current >= limit) return false;
      this.state.storage.sql.exec(
        'INSERT INTO quota (bucket_key, count, expires_at) VALUES (?, ?, ?) ON CONFLICT(bucket_key) DO UPDATE SET count = count + 1',
        key,
        current + 1,
        now + ttlMs
      );
      return true;
    };

    if (!checkAndInc(minKey, perMin, 120_000)) {
      return Response.json({ allowed: false, reason: 'minute_limit' }, { status: 429 });
    }
    if (!checkAndInc(dayKey, perDay, 172_800_000)) {
      return Response.json({ allowed: false, reason: 'daily_limit' }, { status: 429 });
    }
    return Response.json({ allowed: true });
  }
}

async function verifyFirebaseToken(request: Request, projectId: string): Promise<string | null> {
  const authHeader = request.headers.get('Authorization');
  if (!authHeader?.startsWith('Bearer ')) return null;
  const token = authHeader.slice(7).trim();
  if (!token) return null;
  try {
    const { payload } = await jwtVerify(token, FIREBASE_JWKS, {
      issuer: `https://securetoken.google.com/${projectId}`,
      audience: projectId,
    });
    return typeof payload.sub === 'string' && payload.sub.length > 0 ? payload.sub : null;
  } catch {
    return null;
  }
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (request.method === 'GET' && url.pathname === '/health') {
      return Response.json({ ok: true, model: env.GEMINI_MODEL || 'gemini-3.5-flash-lite' });
    }

    if (request.method !== 'POST') {
      return Response.json({ error: 'method_not_allowed' }, { status: 405 });
    }

    const uid = await verifyFirebaseToken(request, env.FIREBASE_PROJECT_ID);
    if (!uid) {
      return Response.json({ error: 'unauthorized' }, { status: 401 });
    }

    // Per-user atomic rate limiting via SQLite Durable Object
    const limiterId = env.USER_RATE_LIMITER.idFromName(uid);
    const limiterStub = env.USER_RATE_LIMITER.get(limiterId);
    const limitRes = await limiterStub.fetch(
      `https://limiter/check?perMin=${env.RATE_LIMIT_PER_MINUTE || 20}&perDay=${env.RATE_LIMIT_PER_DAY || 200}`
    );
    if (limitRes.status === 429) {
      return Response.json(
        { error: 'quota_exhausted', message: 'Daily or per-minute AI quota reached. Offline commands continue working.' },
        { status: 429 }
      );
    }

    if (url.pathname === '/v1/report') {
      const body = (await request.json().catch(() => ({}))) as { reason?: string; languageTag?: string };
      // Log only redacted metadata; never store personal text or transcripts.
      console.log(JSON.stringify({ event: 'ai_reply_reported', lang: body.languageTag || 'unknown', reason: String(body.reason || 'user_flag').slice(0, 80) }));
      return Response.json({ accepted: true });
    }

    if (url.pathname !== '/v1/intent') {
      return Response.json({ error: 'not_found' }, { status: 404 });
    }

    if (!env.GEMINI_API_KEY) {
      return Response.json({ error: 'gemini_not_configured' }, { status: 503 });
    }

    const reqBody = (await request.json().catch(() => null)) as {
      redactedText?: string;
      languageTag?: string;
    } | null;
    const redactedText = (reqBody?.redactedText || '').trim().slice(0, 300);
    const languageTag = (reqBody?.languageTag || 'en-IN').trim().slice(0, 10);
    if (!redactedText) {
      return Response.json({ error: 'empty_text' }, { status: 400 });
    }

    const model = env.GEMINI_MODEL || 'gemini-3.5-flash-lite';
    const geminiUrl = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`;

    const geminiRes = await fetch(geminiUrl, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-goog-api-key': env.GEMINI_API_KEY,
      },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: SYSTEM_INSTRUCTION }] },
        contents: [
          {
            role: 'user',
            parts: [{ text: `Language: ${languageTag}\nCommand: ${redactedText}` }],
          },
        ],
        generationConfig: {
          temperature: 0,
          responseMimeType: 'application/json',
          responseSchema: {
            type: 'OBJECT',
            properties: {
              action: { type: 'STRING', enum: Array.from(ALLOWED_ACTIONS) },
              target: { type: 'STRING' },
              query: { type: 'STRING' },
              channel: { type: 'STRING', enum: ['WHATSAPP', 'SMS'] },
              hour24: { type: 'INTEGER' },
              minute: { type: 'INTEGER' },
              durationSeconds: { type: 'INTEGER' },
              enabled: { type: 'BOOLEAN' },
              percent: { type: 'INTEGER' },
              navAction: { type: 'STRING', enum: ['HOME', 'BACK', 'RECENTS', 'NOTIFICATIONS', 'SCROLL_DOWN', 'SCROLL_UP'] },
              panel: { type: 'STRING', enum: ['WIFI', 'BLUETOOTH'] },
            },
            required: ['action'],
          },
        },
      }),
    });

    if (geminiRes.status === 429) {
      return Response.json(
        { error: 'upstream_quota_exhausted', message: 'Gemini free-tier quota temporarily exhausted. Offline commands still work.' },
        { status: 429 }
      );
    }
    if (!geminiRes.ok) {
      return Response.json({ error: 'upstream_error' }, { status: 502 });
    }

    const data = (await geminiRes.json()) as {
      candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
    };
    const rawJson = data.candidates?.[0]?.content?.parts?.[0]?.text;
    if (!rawJson) {
      return Response.json({ action: 'UNKNOWN' });
    }

    try {
      const parsed = JSON.parse(rawJson) as { action?: string };
      if (!parsed.action || !ALLOWED_ACTIONS.has(parsed.action)) {
        return Response.json({ action: 'UNKNOWN' });
      }
      return Response.json(parsed);
    } catch {
      return Response.json({ action: 'UNKNOWN' });
    }
  },
};
