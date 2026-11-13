package com.vortechsinc;

import com.vortechsinc.machine.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(VortechsInc.ID)
@PrefixGameTestTemplate(false)
public final class FurnaceGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 2);
    private static ElectricFurnaceEntity furnace(GameTestHelper h) {
        h.setBlock(POS, VortechsInc.FURNACE.get());
        return h.getBlockEntity(POS);
    }
    private static void charge(ElectricFurnaceEntity f, int amount) {
        // Seed stored energy for isolated processing tests; the separate integration test uses real FE transfer.
        f.energy.deserializeNBT(f.getLevel().registryAccess(), IntTag.valueOf(Math.min(amount, ElectricFurnaceEntity.CAPACITY)));
    }
    private static void ticks(GameTestHelper h, ElectricFurnaceEntity f, int count) {
        for (int i = 0; i < count; i++) ElectricFurnaceEntity.tick(h.getLevel(), f.getBlockPos(), f.getBlockState(), f);
    }
    @GameTest(template = "empty")
    public static void alloyRecipes(GameTestHelper h) {
        var manager = h.getLevel().getRecipeManager();
        var smelt = manager.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(VortechsInc.BLEND.toStack()), h.getLevel()).orElseThrow();
        h.assertTrue(smelt.value().getCookingTime() == 200 && smelt.value().getExperience() == .1F, "Blend smelting balance");
        h.assertTrue(smelt.value().getResultItem(h.getLevel().registryAccess()).is(VortechsInc.INGOT.get()), "Smelting output");
        var blast = manager.getRecipeFor(RecipeType.BLASTING, new SingleRecipeInput(VortechsInc.BLEND.toStack()), h.getLevel()).orElseThrow();
        h.assertTrue(blast.value().getCookingTime() == 100, "Blasting time");
        h.assertTrue(VortechsInc.INGOT.toStack().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.parse("c:ingots/red_copper"))), "Common ingot tag");
        var grid = CraftingInput.of(2, 2, java.util.List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.REDSTONE), ItemStack.EMPTY, ItemStack.EMPTY));
        var blend = manager.getRecipeFor(RecipeType.CRAFTING, grid, h.getLevel()).orElseThrow();
        h.assertTrue(blend.value().assemble(grid, h.getLevel().registryAccess()).is(VortechsInc.BLEND.get()), "Blend crafting");
        var stacks = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) stacks.add(i == 4 ? new ItemStack(Items.FURNACE) : VortechsInc.INGOT.toStack());
        var machineGrid = CraftingInput.of(3, 3, stacks);
        var machine = manager.getRecipeFor(RecipeType.CRAFTING, machineGrid, h.getLevel()).orElseThrow();
        h.assertTrue(machine.value().assemble(machineGrid, h.getLevel().registryAccess()).is(VortechsInc.FURNACE_ITEM.get()), "Furnace crafting");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void exactEnergyAndTiming(GameTestHelper h) {
        var f = furnace(h); charge(f, 4000); f.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 2));
        ticks(h, f, 99);
        h.assertTrue(f.items.getStackInSlot(1).isEmpty() && f.energy.getEnergyStored() == 2020, "No early output; 20 FE per tick");
        ticks(h, f, 1);
        h.assertTrue(f.items.getStackInSlot(1).is(Items.IRON_INGOT) && f.items.getStackInSlot(1).getCount() == 1, "One output at tick 100");
        h.assertTrue(f.items.getStackInSlot(0).getCount() == 1 && f.energy.getEnergyStored() == 2000, "Consume exactly one input and 2000 FE");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void pauseResumeAndReset(GameTestHelper h) {
        var f = furnace(h); charge(f, 200); f.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON)); ticks(h, f, 10);
        ticks(h, f, 30); h.assertTrue(f.data.get(0) == 10, "No-power pause preserves progress");
        charge(f, 4000); f.items.setStackInSlot(1, new ItemStack(Items.COBBLESTONE)); ticks(h, f, 10);
        h.assertTrue(f.data.get(0) == 10 && f.energy.getEnergyStored() == 4000, "Incompatible output pauses without FE drain");
        f.items.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 64)); ticks(h, f, 10);
        h.assertTrue(f.data.get(0) == 10 && f.energy.getEnergyStored() == 4000, "Full output pauses");
        f.items.setStackInSlot(1, ItemStack.EMPTY); ticks(h, f, 5); h.assertTrue(f.data.get(0) == 15, "Resume progress");
        f.items.setStackInSlot(0, new ItemStack(Items.RAW_GOLD)); ticks(h, f, 1); h.assertTrue(f.data.get(0) == 1, "Different recipe resets");
        f.items.setStackInSlot(0, new ItemStack(Items.STICK)); ticks(h, f, 1);
        h.assertTrue(f.data.get(0) == 0 && f.data.get(1) == 0, "Invalid input clears progress");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void capabilitiesAndSimulation(GameTestHelper h) {
        var f = furnace(h);
        for (Direction side : Direction.values()) {
            var energy = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, f.getBlockPos(), side);
            h.assertTrue(energy != null && energy.receiveEnergy(1000, true) == 200 && energy.getEnergyStored() == 0, "FE simulation and receive limit on " + side);
            h.assertTrue(!energy.canExtract() && energy.extractEnergy(100, false) == 0, "Never export FE");
            var items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, f.getBlockPos(), side);
            ItemStack iron = new ItemStack(Items.RAW_IRON);
            if (side == Direction.DOWN) h.assertTrue(!items.insertItem(0, iron, false).isEmpty(), "Bottom rejects insert");
            else {
                h.assertTrue(items.insertItem(0, iron, true).isEmpty() && f.items.getStackInSlot(0).isEmpty(), "Item simulation is read only");
                h.assertTrue(!items.insertItem(0, new ItemStack(Items.STICK), false).isEmpty(), "Reject invalid input");
                f.items.setStackInSlot(0, iron.copy());
                h.assertTrue(items.extractItem(0, 1, false).isEmpty(), "No input extraction");
                f.items.setStackInSlot(0, ItemStack.EMPTY);
            }
        }
        charge(f, 19900);
        h.assertTrue(f.energy.receiveEnergy(200, false) == 100 && f.energy.getEnergyStored() == 20000, "Capacity enforced");
        f.items.setStackInSlot(0, new ItemStack(Items.STICK)); ticks(h, f, 10);
        h.assertTrue(f.energy.getEnergyStored() == 20000, "Idle consumes no energy");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void persistenceAndBreak(GameTestHelper h) {
        var f = furnace(h); charge(f, 6000); f.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 3)); ticks(h, f, 225);
        CompoundTag saved = f.saveWithoutMetadata(h.getLevel().registryAccess());
        var restored = new ElectricFurnaceEntity(f.getBlockPos(), f.getBlockState());
        restored.setLevel(h.getLevel()); restored.loadWithComponents(saved, h.getLevel().registryAccess());
        h.assertTrue(restored.energy.getEnergyStored() == 1500 && restored.data.get(0) == 25, "Energy and partial progress survive NBT roundtrip");
        h.assertTrue(restored.items.getStackInSlot(0).getCount() == 1 && restored.items.getStackInSlot(1).getCount() == 2, "Inventory survives");
        ticks(h, restored, 75); h.assertTrue(restored.items.getStackInSlot(1).getCount() == 3, "Resumes same recipe after load");
        h.assertTrue(restored.saveWithoutMetadata(h.getLevel().registryAccess()).getCompound("recipesUsed").getInt("minecraft:iron_ingot_from_smelting_raw_iron") == 3, "Recipe XP counts survive");
        h.setBlock(POS, Blocks.AIR);
        h.assertItemEntityPresent(Items.RAW_IRON, POS, 2); h.assertItemEntityPresent(Items.IRON_INGOT, POS, 2);
        h.assertEntityPresent(EntityType.EXPERIENCE_ORB, POS, 2);
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 160)
    public static void hopperAutomation(GameTestHelper h) {
        var f = furnace(h); charge(f, 4000);
        h.setBlock(POS.above(), Blocks.HOPPER);
        h.setBlock(POS.below(), Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(POS.above());
        top.setItem(0, new ItemStack(Items.RAW_IRON));
        h.succeedWhen(() -> {
            HopperBlockEntity bottom = h.getBlockEntity(POS.below());
            h.assertTrue(bottom.getItem(0).is(Items.IRON_INGOT), "Hoppers insert and extract processed output");
        });
    }

    @GameTest(template = "empty")
    public static void datapackRecipeAndInsufficientEnergy(GameTestHelper h) {
        var f = furnace(h);
        f.items.setStackInSlot(0, new ItemStack(Items.GRAVEL));
        f.energy.receiveEnergy(19, false); ticks(h, f, 1);
        h.assertTrue(f.energy.getEnergyStored() == 19 && f.data.get(0) == 0, "Never consume a partial tick of FE");
        f.energy.receiveEnergy(41, false);
        ticks(h, f, 2);
        h.assertTrue(f.items.getStackInSlot(1).isEmpty(), "Odd recipe duration rounds up");
        ticks(h, f, 1);
        h.assertTrue(f.items.getStackInSlot(1).is(Items.FLINT) && f.items.getStackInSlot(1).getCount() == 2, "Datapack multi-item output");
        h.assertTrue(f.energy.getEnergyStored() == 0 && f.items.getStackInSlot(0).isEmpty(), "Exact FE and input for custom recipe");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void twoMenusShiftClickAndExperience(GameTestHelper h) {
        var f = furnace(h); charge(f, 6000); f.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 3));
        var first = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("54c87f82-a1c1-4af3-9163-4f4fb65904ae"), "VortechsTestA"));
        var second = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("7cb4be6a-6940-4a7f-8b20-7dfe4ed3dc6c"), "VortechsTestB"));
        var a = new ElectricFurnaceMenu(1, first.getInventory(), f, f.data);
        var b = new ElectricFurnaceMenu(2, second.getInventory(), f, f.data);
        ticks(h, f, 300);
        h.assertTrue(a.getSlot(1).getItem().getCount() == 3 && b.getSlot(1).getItem().getCount() == 3, "Two menus share authoritative output");
        a.quickMoveStack(first, 1);
        h.assertTrue(f.items.getStackInSlot(1).isEmpty() && b.getSlot(1).getItem().isEmpty(), "Shift click updates shared inventory");
        h.assertTrue(first.getInventory().countItem(Items.IRON_INGOT) == 3, "Shift click transfers exactly three ingots");
        h.assertTrue(f.saveWithoutMetadata(h.getLevel().registryAccess()).getCompound("recipesUsed").isEmpty(), "Taking output claims pending XP once");
        f.awardExperience(second);
        h.assertTrue(f.saveWithoutMetadata(h.getLevel().registryAccess()).getCompound("recipesUsed").isEmpty(), "Second player cannot claim XP again");
        first.getInventory().setItem(9, new ItemStack(Items.RAW_GOLD));
        a.quickMoveStack(first, 2);
        h.assertTrue(f.items.getStackInSlot(0).is(Items.RAW_GOLD), "Shift click inserts valid input");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void receivingLimitAcrossFaces(GameTestHelper h) {
        var f = furnace(h);
        var north = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, f.getBlockPos(), Direction.NORTH);
        var south = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, f.getBlockPos(), Direction.SOUTH);
        h.assertTrue(north.receiveEnergy(150, false) == 150, "Initial transfer");
        h.assertTrue(south.receiveEnergy(150, true) == 50 && f.energy.getEnergyStored() == 150, "Simulation respects remaining budget without mutation");
        h.assertTrue(south.receiveEnergy(150, false) == 50 && north.receiveEnergy(1, false) == 0, "200 FE/t shared across faces and calls");
        h.runAfterDelay(1, () -> {
            h.assertTrue(north.receiveEnergy(200, false) == 200 && f.energy.getEnergyStored() == 400, "Receive budget resets next tick");
            h.succeed();
        });
    }
}

