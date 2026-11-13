# Vortechs Inc

A Minecraft **1.21.1** tech mod built with **NeoForge 21.1.265**. Version **0.1.0** introduces Red Copper and an FE-powered Electric Furnace.

## Play

1. Install Minecraft 1.21.1 with NeoForge 21.1.265, using Java 21.
2. Copy `build/libs/vortechsinc-0.1.0.jar` into the instance's `mods` directory. Install it on both client and server for multiplayer.
3. Add an external FE source. The tested optional setup is [Mekanism](https://modrinth.com/mod/mekanism) and [Mekanism Generators](https://modrinth.com/mod/mekanism-generators), both **10.7.19.85**. Neither is a dependency of Vortechs Inc.

Craft **one copper ingot + one redstone dust** shapelessly into **one Red Copper Blend**. Smelt it in a furnace (10 seconds) or blast furnace (5 seconds) to get one Red Copper Ingot and 0.1 XP. Surround a furnace with eight Red Copper Ingots in a crafting table to make an Electric Furnace.

Place the machine with its front facing you. Right-click to open it. Put a smeltable item in the left slot and take the result from the right slot. Shift-click transfers items. The energy bar shows stored FE on hover; the status line explains why processing is paused.

For the tested power setup, place a Mekanism Heat Generator, connect its front output through Basic Universal Cable to any face of the Electric Furnace, and put coal in the generator's fuel slot. Put a hopper above or beside the furnace to insert ingredients and one below to collect results.

The furnace accepts ordinary smelting recipes, including datapack recipes, at half their normal cooking time (rounded up). It spends **20 FE per processing tick**, receives at most **200 FE per tick across all faces and transfers**, and holds **20,000 FE**. Standard 200-tick smelting takes 100 ticks and 2,000 FE. Fuel items are unnecessary. It pauses without consuming FE when power is insufficient or output is blocked.

Inventory, FE, progress, and unclaimed recipe XP persist in the world. Taking output manually claims accumulated XP, including XP earned while hoppers removed previous results. Breaking the furnace releases its contents and pending XP. A pickaxe recovers the machine; stored FE and partial progress are lost on breaking. There are no upgrades or configurable sides in v0.1.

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

Tests use Minecraft's dedicated GameTest server. Development tests and their custom recipe are excluded from the release JAR. The integration test uses a real coal-fed Mekanism Heat Generator and Basic Universal Cable; it does not inject FE into the furnace itself.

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
