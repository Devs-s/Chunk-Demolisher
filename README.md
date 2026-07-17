# Chunk-Demolisher — Autonomous Quarry Mod (Fabric, MC 1.21.11)

An autonomous mining assistant mod: select a region (up to 12 chunks), register chest rooms
for storage, pick one of those rooms as the room the AI should also pull spare pickaxes from,
configure safety settings, and let the AI excavate the region while depositing everything it
mines and swapping in fresh pickaxes automatically.

## ⚠️ Important: read this before building

This project was generated without access to a Minecraft/Gradle build environment, so **it
has not been compiled or run**. It is written to the best standard achievable from
documentation and API knowledge, targeting Minecraft 1.21.11 on Fabric, but a project this
size (dozens of classes touching block/registry/networking APIs that change frequently
between Minecraft versions) will very likely need a compile-fix pass. This README tells you
exactly where to look first.

### Most likely things to fix on first compile

1. **Yarn mappings pin in `gradle.properties`.** The `yarn_mappings` value is a best-effort
   guess at the time of writing. Go to https://fabricmc.net/develop, pick 1.21.11, and paste
   in whatever the actual current Yarn build string is. Do the same for `loader_version` and
   `fabric_version`.
2. **NBT accessor API** (`NbtCompound.getInt(...)`, `getString(...)`, etc.). Recent Minecraft
   versions changed several `NbtCompound` getters to return `Optional<T>` instead of a raw
   primitive with a default-value overload. This project is written assuming the
   `Optional`-returning style (e.g. `tag.getInt("x").orElse(0)`). If your exact mappings still
   use the older `getInt(String, int)` two-arg form, it's a mechanical find/replace in
   `persistence/JobPersistence.java`, `storage/StorageRoom.java`, and
   `statistics/SessionStats.java`.
3. **`PacketCodec` wide-record encoding** in `gui/net/MinerPayloads.java`. Written using the
   1.20.5+ `CustomPayload`/`PacketCodec` networking API. `DashboardDataPayload` uses a manual
   `PacketCodec.of(writer, reader)` because it has more fields than `PacketCodec.tuple(...)`
   supports — if a future mapping renames these methods, this is the file to check first.
4. **Ore block tags** referenced in `ai/MiningAI.java` (`BlockTags.COAL_ORES`, etc.) — these
   tag names have been stable for a while but double-check against your exact registry
   snapshot.
5. **Fabric API module names.** `fabric-api` is declared as a single umbrella dependency in
   `build.gradle` for simplicity. If your Loom setup prefers per-module Fabric API
   dependencies (e.g. `fabric-lifecycle-events-v1`, `fabric-networking-api-v1`,
   `fabric-rendering-v1`, `fabric-key-binding-api-v1`), split the dependency accordingly —
   the umbrella jar will still work but is heavier than necessary.
6. **`fabric.mod.json` entrypoints** assume package `com.chunkdemolisher.mod` — if you rename the
   Gradle group/package, update both entrypoints and `maven_group` in `gradle.properties`.

None of these are placeholders or missing logic — every class in this project has a complete,
real implementation. They're the specific spots where "which exact MC 1.21.11 API spelling"
is the only thing that couldn't be verified without a live build.

## Building

> **Note:** this project ships `gradle/wrapper/gradle-wrapper.properties` (pinning Gradle
> 8.10) but not the wrapper jar/scripts themselves, since those are binary/generated files
> that couldn't be produced in this sandboxed environment. Before the commands below will
> work, run this once (requires a local Gradle install, or `gradle` via SDKMAN/your package
> manager):
> ```
> gradle wrapper --gradle-version 8.10
> ```
> That regenerates `gradlew`, `gradlew.bat`, and `gradle/wrapper/gradle-wrapper.jar` to match
> the properties file already included.

```
git clone <this project>
cd chunkdemolisher
gradle wrapper --gradle-version 8.10   # one-time, see note above
./gradlew build
```

The compiled mod jar will be in `build/libs/`. Drop it into your Fabric-loader `mods/`
folder alongside a matching Fabric API jar for 1.21.11.

Run tests with `./gradlew test`. Note: a handful of classes (anything touching
`net.minecraft.item.Items`, `Blocks`, or other static registry references — e.g.
`tools/ToolTier.java`) require Minecraft's registry bootstrap to be initialized before use.
The included tests deliberately stick to registry-independent classes (`RegionBounds`, the
mining pattern strategies, `SafetySettings`) so they run under plain JUnit without a game
bootstrap. If you want coverage of registry-dependent classes too, add Fabric Loom's
`fabric-loader-junit`/game-test scaffolding, which spins up the needed bootstrap.

## Design overview

### Autonomy model

