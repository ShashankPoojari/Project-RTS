# Private Command (Project Bastion) — Alpha v0.001

**Private Command** is a complete, offline-first, touch-first 2D military Real-Time Strategy (RTS) game for Android phones and tablets, engineered in Kotlin and Jetpack Compose with a strict simulation/presentation architecture.

## Key Features (Version 1 — Alpha v0.001)
- **Deterministic Fixed-Timestep Simulation (20 Hz)**: Strictly decoupled from Jetpack Compose UI and rendering (`com.example.game.simulation`).
- **Complete 17-Unit Faction Roster across 3 Tech Tiers**:
  - **Tier 1**: Engineer Truck, Scout Buggy, Scout Plane, Light Tank
  - **Tier 2**: Heavy Engineer, Heavy Tank, Hover Tank (crosses water), Flak Truck, Missile Launcher, Mobile Artillery, Gunship, Bomber, Repair Vehicle
  - **Tier 3**: Siege Walker, Rocket Battery, Heavy Bomber, **Colossus Walker** (Experimental Mega Unit requiring Tech Tier 3 + Rare-Ore Mine)
- **5 Defensive Structures & Anti-Turret-Spam Rules**: Gun Turret, Armored Wall, Anti-Air Turret, Radar Array, and regenerating Shield Tower, balanced with power drain and sector density caps.
- **Economy & In-Place Tech Upgrades**: Credits from Extractors/Rare-Ore Mines + HQ passive recovery income; Power from Generators with low-power slowdown; Land & Air Factories with rally points, production queues, 80% cancel refunds, and in-place Tier 1 → Tier 2 → Tier 3 upgrades.
- **Optional Superweapon**: Missile Silo with charge timer, target selection, ballistic flight, and shockwave blast (toggleable in Skirmish setup).
- **4 Deterministic Procedural Map Layouts**: Mainland, Choke Point, Center Point, and Outlands with reproducible seeds and 3-state Fog of War (Unexplored / Explored / Visible).
- **Fair Rule-Abiding AI**: Easy, Normal, Hard, and Expert difficulties using identical credits, power, production, and Fog of War rules — no hidden unit spawning or resource cheating.
- **Touch-First Mobile Controls**: Tap select, double-tap same-type select, two-finger drag box select (+ one-thumb BOX toggle), long-press factory rally / attack-move, pinch-to-zoom with strategic zoom-out icons, interactive minimap (tap to jump, drag to order), auto control groups (`LAND`, `AIR`, `BLD`, custom `GRP`), Pause with orders enabled, 1x/2x speed, and Left-Handed mode.
- **Game Modes**: Configurable 1v1–1v3 Skirmish with 4 Victory Conditions (Elimination, Assassination, Arms Race, Mega Project), **12 Hand-Designed Tactical Challenges**, and a **4-Step Interactive Tutorial**.
- **Versioned Local Persistence & Offline Audio**: 4 manual save slots + automatic recovery save with corrupted-save validation, persisted Settings, and procedural PCM combat/UI audio synthesis.

## Opening & Running the Project
1. Open the root directory in Android Studio (Koala / Ladybug or newer) with JDK 17+.
2. Let Gradle sync automatically.
3. Run the `app` configuration on an Android phone or tablet (API 24+, landscape mode).

## Exporting Android APKs
- **Debug APK**: `./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
- **Signed Release APK**: Provide `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables, then run `./gradlew :app:assembleRelease`.
- **Automated Tests**: `./gradlew :app:testDebugUnitTest`

## GitHub Actions CI/CD Configuration
Workflow file: `.github/workflows/private-command.yml`
- Runs automatically on `push` to `main`/`master` and manually via `workflow_dispatch`.
- Executes all JVM & Robolectric tests, uploads test reports, and builds & validates the Debug APK.
- To enable automatic signed Release APK generation, configure these repository secrets:
  - `KEYSTORE_BASE64`: Base64-encoded `.jks` upload keystore (`base64 -w 0 my-upload-key.jks`)
  - `STORE_PASSWORD`: Keystore password
  - `KEY_PASSWORD`: Signing key password (alias `upload`)
- When secrets are absent, the workflow succeeds with a verified Debug APK and logs that release signing was skipped.

## Modifying Units, Balancing, Maps & Missions
- **Units & Buildings**: Edit `app/src/main/java/com/example/game/core/BalanceData.kt`. All HP, armor, speed, range, damage, cooldown, counter multipliers, costs, and anti-turret-spam limits are centralized here.
- **Maps**: Add or tune procedural layouts in `app/src/main/java/com/example/game/world/MapGenerator.kt`.
- **Challenges & Tutorial**: Add or customize mission setups and completion rules in `app/src/main/java/com/example/game/missions/ChallengeCatalog.kt`.

## Version & Build Metadata
- **Release**: Alpha v0.001 (`versionCode = 1`, `versionName = "0.001-alpha"`)
- **Connectivity**: 100% offline-first (works in airplane mode; zero network permissions required)
- **Future Expansion Hooks**: Simulation state is isolated from UI/rendering to support a second faction, naval units, replays, map editor, and LAN/online multiplayer in post-v1 releases.
