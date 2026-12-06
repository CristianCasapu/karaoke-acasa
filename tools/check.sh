#!/usr/bin/env bash
# Poarta unică de verificare. Commit doar dacă iese cu codul 0.
# Rulare:  bash tools/check.sh > "$LOG" 2>&1; rc=$?   (fără pipe înainte de a citi rc)
# Pași: static (sedilă, secrete), apoi în containerul de dezvoltare: lint, teste unitare, build debug.
set -u
export LC_ALL=C.UTF-8
cd "$(dirname "$0")/.." || exit 2

FAILED=()
RAN=0
step() {
  local name="$1"; shift
  RAN=$((RAN + 1))
  printf '\n=== %s ===\n' "$name"
  local t0=$SECONDS
  if "$@"; then
    printf -- '--- OK %s (%ss)\n' "$name" $((SECONDS - t0))
  else
    printf -- '--- EȘEC %s (rc=%s, %ss)\n' "$name" "$?" $((SECONDS - t0))
    FAILED+=("$name")
  fi
}
nu_gasi() { grep "$@"; local r=$?; [ $r -eq 1 ] && return 0; [ $r -eq 2 ] && echo "grep a dat eroare (rc=2)"; return 1; }
SRC=(--exclude-dir=superpowers --exclude-dir=.superpowers --include='*.kt' --include='*.kts' --include='*.xml' --include='*.md' --include='*.toml' --include='*.yml'
     --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.git)

step diacritice-sedila nu_gasi -rnP '[\x{015E}\x{015F}\x{0162}\x{0163}]' "${SRC[@]}" .
step secrete nu_gasi -rnE '(KEYSTORE_PASSWORD|KEY_PASSWORD|API_TOKEN)\s*=\s*"[^"$]{6,}' "${SRC[@]}" .
step gradle bash tools/dev.sh ./gradlew --no-daemon --console=plain lintDebug testDebugUnitTest assembleDebug

printf '\n=== REZUMAT: %s pași, %s eșecuri ===\n' "$RAN" "${#FAILED[@]}"
if [ ${#FAILED[@]} -gt 0 ]; then echo "EȘEC: ${FAILED[*]}"; exit 1; fi
echo VERDE
