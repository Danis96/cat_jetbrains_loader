# Irina & Hani Loader

<p align="center">
  <img src="docs/img/irina.png" width="120" alt="Irina">
  <img src="docs/img/hani.png" width="120" alt="Hani">
</p>

An IntelliJ Platform / Android Studio plugin that replaces the boring progress bars with two longcats.
**Irina** (grey, black beret, big appetite) runs to her food bowl. **Hani** (calico) chases her ball of yarn.
The more progress, the longer the cat gets.

## Scenes

| Where | Who | What happens |
|---|---|---|
| Main loader | Irina and Hani | Irina stretches toward the bowl, Hani chases the yarn right behind her. Done = Irina eats, Hani catches the yarn, hearts. |
| Gradle build | Irina | Stretches to the bowl. Success: she eats. Failure: she gets flattened and the bowl is empty. |
| Indexing | Hani | Chases the yarn forever (no percentage known). |
| Gradle sync | Hani | The yarn unwinds, the thread is the progress. Failure: Hani gets tangled. |
| Status bar widget | Both | Tests (kibble fills the bowl), app launch (Hani jumps on the yarn), git push (Irina carries the bowl), git pull (Hani drags the yarn), idle for 5 min (both sleep), build longer than 2 min (Irina asks *"Gdje je hrana?"*). |

<p align="center">
  <img src="docs/img/compare-dark-2x.png" width="49%" alt="Progress bars, dark theme">
  <img src="docs/img/compare-light-2x.png" width="49%" alt="Progress bars, light theme">
</p>

<p align="center">
  <img src="docs/img/widget-dark-2x.png" width="49%" alt="Status bar widget, dark theme">
  <img src="docs/img/widget-light-2x.png" width="49%" alt="Status bar widget, light theme">
</p>

## Settings

**Settings → Appearance & Behavior → Irina & Hani**

- enable/disable the plugin, pause the animation
- main loader: both cats, only Irina or only Hani
- speed and thickness sliders
- per-bar and status bar toggles, with a live preview

Works with light and dark themes, HiDPI/Retina, and falls back to the normal bar when the bar is too small.

## Requirements

- Android Studio 2026.2 or newer (build `262+`), or another IntelliJ Platform IDE of the same version
- JDK 25 to build (the JBR bundled with Android Studio works)

## Build

Set the paths in `gradle.properties`:

```properties
org.gradle.java.home=/Applications/Android Studio.app/Contents/jbr/Contents/Home
studioPath=/Applications/Android Studio.app
```

```bash
./gradlew buildPlugin   # zip in build/distributions
./gradlew runIde        # sandbox IDE with the plugin
./gradlew test          # renders every scene to build/renders/*.png
```

Install the zip with **Settings → Plugins → ⚙ → Install Plugin from Disk…**

## How it works

- `paint/` – pure Java2D painters, no IDE dependency, so tests render every scene to PNG headlessly.
- `ide/` – `CatProgressBarUI` replaces `JProgressBar` painting, plus listeners for Gradle, tests, launch and git.
- Heads are PNGs (`src/main/resources/cats`), scaled to exact device pixels and cached. Irina's head is brightened so her dark beret stays visible on dark themes.
- Design source of truth: `design/longcat.html` (open in a browser). More in [`docs/PLAN.md`](docs/PLAN.md).

## License

Add a license before publishing.
