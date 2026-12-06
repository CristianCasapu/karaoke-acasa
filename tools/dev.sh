#!/usr/bin/env bash
# Rulează o comandă în containerul de dezvoltare Android (SDK + JDK 17), fără nimic instalat pe gazdă.
# Utilizare: bash tools/dev.sh ./gradlew testDebugUnitTest
# Cache-ul Gradle/Robolectric stă în volumul Docker „karaoke-gradle” (label karaoke=1).
set -euo pipefail
cd "$(dirname "$0")/.."
IMG="ghcr.io/cirruslabs/android-sdk:35"
VOL="karaoke-gradle"
U="$(id -u):$(id -g)"
sudo -n docker volume inspect "$VOL" >/dev/null 2>&1 || {
  sudo -n docker volume create --label karaoke=1 "$VOL" >/dev/null
  sudo -n docker run --rm --label karaoke=1 -v "$VOL":/cache "$IMG" chown -R "$U" /cache
}
TTY=(); [ -t 0 ] && TTY=(-t)
exec sudo -n docker run --rm -i "${TTY[@]}" --label karaoke=1 --name "karaoke-dev-$$" \
  --user "$U" -e HOME=/cache/home -e ROBOLECTRIC_HOME=/cache/home -e ROBOLECTRIC_REPO=https://maven-central.storage-download.googleapis.com/maven2 -e GRADLE_USER_HOME=/cache/gradle -e ANDROID_USER_HOME=/cache/android \
  -v "$PWD":/w -v "$VOL":/cache -w /w --cpus 12 --memory 10g \
  "$IMG" "$@"
