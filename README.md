# Vortechs Inc

A Minecraft **26.3** tech mod built with **NeoForge 26.3.0.101**. Vortechs Inc adds Red Copper equipment, rechargeable cells, a generator, cable, Electric Furnace, and two FE-powered manufacturing machines. No other mod is needed for power. See [verification status](docs/VERIFICATION.md).

## Play

1. Install Minecraft 26.3 with NeoForge 26.3.0.101, using Java 25.
2. Copy `build/libs/vortechsinc-0.3.0.jar` into the instance's `mods` directory. Install it on both client and server for multiplayer.
3. Craft a Fuel Generator and Red Copper Cable using the recipes below. External FE is also supported: the tested optional setup is [Mekanism](https://modrinth.com/mod/mekanism) and [Mekanism Generators](https://modrinth.com/mod/mekanism-generators), both **10.7.19.85**. Neither is a dependency of Vortechs Inc.

Craft **one raw copper + one redstone dust** shapelessly into **one Redstone Caked Raw Copper**. If you have Copper Dust, you can also craft **two Copper Dust + one redstone dust** shapelessly into **two Red Copper Blend**.

Redstone Caked Raw Copper, Red Copper Blend, and Red Copper Dust each cook into **one Red Copper Ingot** and award 0.1 XP. Each takes 10 seconds in a furnace or 5 seconds in a blast furnace. Surround a furnace with eight Red Copper Ingots in a crafting table to make an Electric Furnace.

Place the machine with its front facing you. Right-click to open it. Put a smeltable item in the left slot and take the result from the right slot. Shift-click transfers items. The energy bar shows stored FE on hover; the status line explains why processing is paused.

For a self-contained setup, connect any face of a Fuel Generator to any face of the Electric Furnace with Red Copper Cable, then put coal in the generator. It also works directly adjacent to the furnace. Put a hopper above or beside the furnace to insert ingredients and one below to collect results.

The furnace accepts ordinary smelting recipes, including datapack recipes, at half their normal cooking time (rounded up). It spends **20 FE per processing tick**, receives at most **200 FE per tick across all faces and transfers**, and holds **20,000 FE**. Standard 200-tick smelting takes 100 ticks and 2,000 FE. Fuel items are unnecessary. It pauses without consuming FE when power is insufficient or output is blocked.

## Manufacturing

Craft the **Machining Table** with four iron ingots, two Red Copper Ingots, and a crafting table. Use the pattern below (`I` = iron ingot, `R` = Red Copper Ingot, `T` = crafting table).

```text
IRI
 T
IRI
```

Power the table directly from the Fuel Generator or through Red Copper Cable. Insert iron, copper, gold, Red Copper, or Blue Iron ingots. Click the desired Plate, Rod, Gear, or Coil to queue one part. Shift-click to fill the available output space with a batch limited by the input on hand. Each part takes one ingot, 20 ticks, and 400 FE. The table accepts up to 200 FE/t and stores 20,000 FE.

The table saves its inventory, charge, and pending work. It pauses on low power or a blocked output and cancels pending work if the input can no longer supply the queue. Load and collect items through the screen. Breaking the block drops its inventory and discards stored FE and partial progress. Use a pickaxe to recover it.

Craft the **Industrial Grinder** from four iron plates, two iron rods, one copper coil, and one Red Copper Ingot (`P` = iron plate, `D` = iron rod, `C` = copper coil, `R` = Red Copper Ingot).

```text
PCP
DRD
P P
```

Power it like the Electric Furnace. Iron, gold, and copper ores (including deepslate variants) and their raw metals each produce two matching dust. One Red Copper Blend or one Red Copper Ingot produces one Red Copper Dust. Grinding recipes take 100 ticks and 2,000 FE by default.

The Electric Furnace saves its inventory, FE, progress, and unclaimed recipe XP in the world. Taking output manually claims accumulated XP, including XP earned while hoppers removed previous results. Breaking the furnace releases its contents and pending XP. A pickaxe recovers the machine; stored FE and partial progress are lost on breaking. There are no upgrades or configurable sides in v0.2.

## Self-contained early power

**Fuel Generator:** craft four Red Copper Ingots, four iron ingots, and a furnace in this pattern (`R` = Red Copper, `I` = iron, `F` = furnace):

```text
RIR
IFI
RIR
```

It generates **20 FE/t** using ordinary furnace fuels and their normal burn durations. A coal or charcoal supplies 1,600 generation ticks / 32,000 FE. The 20,000-FE buffer pauses generation and preserves fuel time when it cannot hold a full generation tick. It pushes energy to adjacent consumers or cables and exposes an output-only FE capability on every face, with **200 FE/t shared total output**.

Right-click a placed generator with a **Steam Upgrade Kit** to upgrade it. Fill the 8,000 mB tank by right-clicking with water buckets or pumping water into the top. The generator produces **30 FE/t** while it can spend 1 mB of water each generation tick. A fully assisted coal or charcoal burn yields **48,000 FE**. A generator keeps its steam upgrade when mined and placed again, and starts with an empty tank.

Right-click for fuel, returned-container, burn-time and FE displays. A hopper above or beside inserts fuel; one below extracts returned containers. Container fuels such as lava buckets return their empty bucket in the right slot and cannot start if that slot is blocked. Shift-click works for both slots. Fuel inventory, remaining burn time, and buffered FE save with the world. Breaking drops inventory, while FE and partially burned fuel time are lost. Use a pickaxe to recover the generator.

**Red Copper Cable:** place three Red Copper Ingots in one crafting row to obtain **six cables**. Cables form thin connecting arms on all six faces. They carry up to **200 FE/t per connected loaded network**, without loss or energy storage. Branches, loops, multiple generators, and multiple consumers are supported; consumer priority rotates each world tick. A network split may conservatively share its previous budget until the next tick, and merging networks retains already-spent budgets.

Cables accept **pushed** standard FE and forward only what loaded consumers accept. They do not actively pull from passive-only sources or load chunks. Unloaded sections disconnect transport until loaded again. A safety bound of 4,096 connected loaded cable blocks prevents unbounded traversal; larger connected networks accept no transfer. Breaking or replacing a cable changes routing immediately. There are no cable tiers, losses, buffers, waterlogging, or side modes in this version. Use a pickaxe to recover cable.

**Battery Bank.** Craft four Red Copper Plates in the corners, four Red Copper Power Cells on the edges, and one Red Copper Cable in the center. The resulting block starts empty, even when crafted with charged cells.

The bank stores **256,000 FE**. The arrow-marked front faces you when placed and supplies up to **200 FE/t**. The other five faces accept power pushed by generators and cables, sharing a separate **200 FE/t** input limit. For parallel banks, connect inputs to a shared generator-side cable run and fronts to a separate consumer-side run. Each cable run retains its own shared transfer limit.

Right-click to see the fill bar and exact stored FE. Charge saves with the placed block. A pickaxe recovers an empty bank.

One generator supplies the sustained 20 FE/t demand of two Electric Furnaces. External power remains optional: Mekanism generators and cables can be mixed with ours, and our generator/cable can feed Mekanism storage.

## Fluid handling

Place a **Water Collector** directly above a water source block. It collects up to 1,000 mB per second and leaves the source in place. Connect **Fluid Pipes** to the collector's top or sides and run them to a tank or the top of a steam-upgraded generator. Pipe junctions can feed several destinations, with nearer ports served first.

A **Blue Iron Tank** holds up to **32,000 mB** of one fluid at a time. Right-click with an empty hand to check its contents, or with a bucket to fill or drain it. A pipe or fluid input below the tank receives up to 1,000 mB per second from the bottom outlet. When chaining tanks, place the receiving tank lower than the supplying tank. Fluid saves with the placed block. A pickaxe recovers an empty tank.

All three blocks have crafting recipes. Unlock them by acquiring a Red Copper Plate for the collector, a copper ingot for the pipes, or a Blue Iron Plate for the tank.

## Drill and rechargeable power cells

The **Red Copper Drill** combines an iron-speed pickaxe and shovel with **iron harvest access**. It mines one block at a time and cannot harvest diamond-required blocks such as obsidian. It has no durability, enchantments, area mode, or shovel path action. Sneak-right-click in either hand to open the cell slot; the drill stays locked in its opening inventory slot while the screen is open. Shift-click installs or removes one cell. A missing cell or less than 25 FE gives bare-hand speed and harvest rules.

Each **Red Copper Power Cell** stores **51,200 FE**, shared by all tools of this tier. The drill spends **25 FE per successful nonzero-hardness block break** (2,048 blocks per full cell), including blocks outside its effective tool categories. Canceled/failed breaks, instant blocks, attacks, and creative mining spend no FE. Tools and cells never wear out. Tooltips and charge bars display remaining power.

Empty cells stack to **64**; full cells form a separate stack of **64**. Partially charged cells stay individually, even when their charge matches. Newly crafted cells are empty and drills have no installed cell. Individual loose cells accept standard FE from compatible external item chargers, up to 200 FE/t; multi-cell stacks cannot be charged in place. The drill itself cannot receive FE, and cells do not export FE into machines.

Craft each item with these patterns. `R` is a Red Copper Ingot, `I` an iron ingot, `C` a Red Copper Cable, `P` a Red Copper plate, `D` an iron rod, `G` an iron gear, and `W` a copper coil.

```text
Power Cell     Drill          Charging Station
 P              DG            RIR
RIP             WD            ICI
               R              RIR
```

The **Red Copper Charging Station** holds **exactly one cell**, with no second slot or internal FE buffer. Connect any face to a generator or Red Copper Cable and insert a cell through its screen. It accepts up to **200 FE/t total across all faces** directly into that cell. Empty or full stations accept no FE. A full charge takes **128 seconds** from one dry generator (20 FE/t) or **12.8 seconds** with a sustained 200 FE/t supply; cable capacity and other consumers still apply.

A hopper above or beside inserts one non-full cell from its external stack. A hopper below extracts only a full cell. Waiting cells remain outside the station, so automation does not add stack buffering to this tier. Players may manually insert a full cell or remove a partial one. The screen shows charge and empty, charging, waiting-for-power, or full status. Inventory and cell charge persist across saves. Breaking the station releases the installed cell with its charge intact; a pickaxe recovers the station.

## Portable Wall Climber

Craft one from four iron plates, two iron gears, one iron rod, one copper coil and one Red Copper plate. Right-click the side of a flat wall from solid footing to deploy it. Right-click the cage with a Red Copper Power Cell to install it, then right-click with an empty hand to board.

Hold forward to ascend and back to descend. The brake holds when you release the controls, the path is blocked, or the cell runs out. Travel costs 8 FE per tick at 2 blocks per second. While stopped, hold a spare cell in your main hand and press **V** (rebindable) to exchange it with the installed cell.

Press Sneak from the seat to exit onto a nearby landing. The climber stops at the last supported position at the cliff lip, where you can exit if the ledge is clear. Bring a spare cell if there is no landing along the route. Removing the wall puts the climber into a braked state until support is restored.

Sneak-right-click the empty cage from a landing to pack it. The packed climber retains its cell. Sneak-use the packed item to remove the cell for charging. Only the player who deployed the climber can operate or pack it.

## Develop and verify

The official [NeoForge ModDevGradle MDK](https://github.com/NeoForgeMDKs/MDK-26.3-ModDevGradle) is the project foundation. The Gradle wrapper is pinned and the Java 25 compiler/runtime toolchain resolves automatically through Foojay. The wrapper itself requires a compatible installed JVM; Java 25 is recommended.

```powershell
.\gradlew.bat build
.\gradlew.bat runGameTestServer
.\gradlew.bat runClient
```

The optional Mekanism integration remains pinned to Minecraft 1.21.1 and is not available on this migration branch. Do not use the integration commands below until compatible 26.3 Mekanism releases and test fixtures are selected.

Optional integration environment (downloads verified pinned releases into ignored `.local-mods`):

```powershell
.\tools\fetch-integration-mods.ps1
.\gradlew.bat runGameTestServer -Pintegration
.\gradlew.bat runClient -Pintegration
```

Tests use Minecraft's dedicated GameTest server. Development tests and their custom recipe are excluded from the release JAR. Integration tests use actual generators, cable networks, and external storage. The end-to-end tests do not inject FE into the furnace itself.

For a normal dedicated server, use `gradlew.bat runServer` after reviewing and accepting Minecraft's EULA yourself in the generated run directory. Use an authenticated launcher instance with the packaged mod for normal multiplayer play.

Edit recipes, translations, and textures directly in `src/main/resources`. The optional Python 3 tool generates only the machining part item definitions and models, plus the Red Copper Cable models and multipart blockstate. It checks the committed JSON by default and prints any differences. Use `--output` to export the generated files for review.

```powershell
python tools\generate_models.py
python tools\generate_models.py --output build\generated-models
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
