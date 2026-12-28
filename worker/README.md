# REXX API Gateway (`worker/`)

Serverless **Cloudflare Workers Free Tier** gateway (never sleeps, zero card required).
All AI API keys live **only** as Worker secrets — never inside the Android APK.

## Free-Tier Limits & Exhaustion Behavior (Verified Dec 2026)

| Service | Free-Tier Limit | What Happens When Exhausted |
| :--- | :--- | :--- |
| **Cloudflare Workers** | `100,000` req/day, `10 ms` CPU/invocation, `5 GB` SQLite Durable Objects | Hard-stops at `00:00 UTC`. App displays clean quota notice; local rule commands continue working. |
| **Gemini STT (`gemini-transcribe-1`)** | `30` RPM, `100K` TPM, `300` RPD | Worker automatically **fails over to Groq Whisper** (`whisper-large-v3-turbo`). |
| **Groq Whisper (`whisper-large-v3-turbo`)** | `10` RPM, `100` RPD, `1,800` sec/hr, `7,200` sec/day | Worker returns `429 quota_exhausted`; app tells the user clearly without crashing. |
| **Gemini Intent/Email (`gemini-3.5-flash-lite`)** | Dynamic AI Studio free tier (~`1,500` RPD shared) | Worker automatically **fails over to Groq (`openai/gpt-oss-20b`)**. |
| **Per-User Durable Object Cap** | `20` req/min, `200` req/day (configurable in `wrangler.toml`) | Returns `429` with `retryAfterSeconds` so one user cannot drain shared free quotas. |

> Note: On the Gemini API free tier, submitted audio/text may be used by Google to improve its products. REXX replaces phone numbers, emails, OTPs, and message bodies with placeholders before calling `/v1/intent`.

## Deploy Steps
```powershell
cd worker
npm install
npm run typecheck
npx wrangler login
npx wrangler secret put GEMINI_API_KEY
npx wrangler secret put GROQ_API_KEY
npx wrangler deploy
```

Then add the printed Worker URL to `gradle.properties`:
```properties
REXX_WORKER_BASE_URL=https://rexx-gemini-proxy.<your-subdomain>.workers.dev
```
Check health anytime:
```powershell
curl https://rexx-gemini-proxy.<your-subdomain>.workers.dev/health
```
