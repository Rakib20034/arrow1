<div align="center">

<img src="./docs/assets/banner.svg" alt="TamsharGame — Native 120 FPS Android Arrow Puzzle Game" width="100%" />

<br />

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--36)-4ADE80?style=for-the-badge&logo=android&logoColor=1E1F2D)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Kotlin-2.x-596CFF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-A9B6F5?style=for-the-badge&logo=jetpackcompose&logoColor=1E1F2D)](https://developer.android.com/compose)
[![FPS](https://img.shields.io/badge/Refresh%20Rate-Up%20to%20120%20FPS-FFC857?style=for-the-badge)](#highlights)
[![Storage](https://img.shields.io/badge/Storage-Room%20%2B%20DataStore-B9C4FA?style=for-the-badge)](#architecture)
[![Developer](https://img.shields.io/badge/Developer-RAKIB-FF4659?style=for-the-badge)](#credits)

<p>
  <a href="#highlights"><strong>Highlights</strong></a> •
  <a href="#power-ups"><strong>Power-Ups</strong></a> •
  <a href="#shaped-boards"><strong>12 Shapes</strong></a> •
  <a href="#game-modes"><strong>Game Modes</strong></a> •
  <a href="#architecture"><strong>Architecture</strong></a> •
  <a href="#download--build"><strong>Download &amp; Build</strong></a>
</p>

</div>

---

## ✨ Highlights

**TamsharGame** is a crisp, native Android arrow extraction puzzle game built with **Kotlin**, **Jetpack Compose**, and a custom hardware-accelerated **2D Canvas renderer** synchronized to display VSync via `Choreographer`.

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>🎯 Interlocking Bent-Path Geometry</h3>
      <p>Continuous L-, U-, and S-shaped arrows with rounded corners and sharp triangular arrowheads. Exact mathematical grid collision distinguishes an arrow's own body from blockers and valid exit rays.</p>
    </td>
    <td width="50%" valign="top">
      <h3>⚡ True 120 FPS Canvas Engine</h3>
      <p>Zero allocations inside <code>onDraw()</code>, pre-cached static <code>Path</code> geometry, idle Choreographer sleep (0% idle redraw cost), and adaptive 30 / 60 / 90 / 120 Hz refresh-rate control.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🧠 Expert-Level From Stage 1</h3>
      <p>Every campaign board is packed tightly using <strong>Dense Path Partitioning + Dependency-Guided Peeling</strong> and verified cycle-free and 100% solvable by <code>PuzzleSolver</code>.</p>
    </td>
    <td width="50%" valign="top">
      <h3>💾 Seamless Offline Persistence</h3>
      <p>Local <strong>Room DB</strong> + <strong>DataStore</strong> save your unlocked levels, star ratings, daily streaks, achievements, mid-game snapshots, and display/audio preferences with zero internet required.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🔊 Synthesized Audio &amp; Haptics</h3>
      <p>Zero-asset procedural PCM sound effects paired with crisp haptic feedback for selection, extraction, mistake bumps, power-ups, and heart refills.</p>
    </td>
    <td width="50%" valign="top">
      <h3>🎨 Accessible Adaptive UI</h3>
      <p>Edge-to-edge layouts with pinch-to-zoom &amp; pan, 48dp touch targets, optional grid guides, reduced-motion mode, and 3 palettes: <em>Classic Navy</em>, <em>High Contrast</em>, and <em>Color-Blind Safe</em>.</p>
    </td>
  </tr>
</table>

---

## ⚡ Power-Ups

Every level gives you **100 charges of each power-up** right in the bottom-right dock — ready whenever a board gets deeply knotted:

<div align="center">
  <img src="./docs/assets/powerups.svg" alt="TamsharGame 4 Power-Ups: Heart Refill, X-Ray Scan, Auto-Clear, Hint" width="100%" />
</div>

| Power-Up | Effect | Charges Per Level |
| :--- | :--- | :---: |
| ❤️ **Heart Refill** | Restores **+1 lost heart** up to the level maximum with chime and haptic feedback. | **100** |
| 👁️ **X-Ray Scan** | Highlights **all currently clear arrows** with pulsing exit rays for 5 seconds. | **100** |
| ⚡ **Auto-Clear** | Picks the best unblocked arrow via `PuzzleSolver` and **extracts it immediately**. | **100** |
| 💡 **Hint** | Highlights a single safe arrow and draws its dashed escape trajectory. | **100** |

> In **Relaxed Mode**, Hint, Auto-Clear, and X-Ray work freely without counters, and hearts are unlimited.

---

## 🧩 Shaped Boards

Campaign levels cycle through **12 custom silhouette shapes**, scaling from dense expert boards at Level 1 to massive high-chain labyrinths:

<div align="center">
  <img src="./docs/assets/shapes-gallery.svg" alt="12 Themed Board Shapes in TamsharGame" width="100%" />
</div>

---

## 🎮 Game Modes

| Mode | Hearts | Difficulty & Rules |
| :--- | :---: | :--- |
| 🏆 **Campaign** | 3 Hearts | 200+ deterministic, shape-themed levels with deep dependency chains and star ratings. |
| 📅 **Daily Challenge** | 3 Hearts | One unique seeded board every day — build and track your daily completion streak. |
| ♾️ **Relaxed** | Unlimited | No mistakes penalty, unlimited power-ups — pure stress-free puzzle flow. |
| 🔥 **Challenge** | 2 Hearts | Tighter hearts, larger dense grids, and minimal opening moves for masters. |

---

## 🏗️ Architecture

TamsharGame follows a clean, decoupled **MVVM** architecture with pure-Kotlin game logic separated from Android UI and rendering:

```mermaid
flowchart LR
    UI["Jetpack Compose UI\n(Home • Levels • Profile • Settings • Gameplay)"] --> VM["GameViewModel\n(StateFlow & Lifecycle)"]
    VM --> ENGINE["GameEngine\n(Pure Kotlin State Machine)"]
    ENGINE --> SOLVER["PuzzleSolver &\nCollisionDetector"]
    GEN["LevelGenerator\n(Partition & Peel)"] --> SOLVER
    VM --> GEN
    VM --> REPO["GameRepository"]
    REPO --> ROOM["Room Database\n(Progress & Snapshots)"]
    REPO --> DS["DataStore\n(Settings & Preferences)"]
    UI --> CANVAS["PuzzleBoardView\n(Hardware 2D Canvas @ 120Hz)"]
    VM --> FX["SoundManager • HapticsManager\nRefreshRateManager"]
```

For a deeper technical breakdown, see [`docs/ARCHITECTURE.md`](./docs/ARCHITECTURE.md).

---

## 📥 Download & Build

### Option 1 — Download Ready-to-Install APK (Recommended)
Every push automatically builds and publishes the latest APK via **GitHub Actions** ([`build-apk.yml`](./.github/workflows/build-apk.yml)):

1. Open the **Releases** tab on the right side of this repository.
2. Download `TamsharGame-v1.0.<run>.apk` from the **Latest** release under **Assets**.
3. Open the APK on your Android device *(allow "Install unknown apps" if prompted)*.

### Option 2 — Build Locally with Gradle

```bash
# Run pure JVM engine, solver, and level generator tests
./gradlew :app:testDebugUnitTest \
  --tests "com.example.arrowescape.GameEngineAndSolverTest" \
  --tests "com.example.arrowescape.LevelGeneratorTest" \
  --tests "com.example.arrowescape.GameRepositoryLogicTest"

# Assemble debug APK
./gradlew :app:assembleDebug
```

> Output APK: `app/build/outputs/apk/debug/app-debug.apk`

---

## 📁 Project Structure

```text
TamsharGame/
├── .github/workflows/
│   ├── build-apk.yml          # Automated APK build & GitHub Release publisher
│   └── android-ci.yml         # CI unit tests & debug APK verification
├── docs/
│   ├── ARCHITECTURE.md        # Engine, solver, and rendering architecture notes
│   └── assets/                # Custom SVG visuals for this README
└── app/src/main/java/com/example/arrowescape/
    ├── audio/                 # Procedural PCM SoundManager
    ├── core/                  # Constants, 120Hz RefreshRateManager, Color/Theme
    ├── data/                  # Room Database (v3 + migrations), DataStore, Repository
    ├── game/
    │   ├── engine/            # Arrow, CollisionDetector, PuzzleSolver, GameEngine
    │   ├── generation/        # LevelGenerator & 12 BoardShape silhouettes
    │   ├── models/            # Domain models & settings
    │   └── rendering/         # Zero-allocation 2D Canvas PuzzleBoardView
    ├── haptics/               # HapticsManager
    ├── navigation/            # Adaptive NavigationBar / NavigationRail routing
    ├── ui/                    # Home, Levels, Profile, Settings, Gameplay screens
    └── viewmodel/             # GameViewModel
```

---

## 👨‍💻 Credits

<div align="center">

**TamsharGame** — Designed & Developed by **RAKIB**

*Made natively with Kotlin, Jetpack Compose & pure mathematical puzzle design.*

</div>
