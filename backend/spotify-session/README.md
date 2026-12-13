# Spotify session adapter

Optional internal service for Spotify-delivered lyrics and backup Canvas lookup. It observes an operator-managed Spotify web session using Python, Playwright and Chromium. It does not play audio or expose login, download, export or administration endpoints. Availability depends on Spotify's responses and session validity; a working session does not establish permission for an integration.

Run `service.py` with Playwright and its Chromium runtime installed. `SP_DC_FILE` points to a restricted session-cookie file; `ORIGIN_SECRET_FILE` points to the shared internal origin credential. Never put their contents in source, environment values, images, APKs or logs.

The service listens only on `127.0.0.1:8791`. The origin authenticates internal requests with `X-VV-Origin-Secret`; the public Worker continues to enforce signed installations, replay protection, rate limits and version policy. Keep the listener private. Use an unprivileged user, read-only source/root filesystem, limited writable temporary storage and bounded container resources.

Only exact track IDs are accepted. Responses are bounded and filtered to lyric fields or validated Spotify CDN video URLs. Session credentials stay in server memory or restricted files. Concurrent duplicate requests share work, caches are bounded, and upstream rejection/rate limits trigger cooldowns. There is no challenge bypass. Canvas may legitimately be absent for a recording.

If the session expires, the operator must refresh it privately. Atomically replacing a bind-mounted secret file requires recreating the container so it mounts the new file. Never ask an app user to supply this operator session.

Run tests with `python3 -m unittest discover -s backend/spotify-session -p 'test_*.py'`.
