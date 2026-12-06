# Karaoke Acasă

O aplicație Android pentru tabletă, în landscape. Găsește muzica de pe dispozitiv, o organizează pe foldere și o redă cu versurile alături, scrise mare, câte un vers pe linie. Modul karaoke e opțional.

Versurile vin de la un server [ringtone-api](https://github.com/CristianCasapu/ringtone-api) propriu (`GET /api/v1/lyrics`) și se salvează lângă melodie (`.lrc` sau `.txt`).

Aplicația e făcută pentru uz personal. Interfața e în română.

## Instalare
1. Descarci APK-ul din [Releases](../../releases) și îl instalezi. Android cere permisiunea „Instalează aplicații necunoscute”.
2. În **Setări** introduci adresa serverului ringtone-api și tokenul lui.

## Build
Build-ul e făcut de GitHub Actions: la fiecare push un APK debug, la fiecare tag `v*` un release.

Local, fără Android SDK pe gazdă, folosești containerul de dezvoltare:

```bash
bash tools/dev.sh ./gradlew testDebugUnitTest assembleDebug
bash tools/check.sh   # poarta: sedilă, secrete, lint, teste, APK
```

## Licență
MIT. Vezi [LICENSE](LICENSE).
