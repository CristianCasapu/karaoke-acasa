# Changelog — Karaoke Acasă

Formatul: [Keep a Changelog](https://keepachangelog.com/ro/1.1.0/). Versiunile urmează SemVer sau `vAAAA.LL.ZZ-N`.
Pe paginile publice apare doar ce e live; restul stă la „Nepublicat”. Detaliile interne (infrastructură, vulnerabilități) nu intră aici.

## [Nepublicat]

## [0.14.1] - 2026-12-09
### Schimbat
- „Organizare librărie” se numește acum „Organizează biblioteca”, ca restul aplicației.
- Meniurile, glisoarele, butoanele playerului și tastele de diacritice din editor au culorile aplicației (vișiniu), nu lila implicit.
### Reparat
- Pe telefon, fereastra „Alege versurile” nu mai iese din ecran: butoanele de jos se văd întregi, și în portret, și ținut culcat.
- Pe telefonul ținut culcat, titlul piesei din player se citește (coperta mică lasă loc titlului).
- Mărimea textului și a afișajului aleasă în setările Android se aplică imediat și pe un dispozitiv în altă limbă decât româna.

## [0.14.0] - 2026-12-09
### Adăugat
- La prima pornire, aplicația arată toate dosarele cu muzică găsite („Am găsit muzică în:”), fiecare cu numărul de piese, toate bifate. Propune dosarul Music întreg (îl creează dacă lipsește) și dosarele proprii, nu Download, Documents sau dosarele altor aplicații.
- Setări → Biblioteca: dosarele alese, cu numărul de piese și „Scoate”; dosarele găsite și neadăugate, cu „Adaugă”; „Adaugă alt dosar” și „Caută din nou”. Scoaterea unui dosar nu atinge fișierele.
- Setări → Redare → „Butoanele playerului”: fiecare buton se poate arăta sau ascunde. Cele ascunse lasă locul versurilor. Pornește/Pauză, bara de timp, Înapoi și meniul rămân mereu.
### Schimbat
- Setările sunt împărțite pe teme: Biblioteca, Redare, Aspect, Versuri și server, Actualizări. Pe tabletă temele stau în stânga, iar tema aleasă în dreapta. Pe telefon apare întâi lista temelor. Din player, Setările se deschid la Redare.
- Biblioteca se redeschide în dosarul în care ai rămas, și după repornirea aplicației.
- Aplicația cere de acum cel puțin Android 12.
- Adresa serverului de versuri e inclusă în aplicație și nu se mai afișează în Setări. În „Versuri și server” rămân cheia API (pentru o cheie premium) și „Verifică legătura”, care verifică și cheia. O cheie premium se salvează doar dacă serverul o acceptă, iar cheia inclusă rămâne în aplicație.

## [0.13.0] - 2026-12-09
### Adăugat
- Butonul „De la început” în player: cu redarea automată pornită piesa cântă de la început, cu ea oprită așteaptă Play.
- Sus, lângă ⋮, două butoane care arată și schimbă setările: „Redare automată” („Automat” / „Cu Play”) și „La finalul piesei” („Următoarea” → „Repetă” → „Aleatoriu” → „Doar asta”). După fiecare apăsare apare un mesaj scurt.
### Schimbat
- „Piesa anterioară” și „Piesa următoare” sunt mereu active: la capetele dosarului trec la cealaltă margine, iar piesa cântă sau așteaptă Play, după redarea automată.
- „Doar piesa curentă” se oprește la final pe aceeași piesă, iar anterioară și următoare merg și în acest mod.
- Pe telefoanele înguste, inima „O iubesc” stă în ⋮ („Stele…”), ca butoanele noi să încapă sus.

## [0.12.0] - 2026-12-09
### Adăugat
- Cât se caută versurile sau se face negativul, aplicația arată ce se întâmplă pe server (de pildă „Caut după artist și titlu…”, „Scot vocea…”), cât la sută e gata și cam cât mai durează.
- În „Alege versurile”, variantele ale căror timpi au fost făcuți pentru altă înregistrare poartă semnul „timpii pot fi decalați” și nu se mai salvează singure.
### Schimbat
- Procentul înaintează lin și nu mai sare înapoi.
- Negativul are o singură bară, de la descărcare până la salvare, iar bara de activitate de sus arată procentul.
### Reparat
- Când serverul e ocupat sau refuză cheia, aplicația o spune limpede, iar căutarea pentru mai multe piese se oprește în loc să le treacă drept „negăsite”.

## [0.11.0] - 2026-12-09
### Adăugat
- „Raportează versurile”, în ⋮ din player: alegi ce e în neregulă („E altă piesă”, „Au greșeli”, „Lipsesc versuri”, „Nu se potrivesc cu muzica”) și raportarea pleacă singură. După aceea rândul arată „Versuri raportate”.
- Versurile scrise cu „Scrie versurile” ajung și în biblioteca comună de versuri, ca să le găsească și alții pentru aceeași piesă. Versurile editate peste o variantă găsită rămân doar pe dispozitiv.
- În „Alege versurile”: variantele scrise de alți utilizatori apar ca „de la un utilizator”, iar cele îndreptate după o raportare poartă semnul „corectată”.

## [0.10.0] - 2026-12-08
### Adăugat
- Setări → „Redare”: comutatoarele „Mod karaoke” și „Redare automată”.
- În ⋮ de pe piesă, în bibliotecă: „Activare mod karaoke”, la piesele care au versuri cu timpi. E același comutator ca în Setări și în player.
- „Trimite versurile”, în ⋮ de pe piesă și în ⋮ din player: versurile pleacă drept text, cu titlul și artistul sus, prin fereastra de trimitere a tabletei (mesaj, e-mail, WhatsApp).
- „Trimite negativul” / „Trimite melodia”, în aceleași meniuri: fișierul audio, așa cum e, sub numele lui.
- „Scrie versurile”: pentru piesa la care versurile nu se găsesc, le scrii sau le lipești tu. Apare în ⋮ din player, pe ecranul „Hai să le căutăm altfel” și în ⋮ de pe piesă, la piesele fără versuri. Se salvează lângă piesă.

### Schimbat
- Redarea automată e oprită la început: piesa atinsă se încarcă și așteaptă să apeși Play. La fel piesa următoare, la sfârșitul celei curente și după „înainte” / „înapoi”. O pornești din Setări → „Redare automată”.

## [0.9.0] - 2026-12-08
### Adăugat
- Fereastra „Alege versurile”: când serverul găsește mai multe variante, le vezi pe toate, cu titlul, artistul, sursa și primele versuri. Atingi una ca s-o vezi întreagă și o salvezi cu „Salvează aceste versuri”. Cu „Renunță” variantele rămân la îndemână, pe butonul „Alege versurile (N)”.
- Strofe: versurile apar pe strofe, iar refrenul e marcat cu „Refren” și o bară colorată.
- În bibliotecă, piesele pentru care sunt mai multe variante au semnul „alege versurile”.
- Detalii: cine a scris versurile, cine a compus muzica și interpretul original. Un nume ghicit apare cu „(probabil)”.
- Textierul, compozitorul, albumul și anul se scriu și în fișierul piesei, doar în câmpurile goale. Numele ghicite nu se scriu. Se scrie doar ce a găsit serverul pentru același titlu ca al piesei; ce a găsit pentru alt titlu apare numai în „Detalii”.

### Schimbat
- Versurile se caută într-un singur drum: întâi informațiile piesei, apoi variantele de versuri. O singură variantă se salvează singură; mai multe se aleg din fereastră. O variantă unică găsită doar după titlu se alege și ea din fereastră, fiindcă poate fi a altei piese cu același nume.
- Informațiile găsite pentru alt titlu nu mai schimbă numele piesei și nu mai aduc copertă, nici la curățenie; versurile se caută cu titlul piesei.
- La căutarea pentru mai multe piese se salvează singure doar versurile sigure; restul rămân de ales.
- „Alte variante” nu mai înlocuiește versurile pe care le ai: arată doar variantele diferite.
- Organizarea librăriei: cifrele din titlu rămân („20 de zile”, „Anul 2000”). Numărul de ordine de la începutul numelui („07 Artist - Titlu”, „01. Titlu”) se scoate în continuare. Anul se scoate doar când e umplutură: lângă „NOU”, „Live”, „HIT” sau singur după artist ori după un titlu de cel puțin trei cuvinte.
- Organizarea librăriei: piesa își păstrează scrierea și artistul din numele ei. De la server se iau doar diacriticele, nu majusculele („20 De Zile”), nu semnele și nu alt artist. Numele luate mai demult cu majusculele serverului se rescriu la următoarea organizare.

### Reparat
- După căutarea pentru mai multe piese, semnul „versuri” apare imediat în listă.
- Organizarea librăriei și „Ascultă și alege” nu mai scot din „Detalii” textierul și compozitorul deja găsite.
- Organizarea librăriei: „.mp4” rămas în numele unui negativ nu mai ajunge în titlu, iar apostroful de la sfârșitul unui cuvânt („doru'”) rămâne.
- Organizarea librăriei: un nume nu mai e „nesigur” doar pentru că o virgulă sau o cratimă e pusă altfel.

## [0.8.0] - 2026-12-08
### Adăugat
- Tonul: în player, din ⋮, „Mai jos” și „Mai sus” mută piesa cu câte un semiton, până la 4 în fiecare parte. Fiecare piesă își ține tonul ei, iar în Setări se alege un ton general. „Tonul original” readuce piesa la cum a fost înregistrată.
- Negativ și original: când serverul face un negativ, aduce și piesa originală, ascunsă lângă el. În player, comutatorul „Negativ / Original” trece de la una la alta din același loc al piesei.
- Meniul ⋮ pe fiecare piesă din bibliotecă: „Mută în…”, „Redenumește”, „Caută versurile din nou”, „Detalii”.
- Selecție: „Selectează tot”, „Dosar nou” la mutare, ștergere în coș, informații și versuri pentru toate piesele alese.
- Căutarea în masă de informații și versuri, cu cel mult un minut pe piesă.
- Detalii → „Caută informațiile”: scrii artistul și titlul, iar aplicația aduce albumul, anul și coperta.
- După „Caută manual”, albumul, anul și coperta se caută cu numele scrise de tine.
- Muzica favorită. În player, „Îmi place” dă piesei 4 stele, iar „O iubesc” 5 stele. Piesele cu 4 sau 5 stele apar în „Muzică favorită”, primul rând din bibliotecă, cele iubite primele.
- Stele de la 1 la 5 pentru orice piesă: din ⋮ → „Stele…” în player sau pentru mai multe piese selectate deodată în bibliotecă. Lângă titlu, o inimă arată piesele favorite.
- Stelele se scriu și în fișierul piesei, ca să le vadă și alte playere. Stelele puse deja de alte playere apar în aplicație.

### Schimbat
- Versurile: aplicația nu mai spune „Nu am găsit”. Când căutarea obișnuită nu le găsește, încearcă toate variantele după titlu și citirea numelui fișierului, apoi îți propune „Corectează numele” sau „Caută din nou”.
- Numele pieselor: informațiile găsite nu mai înlocuiesc artistul scris în numele fișierului.
- Piesele din coșul Android nu mai apar în bibliotecă.

### Reparat
- Versurile lungi continuă pe rândul următor, la aceeași mărime, în loc să fie tăiate cu „…”.
- Numele corectate în timpul redării apar imediat în player.
- „Caută versurile din nou” spune „Am găsit” doar când a găsit versuri noi; altfel le păstrează pe cele vechi.
- Butoanele tonului stau pe loc când se schimbă cifra, iar două atingeri rapide schimbă tonul cu două trepte.
- Pe telefon, titlul ocupă tot rândul în bibliotecă.
- Detaliile arată fișierele mici în KB.
- „Muzică favorită” arată imediat câte piese are, după ce dai stele.
- Înapoi din player sau din Setări te duce în dosarul în care erai, nu la primul dosar.
- O piesă căreia îi dai stele sau căreia îi anulezi organizarea rămâne în bibliotecă după repornirea aplicației.

## [0.7.3] - 2026-12-07
### Reparat
- Căutarea: rezultatele se văd în timp ce scrii. Tastatura împingea biblioteca sub ea și ecranul rămânea alb.
- „Rezultate: o piesă” (era „1 piese”).
- „Creează negativ” fără server spune că negativul are nevoie de server (pomenea de versuri).
- În bibliotecă, semnul „se cântă” apare doar cât piesa chiar cântă; după pauză sau la final rămâne doar titlul colorat.
- Editorul de versuri: pe tabletă, literele ă â î ș ț Ă Â Î Ș Ț stau pe un singur rând.
- Setări: serverul are titlul lui de secțiune, iar „Actualizări” arată ca celelalte secțiuni; tot rândul „Actualizări automate” se poate atinge.
- Cititorul de ecran anunță bara de poziție din player și piesa care se cântă.
- „o piesă selectată” (era „1 selectate”).

## [0.7.2] - 2026-12-07
### Reparat
- Ecranul „Nu am găsit muzică” nu mai blochează aplicația: are „Caută din nou”, „Alege dosarul” și „Setări”.
- Piesele copiate de curând pe tabletă apar imediat: la „Caută din nou” și la alegerea unui dosar, aplicația cere Android să le citească, chiar dacă Android încă nu terminase.

## [0.7.1] - 2026-12-07
### Reparat
- O organizare rămasă neterminată de la o versiune mai veche se reia doar cu fișierele din dosarele alese în Setări.
- Fișierele din afara dosarelor alese nu mai sunt notate ca „văzute”: dacă adaugi mai târziu dosarul lor, ele se organizează automat.
- O apăsare dublă pe „Pornește” pornește o singură organizare.

## [0.7.0] - 2026-12-07
### Schimbat
- Design aerisit, cu conținutul pe primul loc. Biblioteca are un singur rând sus: titlul, căutarea, „Arată și ordonează” și meniul ⋮. Lista are tot restul ecranului. „Creează negativ”, „Organizare librărie”, „Dosar nou”, Setările și „Despre” sunt în ⋮.
- Setări → „Aspect”: mărimea butoanelor (Mici, Medii, Mari, Foarte mari), spațiul versurilor în player (50–80%) și mărimea textului. Previzualizarea textului nu se mai suprapune la mărimile mari.
- Playerul: versurile au tot spațiul ales și nu mai sunt acoperite de butoane. Butoanele de la versuri nu se mai ascund după 6 secunde. Mărimea textului, modul karaoke, căutarea, variantele, editarea, Setările și „Oprește redarea” sunt în ⋮.
- „Oprește”: oprește melodia și ascunde bara cu melodia curentă, din bibliotecă și din player.
- „Organizare librărie” (fostă „curățenie”) are ecranul ei, deschis din ⋮: câte fișiere sunt de pus în ordine, „Pornește”, organizarea automată a fișierelor noi și organizările anterioare, cu raport și anulare. Bannerul din bibliotecă a dispărut.
- Toate celelalte ecrane au aceleași margini și spațieri. Pe tabletă textul rămâne la o lățime ușor de citit, iar butoanele principale stau jos, mereu la vedere.
- Ce rulează în fundal apare ca un indicator mic în rândul de sus al bibliotecii (la „Foarte mari”, pe un telefon îngust, în ⋮ → „Activitate”). În player apare în ⋮, ca nimic să nu stea peste versuri.
- Organizarea arată cât a progresat („3 din 40 fișiere”). Setările arată spațiul pe care îl primesc efectiv versurile, când butoanele mari cer mai mult loc.

### Reparat
- Organizarea număra și putea redenumi toate fișierele audio din telefon, nu doar pe cele din dosarele alese în Setări. Acum se uită doar în dosarele alese.

## [0.6.1] - 2026-12-07
### Schimbat
- Butoanele de la versuri (mărimea textului, karaoke, căutare, variante, editare) dispar după 6 secunde fără atingere, ca versurile să aibă tot ecranul. Revin la prima atingere. Dacă versurile nu au fost găsite, butoanele rămân.
- Ecranul nu se mai stinge cât timp aplicația e deschisă, nu doar cât rulează o melodie.

## [0.6.0] - 2026-12-07
### Adăugat
- Curățenia bibliotecii (oprirea cu „Oprește” încheie lotul; ce s-a făcut până atunci se poate anula): fișierele primesc nume în formatul „Artist - Titlu - melodie” sau „Artist - Titlu - negativ”. Artistul și titlul vin, în ordine, din ce s-a ales în aplicație, din tag-uri, din numele fișierului și din reguli. AI-ul citește în loturi numele rămase, iar furnizorii confirmă rezultatul. După redenumire se scriu tag-urile (artist, titlu, album, an, copertă), pe o copie verificată. Prima curățenie pornește din bannerul din bibliotecă; după aceea, fișierele noi se curăță automat (se poate opri din Setări). Curățenia rulează în fundal, cu notificare, și se reia după o întrerupere. Raportul arată numele vechi și noi, de unde vine identitatea și ce e nesigur. Orice curățenie se poate anula (ultimele 5 pornite de tine și ultimele 20 automate).
- „Ascultă și alege”: pentru fișierele la care numele e nesigur, raportul curățeniei arată variantele găsite (din reguli și de la AI). Poți asculta piesa direct din acel ecran, alegi varianta bună sau scrii tu numele. Fișierul e redenumit, primește tag-urile, iar alegerea ta nu mai e schimbată de aplicație.
- Centrul de activitate: o bandă sus arată ce rulează în fundal (versuri, variante, album și copertă, negativ, actualizare, curățenie). La final apare un mesaj cu rezultatul, iar cu aplicația închisă, o notificare.
- Bara de volum în player: „Mai încet”, „Mai tare” și o bară care schimbă volumul telefonului direct din aplicație. Urmărește și butoanele laterale.
- Profilul dispozitivului: la prima pornire și după fiecare actualizare, aplicația trimite serverului marca, modelul, versiunea Android, ecranul, limba și versiunea aplicației, cu un id al instalării. Jurnalul aplicației se leagă de acest profil, ca o problemă să poată fi pusă pe seama telefoanelor pe care apare.
- Jurnalul aplicației: evenimentele și erorile se trimit la server, ca problemele să poată fi găsite și reparate. Fără token, chei sau versuri.

### Reparat
- Aplicația se închidea singură la pornire pe telefon (0.5.0): o regulă de citire a numelor nu era acceptată de Android. Toate regulile sunt acum verificate la build după regulile Android.

## [0.5.0] - 2026-12-06
### Adăugat
- Metadatele: la pornirea unei melodii, aplicația cere serverului albumul, anul și coperta. Caută după artist și titlu, apoi cu cele două inversate, apoi după citirea AI a numelui fișierului. Coperta apare în listă, în mini-player și în player; albumul și anul apar sub artist. Versurile se caută cu artistul și titlul găsite în metadate.
- Setări → „La finalul piesei”: începe următoarea, repetă aceeași piesă, aleatoriu sau doar piesa curentă.
- Rotița de setări sus în dreapta, în bibliotecă și în player.
- Actualizarea se caută la fiecare deschidere a aplicației; când e descărcată apare „Instalează acum”.

### Adăugat
- Variantele de versuri: când versurile nu se găsesc, aplicația le caută după titlu și le arată ca listă (cine cântă, sursa, primele versuri). Atingi o variantă, o vezi întreagă și o salvezi. „Alte variante” și „Caută manual” deschid aceeași listă.
- Dacă nu e nicio variantă, serverul citește numele fișierului cu AI și caută din nou. Dacă nici așa nu se găsește nimic, aplicația propune artistul și titlul, cu „Caută versurile” și „Corectează”.

### Reparat
- Player-ul se potrivește oricărui ecran. Pe tabletă orizontală, coperta ia doar spațiul rămas și butoanele nu mai ies din ecran. Pe un telefon mic ținut orizontal, butoanele de redare se micșorează ca să încapă toate cinci, iar butoanele de sub versuri stau pe un rând care derulează orizontal.
- Negativele cu „(Backing Track)”, „(Acompaniament)” sau numele programului de separare (MDX, RoFormer) sunt recunoscute ca negative.
- Biblioteca arată doar fișiere MP3 și MP4 (inclusiv cele trimise pe WhatsApp ca video); negativele noi se salvează ca MP3, iar cele vechi „(negativ).m4a” devin „.mp4” fără reencodare.
- Ecranul principal pe telefon (varianta A aleasă de proprietar): titlul cu sortare, setări și meniu sus, căutarea pe toată lățimea, filtrul dedesubt și butonul plutitor „Creează negativ”. Pe tabletă rămâne navigatorul.
- Player-ul pe telefon ținut orizontal: textul se vede (nu mai e negru pe fundal închis), butoanele de versuri nu se mai strâng, controalele încap.

## [0.4.0] - 2026-12-06
### Adăugat
- Negative și melodii, separate: în navigator alegi „Toate”, „Melodii” sau „Negative” (și la căutare). Negativele au insigna „negativ”; tipul se ghicește din nume („negativ”, „instrumental”, „karaoke”, „minus”) sau din dosarul „Negative” și se poate schimba: ține apăsat pe piesă → „Marchează ca negativ / melodie”.
- „Caută manual” în player: când versurile nu se găsesc (sau sunt greșite), corectezi artistul și titlul și cauți din nou.

### Reparat
- „Deschide cu” din managerul de fișiere merge și când aplicația era închisă; dacă fișierul nu e găsit în bibliotecă, piesa se redă oricum, fără versuri.
- Biblioteca răspunde mai repede la deschiderea dosarelor și la schimbarea filtrului.

## [0.3.0] - 2026-12-06
### Adăugat
- Interfață nouă, în culorile iconiței:
  - biblioteca e un navigator, cu dosarele în stânga, piesele în dreapta și căutarea în toate dosarele;
  - player-ul e o scenă karaoke întunecată, în care versul curent e mare și subliniat.
- Iconiță nouă, adaptivă.
- Mai multe dosare cu muzică (Setări → Adaugă dosar).
- Ecran complet. Atingerea notificării te readuce în player.
- Serverul de versuri e inclus în aplicație: merge direct după instalare.
- „Creează negativ” te întreabă unde să salveze, implicit în dosarul deschis.
- Piesele fără metadate primesc artistul și titlul din numele fișierului („Artist - Titlu”).
- Piesele se pot deschide din managerul de fișiere („Deschide cu Karaoke Acasă”).

### Reparat
- Câmpurile de text rămân deasupra tastaturii.
- Bara piesei curente nu mai e ascunsă sub butoanele de sistem.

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
