# Changelog — Karaoke Acasă

Formatul: [Keep a Changelog](https://keepachangelog.com/ro/1.1.0/). Versiunile urmează SemVer sau `vAAAA.LL.ZZ-N`.
Pe paginile publice apare doar ce e live; restul stă la „Nepublicat”. Detaliile interne (infrastructură, vulnerabilități) nu intră aici.

## [Nepublicat]

## [0.2.0] - 2026-12-06
### Adăugat
- „Creează negativ”: din bibliotecă sau prin „Distribuie” din YouTube / YouTube Music, aplicația cere serverului piesa fără voce și o salvează în dosarul „Negative”, cu versurile alături, apoi o poți cânta imediat. Are nevoie de ringtone-api 0.4.0.

## [0.1.0] - 2026-12-06
### Adăugat
- Biblioteca: găsește singură dosarul de muzică, foldere, sortare A–Z / Z–A / cele mai noi / cele mai vechi, căutare fără diacritice.
- Organizare: dosar nou, mutare (cu confirmare) și redenumire; versurile salvate merg odată cu piesa, iar nimic nu se suprascrie.
- Player: comenzile în stânga, versurile mari în dreapta (în portret una sub alta), redare în fundal cu notificare.
- Versuri: din fișierul de lângă melodie (.lrc/.txt) sau de la serverul ringtone-api, salvate lângă melodie; A−/A+ și ciupire (18–64), „Activare mod karaoke” pentru versurile sincronizate.
- Editor rapid de versuri: „Înlocuiește peste tot”, rândul ă â î ș ț, timpii păstrați.
- Setări: serverul și tokenul (criptat pe dispozitiv), mărimea textului, dosarul de muzică.
- Actualizare automată din GitHub Releases și „Trimite aplicația” (link sau APK).
- „Despre”: dedicația pentru Paul Untaru.
- Schelet de proiect creat din `~/directive-ai`: Gradle 8.11 + Compose, temă dark/light după sistem cu contrast ≥ 7:1, build în container și pe GitHub Actions (APK debug la fiecare push, release la tag).
