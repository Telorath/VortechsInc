package com.vortechsinc;

import com.vortechsinc.machine.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.neoforged.neoforge.capabilities.Capabilities;

public final class FurnaceGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 2);
    private static ElectricFurnaceEntity furnace(GameTestHelper h) {
        h.setBlock(POS, VortechsInc.FURNACE.get());
        return h.getBlockEntity(POS, ElectricFurnaceEntity.class);
    }
    private static void charge(ElectricFurnaceEntity f, int amount) {
        // Seed stored energy for isolated processing tests; the separate integration test uses real FE transfer.
        GameTestSupport.seed(f.energy, Math.min(amount, ElectricFurnaceEntity.CAPACITY));
    }
    private static void ticks(GameTestHelper h, ElectricFurnaceEntity f, int count) {
        for (int i = 0; i < count; i++) ElectricFurnaceEntity.tick(h.getLevel(), f.getBlockPos(), f.getBlockState(), f);
    }
    public static void alloyRecipes(GameTestHelper h) {
        var manager = h.getLevel().recipeAccess();
        var rawGrid = CraftingInput.of(2, 1, java.util.List.of(new ItemStack(Items.RAW_COPPER), new ItemStack(Items.REDSTONE)));
        var rawRecipe = manager.getRecipeFor(RecipeType.CRAFTING, rawGrid, h.getLevel())
                .orElseThrow(() -> new IllegalStateException("Missing caked raw copper recipe"));
        ItemStack cakedCopper = rawRecipe.value().assemble(rawGrid);
        h.assertTrue(cakedCopper.is(VortechsInc.REDSTONE_CAKED_RAW_COPPER.get()) && cakedCopper.getCount() == 1,
                "Raw copper and redstone craft one caked raw copper");

        var dustGrid = CraftingInput.of(3, 1, java.util.List.of(
                VortechsInc.COPPER_DUST.toStack(), VortechsInc.COPPER_DUST.toStack(), new ItemStack(Items.REDSTONE)));
        var dustRecipe = manager.getRecipeFor(RecipeType.CRAFTING, dustGrid, h.getLevel())
                .orElseThrow(() -> new IllegalStateException("Missing copper dust blend recipe"));
        ItemStack blend = dustRecipe.value().assemble(dustGrid);
        h.assertTrue(blend.is(VortechsInc.BLEND.get()) && blend.getCount() == 2,
                "Two copper dust and redstone craft two Red Copper Blend");

        for (ItemStack precursor : java.util.List.of(cakedCopper, blend)) {
            var input = new SingleRecipeInput(precursor.copyWithCount(1));
            var smelt = manager.getRecipeFor(RecipeType.SMELTING, input, h.getLevel())
                    .orElseThrow(() -> new IllegalStateException("Missing smelting recipe for " + precursor));
            h.assertTrue(smelt.value().cookingTime() == 200 && smelt.value().experience() == .1F
                    && smelt.value().assemble(input).is(VortechsInc.INGOT.get()), "Red Copper smelting for " + precursor);
            var blast = manager.getRecipeFor(RecipeType.BLASTING, input, h.getLevel())
                    .orElseThrow(() -> new IllegalStateException("Missing blasting recipe for " + precursor));
            h.assertTrue(blast.value().cookingTime() == 100 && blast.value().experience() == .1F
                    && blast.value().assemble(input).is(VortechsInc.INGOT.get()), "Red Copper blasting for " + precursor);
        }
        h.assertTrue(VortechsInc.INGOT.toStack().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.parse("c:ingots/red_copper"))), "Common ingot tag");
        var stacks = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) stacks.add(i == 4 ? new ItemStack(Items.FURNACE) : VortechsInc.INGOT.toStack());
        var machineGrid = CraftingInput.of(3, 3, stacks);
        var machine = manager.getRecipeFor(RecipeType.CRAFTING, machineGrid, h.getLevel()).orElseThrow();
        h.assertTrue(machine.value().assemble(machineGrid).is(VortechsInc.FURNACE_ITEM.get()), "Furnace crafting");
        h.succeed();
    }
    public static void exactEnergyAndTiming(GameTestHelper h) {
        var f = furnace(h); charge(f, 4000); f.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 2));
        ticks(h, f, 99);
        h.assertTrue(f.items.getStackInSlot(1).isEmpty() && GameTestSupport.amount(f.energy) == 2020, "No early output; 20 FE per tick");
        ticks(h, f, 1);
        h.assertTrue(f.items.getStackInSlot(1).is(Items.IRON_INGOT) && f.items.getStackInSlot(1).getCount() == 1, "One output at tick 100");
        h.assertTrue(f.items.getStackInSlot(0).getCount() == 1 && GameTestSupport.amount(f.energy) == 2000, "Consume exactly one input and 2000 FE");
        h.succeed();
    }
    public static void pauseResumeAndReset(GameTestHelper h) {
        var f = furnace(h); charge(f, 200); f.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON)); ticks(h, f, 10);
        ticks(h, f, 30); h.assertTrue(f.data.get(0) == 10, "No-power pause preserves progress");
        charge(f, 4000); f.items.setStackInSlot(1, new ItemStack(Items.COBBLESTONE)); ticks(h, f, 10);
        h.assertTrue(f.data.get(0) == 10 && GameTestSupport.amount(f.energy) == 4000, "Incompatible output pauses without FE drain");
        f.items.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 64)); ticks(h, f, 10);
        h.assertTrue(f.data.get(0) == 10 && GameTestSupport.amount(f.energy) == 4000, "Full output pauses");
        f.items.setStackInSlot(1, ItemStack.EMPTY); ticks(h, f, 5); h.assertTrue(f.data.get(0) == 15, "Resume progress");
        f.items.setStackInSlot(0, new ItemStack(Items.RAW_GOLD)); ticks(h, f, 1); h.assertTrue(f.data.get(0) == 1, "Different recipe resets");
        f.items.setStackInSlot(0, ItemStack.EMPTY); ticks(h, f, 1);
        h.assertTrue(f.data.get(0) == 0 && f.data.get(1) == 0, "Cleared input resets progress");
        h.succeed();
    }
    public static void capabilitiesAndSimulation(GameTestHelper h) {
        var f = furnace(h);
        for (Direction side : Direction.values()) {
            var energy = h.getLevel().getCapability(Capabilities.Energy.BLOCK, f.getBlockPos(), side);
            h.assertTrue(energy != null && GameTestSupport.receive(energy, 1000, true) == 200 && GameTestSupport.amount(energy) == 0, "FE simulation and receive limit on " + side);
            h.assertTrue(GameTestSupport.extract(energy, 100, false) == 0, "Never export FE");
            var items = h.getLevel().getCapability(Capabilities.Item.BLOCK, f.getBlockPos(), side);
            ItemStack iron = new ItemStack(Items.RAW_IRON);
            if (side == Direction.DOWN) h.assertTrue(!GameTestSupport.insert(items, 0, iron, false).isEmpty(), "Bottom rejects insert");
            else {
                h.assertTrue(GameTestSupport.insert(items, 0, iron, true).isEmpty() && f.items.getStackInSlot(0).isEmpty(), "Item simulation is read only");
                h.assertTrue(!GameTestSupport.insert(items, 0, new ItemStack(Items.STICK), false).isEmpty(), "Reject invalid input");
                f.items.setStackInSlot(0, iron.copy());
                h.assertTrue(GameTestSupport.extract(items, 0, 1, false).isEmpty(), "No input extraction");
                f.items.setStackInSlot(0, ItemStack.EMPTY);
            }
        }
        charge(f, 19900);
        h.assertTrue(GameTestSupport.receive(f.energy, 200, false) == 100 && GameTestSupport.amount(f.energy) == 20000, "Capacity enforced");
        f.items.setStackInSlot(0, new ItemStack(Items.STICK)); ticks(h, f, 10);
        h.assertTrue(GameTestSupport.amount(f.energy) == 20000, "Idle consumes no energy");
        h.succeed();
    }
    public static void persistenceAndBreak(GameTestHelper h) {
        var f = furnace(h); charge(f, 6000); f.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 3)); ticks(h, f, 225);
        CompoundTag saved = f.saveWithoutMetadata(h.getLevel().registryAccess());
        var restored = new ElectricFurnaceEntity(f.getBlockPos(), f.getBlockState());
        restored.setLevel(h.getLevel()); restored.loadWithComponents(GameTestSupport.valueInput(h.getLevel().registryAccess(), saved));
        h.assertTrue(GameTestSupport.amount(restored.energy) == 1500 && restored.data.get(0) == 25, "Energy and partial progress survive NBT roundtrip");
        h.assertTrue(restored.items.getStackInSlot(0).getCount() == 1 && restored.items.getStackInSlot(1).getCount() == 2, "Inventory survives");
        ticks(h, restored, 75); h.assertTrue(restored.items.getStackInSlot(1).getCount() == 3, "Resumes same recipe after load");
        h.assertTrue(restored.saveWithoutMetadata(h.getLevel().registryAccess()).getCompoundOrEmpty("recipesUsed").getIntOr("minecraft:iron_ingot_from_smelting_raw_iron", 0) == 3, "Recipe XP counts survive");
        h.setBlock(POS, Blocks.AIR);
        h.assertItemEntityPresent(Items.RAW_IRON, POS, 2); h.assertItemEntityPresent(Items.IRON_INGOT, POS, 2);
        h.assertEntityPresent(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:experience_orb")), POS, 2);
        h.succeed();
    }
    public static void hopperAutomation(GameTestHelper h) {
        var f = furnace(h); charge(f, 4000);
        h.setBlock(POS.above(), Blocks.HOPPER);
        h.setBlock(POS.below(), Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(POS.above(), HopperBlockEntity.class);
        top.setItem(0, new ItemStack(Items.RAW_IRON));
        h.succeedWhen(() -> {
            HopperBlockEntity bottom = h.getBlockEntity(POS.below(), HopperBlockEntity.class);
            h.assertTrue(bottom.getItem(0).is(Items.IRON_INGOT), "Hoppers insert and extract processed output");
        });
    }
    public static void datapackRecipeAndInsufficientEnergy(GameTestHelper h) {
        var f = furnace(h);
        f.items.setStackInSlot(0, new ItemStack(Items.GRAVEL));
        GameTestSupport.receive(f.energy, 19, false); ticks(h, f, 1);
        h.assertTrue(GameTestSupport.amount(f.energy) == 19 && f.data.get(0) == 0, "Never consume a partial tick of FE");
        GameTestSupport.receive(f.energy, 41, false);
        ticks(h, f, 2);
        h.assertTrue(f.items.getStackInSlot(1).isEmpty(), "Odd recipe duration rounds up");
        ticks(h, f, 1);
        h.assertTrue(f.items.getStackInSlot(1).is(Items.FLINT) && f.items.getStackInSlot(1).getCount() == 2, "Datapack multi-item output");
        h.assertTrue(GameTestSupport.amount(f.energy) == 0 && f.items.getStackInSlot(0).isEmpty(), "Exact FE and input for custom recipe");
        h.succeed();
    }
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
        h.assertTrue(f.saveWithoutMetadata(h.getLevel().registryAccess()).getCompoundOrEmpty("recipesUsed").isEmpty(), "Taking output claims pending XP once");
        f.awardExperience(second);
        h.assertTrue(f.saveWithoutMetadata(h.getLevel().registryAccess()).getCompoundOrEmpty("recipesUsed").isEmpty(), "Second player cannot claim XP again");
        first.getInventory().setItem(9, new ItemStack(Items.RAW_GOLD));
        a.quickMoveStack(first, 2);
        h.assertTrue(f.items.getStackInSlot(0).is(Items.RAW_GOLD), "Shift click inserts valid input");
        h.succeed();
    }
    public static void receivingLimitAcrossFaces(GameTestHelper h) {
        var f = furnace(h);
        var north = h.getLevel().getCapability(Capabilities.Energy.BLOCK, f.getBlockPos(), Direction.NORTH);
        var south = h.getLevel().getCapability(Capabilities.Energy.BLOCK, f.getBlockPos(), Direction.SOUTH);
        h.assertTrue(GameTestSupport.receive(north, 150, false) == 150, "Initial transfer");
        h.assertTrue(GameTestSupport.receive(south, 150, true) == 50 && GameTestSupport.amount(f.energy) == 150, "Simulation respects remaining budget without mutation");
        h.assertTrue(GameTestSupport.receive(south, 150, false) == 50 && GameTestSupport.receive(north, 1, false) == 0, "200 FE/t shared across faces and calls");
        h.runAfterDelay(1, () -> {
            h.assertTrue(GameTestSupport.receive(north, 200, false) == 200 && GameTestSupport.amount(f.energy) == 400, "Receive budget resets next tick");
            h.succeed();
        });
    }
}

