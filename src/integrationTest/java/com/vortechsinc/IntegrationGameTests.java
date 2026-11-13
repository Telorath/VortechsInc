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
}
