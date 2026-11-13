# Vortechs Inc design history

## Intent

Prove that a creative brief can become a maintainable, playable tech mod. The player obtains Red Copper before building an FE-powered Electric Furnace. Industrial corporate identity, vanilla-style gray machinery, copper-red trim, illuminated active front. The user directs creative choices; the coordinator owns project management and workflow transitions.

## Architecture

- `VortechsInc` owns registries and capability registration. Material items have no machine dependency.
- `ElectricFurnaceBlock` owns placement orientation, screen opening, rendering state, block-entity creation, and destruction behavior.
- `ElectricFurnaceEntity` owns authoritative ticking, inventory, recipe lookup, energy, XP accounting, and NBT persistence. It uses vanilla `RecipeType.SMELTING`; no custom recipe type or packets are needed.
- `ElectricFurnaceMenu` exposes two machine slots plus the player inventory and synchronizes progress, duration, energy, and status through vanilla container data. Multiple viewers share server inventory; each client receives its own menu updates.
- Client screen registration and rendering live in the client package and load only on the client distribution.
- Resource generation is an explicit Python tool. Generated resources are committed, so ordinary Java builds do not require Python.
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
