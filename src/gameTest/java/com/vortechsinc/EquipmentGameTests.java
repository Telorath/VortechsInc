package com.vortechsinc;

import com.mojang.authlib.GameProfile;
import com.vortechsinc.equipment.*;
import com.vortechsinc.power.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import java.util.UUID;

public final class EquipmentGameTests {
    private static final BlockPos POS = new BlockPos(3, 2, 3);
    private static ItemStack cell(int charge) {
        ItemStack cell = VortechsInc.POWER_CELL.toStack(); PowerCells.setCharge(cell, charge); return cell;
    }
    private static ChargingStationEntity station(GameTestHelper h) {
        h.setBlock(POS, VortechsInc.CHARGER.get()); return h.getBlockEntity(POS, ChargingStationEntity.class);
    }
    private static ServerPlayer player(GameTestHelper h, String name) {
        var p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name));
        p.getInventory().clearContent(); p.setGameMode(GameType.SURVIVAL);
        p.setPos(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(POS))); return p;
    }
    public static void flashlightHandsAndCells(GameTestHelper h) {
        var player = player(h, "FlashlightTest");
        var inventory = player.getInventory();
        inventory.setSelectedSlot(0);
        ItemStack lamp = VortechsInc.FLASHLIGHT.toStack();
        ItemStack red = cell(1000);
        PowerCells.install(lamp, red);
        inventory.setItem(0, lamp);
        var tick = new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player);
        var item = VortechsInc.FLASHLIGHT.get();
        int blockLight = h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, h.absolutePos(POS));
        item.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(FlashlightItem.emittingHand(player) == InteractionHand.MAIN_HAND, "Main hand toggles on");
        FlashlightItem.tick(tick);
        int charge = PowerCells.charge(PowerCells.installed(lamp));
        h.assertTrue(charge < 1000, "An active main hand lamp consumes charge");

        inventory.setItem(0, ItemStack.EMPTY);
        inventory.setItem(9, lamp);
        FlashlightItem.tick(tick);
        h.assertTrue(FlashlightItem.emittingHand(player) == null && PowerCells.charge(PowerCells.installed(lamp)) == charge,
                "Stored lamp retains the switch state without emitting or draining");
        h.assertTrue(h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, h.absolutePos(POS)) == blockLight,
                "Toggling and emitting do not alter block light");

        ItemStack restored = GameTestSupport.copy(lamp, h.getLevel().registryAccess());
        h.assertTrue(ItemStack.isSameItemSameComponents(lamp, restored) && FlashlightItem.isOn(restored),
                "The cell, switch, and fractional charge survive serialization");
        inventory.setItem(9, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, restored);
        item.use(h.getLevel(), player, InteractionHand.OFF_HAND);
        h.assertTrue(FlashlightItem.emittingHand(player) == null, "Offhand toggles off");
        item.use(h.getLevel(), player, InteractionHand.OFF_HAND);
        FlashlightItem.tick(tick);
        h.assertTrue(FlashlightItem.emittingHand(player) == InteractionHand.OFF_HAND
                && PowerCells.charge(PowerCells.installed(restored)) < charge, "Offhand toggles on and draws power");

        var menu = new FlashlightMenu(1, inventory, Inventory.SLOT_OFFHAND);
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        h.assertTrue(PowerCells.charge(menu.getCarried()) > 0 && PowerCells.installed(restored).isEmpty()
                && !FlashlightItem.isOn(restored), "Removing a cell preserves its charge and switches the lamp off");
        ItemStack blue = VortechsInc.BLUE_IRON_POWER_CELL.toStack();
        PowerCells.setCharge(blue, 1);
        menu.setCarried(blue);
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        h.assertTrue(!FlashlightItem.isOn(restored) && PowerCells.installed(restored).is(VortechsInc.BLUE_IRON_POWER_CELL.get()),
                "Blue Iron fits in the same slot and does not restart the lamp");
        item.use(h.getLevel(), player, InteractionHand.OFF_HAND);
        FlashlightItem.tick(tick);
        h.assertTrue(!FlashlightItem.isOn(restored) && !restored.isDamageableItem()
                && PowerCells.charge(PowerCells.installed(restored)) == 0, "Depletion switches off without damaging the item");
        h.succeed();
    }

    public static void flashlightRuntime(GameTestHelper h) {
        var player = player(h, "LampRuntime");
        var tick = new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player);
        int referenceCapacity = VortechsInc.POWER_CELL.get().capacity();
        for (ItemStack cell : java.util.List.of(VortechsInc.POWER_CELL.toStack(), VortechsInc.BLUE_IRON_POWER_CELL.toStack())) {
            int capacity = PowerCells.capacity(cell);
            PowerCells.setCharge(cell, capacity);
            ItemStack lamp = VortechsInc.FLASHLIGHT.toStack();
            PowerCells.install(lamp, cell);
            player.setItemInHand(InteractionHand.MAIN_HAND, lamp);
            VortechsInc.FLASHLIGHT.get().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
            int expectedTicks = (int) Math.ceil((double) capacity * FlashlightItem.TARGET_TICKS / referenceCapacity);
            for (int count = 1; count < expectedTicks; count++) FlashlightItem.tick(tick);
            h.assertTrue(FlashlightItem.isOn(lamp), "A full cell still emits on its last funded tick");
            FlashlightItem.tick(tick);
            h.assertTrue(!FlashlightItem.isOn(lamp) && PowerCells.charge(PowerCells.installed(lamp)) == 0,
                    "A full cell depletes on tick " + expectedTicks);
        }
        h.succeed();
    }
    public static void cellStatesAndEnergyCapability(GameTestHelper h) {
        ItemStack empty = cell(0), full = cell(PowerCells.CAPACITY), partial = cell(1);
        h.assertTrue(empty.getMaxStackSize() == 64 && full.getMaxStackSize() == 64 && partial.getMaxStackSize() == 1, "Only endpoints stack");
        PowerCells.setCharge(partial, 0);
        h.assertTrue(ItemStack.isSameItemSameComponents(empty, partial), "Depleted cells merge with crafted cells");
        EnergyHandler energy = ItemAccess.forStack(partial).getCapability(Capabilities.Energy.ITEM);
        h.assertTrue(energy != null && GameTestSupport.receive(energy, 900, true) == 200 && PowerCells.charge(partial) == 0, "Standard item FE simulation");
        h.assertTrue(GameTestSupport.receive(energy, 150, false) == 150, "Item FE accepted");
        h.assertTrue(GameTestSupport.receive(energy, 150, false) == 150, "Item transfer limit applies per operation");
        h.assertTrue(GameTestSupport.extract(energy, 200, false) == 0, "Cell cannot power machines");
        empty.setCount(64);
        h.assertTrue(GameTestSupport.receive(ItemAccess.forStack(empty).getCapability(Capabilities.Energy.ITEM), 200, false) == 0 && PowerCells.charge(empty) == 0, "Never mutate a multi-cell stack");
        h.runAfterDelay(1, () -> {
            h.assertTrue(GameTestSupport.receive(energy, 100, false) == 100 && PowerCells.charge(partial) == 400, "Loose-cell capability remains usable on later ticks");
            PowerCells.setCharge(partial, PowerCells.CAPACITY - 1);
            h.assertTrue(GameTestSupport.receive(energy, 200, false) == 1 && ItemStack.isSameItemSameComponents(partial, full), "Full cells canonicalize and never overfill");
            h.succeed();
        });
    }
    public static void stationSingleCellAndSidedAutomation(GameTestHelper h) {
        var s = station(h); var input = s.automation(Direction.UP); var output = s.automation(Direction.DOWN);
        ItemStack stack = VortechsInc.POWER_CELL.toStack(64);
        h.assertTrue(GameTestSupport.insert(input, 0, stack, true).getCount() == 63 && s.items.getStackInSlot(0).isEmpty(), "Simulated split does not insert");
        h.assertTrue(GameTestSupport.insert(input, 0, stack, false).getCount() == 63 && s.items.getStackInSlot(0).getCount() == 1, "Only one of 64 cells enters");
        h.assertTrue(stack.getCount() == 64 && GameTestSupport.insert(input, 0, stack, false).getCount() == 64, "No input buffering or caller mutation");
        h.assertTrue(GameTestSupport.extract(input, 0, 1, false).isEmpty() && GameTestSupport.extract(output, 0, 1, false).isEmpty(), "Automation cannot extract incomplete cells");
        h.assertTrue(!GameTestSupport.insert(output, 0, cell(0), false).isEmpty(), "Bottom refuses insertion");
        s.items.setStackInSlot(0, cell(PowerCells.CAPACITY));
        h.assertTrue(GameTestSupport.extract(output, 0, 64, true).getCount() == 1 && !s.items.getStackInSlot(0).isEmpty(), "Full extraction simulation");
        h.assertTrue(GameTestSupport.extract(output, 0, 64, false).getCount() == 1 && s.items.getStackInSlot(0).isEmpty(), "One full cell leaves");
        h.assertTrue(!GameTestSupport.insert(input, 0, cell(PowerCells.CAPACITY), false).isEmpty(), "Automation refuses full input");
        h.assertTrue(!GameTestSupport.insert(s.automation(null), 0, new ItemStack(Items.COAL), false).isEmpty(), "Unsided rejects noncells");
        s.items.setStackInSlot(0, cell(PowerCells.CAPACITY));
        h.assertTrue(GameTestSupport.receive(s.energy(), 200, false) == 0, "Full cells accept no FE");
        h.succeed();
    }
    public static void stationSharedBudgetAndPersistence(GameTestHelper h) {
        var s = station(h);
        h.assertTrue(GameTestSupport.receive(s.energy(), 200, false) == 0 && GameTestSupport.amount(s.energy()) == 0, "Empty station cannot buffer FE");
        s.items.setStackInSlot(0, cell(0));
        h.runAfterDelay(1, () -> stationSharedBudgetAndPersistenceAfterFirstTick(h, s));
    }
    private static void stationSharedBudgetAndPersistenceAfterFirstTick(GameTestHelper h, ChargingStationEntity s) {
        for (Direction face : Direction.values()) {
            var port = h.getLevel().getCapability(Capabilities.Energy.BLOCK, s.getBlockPos(), face);
            h.assertTrue(port != null && GameTestSupport.receive(port, 200, true) == 200 && GameTestSupport.extract(port, 1, false) == 0, "All faces receive-only and simulate");
        }
        GameTestSupport.receive(s.energy(), 150, false);
        var other = h.getLevel().getCapability(Capabilities.Energy.BLOCK, s.getBlockPos(), Direction.SOUTH);
        h.assertTrue(GameTestSupport.receive(other, 100, true) == 50 && GameTestSupport.receive(other, 100, false) == 50 && GameTestSupport.receive(s.energy(), 1, false) == 0, "One shared 200 FE/t budget");
        ItemStack removed = s.items.extractItem(0, 1, false); s.items.insertItem(0, cell(0), false);
        h.assertTrue(GameTestSupport.receive(s.energy(), 200, false) == 0, "Swapping cells cannot reset tick budget");
        s.items.setStackInSlot(0, removed);
        var loaded = new ChargingStationEntity(s.getBlockPos(), s.getBlockState()); loaded.setLevel(h.getLevel());
        loaded.loadWithComponents(GameTestSupport.valueInput(h.getLevel().registryAccess(), s.saveWithoutMetadata(h.getLevel().registryAccess())));
        h.assertTrue(GameTestSupport.amount(loaded.energy()) == 200 && loaded.items.getStackInSlot(0).getCount() == 1, "Cell survives NBT roundtrip");
        h.runAfterDelay(1, () -> {
            h.assertTrue(GameTestSupport.receive(s.energy(), 200, false) == 200, "Station budget resets");
            var port = s.energy(); h.setBlock(POS, Blocks.AIR);
            h.assertItemEntityPresent(VortechsInc.POWER_CELL.get(), POS, 2);
            h.assertTrue(GameTestSupport.receive(port, 200, false) == 0, "Removed station rejects stale calls"); h.succeed();
        });
    }
    public static void drillMenuTransfersAndLocking(GameTestHelper h) {
        var p = player(h, "DrillMenuTest"); var inv = p.getInventory();
        ItemStack drill = VortechsInc.DRILL.toStack(); inv.setItem(0, drill); inv.setItem(9, VortechsInc.POWER_CELL.toStack(64));
        var menu = new DrillMenu(1, inv, 0);
        menu.quickMoveStack(p, 1);
        h.assertTrue(inv.getItem(9).getCount() == 63 && PowerCells.installed(drill).getCount() == 1, "Shift-click installs exactly one");
        h.assertTrue(!menu.getSlot(28).mayPickup(p) && menu.quickMoveStack(p, 28).isEmpty(), "Tool slot locked");
        menu.clicked(1, 0, ContainerInput.SWAP, p);
        h.assertTrue(inv.getItem(0) == drill, "Hotbar swaps cannot displace drill");
        PowerCells.install(drill, cell(1234));
        menu.clicked(0, 0, ContainerInput.PICKUP, p);
        h.assertTrue(PowerCells.installed(drill).isEmpty() && PowerCells.charge(menu.getCarried()) == 1234, "Manual extraction preserves partial charge");
        menu.clicked(0, 0, ContainerInput.PICKUP, p);
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 1234 && menu.getCarried().isEmpty(), "Manual insertion preserves charge");
        for (int i = 1; i < 36; i++) inv.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        h.assertTrue(menu.quickMoveStack(p, 0).isEmpty() && PowerCells.charge(PowerCells.installed(drill)) == 1234, "Full inventory leaves cell installed");
        inv.setItem(1, ItemStack.EMPTY); menu.quickMoveStack(p, 0);
        h.assertTrue(PowerCells.installed(drill).isEmpty() && PowerCells.charge(inv.getItem(1)) == 1234, "Shift extraction transfers once");
        ItemStack replacementDrill = VortechsInc.DRILL.toStack(); inv.setItem(0, replacementDrill);
        menu.cell.setItem(0, cell(0));
        h.assertTrue(!menu.stillValid(p) && PowerCells.installed(replacementDrill).isEmpty(), "Replaced drill invalidates old menu and rejects insertion");
        h.succeed();
    }
    public static void drillMiningAndPersistence(GameTestHelper h) {
        var p = player(h, "DrillMiningTest"); ItemStack drill = VortechsInc.DRILL.toStack();
        PowerCells.install(drill, cell(PowerCells.CAPACITY)); p.getInventory().setItem(0, drill); p.getInventory().setSelectedSlot(0);
        h.assertTrue(drill.getDestroySpeed(Blocks.STONE.defaultBlockState()) == 6 && drill.getDestroySpeed(Blocks.DIRT.defaultBlockState()) == 6, "Iron-speed pickaxe and shovel");
        h.assertTrue(drill.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()) && !drill.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "Iron harvest access excludes diamond-required blocks");
        h.setBlock(POS, Blocks.STONE); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(h.getBlockState(POS).isAir() && PowerCells.charge(PowerCells.installed(drill)) == PowerCells.CAPACITY - 200, "Real survival break costs 200 FE");
        h.setBlock(POS, Blocks.TORCH); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == PowerCells.CAPACITY - 200, "Instant blocks cost no FE");
        p.setGameMode(GameType.CREATIVE); h.setBlock(POS, Blocks.STONE); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == PowerCells.CAPACITY - 200, "Creative mining costs no FE");
        p.setGameMode(GameType.SURVIVAL); PowerCells.install(drill, cell(200));
        h.setBlock(POS, Blocks.DIRT); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 0 && drill.getDestroySpeed(Blocks.DIRT.defaultBlockState()) == 1, "Last charge powers one break then hand speed");
        h.assertTrue(!drill.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()), "Empty drill cannot harvest stone");
        PowerCells.install(drill, cell(199));
        h.setBlock(POS, Blocks.STONE); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 199, "Insufficient charge remains untouched");
        PowerCells.install(drill, cell(1234));
        var restored = GameTestSupport.copy(drill, h.getLevel().registryAccess());
        h.assertTrue(PowerCells.charge(PowerCells.installed(restored)) == 1234 && !restored.isDamageableItem(), "Nested cell persists without wear");
        for (int i = 0; i < 256; i++) {
            if (i == 0) PowerCells.install(drill, cell(PowerCells.CAPACITY));
            ItemStack installedCell = PowerCells.installed(drill);
            h.assertTrue(PowerCells.consume(installedCell, DrillItem.BASE_POWER_COST), "Base-cost mining charge succeeds");
            PowerCells.install(drill, installedCell);
        }
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 0, "Full cell funds exactly 256 blocks");
        h.succeed();
    }
    public static void chainsawMenuAndMining(GameTestHelper h) {
        var p = player(h, "ChainsawTest"); var inv = p.getInventory();
        ItemStack saw = VortechsInc.CHAINSAW.toStack(); inv.setItem(0, saw); inv.setItem(9, VortechsInc.POWER_CELL.toStack(64));
        var sawAttributes = saw.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
        h.assertTrue(sawAttributes != null && sawAttributes.modifiers().stream().anyMatch(entry ->
                        entry.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                                && entry.modifier().amount() == 6.0)
                        && sawAttributes.modifiers().stream().anyMatch(entry ->
                        entry.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)
                                && entry.modifier().amount() == -2.4),
                "Chainsaw has iron-sword attack damage and swing speed");
        var menu = new ChainsawMenu(1, inv, 0);
        menu.quickMoveStack(p, 1);
        h.assertTrue(inv.getItem(9).getCount() == 63 && PowerCells.installed(saw).getCount() == 1, "Shift-click installs one cell in the chainsaw");
        h.assertTrue(saw.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()) == 1, "Unpowered chainsaw falls back to hand speed");
        PowerCells.install(saw, cell(PowerCells.CAPACITY));
        h.assertTrue(saw.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()) == 6 && saw.getDestroySpeed(Blocks.STONE.defaultBlockState()) == 1,
                "Powered chainsaw is fast on logs and ordinary on other blocks");
        h.assertTrue(saw.isCorrectToolForDrops(Blocks.OAK_LOG.defaultBlockState()), "Powered chainsaw harvests axe blocks");
        p.getInventory().setSelectedSlot(0); h.setBlock(POS, Blocks.OAK_LOG); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(h.getBlockState(POS).isAir() && PowerCells.charge(PowerCells.installed(saw)) == PowerCells.CAPACITY - ChainsawItem.BASE_POWER_COST,
                "Successfully mined log consumes cell power");
        PowerCells.install(saw, cell(199)); h.setBlock(POS, Blocks.OAK_LOG); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(saw)) == 199, "Insufficient charge is preserved");
        h.assertTrue(!saw.isDamageableItem() && menu.stillValid(p), "Chainsaw has no durability buffer and keeps its cell menu bound");
        h.succeed();
    }
    public static void generatorCableChargesCell(GameTestHelper h) {
        var s = station(h); s.items.setStackInSlot(0, cell(0));
        h.setBlock(POS.west(), VortechsInc.CABLE.get()); h.setBlock(POS.west(2), VortechsInc.GENERATOR.get());
        FuelGeneratorEntity generator = h.getBlockEntity(POS.west(2), FuelGeneratorEntity.class); generator.items.setStackInSlot(0, new ItemStack(Items.COAL, 2));
        h.succeedWhen(() -> h.assertTrue(GameTestSupport.amount(s.energy()) == PowerCells.CAPACITY, "Coal generator and cable fully charge one cell"));
    }
    public static void chargingHoppersNeverBufferCells(GameTestHelper h) {
        var s = station(h);
        h.setBlock(POS.above(), Blocks.HOPPER); h.setBlock(POS.below(), Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(POS.above(), HopperBlockEntity.class); top.setItem(0, VortechsInc.POWER_CELL.toStack(3));
        h.setBlock(POS.west(), VortechsInc.GENERATOR.get());
        FuelGeneratorEntity generator = h.getBlockEntity(POS.west(), FuelGeneratorEntity.class); generator.items.setStackInSlot(0, new ItemStack(Items.COAL, 2));
        h.runAfterDelay(20, () -> {
            h.assertTrue(s.items.getStackInSlot(0).getCount() == 1 && top.getItem(0).getCount() == 2, "One charging cell with remainder outside station");
            HopperBlockEntity bottom = h.getBlockEntity(POS.below(), HopperBlockEntity.class); h.assertTrue(bottom.isEmpty(), "Partial cell stays in station");
        });
        h.succeedWhen(() -> {
            HopperBlockEntity bottom = h.getBlockEntity(POS.below(), HopperBlockEntity.class);
            h.assertTrue(PowerCells.charge(bottom.getItem(0)) == PowerCells.CAPACITY, "Hopper extracts only full cell");
            h.assertTrue(s.items.getStackInSlot(0).getCount() <= 1, "No internal buffering");
        });
    }
    public static void failedMiningConservesCharge(GameTestHelper h) {
        var p = player(h, "FailedDrillTest"); p.getInventory().setSelectedSlot(0);
        ItemStack drill = VortechsInc.DRILL.toStack(); PowerCells.install(drill, cell(100)); p.getInventory().setItem(0, drill);
        p.setGameMode(GameType.ADVENTURE);
        h.setBlock(POS, Blocks.STONE);
        boolean broken = p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(!broken && h.getBlockState(POS).is(Blocks.STONE)
                && PowerCells.charge(PowerCells.installed(drill)) == 100,
                "Adventure-mode mining rejected before successful-break callback preserves charge");
        h.succeed();
    }
    public static void exactChargingRates(GameTestHelper h) {
        var slow = station(h); slow.items.setStackInSlot(0, cell(0));
        BlockPos fastPos = POS.east(2); h.setBlock(fastPos, VortechsInc.CHARGER.get());
        ChargingStationEntity fast = h.getBlockEntity(fastPos, ChargingStationEntity.class); fast.items.setStackInSlot(0, cell(0));
        for (int tick = 1; tick <= 320; tick++) {
            final int elapsed = tick;
            h.runAfterDelay(tick, () -> {
                GameTestSupport.receive(slow.energy(), 40, false);
                if (elapsed <= 64) GameTestSupport.receive(fast.energy(), 200, false);
                if (elapsed == 63) h.assertTrue(GameTestSupport.amount(fast.energy()) == 12600, "Fast charge incomplete at 63 ticks");
                if (elapsed == 64) h.assertTrue(GameTestSupport.amount(fast.energy()) == 12800, "Fast charge completes at 64 ticks");
                if (elapsed == 319) h.assertTrue(GameTestSupport.amount(slow.energy()) == 12760, "Generator-rate charge incomplete at 319 ticks");
                if (elapsed == 320) { h.assertTrue(GameTestSupport.amount(slow.energy()) == 12800, "Generator-rate charge completes at 320 ticks"); h.succeed(); }
            });
        }
    }
    public static void equipmentRecipes(GameTestHelper h) {
        String[] names = {"red_copper_power_cell", "red_copper_drill", "red_copper_charging_station"};
        String[][] patterns = {{" P ", "RIP"}, {" DG", " WD", "R  "}, {"RIR", "ICI", "RIR"}};
        for (int recipe = 0; recipe < names.length; recipe++) {
            var grid = new java.util.ArrayList<ItemStack>();
            for (String row : patterns[recipe]) for (char material : row.toCharArray()) grid.add(switch(material) {
                case 'R' -> VortechsInc.INGOT.toStack(); case 'I' -> new ItemStack(Items.IRON_INGOT);
                case 'C' -> VortechsInc.CABLE_ITEM.toStack();
                case 'P' -> partStack("red_copper_plate");
                case 'D' -> partStack("iron_rod");
                case 'G' -> partStack("iron_gear");
                case 'W' -> partStack("copper_coil");
                default -> ItemStack.EMPTY;
            });
            var input = net.minecraft.world.item.crafting.CraftingInput.of(3, patterns[recipe].length, grid);
            var match = h.getLevel().recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, h.getLevel()).orElseThrow();
            var result = match.value().assemble(input);
            h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(result.getItem()).getPath().equals(names[recipe]) && result.getCount() == 1, "Equipment recipe " + names[recipe]);
            if (recipe == 0) h.assertTrue(PowerCells.charge(result) == 0, "Crafted cell starts empty");
            if (recipe == 1) h.assertTrue(PowerCells.installed(result).isEmpty(), "Crafted drill has no cell");
        }
        h.succeed();
    }

    private static ItemStack partStack(String name) {
        var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(VortechsInc.ID, name);
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id));
    }

    public static void stationMenusShareOneCell(GameTestHelper h) {
        var station = station(h); var p = player(h, "StationMenuTest"); var inv = p.getInventory();
        inv.setItem(9, VortechsInc.POWER_CELL.toStack(64));
        var first = new ChargingStationMenu(1, inv, station, station.data);
        var second = new ChargingStationMenu(2, inv, station, station.data);
        first.quickMoveStack(p, 1);
        h.assertTrue(inv.getItem(9).getCount() == 63 && second.getSlot(0).getItem().getCount() == 1, "Station menus share exactly one cell");
        GameTestSupport.receive(station.energy(), 123, false); first.quickMoveStack(p, 0);
        h.assertTrue(station.items.getStackInSlot(0).isEmpty() && second.getSlot(0).getItem().isEmpty(), "Manual shift extraction may remove partial cell");
        h.assertTrue(PowerCells.charge(inv.getItem(8)) == 123, "Extracted charge preserved");
        inv.setItem(27, new ItemStack(Items.COAL)); first.quickMoveStack(p, 19);
        h.assertTrue(inv.getItem(27).isEmpty() && inv.getItem(0).is(Items.COAL), "Entire main inventory shifts to hotbar");
        h.succeed();
    }

    public static void offhandMenuAndClosePreserveCells(GameTestHelper h) {
        var p = player(h, "OffhandDrillTest"); var inv = p.getInventory();
        ItemStack drill = VortechsInc.DRILL.toStack(); inv.setItem(40, drill);
        var menu = new DrillMenu(1, inv, 40);
        menu.setCarried(VortechsInc.POWER_CELL.toStack(64)); menu.clicked(0, 0, ContainerInput.PICKUP, p);
        h.assertTrue(PowerCells.installed(drill).getCount() == 1 && menu.getCarried().getCount() == 63, "Cursor stack inserts exactly one into offhand drill");
        menu.clicked(0, 40, ContainerInput.SWAP, p);
        h.assertTrue(inv.getItem(40) == drill && PowerCells.installed(drill).getCount() == 1, "Offhand swap cannot displace drill");
        menu.removed(p);
        h.assertTrue(PowerCells.installed(drill).getCount() == 1 && inv.countItem(VortechsInc.POWER_CELL.get()) == 63 && menu.getCarried().isEmpty(), "Closing returns cursor remainder and leaves installed cell in tool");
        inv.setItem(40, ItemStack.EMPTY);
        h.assertTrue(!menu.stillValid(p), "Offhand removal invalidates menu"); h.succeed();
    }

}
