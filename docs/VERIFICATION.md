# v0.3 verification - rechargeable tools

This document records the **26.3 migration attempt** targeting Minecraft 26.3 / NeoForge 26.3.0.101 / Java 25. It is not a verified preview. Historical 1.21.1 evidence is preserved in [v0.2 early power](VERIFICATION-v0.2.md), [v0.1 furnace](VERIFICATION-v0.1.md), and the original v0.3 worktree history.

## Automated evidence

- `gradlew.bat compileJava --console=plain` initially resolved Minecraft 26.3 and NeoForge 26.3.0.101, then reported 100 errors due to javac's default limit. With the diagnostic limit raised by a temporary Gradle init script, successive migration passes reduced compiler errors from 221 to 167, 83, 19, and 3; the latest `compileJava` run succeeds.
- `gradlew.bat compileGameTestJava --console=plain` now succeeds. Migrated the former annotation-discovered tests to 26.3 test-function/test-instance registration and updated them to the current transfer, menu, recipe, inventory, and value-input APIs. This verifies compilation only; the 35 GameTests have not been run.
- Ported the source to 26.3's `Identifier`, `GuiGraphicsExtractor`, `ValueInput` / `ValueOutput`, recipe, item tooltip/use, block callback, block entity registration, and menu/container APIs. Replaced removed NeoForge item/energy handlers with transaction-based resource and energy handlers.
- `git diff --check` passes. Git reports line-ending normalization warnings on existing CRLF files; no whitespace errors were reported.
- The optional Mekanism integration still references 1.21.1-only JARs and is disabled for this target pending compatible releases.
- No GameTests or integration tests were run. Client launch, release JAR, FE interoperability, and 26.3 gameplay behavior remain unverified. The generator currently maps dynamic cooking-fuel provider references to a conservative set of common vanilla burn durations; exact provider/context behavior still needs an in-game check.

## Unverified gameplay and regression coverage

The following existing checks and acceptance cases have not been run against the 26.3 port:

- Empty/full cells stack to 64; partial cells are singles. Drained and fully charged cells have canonical components matching their endpoint peers.
- Standard loose-item FE capability, simulation, no extraction, 200 FE/t shared across repeated capability queries, next-tick reset, capacity clamping, and rejection of multi-cell-stack charging.
- One-cell station insertion from a stack of 64, caller-stack preservation, no second-slot buffering, sided and unsided automation policy, simulated insertion/extraction, full-only automated removal, and manual removal at partial charge.
- FE input on every station face, shared receive budget, preservation of the tick budget when cells are swapped, no empty-station buffer, full rejection, save/load roundtrip, drops, and stale removed capability rejection.
- Drill shift-click and normal cursor transfers, exact cell-charge preservation, full-inventory behavior, opening-slot locking, hotbar/offhand swap prevention, invalidation after tool replacement/removal, two station menus sharing inventory, main-inventory shift-click boundaries, offhand ownership, and cursor return on closing without detaching the installed cell.
- Actual survival and creative block breaking, iron-speed stone/dirt effectiveness, iron harvest eligibility including diamond ore but excluding obsidian, final-charge use, bare-hand depleted fallback, no wear, nested cell persistence, and 512-use accounting.
- Canceled mining and a pre-removal tool callback without successful removal spend no FE. Charge settlement accounts for Minecraft calling the tool before actual block removal.
- Actual coal generator and cable charging a cell; actual hopper insertion/full-cell extraction with the remaining input cells held outside the station.
- Exact supply-rate checks: 320 ticks at 40 FE/t, 64 ticks at 200 FE/t. Both remain incomplete one tick before their stated completion.
- All three crafting recipes and newly crafted empty-cell / cell-less-drill defaults.
- Real Mekanism Energy Cube GUI charging slot recharges a loose cell supplied by our fuel generator. The test uses the normal GUI slot through reflection to keep third-party APIs out of compile-time dependencies; default cube automation ports do not expose the same charging-slot insertion path.

## Remaining verification work

- Select compatible Mekanism / Mekanism Generators versions and update the optional integration fetcher and fixtures, or formally drop that integration.
- Run the base and integration GameTest suites when requested, build a release JAR, launch a client, verify FE interoperability, and complete the gameplay acceptance below.

## Human acceptance still required

- Inspect drill/cell item models, charge bars, station active appearance, both screens, hover text, and placement orientation in-game.
- Walk through survival crafting, charging, cell installation, mining to depletion, swapping, and full/empty stack merging in ordinary gameplay.
- Verify two real connected clients, reconnects, death while a drill menu is open, and concurrent station access. Dedicated fake-player menu tests do not prove real network UI behavior.
- Verify normal-world save/restart, chunk unload/reload, charged-cell destruction drops, pickaxe recovery, and wrong-tool station destruction. Automated save roundtrips, drops, and dedicated world saves cover narrower scenarios.
- Existing large-network, external-modpack, and graphical checks from the v0.2 report remain applicable.

No public publishing or traceable committed preview archive was created. Source changes remain available for review in the workspace; the build JAR is directly usable for local playtesting. Use the root README for recipes, controls, and reproduction commands.
