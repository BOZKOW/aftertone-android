# Dedicated Vibe Visualizer backend

This replaces the old combined web-app/helper server. It serves only authenticated app lyrics requests. There is no web player, Bridge, preference relay, remote update endpoint, shell command endpoint, or arbitrary URL proxy.

## Topology

Android → **https://vibe.bozkow.cz** → Cloudflare Worker → service-authenticated origin hostname → **Cloudflare Tunnel** → dedicated PC, Node origin bound to **127.0.0.1:8788**.

No public IP, router port forwarding, or publicly listening origin is needed. The tunnel makes an outbound connection. Keep the existing tunnel and other applications intact. Use a separate hostname such as `origin-vibe.bozkow.cz` for its origin route, requiring the strong server-only origin credential. Cloudflare Access service-token protection is an optional additional layer. Never remove origin credential validation.

The origin holds `SPICY_API_KEY`. The Worker holds only installation-signing/Turnstile secrets, the shared origin credential (and Access credentials only when that optional layer is configured). None belong in Android, URLs, source files, images or logs. All Android-to-domain and Worker-to-origin traffic is HTTPS with normal certificate validation. Localhost HTTP inside the dedicated PC is not an Internet endpoint.

## Status

Implemented: strict query validation, exact Spicy recording search, attribution passthrough, bounded upstream responses/timeouts/concurrency, anonymous signed installation grants and requests, atomic Durable Object quotas/replay prevention, localhost origin authentication, and an explicitly configured Worker enable switch. Tests run without dependencies using `node --test`. The current suite has 15 passing cases.

The origin is running in a separate hardened localhost-only container on the dedicated PC, reachable through the authenticated tunnel origin. The public Worker is enabled. Live checks verified HTTPS origin access, signed lyric requests, replay rejection, and anonymous Turnstile registration. The S21 FE completed verification and retrieved word-synced Spicy lyrics with attribution through this service.

The Android client implements Keystore-backed signing, the browser challenge/callback, and credential renewal near expiry. Legacy web pages and Bridge routes are retired (HTTP 410), with the original Nginx configuration backed up privately. Legacy API compatibility remains available for older clients. The container includes a private authenticated health check and rotating logs. Still outstanding: additional hosted-provider adapters, optional Spotify account playback integration, and retiring the legacy API compatibility service. On-device providers and local TTML continue to work independently.

There is deliberately no shared APK secret and no account/login requirement. A client creates a P-256 key in Android Keystore and registers its public JWK through `/v1/install` after a Turnstile `install` challenge. Grants last 24 hours. Normal GET requests carry a fresh timestamp, random nonce and an ECDSA SHA-256 signature bound to the exact path/query. Signature format is WebCrypto's 64-byte r||s; Android's DER-encoded ECDSA signatures need conversion. The canonical string is method, path plus query, base64url SHA-256 of empty body, timestamp in seconds, and nonce, joined with newlines. Registration and renewal are integrated in the Android preview.

An anonymous credential is abuse control, not proof an open-source client is unmodified. Keep registration/IP/installation/global quotas, Cloudflare WAF controls and budget alerts enabled. Do not rely on User-Agent or origin allowlists as authentication.

## Deployment prerequisites

1. Node 22+ on the origin, or the container example below. Run the origin as an unprivileged user. Copy secrets directly on the server into a permission-restricted environment file, outside the source directory. Use a unique random `ORIGIN_SECRET` of at least 32 characters and the existing Spicy key; do not transmit the key through chat.
2. Route a new Cloudflare Tunnel hostname to `http://127.0.0.1:8788`. Optionally add a Cloudflare Access service-token-only application for that hostname.
3. Provision the Worker Durable Object binding/migration in `wrangler.jsonc`; configure `ORIGIN_URL` as that HTTPS hostname. Store `ORIGIN_SECRET`, `TURNSTILE_SECRET` and `INSTALL_SIGNING_SECRET` as Worker secrets. Only when Access is configured, also store `CF_ACCESS_CLIENT_ID` and `CF_ACCESS_CLIENT_SECRET`. The signing secret must be at least 32 random characters.
4. Provision Turnstile for `vibe.bozkow.cz`, action `install`. Its public site key may be in the app/challenge page; its secret may not. The `/activate` browser page serves the installation challenge; configure its public site key in `TURNSTILE_SITE_KEY`.
5. Deploy with `ENABLED=false` initially. Verify rejection of unsigned requests, replay, quota responses, Access bypass attempts, provider outages and missing credentials. Only then enable staging clients and production rollout.

For hosts with Compose, `compose.yaml` supplies the isolation, resource limits, log rotation and health check. Set `VV_SECRET_DIR`, `VV_UID`, and `VV_GID` on the dedicated host; secrets remain in private files, outside the checkout.

If the host has no working Compose plugin, set `VV_SECRET_DIR` (and optionally `VV_UID`, `VV_GID`, `VV_IMAGE`) and run `./deploy.sh`. It only replaces its own labelled origin container. On this ZimaOS host the legacy Docker builder is selected with `DOCKER_BUILDKIT=0`; no system Docker plugins were installed.

Container example: build `Dockerfile` from this directory, then run with host networking, a read-only filesystem, `--cap-drop=ALL --security-opt=no-new-privileges`, and only the two required read-only secret file mounts (`ORIGIN_SECRET_FILE` and `SPICY_API_KEY_FILE`). Keep Cloudflare management credentials outside the container; never mount the entire management/secrets directory. Host networking lets the origin bind localhost while the existing host-networked tunnel reaches it; do not publish a LAN-facing port. Never mount the old web files, prefs or Docker socket into the new container.

The old app/server must remain available until verified cutover. Back up its container configuration and routes privately on the dedicated PC. After cutover, stop only the old Vibe web/helper containers, remove their hostname mappings, and retain a short rollback window before deleting files. Do not remove unrelated hosted services.

Successful origin lyric responses are cached in memory for one hour, bounded to 128 entries and 16 MiB of serialized data. Failed responses are not cached; authentication and quotas still apply to cache hits.

## Personal Windows checker

A separate, disabled-by-default availability endpoint is implemented for a personal Windows client. It has its own application identity, approved-installation allowlist, credentials, explicit provider-key configuration and quotas; it returns metadata only and bypasses the Android response cache. Private deployment handoffs are not published. Android retains its existing enrollment and lookup routes.

## Lookup services

Simultaneous requests for the same normalized recording share upstream work. Successful metadata lookups also populate an exact recording-ID cache alias. Every alias retains the original upstream provenance; reuse never starts a new content-retention period. Failed responses are not cached. Request authentication, replay checks and quotas still apply before cache access.

`QQ_PROVIDER_ENABLED=true` enables the signed `/api/qq` metadata route. The origin calls Better Lyrics' documented, key-free QQ endpoint, caches successful QRC responses for one hour and shares simultaneous requests. It respects upstream rate limits and returns distinct access, response-format and availability errors. Android validates available recording tags and timings before displaying a result.

`SPOTIFY_SESSION_ENABLED=true` and `OWN_CANVAS_ENABLED=true` independently enable signed `/api/spotify-lyrics` and `/api/canvas` routes. Their capabilities are advertised in `/v1/app-config`. See [the session adapter](spotify-session/README.md). These routes use the same Android installation verification and version policy; no session secret is sent to Android.

Tests: `node --test backend/test/*.mjs` and `python3 -m unittest discover -s backend/spotify-session -p 'test_*.py'`.
