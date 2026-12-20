# Arrow Escape — Technical Architecture & Engineering Guide

## 1. Game Engine (`com.example.arrowescape.game.engine`)
- **Pure Kotlin Logical Grid:** Every arrow is defined by an ordered list of orthogonally adjacent `GridPoint(x, y)` cells from `tail` to `head` and an explicit `Direction` matching the final segment.
- **Exact Collision Detection (`CollisionDetector`):** Evaluates the ray cast from `head + direction` to the board boundary. Explicitly distinguishes:
  - Empty board space (clear)
  - Board boundary (successful exit)
  - Other active arrows (blocked; returns `blockingArrowId`, `collisionCell`, and `freeStepsBeforeCollision`)
  - The arrow's own body (accounts for tail-forward rail displacement)
  - Permanent obstacles / shaped board bounds
- **Authoritative State Machine (`GameEngine`):** Transitions strictly between `MAIN_MENU`, `LEVEL_INTRODUCTION`, `PLAYING`, `ARROW_MOVING`, `MISTAKE_FEEDBACK`, `PAUSED`, `LEVEL_COMPLETED`, and `GAME_OVER`. Taps during `ARROW_MOVING` or `MISTAKE_FEEDBACK` are ignored to prevent double-extraction or duplicate heart deductions.

## 2. Puzzle Solver & Procedural Generator (`PuzzleSolver`, `LevelGenerator`)
- **Dependency Graph & Topological Waves:** Constructs the directed blocking graph (`blocker -> blocked`) and runs Kahn's algorithm to detect cycles/deadlocks and compute `waveCount` and `maxChainDepth`.
- **Memoized State-Hashed Search:** Explores extraction sequences using boolean state keys and a failed-state cache (`HashSet<List<Boolean>>`) to measure branching factor and confirm full solvability.
- **Reverse-Order Dependency Construction:** Places arrows from last-to-exit back to first-to-exit while actively intersecting earlier exit rays, producing L, U, S, and multi-bend mazes that are then independently verified by `PuzzleSolver` off the main thread (`Dispatchers.Default`).
- **Engine-Backed Hints:** `PuzzleSolver.findHint()` inspects currently clear arrows and selects the move that unblocks the maximum number of remaining arrows.

## 3. 120 FPS Display & Canvas Rendering (`PuzzleBoardView`, `RefreshRateManager`, `FrameMetricsMonitor`)
- **Refresh-Rate Negotiation:** `RefreshRateManager` queries `Display.supportedModes`, respects `PowerManager.isPowerSaveMode` and `PowerManager.currentThermalStatus`, and sets `WindowManager.LayoutParams.preferredDisplayModeId` / `preferredRefreshRate` only on gameplay transitions (restoring OS defaults on menus).
- **Zero-Allocation Draw Loop:** `PuzzleBoardView` caches static rounded-corner `Path` geometry and `Paint` objects whenever board state/dimensions change.
- **Display-Synchronized Choreographer:** Runs `Choreographer.FrameCallback` strictly during active extraction, collision, or hint animations (0% idle redraw overhead).
- **Developer Telemetry:** `FrameMetricsMonitor` uses `Window.OnFrameMetricsAvailableListener` and active animation frame deltas to measure actual FPS, avg/P95 frame durations, and dropped frames when the Developer Performance Overlay is enabled in Settings.
