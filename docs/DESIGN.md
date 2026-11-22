# Vortechs Inc design history

## Intent

Prove that a creative brief can become a maintainable, playable tech mod. The player obtains Red Copper before building an FE-powered Electric Furnace. Industrial corporate identity, vanilla-style gray machinery, copper-red trim, illuminated active front. The user directs creative choices; the coordinator owns project management and workflow transitions.

## Architecture

- `VortechsInc` owns registries and capability registration. Material items have no machine dependency.
- `ElectricFurnaceBlock` owns placement orientation, screen opening, rendering state, block-entity creation, and destruction behavior.
- `ElectricFurnaceEntity` owns authoritative ticking, inventory, recipe lookup, energy, XP accounting, and NBT persistence. It uses vanilla `RecipeType.SMELTING`; no custom recipe type or packets are needed.
- `ElectricFurnaceMenu` exposes two machine slots plus the player inventory and synchronizes progress, duration, energy, and status through vanilla container data. Multiple viewers share server inventory; each client receives its own menu updates.
- Every machine input is defined by one `ItemInputRule`, shared by its inventory validator and menu slot. Menus evaluate recipe-backed rules against the player's level for immediate client feedback; client inventory mirrors allow the validated placement to render, while the server applies the same rule authoritatively. `PowerCells.CELL_INPUT_RULE` also covers the charger and installed-cell slots in equipment menus. New item slots should use `ItemInputRule.createSlot` and `acceptsForStorage` instead of separate menu and inventory predicates.
- Client screen registration and rendering live in the client package and load only on the client distribution.
- Committed resources are the source for recipes, translations, and textures. The optional `tools/generate_models.py` tool owns the machining part item definitions and models, plus the Red Copper Cable models and blockstate. Those generated JSON files are committed so ordinary Java builds do not require Python.
- GameTests and fixtures live outside the main source set and release JAR. Optional integration exercises unmodified third-party mods without linking against their APIs.

## Processing contract

Input slot 0, output slot 1. FE capacity 20,000, shared receive limit 200 per tick, consumption 20 per successful processing tick. The capability never exports FE. Input automation accepts valid smelting ingredients from top/sides and cannot extract; bottom automation extracts only output and cannot insert. FE is accepted on all faces. Unsided inventory access follows the input policy.

Duration is `max(1, ceil(recipeCookingTime / 2))`. Select recipes using Minecraft's recipe manager, assemble results with registry access, and compare item components before stacking. A full or incompatible output pauses progress. Less than 20 FE pauses progress. Neither pause spends energy or ingredients. Changing the recipe or invalidating the input resets progress; ingredients are consumed only at completion. Changing quantity within the same recipe preserves progress.

Store inventory, energy, active recipe ID, progress, duration, and recipe completion counts in block-entity NBT. XP follows vanilla recipe-based fractional rounding and is claimed on manual output extraction or destruction; claim clears counts to prevent duplicate XP. Breaking does not transfer FE/progress to the dropped machine.

## Delivery milestones

| Ticket | Deliverable | Review evidence |
| --- | --- | --- |
| VTECHMC-0001 | Pinned toolchain and workspace | Build and client/dedicated runtime loading |
| VTECHMC-0002 | Blend, alloy, tags, recipes, unlocks, textures | Recipe GameTests and human survival review |
| VTECHMC-0003 | Furnace processing, UI, FE, automation, persistence | Edge-case GameTests and human UI/multiplayer review |
| VTECHMC-0004 | Playable packaged release | Integration test, installation guide, human walkthrough |

Workflow: To do → In progress → Agent Review → Human review. Only the user moves tickets to Done. Review notes must distinguish implemented behavior, automated evidence, and unverified human scenarios.

## v0.1 boundaries (historical)

No world generation, own generator/cables, additional machines, equipment, upgrades, side configuration, public publishing, or extra mod dependencies. Namespace `vortechsinc`, display name Vortechs Inc, version 0.1.0. Retain All Rights Reserved until the user chooses a distribution license.

## v0.2: self-contained early power

The user expanded scope to a generator and cable. Default creative choice: a furnace-fuel generator at 40 FE/t and Red Copper Cable at 200 FE/t. Keep Minecraft, NeoForge and Java version pins unchanged, retain furnace registry IDs/NBT, and release a locally archived 0.2.0 preview.

