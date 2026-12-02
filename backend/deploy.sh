#!/bin/sh
# Dedicated origin deployment; all credentials stay in server-side files.
set -eu
: "${VV_SECRET_DIR:?Set VV_SECRET_DIR to the private server-side secret directory}"
VV_IMAGE=${VV_IMAGE:-vibe-backend:0.65.1}
VV_UID=${VV_UID:-$(id -u)}
VV_GID=${VV_GID:-$(id -g)}
for file in origin_secret spicy_key; do
  test -s "$VV_SECRET_DIR/$file" || { printf '%s\n' "Missing server credential file: $file" >&2; exit 1; }
done
docker build -t "$VV_IMAGE" "$(dirname "$0")"
if docker container inspect vibe-backend >/dev/null 2>&1; then
  label=$(docker container inspect vibe-backend --format '{{index .Config.Labels "io.github.bozkow.vibe-backend"}}')
  test "$label" = true || { printf '%s\n' 'Refusing to replace an unrelated container.' >&2; exit 1; }
  docker stop vibe-backend >/dev/null
  docker rm vibe-backend >/dev/null
fi
docker run -d --name vibe-backend --label io.github.bozkow.vibe-backend=true \
  --network host --user "$VV_UID:$VV_GID" --read-only --cap-drop ALL \
  --security-opt no-new-privileges --memory 256m --pids-limit 64 --restart unless-stopped \
  --log-opt max-size=10m --log-opt max-file=3 \
  -v "$VV_SECRET_DIR/origin_secret:/run/secrets/origin_secret:ro" \
  -v "$VV_SECRET_DIR/spicy_key:/run/secrets/spicy_key:ro" \
  -e ORIGIN_SECRET_FILE=/run/secrets/origin_secret -e SPICY_API_KEY_FILE=/run/secrets/spicy_key "$VV_IMAGE"
