# Dedicated Vibe Visualizer backend

This replaces the old combined web-app/helper server. It serves only authenticated app lyrics requests. There is no web player, Bridge, preference relay, remote update endpoint, shell command endpoint, or arbitrary URL proxy.

## Topology

Android → **https://vibe.bozkow.cz** → Cloudflare Worker → service-authenticated origin hostname → **Cloudflare Tunnel** → dedicated PC, Node origin bound to **127.0.0.1:8788**.

No public IP, router port forwarding, or publicly listening origin is needed. The tunnel makes an outbound connection. Keep the existing tunnel and other applications intact. Use a separate hostname such as `origin-vibe.bozkow.cz` for its origin route, requiring the strong server-only origin credential. Cloudflare Access service-token protection is an optional additional layer. Never remove origin credential validation.

The origin holds `SPICY_API_KEY`. The Worker holds only installation-signing/Turnstile secrets, the shared origin credential (and Access credentials only when that optional layer is configured). None belong in Android, URLs, source files, images or logs. All Android-to-domain and Worker-to-origin traffic is HTTPS with normal certificate validation. Localhost HTTP inside the dedicated PC is not an Internet endpoint.

## Status

Implemented: strict query validation, exact Spicy recording search, attribution passthrough, bounded upstream responses/timeouts/concurrency, anonymous signed installation grants and requests, atomic Durable Object quotas/replay prevention, localhost origin authentication, and a disabled-by-default Worker configuration. Tests run without dependencies using `node --test`. The current suite has 12 passing cases.

Staged origin: a separate hardened localhost-only container on the dedicated PC has passed unauthorized-request denial, health checks and a live Spicy lookup. The old web/helper containers remain untouched pending cutover. The Cloudflare Worker and Durable Object are deployed with `ENABLED=false`; installation-signing and Turnstile secrets are provisioned server-side. The origin tunnel ingress has been added while preserving existing routes.

Not yet implemented: Android installation registration/browser challenge and request signing, the origin DNS record/cutover, automatic origin health monitoring, additional hosted-provider adapters, optional Spotify account playback integration. Existing on-device providers and local TTML remain the fallback. No production service should be enabled before these rollout checks finish.

There is deliberately no shared APK secret and no account/login requirement. A client creates a P-256 key in Android Keystore and registers its public JWK through `/v1/install` after a Turnstile `install` challenge. Grants last 24 hours. Normal GET requests carry a fresh timestamp, random nonce and an ECDSA SHA-256 signature bound to the exact path/query. Signature format is WebCrypto's 64-byte r||s; Android's DER-encoded ECDSA signatures need conversion. The canonical string is method, path plus query, base64url SHA-256 of empty body, timestamp in seconds, and nonce, joined with newlines. Installation registration and renewal must be integrated before switching the Android default.

An anonymous credential is abuse control, not proof an open-source client is unmodified. Keep registration/IP/installation/global quotas, Cloudflare WAF controls and budget alerts enabled. Do not rely on User-Agent or origin allowlists as authentication.

## Deployment prerequisites

1. Node 22+ on the origin, or the container example below. Run the origin as an unprivileged user. Copy secrets directly on the server into a permission-restricted environment file, outside the source directory. Use a unique random `ORIGIN_SECRET` of at least 32 characters and the existing Spicy key; do not transmit the key through chat.
2. Route a new Cloudflare Tunnel hostname to `http://127.0.0.1:8788`. Optionally add a Cloudflare Access service-token-only application for that hostname.
3. Provision the Worker Durable Object binding/migration in `wrangler.jsonc`; configure `ORIGIN_URL` as that HTTPS hostname. Store `ORIGIN_SECRET`, `TURNSTILE_SECRET` and `INSTALL_SIGNING_SECRET` as Worker secrets. Only when Access is configured, also store `CF_ACCESS_CLIENT_ID` and `CF_ACCESS_CLIENT_SECRET`. The signing secret must be at least 32 random characters.
4. Provision Turnstile for `vibe.bozkow.cz`, action `install`. Its public site key may be in the app/challenge page; its secret may not. Add an installation challenge page/client flow before enabling registration in the app.
5. Deploy with `ENABLED=false` initially. Verify rejection of unsigned requests, replay, quota responses, Access bypass attempts, provider outages and missing credentials. Only then enable staging clients and production rollout.

Container example: build `Dockerfile` from this directory, then run with host networking, a read-only filesystem, `--cap-drop=ALL --security-opt=no-new-privileges`, and only the two required read-only secret file mounts (`ORIGIN_SECRET_FILE` and `SPICY_API_KEY_FILE`). Keep Cloudflare management credentials outside the container; never mount the entire management/secrets directory. Host networking lets the origin bind localhost while the existing host-networked tunnel reaches it; do not publish a LAN-facing port. Never mount the old web files, prefs or Docker socket into the new container.

The old app/server must remain available until verified cutover. Back up its container configuration and routes privately on the dedicated PC. After cutover, stop only the old Vibe web/helper containers, remove their hostname mappings, and retain a short rollback window before deleting files. Do not remove unrelated hosted services.