- `FuelGeneratorBlock/Entity/Menu` provide a two-slot machine: fuel input and container return. Fuel time uses the standard furnace fuel hook. Start only when the complete container remainder fits; generate only with room for a full 40-FE tick; pause fuel time when full. Save FE, inventory, total and remaining burn ticks. No XP is produced. Breaking drops inventory but loses FE and remaining burn time.
- Generator inventory automation accepts fuel from top/sides, extracts returns from below, and respects simulation. The output-only energy handler shares a 200-FE/t extraction budget across all faces, external pulls, and automatic pushes. Face priority rotates each tick; only loaded neighbors are queried.
- `RedCopperCableBlock` provides six-sided multipart models and matching selection/collision shapes. Arms refresh on placement and neighbor updates. The block entity has no ticker and no stored FE or persistent network data.
- Cable receive calls discover the current loaded component using a bounded breadth-first traversal. No stale topology cache or chunk loading. Deduplicate endpoint handlers, exclude the incoming source, order endpoints by position, rotate the starting consumer each world tick, and forward accepted amounts only. Reentrant routing through an external network is guarded to prevent recursion.
- Connected cables share an immutable per-tick transfer budget. A merge sums distinct earlier budgets; a split can conservatively retain the spent budget until the next tick. Simulated transfer changes no energy or budget. More than 4,096 connected loaded cable blocks disables routing as a traversal safeguard.
- Capability ports remain stable as topology changes, and consult current connections on each transfer. Ordinary NeoForge block-entity removal invalidation handles cached external references; removed cable ports reject transfers.
- Recipes: generator uses four Red Copper, four iron and one furnace; three Red Copper in a row makes six cables. Both have recipe unlocks, pickaxe loot, and original generated textures.

Milestones VTECHMC-0005 (generator), VTECHMC-0006 (cable), and VTECHMC-0007 (integration and archived build) follow the existing review workflow. No external FE dependency is required. No world generation, extra tiers, batteries, waterlogging, configurable ports, redstone modes, or public publishing are included.

## v0.3: Red Copper equipment framework

Adds `red_copper_drill`, `red_copper_power_cell`, and `red_copper_charging_station`; existing registry IDs, saves, power behavior, and toolchain pins remain unchanged. The historical v0.2 equipment/battery exclusions are superseded by this milestone.

- `PowerCellItem` is the shared cell contract: each registered cell item supplies its own capacity and FE transfer rate. `PowerCells.CELL_INPUT_RULE` accepts any `PowerCellItem`; charge normalization and installed-cell operations use that item's capacity without listing cell types. A persisted/networked integer component stores charge. Partial cells stack singly; empty and full cells stack to 64.
- `CellEnergy` exposes receive-only standard FE using the cell item's capacity and transfer rate. The charging station uses the same per-cell values for automation, status, and its shared per-tick budget. A new cell type configures a `PowerCellItem` and registers its energy capability; the shared cell rule/service needs no type-specific edit. No item charging on tools, machine discharge from cells, or charging stacked cells.
- The base `DrillItem` provides tag-based pickaxe/shovel effectiveness, speed 6, and the iron incorrect-block tag for harvest access. Without 25 FE it provides speed 1 and no tool-required harvest eligibility. Nonzero-hardness successful mining costs 25 FE, including ineffective blocks; creative use and attacks are free.
- Powered tools check current cell charge for mining speed and harvest eligibility, then deduct their runtime cost in `mineBlock`, which Minecraft calls on the successful block-break path. This preserves final-charge harvest eligibility without pending-break tracking; rejected breaks do not spend charge.
- `DrillMenu` binds to the exact opening inventory slot and stack identity, supports either hand, disallows moving the drill and hotbar swapping it, and invalidates on removal/replacement/death. Server cell operations write directly to the bound tool; the client holds an ordinary synchronized slot mirror. Closing never drops the installed cell.
- `ChargingStationEntity` owns one hard-limited physical cell slot. Its stable receive-only FE port writes directly into the cell with a shared 200 FE/t budget; swapping cells does not reset it. No auxiliary FE or item buffer. Top/sides/unsided automation insert non-full cells, bottom extracts only full ones; UI may remove any charge. Simulations do not mutate inventory or FE. Removed ports reject transfers. Save inventory only; destruction drops the charged cell.
- `ChargingStationBlock/Menu` follow existing orientation, pickaxe recovery, server ticking, screen validity, and shift-click conventions. The charging station uses the shared `client.CellScreen`. Server menu data synchronizes charge/status; item components synchronize exact cell state.
- The equipment textures, translations, recipes and unlocks, station loot, and extended mining tag are maintained in `src/main/resources`.

