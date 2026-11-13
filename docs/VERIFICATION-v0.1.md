# v0.1 verification

Implementation and automated verification completed November 12, 2026. This is a **human-review build**, not a claim that every playtest scenario has been exercised.

## Automated evidence

- `gradlew.bat build runGameTestServer`: successful build and **9 required GameTests passed** with Vortechs Inc and NeoForge only.
- `gradlew.bat runGameTestServer -Pintegration`: **10 required GameTests passed**, including a real Mekanism Heat Generator burning coal and powering the furnace through Basic Universal Cable. Both optional mods are pinned to 10.7.19.85 and their downloaded JARs were verified against Modrinth SHA-512 hashes.
- `gradlew.bat runClient`: Java 21 client launched with the pinned NeoForge version, registered client code, loaded the generated assets, and completed atlas creation without mod/asset errors. Minecraft emits its existing translucent shader sampler warning.
- Release JAR inspection: machine classes, metadata, all six original textures, recipes, loot and tags included; GameTests, custom test recipe, test structure, and template example content excluded.
- Source review covered inventory mutation, sided access, capability simulation, recipe matching, component-aware output stacking, client/server separation, XP accounting, persistence, and per-tick FE receive budgeting. A status-label overlap identified during coordinate review was corrected; graphical inspection remains outstanding.

The nine base tests cover:

1. Blend and machine crafting, smelting/blasting times and output, alloy XP, and the common ingot tag.
2. Exact 100-tick smelting, 20 FE/t expenditure, and input/output counts.
3. No-power, incompatible-output, and full-output pauses; resume; different-recipe and invalid-input resets.
4. FE and item capabilities on all six faces; simulation without mutation; rejected input/output operations; capacity and idle behavior.
5. Saved inventory, FE, partial progress, recipe identity and XP counts; resumed processing; destruction drops and XP orbs.
6. Real hopper insertion and output extraction.
7. A development datapack recipe with an odd five-tick cooking duration and a two-item output; rounding to three ticks; less than 20 FE cannot process.
8. Two fake-player menus sharing authoritative inventory; shift-click input/output; XP claim cleared once. This is not a two-network-client test.
9. Shared 200 FE/t receive limit across faces/calls, read-only simulation, and receive-budget reset on the next world tick.

## Human acceptance still required

- Inspect textures, placement orientation, active glow, screen layout, tooltips, and status labels in-game. Windows screenshot capture repeatedly timed out, including after raising the test window, so these could not be visually verified here.
- Complete the progression in survival using acquired ingredients, a vanilla furnace, and the documented external FE setup.
- Connect two real clients to a normal dedicated server; open the same furnace and check slot/progress/energy synchronization and concurrent clicks.
- Unload/reload an actual world chunk and restart a normal world/server while processing. NBT roundtrips and server world saves were tested; the full world lifecycle walkthrough remains unverified.
- Verify pickaxe recovery versus an incorrect tool, machine orientation after rotating placement, and XP pickup during ordinary play.

## Reproduction

Use the commands and installation instructions in the root README. Client, ordinary server, and GameTest runs use separate directories under `run/` to prevent shared logs or world locks. A normal dedicated server's EULA must be reviewed and accepted by the user.

The development source sets include a gravel-to-flint test recipe; that recipe is **absent from the release JAR**. Use the packaged JAR in a launcher instance for release acceptance.

LunaTask VTECHMC-0001 through VTECHMC-0004 are handed to Human review with these limitations. Only the user should mark them Done.
