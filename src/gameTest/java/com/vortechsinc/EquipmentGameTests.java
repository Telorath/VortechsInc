package com.vortechsinc;

import com.mojang.authlib.GameProfile;
import com.vortechsinc.equipment.*;
import com.vortechsinc.power.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;
import java.util.UUID;

@GameTestHolder(VortechsInc.ID)
@PrefixGameTestTemplate(false)
public final class EquipmentGameTests {
    private static final BlockPos POS = new BlockPos(3, 2, 3);
    private static ItemStack cell(int charge) {
        ItemStack cell = VortechsInc.POWER_CELL.toStack(); PowerCells.setCharge(cell, charge); return cell;
    }
    private static ChargingStationEntity station(GameTestHelper h) {
        h.setBlock(POS, VortechsInc.CHARGER.get()); return h.getBlockEntity(POS);
    }
    private static ServerPlayer player(GameTestHelper h, String name) {
        var p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name));
        p.getInventory().clearContent(); p.setGameMode(GameType.SURVIVAL);
        p.setPos(h.absolutePos(POS).getCenter()); return p;
    }
    @GameTest(template = "empty")
    public static void cellStatesAndEnergyCapability(GameTestHelper h) {
        ItemStack empty = cell(0), full = cell(PowerCells.CAPACITY), partial = cell(1);
        h.assertTrue(empty.getMaxStackSize() == 64 && full.getMaxStackSize() == 64 && partial.getMaxStackSize() == 1, "Only endpoints stack");
        PowerCells.setCharge(partial, 0);
        h.assertTrue(ItemStack.isSameItemSameComponents(empty, partial), "Depleted cells merge with crafted cells");
        var energy = partial.getCapability(Capabilities.EnergyStorage.ITEM);
        h.assertTrue(energy != null && energy.receiveEnergy(900, true) == 200 && PowerCells.charge(partial) == 0, "Standard item FE simulation");
        h.assertTrue(energy.receiveEnergy(150, false) == 150, "Item FE accepted");
        h.assertTrue(partial.getCapability(Capabilities.EnergyStorage.ITEM).receiveEnergy(150, false) == 50, "Repeated queries share tick budget");
        h.assertTrue(!energy.canExtract() && energy.extractEnergy(200, false) == 0, "Cell cannot power machines");
        empty.setCount(64);
        h.assertTrue(empty.getCapability(Capabilities.EnergyStorage.ITEM).receiveEnergy(200, false) == 0 && PowerCells.charge(empty) == 0, "Never mutate a multi-cell stack");
        h.runAfterDelay(1, () -> {
            h.assertTrue(energy.receiveEnergy(100, false) == 100 && PowerCells.charge(partial) == 300, "Loose-cell budget resets");
            PowerCells.setCharge(partial, PowerCells.CAPACITY - 1);
            h.assertTrue(energy.receiveEnergy(200, false) == 1 && ItemStack.isSameItemSameComponents(partial, full), "Full cells canonicalize and never overfill");
            h.succeed();
        });
    }
    @GameTest(template = "empty")
    public static void stationSingleCellAndSidedAutomation(GameTestHelper h) {
        var s = station(h); var input = s.automation(Direction.UP); var output = s.automation(Direction.DOWN);
        ItemStack stack = VortechsInc.POWER_CELL.toStack(64);
        h.assertTrue(input.insertItem(0, stack, true).getCount() == 63 && s.items.getStackInSlot(0).isEmpty(), "Simulated split does not insert");
        h.assertTrue(input.insertItem(0, stack, false).getCount() == 63 && s.items.getStackInSlot(0).getCount() == 1, "Only one of 64 cells enters");
        h.assertTrue(stack.getCount() == 64 && input.insertItem(0, stack, false).getCount() == 64, "No input buffering or caller mutation");
        h.assertTrue(input.extractItem(0, 1, false).isEmpty() && output.extractItem(0, 1, false).isEmpty(), "Automation cannot extract incomplete cells");
        h.assertTrue(!output.insertItem(0, cell(0), false).isEmpty(), "Bottom refuses insertion");
        PowerCells.setCharge(s.items.getStackInSlot(0), PowerCells.CAPACITY);
        h.assertTrue(output.extractItem(0, 64, true).getCount() == 1 && !s.items.getStackInSlot(0).isEmpty(), "Full extraction simulation");
        h.assertTrue(output.extractItem(0, 64, false).getCount() == 1 && s.items.getStackInSlot(0).isEmpty(), "One full cell leaves");
        h.assertTrue(!input.insertItem(0, cell(PowerCells.CAPACITY), false).isEmpty(), "Automation refuses full input");
        h.assertTrue(!s.automation(null).insertItem(0, new ItemStack(Items.COAL), false).isEmpty(), "Unsided rejects noncells");
        s.items.setStackInSlot(0, cell(PowerCells.CAPACITY));
        h.assertTrue(s.energy.receiveEnergy(200, false) == 0, "Full cells accept no FE");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void stationSharedBudgetAndPersistence(GameTestHelper h) {
        var s = station(h);
        h.assertTrue(s.energy.receiveEnergy(200, false) == 0 && s.energy.getEnergyStored() == 0, "Empty station cannot buffer FE");
        s.items.setStackInSlot(0, cell(0));
        for (Direction face : Direction.values()) {
            var port = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, s.getBlockPos(), face);
            h.assertTrue(port != null && port.receiveEnergy(200, true) == 200 && port.extractEnergy(1, false) == 0, "All faces receive-only and simulate");
        }
        s.energy.receiveEnergy(150, false);
        var other = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, s.getBlockPos(), Direction.SOUTH);
        h.assertTrue(other.receiveEnergy(100, true) == 50 && other.receiveEnergy(100, false) == 50 && s.energy.receiveEnergy(1, false) == 0, "One shared 200 FE/t budget");
        ItemStack removed = s.items.extractItem(0, 1, false); s.items.insertItem(0, cell(0), false);
        h.assertTrue(s.energy.receiveEnergy(200, false) == 0, "Swapping cells cannot reset tick budget");
        s.items.setStackInSlot(0, removed);
        var loaded = new ChargingStationEntity(s.getBlockPos(), s.getBlockState()); loaded.setLevel(h.getLevel());
        loaded.loadWithComponents(s.saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(loaded.energy.getEnergyStored() == 200 && loaded.items.getStackInSlot(0).getCount() == 1, "Cell survives NBT roundtrip");
        h.runAfterDelay(1, () -> {
            h.assertTrue(s.energy.receiveEnergy(200, false) == 200, "Station budget resets");
            var port = s.energy; h.setBlock(POS, Blocks.AIR);
            h.assertItemEntityPresent(VortechsInc.POWER_CELL.get(), POS, 2);
            h.assertTrue(port.receiveEnergy(200, false) == 0, "Removed station rejects stale calls"); h.succeed();
        });
    }
    @GameTest(template = "empty")
    public static void drillMenuTransfersAndLocking(GameTestHelper h) {
        var p = player(h, "DrillMenuTest"); var inv = p.getInventory();
        ItemStack drill = VortechsInc.DRILL.toStack(); inv.setItem(0, drill); inv.setItem(9, VortechsInc.POWER_CELL.toStack(64));
        var menu = new DrillMenu(1, inv, 0);
        menu.quickMoveStack(p, 1);
        h.assertTrue(inv.getItem(9).getCount() == 63 && PowerCells.installed(drill).getCount() == 1, "Shift-click installs exactly one");
        h.assertTrue(!menu.getSlot(28).mayPickup(p) && menu.quickMoveStack(p, 28).isEmpty(), "Tool slot locked");
        menu.clicked(1, 0, ClickType.SWAP, p);
        h.assertTrue(inv.getItem(0) == drill, "Hotbar swaps cannot displace drill");
        PowerCells.install(drill, cell(1234));
        menu.clicked(0, 0, ClickType.PICKUP, p);
        h.assertTrue(PowerCells.installed(drill).isEmpty() && PowerCells.charge(menu.getCarried()) == 1234, "Manual extraction preserves partial charge");
        menu.clicked(0, 0, ClickType.PICKUP, p);
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 1234 && menu.getCarried().isEmpty(), "Manual insertion preserves charge");
        for (int i = 1; i < 36; i++) inv.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        h.assertTrue(menu.quickMoveStack(p, 0).isEmpty() && PowerCells.charge(PowerCells.installed(drill)) == 1234, "Full inventory leaves cell installed");
        inv.setItem(1, ItemStack.EMPTY); menu.quickMoveStack(p, 0);
        h.assertTrue(PowerCells.installed(drill).isEmpty() && PowerCells.charge(inv.getItem(1)) == 1234, "Shift extraction transfers once");
        inv.setItem(0, VortechsInc.DRILL.toStack());
        h.assertTrue(!menu.stillValid(p) && menu.cell.insertItem(0, cell(0), false).getCount() == 1, "Replaced drill invalidates old menu");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void drillMiningAndPersistence(GameTestHelper h) {
        var p = player(h, "DrillMiningTest"); ItemStack drill = VortechsInc.DRILL.toStack();
        PowerCells.install(drill, cell(PowerCells.CAPACITY)); p.getInventory().setItem(0, drill); p.getInventory().selected = 0;
        h.assertTrue(drill.getDestroySpeed(Blocks.STONE.defaultBlockState()) == 6 && drill.getDestroySpeed(Blocks.DIRT.defaultBlockState()) == 6, "Iron-speed pickaxe and shovel");
        h.assertTrue(drill.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()) && !drill.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "Iron harvest access excludes diamond-required blocks");
        h.setBlock(POS, Blocks.STONE); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(h.getBlockState(POS).isAir() && PowerCells.charge(PowerCells.installed(drill)) == 12775, "Real survival break costs 25 FE");
        h.setBlock(POS, Blocks.TORCH); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 12775, "Instant blocks cost no FE");
        p.setGameMode(GameType.CREATIVE); h.setBlock(POS, Blocks.STONE); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 12775, "Creative mining costs no FE");
        p.setGameMode(GameType.SURVIVAL); PowerCells.install(drill, cell(25));
        h.setBlock(POS, Blocks.DIRT); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 0 && drill.getDestroySpeed(Blocks.DIRT.defaultBlockState()) == 1, "Last charge powers one break then hand speed");
        h.assertTrue(!drill.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()), "Empty drill cannot harvest stone");
        PowerCells.install(drill, cell(24));
        h.setBlock(POS, Blocks.STONE); p.gameMode.destroyBlock(h.absolutePos(POS));
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 24, "Insufficient charge remains untouched");
        PowerCells.install(drill, cell(1234));
        var saved = drill.save(h.getLevel().registryAccess());
        var restored = ItemStack.parseOptional(h.getLevel().registryAccess(), (net.minecraft.nbt.CompoundTag) saved);
        h.assertTrue(PowerCells.charge(PowerCells.installed(restored)) == 1234 && !restored.isDamageableItem(), "Nested cell persists without wear");
        for (int i = 0; i < 512; i++) { if (i == 0) PowerCells.install(drill, cell(PowerCells.CAPACITY)); PowerCells.consume(drill); }
        h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 0, "Full cell funds exactly 512 blocks");
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 380)
    public static void generatorCableChargesCell(GameTestHelper h) {
        var s = station(h); s.items.setStackInSlot(0, cell(0));
        h.setBlock(POS.west(), VortechsInc.CABLE.get()); h.setBlock(POS.west(2), VortechsInc.GENERATOR.get());
        FuelGeneratorEntity generator = h.getBlockEntity(POS.west(2)); generator.items.setStackInSlot(0, new ItemStack(Items.COAL));
        h.succeedWhen(() -> h.assertTrue(s.energy.getEnergyStored() == PowerCells.CAPACITY, "Coal generator and cable fully charge one cell"));
    }
    @GameTest(template = "empty", timeoutTicks = 380)
    public static void chargingHoppersNeverBufferCells(GameTestHelper h) {
        var s = station(h);
        h.setBlock(POS.above(), Blocks.HOPPER); h.setBlock(POS.below(), Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(POS.above()); top.setItem(0, VortechsInc.POWER_CELL.toStack(3));
        h.setBlock(POS.west(), VortechsInc.GENERATOR.get());
        FuelGeneratorEntity generator = h.getBlockEntity(POS.west()); generator.items.setStackInSlot(0, new ItemStack(Items.COAL));
        h.runAfterDelay(20, () -> {
            h.assertTrue(s.items.getStackInSlot(0).getCount() == 1 && top.getItem(0).getCount() == 2, "One charging cell with remainder outside station");
            HopperBlockEntity bottom = h.getBlockEntity(POS.below()); h.assertTrue(bottom.isEmpty(), "Partial cell stays in station");
        });
        h.succeedWhen(() -> {
            HopperBlockEntity bottom = h.getBlockEntity(POS.below());
            h.assertTrue(PowerCells.charge(bottom.getItem(0)) == PowerCells.CAPACITY, "Hopper extracts only full cell");
            h.assertTrue(s.items.getStackInSlot(0).getCount() <= 1, "No internal buffering");
        });
    }
    @GameTest(template = "empty")
    public static void canceledAndFailedMiningConserveCharge(GameTestHelper h) {
        var p = player(h, "CanceledDrillTest"); p.getInventory().selected = 0;
        ItemStack drill = VortechsInc.DRILL.toStack(); PowerCells.install(drill, cell(100)); p.getInventory().setItem(0, drill);
        h.setBlock(POS, Blocks.STONE);
        java.util.function.Consumer<net.neoforged.neoforge.event.level.BlockEvent.BreakEvent> cancel = event -> {
            if (event.getPlayer() == p) event.setCanceled(true);
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(cancel);
        try { p.gameMode.destroyBlock(h.absolutePos(POS)); }
        finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(cancel); }
        h.assertTrue(h.getBlockState(POS).is(Blocks.STONE) && PowerCells.charge(PowerCells.installed(drill)) == 100, "Canceled break spends nothing");
        // Exercise the pre-removal tool callback without completing the removal.
        drill.mineBlock(h.getLevel(), Blocks.STONE.defaultBlockState(), h.absolutePos(POS), p);
        h.runAfterDelay(2, () -> {
            h.assertTrue(PowerCells.charge(PowerCells.installed(drill)) == 100, "Unsuccessful removal spends nothing"); h.succeed();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 340)
    public static void exactChargingRates(GameTestHelper h) {
        var slow = station(h); slow.items.setStackInSlot(0, cell(0));
        BlockPos fastPos = POS.east(2); h.setBlock(fastPos, VortechsInc.CHARGER.get());
        ChargingStationEntity fast = h.getBlockEntity(fastPos); fast.items.setStackInSlot(0, cell(0));
        for (int tick = 1; tick <= 320; tick++) {
            final int elapsed = tick;
            h.runAfterDelay(tick, () -> {
                slow.energy.receiveEnergy(40, false);
                if (elapsed <= 64) fast.energy.receiveEnergy(200, false);
                if (elapsed == 63) h.assertTrue(fast.energy.getEnergyStored() == 12600, "Fast charge incomplete at 63 ticks");
                if (elapsed == 64) h.assertTrue(fast.energy.getEnergyStored() == 12800, "Fast charge completes at 64 ticks");
                if (elapsed == 319) h.assertTrue(slow.energy.getEnergyStored() == 12760, "Generator-rate charge incomplete at 319 ticks");
                if (elapsed == 320) { h.assertTrue(slow.energy.getEnergyStored() == 12800, "Generator-rate charge completes at 320 ticks"); h.succeed(); }
            });
        }
    }
    @GameTest(template = "empty")
    public static void equipmentRecipes(GameTestHelper h) {
        String[] names = {"red_copper_power_cell", "red_copper_drill", "red_copper_charging_station"};
        String[][] patterns = {{" R ", "RIR", " R "}, {" II", " RI", "R  "}, {"RIR", "ICI", "RIR"}};
        for (int recipe = 0; recipe < names.length; recipe++) {
            var grid = new java.util.ArrayList<ItemStack>();
            for (String row : patterns[recipe]) for (char material : row.toCharArray()) grid.add(switch(material) {
                case 'R' -> VortechsInc.INGOT.toStack(); case 'I' -> new ItemStack(Items.IRON_INGOT);
                case 'C' -> VortechsInc.CABLE_ITEM.toStack(); default -> ItemStack.EMPTY;
            });
            var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, grid);
            var match = h.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, h.getLevel()).orElseThrow();
            var result = match.value().assemble(input, h.getLevel().registryAccess());
            h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(result.getItem()).getPath().equals(names[recipe]) && result.getCount() == 1, "Equipment recipe " + names[recipe]);
            if (recipe == 0) h.assertTrue(PowerCells.charge(result) == 0, "Crafted cell starts empty");
            if (recipe == 1) h.assertTrue(PowerCells.installed(result).isEmpty(), "Crafted drill has no cell");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void stationMenusShareOneCell(GameTestHelper h) {
        var station = station(h); var p = player(h, "StationMenuTest"); var inv = p.getInventory();
        inv.setItem(9, VortechsInc.POWER_CELL.toStack(64));
        var first = new ChargingStationMenu(1, inv, station, station.data);
        var second = new ChargingStationMenu(2, inv, station, station.data);
        first.quickMoveStack(p, 1);
        h.assertTrue(inv.getItem(9).getCount() == 63 && second.getSlot(0).getItem().getCount() == 1, "Station menus share exactly one cell");
        station.energy.receiveEnergy(123, false); first.quickMoveStack(p, 0);
        h.assertTrue(station.items.getStackInSlot(0).isEmpty() && second.getSlot(0).getItem().isEmpty(), "Manual shift extraction may remove partial cell");
        h.assertTrue(PowerCells.charge(inv.getItem(8)) == 123, "Extracted charge preserved");
        inv.setItem(27, new ItemStack(Items.COAL)); first.quickMoveStack(p, 19);
        h.assertTrue(inv.getItem(27).isEmpty() && inv.getItem(0).is(Items.COAL), "Entire main inventory shifts to hotbar");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void offhandMenuAndClosePreserveCells(GameTestHelper h) {
        var p = player(h, "OffhandDrillTest"); var inv = p.getInventory();
        ItemStack drill = VortechsInc.DRILL.toStack(); inv.setItem(40, drill);
        var menu = new DrillMenu(1, inv, 40);
        menu.setCarried(VortechsInc.POWER_CELL.toStack(64)); menu.clicked(0, 0, ClickType.PICKUP, p);
        h.assertTrue(PowerCells.installed(drill).getCount() == 1 && menu.getCarried().getCount() == 63, "Cursor stack inserts exactly one into offhand drill");
        menu.clicked(0, 40, ClickType.SWAP, p);
        h.assertTrue(inv.getItem(40) == drill && PowerCells.installed(drill).getCount() == 1, "Offhand swap cannot displace drill");
        menu.removed(p);
        h.assertTrue(PowerCells.installed(drill).getCount() == 1 && inv.countItem(VortechsInc.POWER_CELL.get()) == 63 && menu.getCarried().isEmpty(), "Closing returns cursor remainder and leaves installed cell in tool");
        inv.setItem(40, ItemStack.EMPTY);
        h.assertTrue(!menu.stillValid(p), "Offhand removal invalidates menu"); h.succeed();
    }

}
