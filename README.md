# 格格必入 · Line & Order

![Feature Graphic](play_store_assets/feature_graphic_1024x500.png)

A native Android path-logic puzzle game built from scratch with **Kotlin, Jetpack Compose, and Material Design 3**.

Draw one continuous orthogonal trail starting from `1`, visit every numbered checkpoint in ascending order without crossing walls, cover every square on the grid, and finish on the highest number.

## Highlights

- **Daily Gauntlet (`5×5 → 8×8`)**: 4 deterministic daily stages with streak tracking, Daily Crown rewards, 14-day archive backfill, and spoiler-free result sharing.
- **400-Level Campaign Map**: 4 board sizes (`5×5`, `6×6`, `7×7`, `8×8`) × 100 levels each across 5 themed chapters with 3-star ratings and an S-winding progression map.
- **Custom Practice**: Mix and match board sizes and mechanics for endless guaranteed-solvable boards.
- **Streak Ladder & Shields**: 6 progression ranks, unlockable board palettes (*Jade Ceramic*, *Blueprint*, *Terracotta*, *Aurora*), and Streak Shields earned every 7-day streak.
- **Three Signature Mechanics**:
  - **One-Way Arrows**: Constrained exit direction and reverse-entry blocking.
  - **Paired Portals (`A` / `B`)**: Instant cross-grid warp generated via Hamiltonian Path-Splice.
  - **Timed Blind Solve**: Preview countdown followed by frosted `?` masking with limited Peeks and Pure Memory bonus.
- **Mobile-First Polish**: Warm Paper (Light) & Obsidian (Dark) themes, Corner Assist swipe smoothing, Dead-End Cell Warning (BFS split detection), Smart Hints, illustrated swipeable rules guide, synthesized wooden chimes, haptics, and instant **繁體中文 / English** switching.

## Tech Stack

- **UI**: Jetpack Compose + Material Design 3 + Custom 60fps `Canvas` board + Type-Safe Navigation Compose
- **Architecture**: Single Activity, UDF (`StateFlow` / `SharedFlow`), pure Kotlin game engine (`domain/`)
- **Persistence**: Jetpack DataStore Preferences + `kotlinx.serialization`
- **Build**: Gradle 9.1.0, AGP 9.0.1, Kotlin 2.3.10, `compileSdk = 36`, `minSdk = 26`

## Build & Test

```bash
# Run unit tests (200+ solvability checks, engine rules, campaign & streak tests)
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build signed release AAB (requires local keystore.properties + *.jks)
./gradlew bundleRelease
```
