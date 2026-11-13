package com.vortechsinc;

import com.vortechsinc.machine.ElectricFurnaceEntity;
import com.vortechsinc.power.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.IntTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(VortechsInc.ID)
@PrefixGameTestTemplate(false)
public final class PowerGameTests {
    private static FuelGeneratorEntity generator(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, VortechsInc.GENERATOR.get()); return h.getBlockEntity(pos);
    }
    private static ElectricFurnaceEntity furnace(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, VortechsInc.FURNACE.get()); return h.getBlockEntity(pos);
    }
    private static IEnergyStorage cable(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, VortechsInc.CABLE.get()); return port(h, pos, Direction.WEST);
    }
    private static IEnergyStorage port(GameTestHelper h, BlockPos pos, Direction face) {
        return h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(pos), face);
    }
    private static void tick(GameTestHelper h, FuelGeneratorEntity g, int times) {
        for (int i = 0; i < times; i++) FuelGeneratorEntity.tick(h.getLevel(), g.getBlockPos(), g.getBlockState(), g);
    }
    @GameTest(template = "empty")
    public static void fuelGenerationAndFullBuffer(GameTestHelper h) {
        var g = generator(h, new BlockPos(2,2,2));
        g.items.setStackInSlot(0, new ItemStack(Items.COAL, 2)); tick(h, g, 1);
        h.assertTrue(g.energy.getEnergyStored() == 40 && g.data.get(0) == 1599 && g.items.getStackInSlot(0).getCount() == 1, "One coal starts 1600 fuel ticks and produces 40 FE");
        tick(h, g, 499);
        h.assertTrue(g.energy.getEnergyStored() == 20000 && g.data.get(0) == 1100, "Exactly 500 generation ticks fill buffer");
        tick(h, g, 100);
        h.assertTrue(g.energy.getEnergyStored() == 20000 && g.data.get(0) == 1100 && g.items.getStackInSlot(0).getCount() == 1, "Full buffer preserves remaining fuel");
        g.energy.extractEnergy(40, false); tick(h, g, 1);
        h.assertTrue(g.energy.getEnergyStored() == 20000 && g.data.get(0) == 1099, "Resume after draining buffer");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void fuelRemainderAndRejectedFuel(GameTestHelper h) {
        var g = generator(h, new BlockPos(2,2,2));
        h.assertTrue(!g.items.insertItem(0, new ItemStack(Items.COBBLESTONE), false).isEmpty(), "Reject nonfuel");
        g.items.setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET));
        g.items.setStackInSlot(1, new ItemStack(Items.BUCKET, 16)); tick(h, g, 1);
        h.assertTrue(g.energy.getEnergyStored() == 0 && g.items.getStackInSlot(0).is(Items.LAVA_BUCKET) && g.data.get(3) == 3, "Full remainder slot prevents consuming container fuel");
        g.items.setStackInSlot(1, ItemStack.EMPTY); tick(h, g, 1);
        h.assertTrue(g.items.getStackInSlot(1).is(Items.BUCKET) && g.items.getStackInSlot(0).isEmpty() && g.energy.getEnergyStored() == 40, "Container fuel returns one bucket");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void generatorPersistenceAndDrop(GameTestHelper h) {
        BlockPos pos = new BlockPos(2,2,2);
        var g = generator(h, pos); g.items.setStackInSlot(0, new ItemStack(Items.CHARCOAL, 2)); tick(h, g, 10);
        var tag = g.saveWithoutMetadata(h.getLevel().registryAccess());
        var loaded = new FuelGeneratorEntity(g.getBlockPos(), g.getBlockState());
        loaded.setLevel(h.getLevel()); loaded.loadWithComponents(tag, h.getLevel().registryAccess());
        h.assertTrue(loaded.energy.getEnergyStored() == 400 && loaded.data.get(0) == 1590 && loaded.data.get(1) == 1600, "Energy and burn time restored");
        tick(h, loaded, 1);
        h.assertTrue(loaded.energy.getEnergyStored() == 440 && loaded.data.get(0) == 1589 && loaded.items.getStackInSlot(0).getCount() == 1, "Resume without consuming another fuel");
        h.setBlock(pos, Blocks.AIR); h.assertItemEntityPresent(Items.CHARCOAL, pos, 2);
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void generatorOutputLimits(GameTestHelper h) {
        BlockPos pos = new BlockPos(2,2,2); var g = generator(h, pos);
        g.energy.deserializeNBT(h.getLevel().registryAccess(), IntTag.valueOf(1000));
        for (Direction face : Direction.values()) {
            var p = port(h, pos, face);
            h.assertTrue(p != null && !p.canReceive() && p.receiveEnergy(200, false) == 0 && p.canExtract(), "Generator output-only on every face");
        }
        h.assertTrue(port(h,pos,Direction.UP).extractEnergy(500,true) == 200 && g.energy.getEnergyStored() == 1000, "Simulation is read only");
        h.assertTrue(port(h,pos,Direction.NORTH).extractEnergy(150,false) == 150, "First extraction");
        h.assertTrue(port(h,pos,Direction.SOUTH).extractEnergy(150,false) == 50 && g.energy.extractEnergy(1,false) == 0, "Shared 200 FE/t extraction cap");
        h.runAfterDelay(1, () -> { h.assertTrue(g.energy.extractEnergy(200,false) == 200, "Extraction budget resets next tick"); h.succeed(); });
    }
    @GameTest(template = "empty", timeoutTicks = 180)
    public static void standaloneGeneratorCableFurnace(GameTestHelper h) {
        var g = generator(h, new BlockPos(0,2,2));
        cable(h, new BlockPos(1,2,2)); cable(h, new BlockPos(2,2,2)); cable(h, new BlockPos(3,2,2));
        var f = furnace(h, new BlockPos(4,2,2));
        g.items.setStackInSlot(0, new ItemStack(Items.COAL)); f.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        h.succeedWhen(() -> h.assertTrue(f.items.getStackInSlot(1).is(Items.IRON_INGOT), "Our coal generator and cable line power our furnace"));
    }
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void branchesSupplyTwoFurnaces(GameTestHelper h) {
        var g = generator(h, new BlockPos(0,2,2));
        cable(h, new BlockPos(1,2,2)); cable(h, new BlockPos(2,2,2));
        var a = furnace(h, new BlockPos(3,2,2)); var b = furnace(h, new BlockPos(2,2,3));
        g.items.setStackInSlot(0,new ItemStack(Items.COAL));
        a.items.setStackInSlot(0,new ItemStack(Items.RAW_IRON)); b.items.setStackInSlot(0,new ItemStack(Items.RAW_GOLD));
        h.succeedWhen(() -> h.assertTrue(a.items.getStackInSlot(1).is(Items.IRON_INGOT) && b.items.getStackInSlot(1).is(Items.GOLD_INGOT), "Both network branches receive energy"));
    }
    @GameTest(template = "empty")
    public static void cableSimulationLoopsAndSharedLimit(GameTestHelper h) {
        BlockPos a = new BlockPos(1,2,1), b = new BlockPos(2,2,1), c = new BlockPos(2,2,2), d = new BlockPos(1,2,2);
        IEnergyStorage entry = cable(h,a); cable(h,b); cable(h,c); cable(h,d);
        var f = furnace(h,new BlockPos(3,2,2));
        h.assertTrue(entry.receiveEnergy(500,true) == 200 && f.energy.getEnergyStored() == 0, "Cable simulation routes without mutation");
        h.assertTrue(entry.receiveEnergy(500,false) == 200 && f.energy.getEnergyStored() == 200, "Loop routes exactly once");
        h.assertTrue(port(h,c,Direction.UP).receiveEnergy(200,false) == 0, "Shared network budget across entry ports");
        h.assertTrue(entry.getEnergyStored() == 0 && !entry.canExtract() && entry.extractEnergy(200,false) == 0, "Cable stores and exports no buffered energy");
        h.runAfterDelay(1, () -> { h.assertTrue(entry.receiveEnergy(200,false) == 200 && f.energy.getEnergyStored() == 400, "Network budget resets"); h.succeed(); });
    }
    @GameTest(template = "empty")
    public static void cableRemovalAndReconnect(GameTestHelper h) {
        BlockPos a = new BlockPos(1,2,2), b = new BlockPos(2,2,2);
        var entry = cable(h,a); cable(h,b); var f = furnace(h,new BlockPos(3,2,2));
        h.setBlock(b,Blocks.AIR);
        h.assertTrue(entry.receiveEnergy(200,false) == 0 && f.energy.getEnergyStored() == 0, "Broken network cannot transfer");
        cable(h,b);
        h.assertTrue(entry.receiveEnergy(100,false) == 100 && f.energy.getEnergyStored() == 100, "Replacement reconnects immediately");
        h.setBlock(a,Blocks.AIR);
        h.assertTrue(entry.receiveEnergy(100,false) == 0, "Removed cable capability cannot route");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void powerCraftingRecipes(GameTestHelper h) {
        var manager = h.getLevel().getRecipeManager();
        var row = CraftingInput.of(3,1,java.util.List.of(VortechsInc.INGOT.toStack(),VortechsInc.INGOT.toStack(),VortechsInc.INGOT.toStack()));
        var cable = manager.getRecipeFor(RecipeType.CRAFTING,row,h.getLevel()).orElseThrow().value().assemble(row,h.getLevel().registryAccess());
        h.assertTrue(cable.is(VortechsInc.CABLE_ITEM.get()) && cable.getCount() == 6, "Three ingots craft six cables");
        var grid = CraftingInput.of(3,3,java.util.List.of(VortechsInc.INGOT.toStack(),new ItemStack(Items.IRON_INGOT),VortechsInc.INGOT.toStack(),
                new ItemStack(Items.IRON_INGOT),new ItemStack(Items.FURNACE),new ItemStack(Items.IRON_INGOT),
                VortechsInc.INGOT.toStack(),new ItemStack(Items.IRON_INGOT),VortechsInc.INGOT.toStack()));
        h.assertTrue(manager.getRecipeFor(RecipeType.CRAFTING,grid,h.getLevel()).orElseThrow().value().assemble(grid,h.getLevel().registryAccess()).is(VortechsInc.GENERATOR_ITEM.get()), "Generator crafting");
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void hopperFuelAutomation(GameTestHelper h) {
        var g = generator(h,new BlockPos(2,2,2)); h.setBlock(new BlockPos(2,3,2),Blocks.HOPPER);
        HopperBlockEntity hopper = h.getBlockEntity(new BlockPos(2,3,2)); hopper.setItem(0,new ItemStack(Items.COAL));
        h.succeedWhen(() -> h.assertTrue(g.energy.getEnergyStored() > 0 && g.data.get(0) > 0, "Hopper fuels generator"));
    }

    @GameTest(template = "empty")
    public static void twoGeneratorsShareCableBudget(GameTestHelper h) {
        var a = generator(h,new BlockPos(0,2,2)); var b = generator(h,new BlockPos(2,2,0));
        cable(h,new BlockPos(1,2,2)); cable(h,new BlockPos(2,2,2)); cable(h,new BlockPos(2,2,1));
        var f = furnace(h,new BlockPos(3,2,2));
        a.energy.deserializeNBT(h.getLevel().registryAccess(),IntTag.valueOf(1000));
        b.energy.deserializeNBT(h.getLevel().registryAccess(),IntTag.valueOf(1000));
        tick(h,a,1); tick(h,b,1);
        h.assertTrue(f.energy.getEnergyStored() == 200 && a.energy.getEnergyStored() + b.energy.getEnergyStored() == 1800, "Multiple sources cannot exceed shared limit or duplicate FE");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mergingNetworksPreservesTransferBudget(GameTestHelper h) {
        BlockPos left = new BlockPos(1,2,2), right = new BlockPos(3,2,2);
        var a = cable(h,left); var b = cable(h,right);
        var f = furnace(h,new BlockPos(1,2,1)); var g = furnace(h,new BlockPos(3,2,3));
        h.assertTrue(a.receiveEnergy(100,false) == 100 && b.receiveEnergy(100,false) == 100, "Separate networks transfer");
        cable(h,new BlockPos(2,2,2));
        h.assertTrue(a.receiveEnergy(200,true) == 0 && b.receiveEnergy(200,false) == 0, "Merged network sums earlier transfer budgets");
        h.assertTrue(f.energy.getEnergyStored() + g.energy.getEnergyStored() == 200, "Merging adds no FE");
        h.runAfterDelay(1, () -> { h.assertTrue(a.receiveEnergy(200,false) == 200, "Merged network resumes next tick"); h.succeed(); });
    }

    @GameTest(template = "empty")
    public static void generatorMenuAndRemainderAutomation(GameTestHelper h) {
        BlockPos pos = new BlockPos(2,2,2); var g = generator(h,pos);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(
                java.util.UUID.fromString("7988a5f4-6709-41f3-a58a-6d382bfc634a"),"VortechsPowerTest"));
        var menu = new FuelGeneratorMenu(1,player.getInventory(),g,g.data);
        player.getInventory().setItem(9,new ItemStack(Items.COAL)); menu.quickMoveStack(player,2);
        h.assertTrue(g.items.getStackInSlot(0).is(Items.COAL), "Shift click inserts fuel");
        var input = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,h.absolutePos(pos),Direction.UP);
        var output = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,h.absolutePos(pos),Direction.DOWN);
        h.assertTrue(input.extractItem(0,1,false).isEmpty(), "Automation cannot extract unburned fuel");
        g.items.setStackInSlot(1,new ItemStack(Items.BUCKET));
        h.assertTrue(output.extractItem(0,1,true).is(Items.BUCKET) && g.items.getStackInSlot(1).is(Items.BUCKET), "Simulated remainder extraction is read only");
        h.assertTrue(!output.insertItem(0,new ItemStack(Items.COAL),false).isEmpty(), "Bottom cannot insert fuel");
        menu.quickMoveStack(player,1);
        h.assertTrue(g.items.getStackInSlot(1).isEmpty() && player.getInventory().countItem(Items.BUCKET) == 1, "Shift click retrieves remainder");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void cableConnectionGeometryUpdates(GameTestHelper h) {
        BlockPos center = new BlockPos(2,2,2), east = center.east();
        cable(h,center); cable(h,east);
        h.assertTrue(h.getBlockState(center).getValue(RedCopperCableBlock.CONNECTIONS.get(Direction.EAST)), "Cable arm connects to neighboring cable");
        h.setBlock(east,Blocks.AIR);
        h.assertTrue(!h.getBlockState(center).getValue(RedCopperCableBlock.CONNECTIONS.get(Direction.EAST)), "Cable arm retracts after removal");
        generator(h,east);
        h.assertTrue(h.getBlockState(center).getValue(RedCopperCableBlock.CONNECTIONS.get(Direction.EAST)), "Cable connects to generator output capability");
        h.succeed();
    }
}