The AI does **not** walk the player's own entity around the world block-by-block; it treats
the mining job as an autonomous "worker" that directly reads/writes world state at the
current target position each tick, deposits drops into registered storage rooms, and swaps
tools from a chosen storage room — the same trust model as vanilla hoppers/dispensers, just
orchestrated at a much higher level of behavior. The player is free to do anything else while
a job runs. See the class doc on `ai/MiningAI` if you'd rather have the player's literal
entity walk the route (the hook points are called out there).

### Why progress is a single BlockPos, not a saved list of remaining blocks

A 12-chunk job can cover tens of millions of blocks. Storing "everything left to mine" would
make save files huge and slow to load. Instead, every `MiningPatternStrategy`
(`LayerByLayerStrategy`, `QuarryStripStrategy`, `SpiralStrategy`, `OrePriorityStrategy`) is
built so that, given only the *last completed position*, it can regenerate an iterator that
resumes in the exact same order in O(1)-ish time via direct index math (or, for the spiral
pattern, a one-time cached lookup). That's what makes "save mining jobs" / "reload after
restart" cheap and correct rather than approximate.

### Safety layering

Three independent, composable safety layers, matching the spec's separation of concerns:

- `safety.HazardScanner` — environment checks *around the specific block about to be mined*
  (lava, hidden lava, fire, mob proximity, void, suffocation risk).
- `safety.SurvivalMonitor` — checks about *the player's own vitals* (health, hunger, fire,
  oxygen, armor), independent of what's being mined.
- `nether.NetherHazardDetector` — Nether-specific environmental knowledge (lava oceans vs.
  pockets, basalt deltas, fortresses, soul sand/magma, narrow tunnels) layered on top of, not
  replacing, the generic hazard scanner.

### Storage rooms double as tool rooms

There is deliberately no separate "tool room" registration flow. A player registers chest /
barrel / shulker box positions into a named **storage room** (Storage & Tools screen ->
"Register Container Under Crosshair"), the same rooms mined items get deposited into. To tell
the AI where to find spare pickaxes, the player just picks one of those already-registered
room names as the pickaxe room ("Use This Room For Pickaxes") — it can be the same room items
get dropped off in, or a separate one. Once chosen, the screen scans that room's chests
server-side and shows exactly what pickaxes the AI currently sees there (e.g. "Diamond
Pickaxe x3, Iron Pickaxe x1"), so it's never ambiguous whether the right chest was picked.
See `tools.ToolManager#previewPickaxesInToolRoom` and
`gui.StorageConfigScreen` for the implementation.

### Package map

| Package | Responsibility |
|---|---|
| `mining` | Job model, lifecycle status, pattern strategy interface + factory |
| `mining.strategy` | The four concrete excavation orderings |
| `ai` | Per-tick decision loop tying safety/storage/tools/mining together |
| `pathfinding` | A* search + bounded node budget + path cache |
| `safety` | Hazard scanning + survival monitoring |
| `nether` | Nether-specific hazard heuristics |
| `storage` | Storage room model, item sorting/stacking, deposit logic |
| `tools` | Tool tier priority, pickaxe auto-replacement from a chosen chest room |
| `statistics` | Session/lifetime counters |
| `config` | Global mod config + per-job safety settings |
| `commands` | `/miner ...` command tree |
| `persistence` | NBT save/load of jobs |
| `rendering` | In-world chunk-region outline (client) |
| `events` | Server tick loop + player connection hooks |
| `gui` / `gui.net` | Screens (client) + the networking payloads that drive them |
| `utils` | Shared math/logging helpers |

### Performance safeguards

- `ModConfig.maxOperationsPerTick` bounds how many block breaks the *entire server* performs
  per tick across all active jobs (default 2) — this is the main TPS-impact control.
- `ModConfig.maxPathfindingNodes` bounds A* search size so a maze-like cave system can't stall
  a tick.
- `PathCache` avoids recomputing routes the AI takes repeatedly (e.g. mining-front ↔ storage).
- Mining pattern iterators are lazy — nothing about a 12-chunk job is ever materialized into
  an in-memory list of block positions.

## Default assumptions made where the spec didn't specify

- Default region size from `/miner select` (no GUI) is a conservative 3×3 chunk area up to the
  player's current Y — the GUI's chunk-selection screen is the precise way to pick a real
  region.
- One *active* (running/paused) job per player at a time; multiple saved/configured jobs are
  supported and can be swapped in via `/miner import`.
- Tool priority ties are broken by Efficiency, then Fortune, then Unbreaking, then remaining
  durability.
- "ETA" on the dashboard is a rough linear extrapolation from ticks-spent vs. progress-fraction
  — it's explicitly labeled as an estimate, not a guarantee.

## Extending

Adding a new mining pattern: implement `MiningPatternStrategy`, register it in
`MiningPatternStrategyFactory`, add it to the `MiningPattern` enum and to the
`CyclingButtonWidget` values list in `ChunkSelectionScreen`. Nothing else needs to change —
persistence, resume-on-reload, and the AI loop all work through the strategy interface.
