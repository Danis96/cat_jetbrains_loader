# Plan: Irina & Hani loader

IntelliJ plugin koji standardne progress trake mijenja longcat loaderom: prava glava mačke vuče traku, tijelo se isteže s napretkom.

## Pravila (odlučeno, ne mijenjati)

| | Irina | Hani |
|---|---|---|
| Izgled | siva s bijelom bradom i prsima, zlatne oči | žuta / calico, tamne pruge |
| Debljina | deblja (faktor 1.35), stomak do poda | tanja (faktor 0.8) |
| Cilj | uvijek zdjelica hrane | uvijek klupko |

- Glavni loader: obje. Ostali loaderi: po jedna.
- Dizajn je izvor istine: `design/longcat.html` (otvori u browseru). Geometrija je u `design/src/longcat.template.html`.

## Scenariji v1

| Loader | Ko | Tok | Prošao | Pao |
|---|---|---|---|---|
| Glavni | obje | Irina naprijed ka zdjelici, Hani iza nje juri klupko | Irina jede, Hani ima klupko, srca | nema |
| Gradle build | Irina | isteže se do zdjelice | jede, hrane je manje | spljoštena, zdjelica prazna |
| Indexing | Hani | juri klupko bez kraja | nema | nema |
| Gradle sync | Hani | klupko se odmotava i smanjuje, nit je napredak | stigne klupko, srce | zapetljana u vunu |

## Scenariji v2

Testovi (Irina, granule u zdjelici), pokretanje aplikacije (Hani skače na klupko), git push (Irina nosi zdjelicu), git pull (Hani vuče klupko), mirovanje 5 min (obje spavaju), build duži od 2 min (Irina: "Gdje je hrana?"). Idu u mali widget u status baru, jer nisu obične trake.

## Okruženje (provjereno 2026-12-17)

- Cilj: Android Studio 2026.2.3, build `AI-262.10968.63`, `/Applications/Android Studio.app`
- JDK: ugrađeni JBR 25 sa `javac`, `/Applications/Android Studio.app/Contents/jbr/Contents/Home`. Sistemske Jave i Gradlea nema.
- Zadnje verzije: Gradle 9.9.4, IntelliJ Platform Gradle Plugin 2.20.1
- IntelliJ IDEA nije instalirana. Folder nije git repo.

## Arhitektura

```
IDE događaji (build, sync, indexing)
        -> LoaderState (koji scenarij, ishod)
        -> CatProgressBarUI (Swing, crta na JProgressBar)
        -> Painter-i scenarija (Java2D, bez IDE zavisnosti)
Settings (PersistentStateComponent) -> svi iznad
```

- `CatProgressBarUI` se registruje preko `UIManager` (`ProgressBarUI`), ponovo nakon promjene teme. Pri gašenju plugina vraća se original.
- Painteri su čiste funkcije `(Graphics2D, širina, napredak, vrijeme, ishod)`, pa se testiraju renderom u PNG bez IDE-a.
- Sve je vektorsko osim glava. Glave su PNG 256 px, skaliraju se za Retinu i keširaju.

## Rizici i odluke

- **Traka ne zna koji posao prikazuje.** Scenarij biramo po IDE događajima. Više poslova istovremeno ili nejasno = glavni loader.
- **Ishod stiže kad traka možda već nestane.** Provjeriti u pravom IDE-u. Ako se ne vidi, prošao/pao ide u status bar widget.
- **Gradle često ne daje postotak.** Traka je tada indeterminate: svaki scenarij treba i tu varijantu. Za build nije nacrtana: prijedlog je da Irina trči kratkog tijela ka zdjelici koja bježi.
- **Niske trake.** Dizajn treba oko 24 px. Gdje nema mjesta, crta se tanja verzija bez nogu.
- **CPU.** Najviše 30 fps, samo dok je traka vidljiva.
- **Sitna Irina je tamna.** Riješeno slikom bez kape, posvijetljenom u `design/src/head.swift`.
- **Splash screen** je van opsega.

## Gotovo v1 znači

Instaliran `.zip` u Android Studiju, sva 4 loadera rade u tamnoj i svijetloj temi, settings se pamte, gašenje plugina vraća originalne trake.
