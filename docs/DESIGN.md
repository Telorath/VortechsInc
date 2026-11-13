# Vortechs Inc v0.1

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

## Boundaries

No world generation, own generator/cables, additional machines, equipment, upgrades, side configuration, public publishing, or extra mod dependencies. Namespace `vortechsinc`, display name Vortechs Inc, version 0.1.0. Retain All Rights Reserved until the user chooses a distribution license.
