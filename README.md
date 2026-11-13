# Vortechs Inc

A Minecraft **1.21.1** tech mod built with **NeoForge 21.1.265**. Version **0.2.0** adds a Fuel Generator and Red Copper Cable to the Red Copper / Electric Furnace progression. No other mod is needed for power.

## Play

1. Install Minecraft 1.21.1 with NeoForge 21.1.265, using Java 21.
2. Copy `build/libs/vortechsinc-0.2.0.jar` into the instance's `mods` directory. Install it on both client and server for multiplayer.
3. Craft a Fuel Generator and Red Copper Cable using the recipes below. External FE is also supported: the tested optional setup is [Mekanism](https://modrinth.com/mod/mekanism) and [Mekanism Generators](https://modrinth.com/mod/mekanism-generators), both **10.7.19.85**. Neither is a dependency of Vortechs Inc.

Craft **one copper ingot + one redstone dust** shapelessly into **one Red Copper Blend**. Smelt it in a furnace (10 seconds) or blast furnace (5 seconds) to get one Red Copper Ingot and 0.1 XP. Surround a furnace with eight Red Copper Ingots in a crafting table to make an Electric Furnace.

Place the machine with its front facing you. Right-click to open it. Put a smeltable item in the left slot and take the result from the right slot. Shift-click transfers items. The energy bar shows stored FE on hover; the status line explains why processing is paused.

For a self-contained setup, connect any face of a Fuel Generator to any face of the Electric Furnace with Red Copper Cable, then put coal in the generator. It also works directly adjacent to the furnace. Put a hopper above or beside the furnace to insert ingredients and one below to collect results.

The furnace accepts ordinary smelting recipes, including datapack recipes, at half their normal cooking time (rounded up). It spends **20 FE per processing tick**, receives at most **200 FE per tick across all faces and transfers**, and holds **20,000 FE**. Standard 200-tick smelting takes 100 ticks and 2,000 FE. Fuel items are unnecessary. It pauses without consuming FE when power is insufficient or output is blocked.

Inventory, FE, progress, and unclaimed recipe XP persist in the world. Taking output manually claims accumulated XP, including XP earned while hoppers removed previous results. Breaking the furnace releases its contents and pending XP. A pickaxe recovers the machine; stored FE and partial progress are lost on breaking. There are no upgrades or configurable sides in v0.2.

## Self-contained early power

**Fuel Generator:** craft four Red Copper Ingots, four iron ingots, and a furnace in this pattern (`R` = Red Copper, `I` = iron, `F` = furnace):

```text
RIR
IFI
RIR
```

It generates **40 FE/t** using ordinary furnace fuels and their normal burn durations. A coal or charcoal supplies 1,600 generation ticks / 64,000 FE. The 20,000-FE buffer pauses generation and preserves fuel time when fewer than 40 FE of space remain. It pushes energy to adjacent consumers or cables and exposes an output-only FE capability on every face, with **200 FE/t shared total output**.

Right-click for fuel, returned-container, burn-time and FE displays. A hopper above or beside inserts fuel; one below extracts returned containers. Container fuels such as lava buckets return their empty bucket in the right slot and cannot start if that slot is blocked. Shift-click works for both slots. Fuel inventory, remaining burn time, and buffered FE save with the world. Breaking drops inventory, while FE and partially burned fuel time are lost. Use a pickaxe to recover the generator.

**Red Copper Cable:** place three Red Copper Ingots in one crafting row to obtain **six cables**. Cables form thin connecting arms on all six faces. They carry up to **200 FE/t per connected loaded network**, without loss or energy storage. Branches, loops, multiple generators, and multiple consumers are supported; consumer priority rotates each world tick. A network split may conservatively share its previous budget until the next tick, and merging networks retains already-spent budgets.

Cables accept **pushed** standard FE and forward only what loaded consumers accept. They do not actively pull from passive-only sources or load chunks. Unloaded sections disconnect transport until loaded again. A safety bound of 4,096 connected loaded cable blocks prevents unbounded traversal; larger connected networks accept no transfer. Breaking or replacing a cable changes routing immediately. There are no cable tiers, losses, buffers, waterlogging, or side modes in this version. Use a pickaxe to recover cable.

One generator supplies the sustained 20 FE/t demand of two Electric Furnaces. External power remains optional: Mekanism generators and cables can be mixed with ours, and our generator/cable can feed Mekanism storage.

## Develop and verify

The official [NeoForge ModDevGradle MDK](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle) is the project foundation. The Gradle wrapper is pinned and the Java 21 compiler/runtime toolchain resolves automatically through Foojay. The wrapper itself requires a compatible installed JVM; Java 21 is recommended.

```powershell
.\gradlew.bat build
.\gradlew.bat runGameTestServer
.\gradlew.bat runClient
```

Optional integration environment (downloads verified pinned releases into ignored `.local-mods`):

```powershell
.\tools\fetch-integration-mods.ps1
.\gradlew.bat runGameTestServer -Pintegration
.\gradlew.bat runClient -Pintegration
```

Tests use Minecraft's dedicated GameTest server. Development tests and their custom recipe are excluded from the release JAR. Integration tests use actual generators, cable networks, and external storage. The end-to-end tests do not inject FE into the furnace itself.

For a normal dedicated server, use `gradlew.bat runServer` after reviewing and accepting Minecraft's EULA yourself in the generated run directory. Use an authenticated launcher instance with the packaged mod for normal multiplayer play.

Regenerate JSON resources and original 16×16 pixel textures with Python 3 and Pillow:

```powershell
python -m pip install -r tools\requirements.txt
python tools\generate_resources.py
```

See [design and architecture](docs/DESIGN.md) and [verification status](docs/VERIFICATION.md) for milestone acceptance and outstanding human checks.

## Local progress builds

Commit changes before archiving a preview. Each preview goes into a new folder under ignored `artifacts/`, which survives `gradlew clean`. The folder contains a JAR named with its source commit, SHA-256 checksum, build metadata, source ZIP, and play instructions.

```powershell
.\tools\build-preview.ps1 -Label preview.1 -Verify
# Include the pinned external-power integration test:
.\tools\build-preview.ps1 -Label preview.1 -Integration
```

Keep milestone checkpoints tagged in Git and develop subsequent changes on feature branches. These are local snapshots; no remote backup or publishing is configured.
