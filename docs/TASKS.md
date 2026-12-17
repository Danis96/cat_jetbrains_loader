# Taskovi

Redoslijed je bitan. Označi `[x]` tek kad je provjereno. Detalji i pravila: [PLAN.md](PLAN.md).

## 0. Dizajn
- [x] Glave izrezane: `design/irina.png`, `design/hani.png`
- [x] Preview 4 scenarija: `design/longcat.html`
- [ ] Slika Irine bez kape (od korisnika, nije blokada)

## 1. Setup
- [ ] Gradle wrapper, Kotlin, IntelliJ Platform Gradle Plugin, JDK = JBR iz Android Studija
- [ ] Cilj je lokalni Android Studio, `sinceBuild` 262
- [ ] `plugin.xml`: id, ime "Irina & Hani Loader", opis
- [ ] Provjera: `./gradlew buildPlugin` pravi `.zip`

## 2. Crtanje (bez IDE-a)
- [ ] Tijelo, glava, noge, rep, stomak, po `body()` i `head()` iz templatea
- [ ] Zdjelica, klupko, nit, srce
- [ ] Painteri: glavni, build, indexing, sync
- [ ] Indeterminate varijanta za glavni, build i sync
- [ ] Provjera: test renderuje PNG za 0/50/100%, prošao i pao, 1x i 2x; uporedi s previewom

## 3. Progress bar
- [ ] `CatProgressBarUI` sa glavnim loaderom, determinate i indeterminate
- [ ] Registracija pri startu, nakon promjene teme, vraćanje pri gašenju
- [ ] Uske i niske trake, timer staje kad traka nije vidljiva
- [ ] Provjera: `runIde`, glavni loader vidljiv u obje teme

## 4. Scenariji
- [ ] Praćenje Gradle builda i ishoda
- [ ] Praćenje Gradle synca i ishoda
- [ ] Praćenje indexinga
- [ ] Izbor scenarija, a glavni loader kad je više poslova ili nije jasno
- [ ] Provjera: pravi build koji prođe, build koji padne, sync, indexing

## 5. Settings
- [ ] `Settings > Appearance > Irina & Hani`: uključeno, scenariji, ko trči, brzina, debljina, pauza animacije
- [ ] Živi preview
- [ ] Provjera: izmjena radi odmah i ostaje nakon restarta

## 6. Izlaz v1
- [ ] README sa instalacijom
- [ ] Plugin verifier bez grešaka
- [ ] `.zip` spreman, korisnik ga instalira u svoj Android Studio

## 7. v2
- [ ] Status bar widget
- [ ] Testovi, pokretanje aplikacije, git push, git pull, mirovanje, dug build
