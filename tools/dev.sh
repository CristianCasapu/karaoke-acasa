#!/usr/bin/env bash
# Rulează o comandă în containerul de dezvoltare Android (SDK + JDK 17), fără nimic instalat pe gazdă.
# Utilizare: bash tools/dev.sh ./gradlew testDebugUnitTest
#            bash tools/dev.sh --stop        (oprește containerul acestui dosar)
# Containerul rămâne pornit între comenzi (acordul proprietarului, 2026-12-07), ca Gradle să rămână cald:
# câte unul pentru fiecare dosar de lucru, cu numele karaoke-dev-<hash>. Comenzile intră în el cu `docker exec`.
# Cache-ul Gradle/Robolectric stă în volumul Docker „karaoke-gradle” (label karaoke=1).
set -euo pipefail
cd "$(dirname "$0")/.."
IMG="ghcr.io/cirruslabs/android-sdk:35"
VOL="karaoke-gradle"
U="$(id -u):$(id -g)"
NAME="karaoke-dev-$(printf '%s' "$PWD" | sha1sum | cut -c1-8)"
D=(sudo -n docker)

if [ "${1:-}" = "--stop" ]; then
  "${D[@]}" rm -f "$NAME" >/dev/null 2>&1 || true
  echo "oprit: $NAME"
  exit 0
fi

"${D[@]}" volume inspect "$VOL" >/dev/null 2>&1 || {
  "${D[@]}" volume create --label karaoke=1 "$VOL" >/dev/null
  "${D[@]}" run --rm --label karaoke=1 -v "$VOL":/cache "$IMG" chown -R "$U" /cache
}

if [ "$("${D[@]}" inspect -f '{{.State.Running}}' "$NAME" 2>/dev/null || true)" != "true" ]; then
  "${D[@]}" rm -f "$NAME" >/dev/null 2>&1 || true
  "${D[@]}" run -d --label karaoke=1 --name "$NAME" \
    --user "$U" -e HOME=/cache/home -e ROBOLECTRIC_HOME=/cache/home -e ROBOLECTRIC_REPO=https://maven-central.storage-download.googleapis.com/maven2 -e GRADLE_USER_HOME=/cache/gradle -e ANDROID_USER_HOME=/cache/android \
    -v "$PWD":/w -v "$VOL":/cache -w /w --cpus 12 --memory 10g \
    "$IMG" sleep infinity >/dev/null
fi

TTY=(); [ -t 0 ] && TTY=(-t)
exec "${D[@]}" exec -i "${TTY[@]}" "$NAME" "$@"
