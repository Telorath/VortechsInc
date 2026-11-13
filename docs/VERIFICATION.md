# v0.2 verification - early power

This is a **human-review preview** for Minecraft 1.21.1 / NeoForge 21.1.265. It adds self-contained generation and transport while preserving the v0.1 furnace and material progression. See [the v0.1 report](VERIFICATION-v0.1.md) for historical evidence.

## Automated evidence

- `gradlew.bat build runGameTestServer`: build passed; **23 required GameTests passed** with only Vortechs Inc and NeoForge.
- `gradlew.bat runGameTestServer -Pintegration`: **27 required GameTests passed** with SHA-512-verified Mekanism and Mekanism Generators 10.7.19.85.
- The base suite retains all nine v0.1 regression tests and adds fourteen power tests. End-to-end generation tests use actual world ticks and fuel, without seeding energy into the furnace.
- `gradlew.bat runClient`: the v0.2 client registered both machine screens and loaded generator/cable assets without mod/model errors. Existing Minecraft sound/shader warnings remain unrelated. Windows screenshot capture still times out; graphical inspection was not completed.
- Release JAR contents inspected: generator, cable and furnace classes/resources present; GameTests, custom test recipes/structures, and example template content absent. Resource generation reproduces identical outputs.
- Coordinator source review covered source/consumer energy accounting, simulation, shared per-tick limits, container-fuel remainders, full-buffer pause, saved burn time, loaded-only traversal, removed capability references, network merging, recursion guards, and connection geometry. Consumer ordering was made independent of the entry cable to avoid source-dependent priority.

## Power test coverage

1. Coal starts 1,600 burn ticks and generates 40 FE/t; 500 ticks fill the 20,000-FE buffer. Full buffers conserve remaining burn time and unconsumed fuel; draining resumes generation.
2. Nonfuel rejection, lava-bucket fuel, exactly one returned bucket, and blocked-return-slot protection.
3. Saved generator inventory, energy and burn time; resume without consuming another fuel; inventory drops on destruction.
4. Generator output-only capabilities on all faces; simulation without mutation; shared 200-FE/t extraction limit and next-tick reset.
5. Actual coal-fed generator -> three cables -> furnace, producing an iron ingot.
6. One generator supplying two furnace branches, both producing output.
7. Cable-loop traversal, no stored FE, simulated routing without mutation, shared network transfer limit across entry ports, and next-tick reset.
8. Broken cable stops transport; replacement reconnects; stale removed cable capability rejects transfer.
9. Generator recipe and six-cable crafting yield.
10. Hopper fueling.
11. Two generators on one network conserve FE and share one transfer budget.
12. Joining two networks retains their already-spent transfer budgets.
13. Generator menu shift-clicking and sided/container-return automation, including simulated extraction.
14. Cable arms connect and retract when neighboring cable/generator blocks change.

Four external integration tests verify:

- Mekanism Heat Generator -> Basic Universal Cable -> our furnace (v0.1 regression).
- Mekanism Heat Generator -> Red Copper Cable -> our furnace.
- Our Fuel Generator -> Basic Universal Cable -> our furnace.
- Our Fuel Generator -> Red Copper Cable -> Mekanism Basic Energy Cube, using its normal item-provided placement components to initialize side settings.

## Human acceptance still required

- Inspect actual models, connection arms, active glow, both screens, tooltips, selection boxes and placement orientation in-game.
- Walk through the complete survival progression, including generator and cable crafting and sustained two-furnace use.
- Verify normal-world save/restart and real chunk unload/reload across a cable boundary. NBT roundtrips and dedicated GameTest world saves passed; the full normal-world lifecycle was not manually exercised.
- Test two real connected clients on a normal dedicated server. Fake-player/shared-menu tests do not prove network UI behavior.
- Verify pickaxe recovery and wrong-tool destruction of generator/cable, and returned-container collection in ordinary gameplay.
- Stress/performance-test large networks. Routing is bounded at 4,096 connected loaded cable blocks; this is a safety limit, not a benchmark claim.

## Reproduction and builds

Use the root README for installation, recipes and test commands. Generator/cable power requires no optional mods. Development custom recipes remain excluded from packaged builds.

`tools/build-preview.ps1 -Label preview.1 -Integration` archives a clean committed source snapshot, JAR, SHA-256 checksum, build metadata and these notes under ignored `artifacts/`. Client, server and GameTest run directories are separate. The user must accept the EULA before a normal dedicated-server run.

VTECHMC-0005, VTECHMC-0006 and VTECHMC-0007 are handed to Human review after implementation, coordinator review and automated verification. Only the user moves tickets to Done.
