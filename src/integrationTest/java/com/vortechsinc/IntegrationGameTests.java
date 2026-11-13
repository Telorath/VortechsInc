package com.vortechsinc;

import com.vortechsinc.machine.ElectricFurnaceEntity;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(VortechsInc.ID)
@PrefixGameTestTemplate(false)
public final class IntegrationGameTests {
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void mekanismHeatGeneratorAndCable(GameTestHelper h) {
        h.assertTrue(net.neoforged.fml.ModList.get().isLoaded("mekanismgenerators"), "Integration requires Mekanism Generators");
        BlockPos generator = new BlockPos(2, 2, 3), cable = generator.north(), furnace = cable.north();
        h.setBlock(generator, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanismgenerators:heat_generator")));
        h.setBlock(cable, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanism:basic_universal_cable")));
        h.setBlock(furnace, VortechsInc.FURNACE.get());
        var fuel = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(generator), Direction.UP);
        h.assertTrue(fuel != null && fuel.insertItem(0, new ItemStack(Items.COAL, 16), false).isEmpty(), "Generator accepts coal");
        ElectricFurnaceEntity entity = h.getBlockEntity(furnace);
        entity.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        h.succeedWhen(() -> h.assertTrue(entity.items.getStackInSlot(1).is(Items.IRON_INGOT), "Real Heat Generator and Universal Cable power furnace"));
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void mekanismGeneratorFeedsRedCopperCable(GameTestHelper h) {
        BlockPos source = new BlockPos(2,2,3), cable = source.north(), furnace = cable.north();
        h.setBlock(source,BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanismgenerators:heat_generator")));
        h.setBlock(cable,VortechsInc.CABLE.get()); h.setBlock(furnace,VortechsInc.FURNACE.get());
        var fuel = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,h.absolutePos(source),Direction.UP);
        h.assertTrue(fuel != null && fuel.insertItem(0,new ItemStack(Items.COAL,16),false).isEmpty(), "Fuel external source");
        ElectricFurnaceEntity entity = h.getBlockEntity(furnace); entity.items.setStackInSlot(0,new ItemStack(Items.RAW_IRON));
        h.succeedWhen(() -> h.assertTrue(entity.items.getStackInSlot(1).is(Items.IRON_INGOT), "External FE source powers our cable"));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fuelGeneratorFeedsMekanismCable(GameTestHelper h) {
        BlockPos source = new BlockPos(2,2,3), cable = source.north(), furnace = cable.north();
        h.setBlock(source,VortechsInc.GENERATOR.get());
        h.setBlock(cable,BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanism:basic_universal_cable")));
        h.setBlock(furnace,VortechsInc.FURNACE.get());
        com.vortechsinc.power.FuelGeneratorEntity generator = h.getBlockEntity(source);
        generator.items.setStackInSlot(0,new ItemStack(Items.COAL));
        ElectricFurnaceEntity entity = h.getBlockEntity(furnace); entity.items.setStackInSlot(0,new ItemStack(Items.RAW_IRON));
        h.succeedWhen(() -> h.assertTrue(entity.items.getStackInSlot(1).is(Items.IRON_INGOT), "Our FE generator powers external cable"));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fuelGeneratorAndCableFeedMekanismStorage(GameTestHelper h) {
        BlockPos source = new BlockPos(0,2,2), cable = source.east(), storage = cable.east();
        h.setBlock(source,VortechsInc.GENERATOR.get()); h.setBlock(cable,VortechsInc.CABLE.get());
        h.setBlock(storage,BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanism:basic_energy_cube")));
        // Mekanism's default side configuration is carried by its item components.
        // setBlock alone bypasses the normal BlockItem placement step that applies them.
        h.getBlockEntity(storage).applyComponentsFromItemStack(h.getBlockState(storage).getBlock().asItem().getDefaultInstance());
        com.vortechsinc.power.FuelGeneratorEntity generator = h.getBlockEntity(source);
        generator.items.setStackInSlot(0,new ItemStack(Items.COAL));
        h.succeedWhen(() -> {
            var receiver = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,h.absolutePos(storage),Direction.WEST);
            h.assertTrue(receiver != null && receiver.canReceive(), "External storage accepts FE with normal placement components");
            h.assertTrue(receiver.getEnergyStored() > 0, "Our generator and cable supply external storage");
        });
    }
}
