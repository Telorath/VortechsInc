# v0.3 verification - rechargeable tools

This is a **human-review preview** for Minecraft 1.21.1 / NeoForge 21.1.265. It adds the Red Copper Drill, universal tier power cells, and a one-cell charging station. Historical evidence: [v0.2 early power](VERIFICATION-v0.2.md), [v0.1 furnace](VERIFICATION-v0.1.md).

## Automated evidence

- `gradlew.bat build runGameTestServer`: build passed; **35 required GameTests passed** with only Vortechs Inc and NeoForge (23 existing regression tests plus 12 equipment tests).
- `gradlew.bat runGameTestServer -Pintegration`: **40 required GameTests passed** with the pinned Mekanism / Mekanism Generators 10.7.19.85 installation (the base suite plus four power regressions and one external item-charging test).
- Original resource generation is byte-identical on regeneration. All three new recipes, screens, translations, models/textures, unlocks, station loot, and the pickaxe mining tag are included.
- Release JAR inspection found the new equipment/station classes and resources and no GameTests or custom test recipes/structures. Build output: `build/libs/vortechsinc-0.3.0.jar`.
- `gradlew.bat runClient`: client boot completed texture atlas and animation loading without new model, texture, or screen-registration errors. Existing sound/shader warnings remain. Windows Computer Use window capture timed out on the initial attempt and after refreshing window selection; graphical inspection could not be completed. The test client was stopped afterward.

## Equipment coverage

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

## Human acceptance still required

- Inspect drill/cell item models, charge bars, station active appearance, both screens, hover text, and placement orientation in-game.
- Walk through survival crafting, charging, cell installation, mining to depletion, swapping, and full/empty stack merging in ordinary gameplay.
- Verify two real connected clients, reconnects, death while a drill menu is open, and concurrent station access. Dedicated fake-player menu tests do not prove real network UI behavior.
- Verify normal-world save/restart, chunk unload/reload, charged-cell destruction drops, pickaxe recovery, and wrong-tool station destruction. Automated save roundtrips, drops, and dedicated world saves cover narrower scenarios.
- Existing large-network, external-modpack, and graphical checks from the v0.2 report remain applicable.

No public publishing or traceable committed preview archive was created. Source changes remain available for review in the workspace; the build JAR is directly usable for local playtesting. Use the root README for recipes, controls, and reproduction commands.
