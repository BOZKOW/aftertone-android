# Hosted Vibe Visualizer service

Status: dedicated implementation is in [backend/](../backend/README.md), tested locally but deployed in disabled mode and not yet the Android default. Target: https://vibe.bozkow.cz through a Cloudflare Worker and service-authenticated Cloudflare Tunnel to the dedicated PC. No existing self-hosted installation is silently redirected before the service is ready.

## Access without accounts

Normal lyrics use must require no login. Provision anonymous installation credentials instead: generate a non-exportable signing key in Android Keystore; obtain a single-use server challenge; complete Cloudflare Turnstile in a browser only when abuse screening requires it; verify its token server-side and bind a short-lived access credential to the installation public key. Authenticate requests by signature, method, canonical path, body hash, timestamp and a replay-protected nonce. Never place a shared service token, Spicy secret or Turnstile secret in the APK. Installation keys identify installations, not people; reinstall recovery must not assume a user account.

This limits abuse; it does not prove that an open-source client is unmodified. Enforce installation and IP quotas, a global upstream budget, registration throttling, and revocation. Do not rely on User-Agent, an origin allowlist, package name or an APK-embedded secret as authentication. Turnstile results are single-use; do not cache successful challenge tokens.

## Cloudflare components

- Workers: versioned request validation, signed installation credentials, bounded upstream requests, error mapping and health/readiness endpoints.
- Durable Objects: atomic challenge/nonce consumption, installation quotas and single-flight upstream lookups. A quota must not depend on eventually consistent KV reads.
- Future D1: installation revocation state and migrations; the initial implementation uses short-lived signed grants bound to public keys. Retain minimal data; no plaintext IP history or song listening history.
- Cache API/KV: lyrics cache with absolute expiry (default seven days, never over thirty), negative cache with short expiry. Preserve provider, uploader/maker URLs and all upstream attribution fields. Cache keys include validated recording identity and provider policy; never reuse an arbitrary successful response for a different title.
- Origin environment: Spicy secret. Worker secrets: origin authentication credentials (plus optional Access credentials), credential-signing key and Turnstile secret. No secrets in wrangler configuration, Git, crash reports, Android backups or application logs. Rotate signing keys with key IDs and bounded overlap.

Use a custom domain vibe.bozkow.cz, disable public workers.dev routes, and apply WAF/rate limits to registration and lookup routes. Separate staging credentials/storage from production. Cloudflare account provisioning and DNS access are required before deployment can be verified.

## API boundary

Expose app-specific lookup operations, not an arbitrary upstream URL proxy or lyrics export tool. Bound input length, validate Spotify IDs/ISRC, title/artist/version/duration matching, timeout and response size. Allowlist upstream hosts and paths. Never forward a user-provided Authorization header to a lyrics provider. Do not serve raw upstream failures or echo credentials. Preserve attribution and removal/expiry rules.

Keep the current Android response model for initial migration, then version the contract. Use structured retryable errors, Retry-After, cancellation, jittered backoff and provider circuit breakers. Do not retry commands that could have already changed playback. Public lyric sources may continue directly on-device when their policies permit it; a hosted provider outage must not break local TTML or local playback.

## Spotify playback is separate

Normal lyrics, local files and Android media-session following remain account-free. Spotify cross-device state/control requires optional Spotify authorization with appropriate scopes; anonymous lyrics access cannot grant access to someone's Spotify account. Keep client credentials separate from installation credentials. Never share a playback account among users.

Use Android's monotonic media-session clock for a matching local session, Spotify Web API progress/device state when following remote Spotify playback, and an explicit authority switch when the route changes. Discard responses belonging to a superseded track/request. Freeze clock on confirmed pause; interpolate only while playing at the reported speed. A missing session is unknown state, not evidence that local playback should resume. Respect Spotify account, app quota and Premium requirements for playback control.

## Rollout gates

Before changing the Android default: provision Cloudflare resources/secrets, implement and test anonymous registration/signatures/replay checks and budget enforcement; verify live provider contracts and local-file matching; deploy staging; test on the S21 FE and a remotely playing Spotify device; then deploy production and remove self-hosting setup from the app. Retain local TTML and non-Spotify session behavior throughout. Test outages, credential expiry, rate limits, cache expiry, recording variants, Android process recreation, pause/seek/skip and remote-to-local handoff.