Acceptance: complete survival crafting, generator/cable charging, cell installation, mining, and depleted-cell exchange. Endpoint stacks must merge without losing charge; partial cells must remain singles. Automation must leave waiting cells outside the station. Dedicated GameTests cover conservation, menu locking, save roundtrips, rates, real mining, and hopper charging. Optional integration covers external FE sources/cables/storage and a real Mekanism Energy Cube item charger without compile-time Mekanism imports. Graphical and two-client checks are reported separately from automated evidence.

## Powered grinder

The Grinder reuses the Electric Furnace's 20,000 FE storage, 200 FE/t receive limit, 20 FE/t processing cost, input/output slots, sided automation, and menu status/progress display. It uses a separate `vortechsinc:grinding` recipe type and serializer with an item ingredient, item-stack result, and processing duration (100 ticks by default). Each recipe supplies a registered recipe-viewer display using the Grinder as its station icon. Vanilla iron/gold/copper ore tags and raw metals produce two dust; Red Copper Blend and ingots produce Red Copper Dust. No XP is awarded. Grinding recipes are datapack-extensible; breaking the machine drops its contents and loses stored FE and partial progress.

## Crucible and Blue Iron

- A chamber is a 3×3×3 cube with an air center, one Crucible Controller anywhere on the shell, and 25 Crucible Frames. The controller can be opened from any reachable face. Validation checks loaded blocks before processing or accepting power. A controller with multiple matching chambers reports an ambiguous structure and stays idle. A chamber that cannot be verified because some of its chunks are unloaded is treated as incomplete.
- Each frame presents a stable receive-only FE port and stores no energy. The controller owns a single 20,000 FE buffer and a 200 FE/t receive limit shared by all frames. The controller block has no FE capability. For a frame shared by two complete chambers, the port visits the controllers in a fixed order and offers only energy the preceding controller did not accept. Deposits use the caller's transfer transaction.
- The controller menu provides two interchangeable inputs, one take-only output, progress, energy, and status. A `vortechsinc:crucible` recipe defines two ingredients, an item stack result, and duration. Completion consumes one item from each input and inserts the entire result in a single item transaction. Low energy and blocked output pause progress. An invalid chamber or a change of recipe resets progress. Inventory, FE, recipe ID, and progress persist with the controller. Breaking the controller drops its inventory and loses stored FE and progress. This release uses manual item handling.
- Eight bricks around one Red Copper Ingot yield five frames. The controller uses four Iron Plates, two Red Copper Ingots, two Iron Rods, and one Copper Coil. The first alloy recipe turns one Iron Ingot and one Lapis Lazuli into one Blue Iron Ingot. Provisional balance is 200 processing ticks at 40 FE/t, or 8,000 FE per ingot.

## T2 drill modules

- Sneak-use the drill to open its Battery, Motor, Head, and Arcana slots. Empty motor and head slots use the drill's built-in T1 parts. The Blue Iron Motor raises powered speed from 6 to 8. The Diamond Drill Head grants diamond-tier harvesting and requires three diamonds, a Blue Iron Rod, and a Blue Iron Plate. Both upgrades retain the 25 FE mining cost.
- Red Copper resists enchantment. The Arcana Module uses one Blue Iron Ingot, copper, and glass to carry Efficiency, Fortune, or Silk Touch. Efficiency can coexist with either loot enchantment. The enchanting table and anvil apply vanilla compatibility rules to the module.
- The cell stays in the drill's original container component. A separate drill module component stores the motor, head, and Arcana item stacks with their full data. NeoForge's gameplay enchantment hooks read from the installed module, and the enchantments travel with the module when removed.
