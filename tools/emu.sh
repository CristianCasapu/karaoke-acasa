#!/usr/bin/env bash
# Emulatorul Android pentru testele din aplicație: fără fereastră, într-un container, cu KVM.
# SDK-ul emulatorului, AVD-ul „tablet” (2560×1600, 320 dpi, API 35) și datele lui stau în volumul „karaoke-emu”.
# Utilizare: bash tools/emu.sh start            pornește (gata în ~30 s; „adb wait-for-device” așteaptă)
#            bash tools/emu.sh adb ARGUMENTE…   adb din container (dosarul proiectului e la /w, doar citire)
#            bash tools/emu.sh sh 'COMANDĂ'     o comandă în container
#            bash tools/emu.sh stop
# KARAOKE_EMU_MUSIC=/un/dosar îl face vizibil în container la /music (doar citire), pentru „adb push”.
set -euo pipefail
cd "$(dirname "$0")/.."
D=(sudo -n docker); NAME=karaoke-emu; IMG="ghcr.io/cirruslabs/android-sdk:35"
case "${1:-}" in
  start)
    if "${D[@]}" ps -q -f "name=^${NAME}$" | grep -q .; then echo "pornit deja"; exit 0; fi
    MUSIC=(); [ -n "${KARAOKE_EMU_MUSIC:-}" ] && MUSIC=(-v "$KARAOKE_EMU_MUSIC":/music:ro)
    "${D[@]}" run -d --rm --label karaoke=1 --name "$NAME" --device /dev/kvm --cpus 8 --memory 8g \
      -e ANDROID_SDK_ROOT=/emu/sdk -e ANDROID_HOME=/emu/sdk -e ANDROID_AVD_HOME=/emu/avd -e ANDROID_EMULATOR_HOME=/emu/home \
      -v karaoke-emu:/emu -v "$PWD":/w:ro "${MUSIC[@]}" "$IMG" \
      /emu/sdk/emulator/emulator -avd tablet -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot -memory 4096 >/dev/null
    echo "pornit: $NAME" ;;
  adb) shift; exec "${D[@]}" exec -i "$NAME" /emu/sdk/platform-tools/adb "$@" ;;
  sh) shift; exec "${D[@]}" exec -i "$NAME" bash -c "$*" ;;
  stop) "${D[@]}" stop "$NAME" >/dev/null 2>&1 || true; echo "oprit: $NAME" ;;
  *) sed -n 2,8p "$0"; exit 2 ;;
esac
