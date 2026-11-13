package com.vortechsinc;

import com.vortechsinc.machine.*;
import com.vortechsinc.power.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.*;

@Mod(VortechsInc.ID)
public final class VortechsInc {
    public static final String ID = "vortechsinc";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final DeferredItem<Item> BLEND = ITEMS.registerSimpleItem("red_copper_blend");
    public static final DeferredItem<Item> INGOT = ITEMS.registerSimpleItem("red_copper_ingot");
    public static final DeferredBlock<ElectricFurnaceBlock> FURNACE = BLOCKS.register("electric_furnace", () -> new ElectricFurnaceBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(ElectricFurnaceBlock.LIT) ? 13 : 0)));
    public static final DeferredItem<BlockItem> FURNACE_ITEM = ITEMS.registerSimpleBlockItem(FURNACE);
    public static final DeferredBlock<FuelGeneratorBlock> GENERATOR = BLOCKS.register("fuel_generator", () -> new FuelGeneratorBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(FuelGeneratorBlock.LIT) ? 13 : 0)));
    public static final DeferredItem<BlockItem> GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(GENERATOR);
    public static final DeferredBlock<RedCopperCableBlock> CABLE = BLOCKS.register("red_copper_cable", () -> new RedCopperCableBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0F).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> CABLE_ITEM = ITEMS.registerSimpleBlockItem(CABLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FuelGeneratorEntity>> GENERATOR_ENTITY = ENTITIES.register(
            "fuel_generator", () -> BlockEntityType.Builder.of(FuelGeneratorEntity::new, GENERATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RedCopperCableEntity>> CABLE_ENTITY = ENTITIES.register(
            "red_copper_cable", () -> BlockEntityType.Builder.of(RedCopperCableEntity::new, CABLE.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<FuelGeneratorMenu>> GENERATOR_MENU = MENUS.register(
            "fuel_generator", () -> IMenuTypeExtension.create((id, inv, data) -> new FuelGeneratorMenu(id, inv, data.readBlockPos())));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricFurnaceEntity>> FURNACE_ENTITY = ENTITIES.register(
            "electric_furnace", () -> BlockEntityType.Builder.of(ElectricFurnaceEntity::new, FURNACE.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<ElectricFurnaceMenu>> FURNACE_MENU = MENUS.register(
            "electric_furnace", () -> IMenuTypeExtension.create((id, inv, data) -> new ElectricFurnaceMenu(id, inv, data.readBlockPos())));

    public VortechsInc(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); MENUS.register(bus);
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.vortechsinc"))
                .icon(() -> INGOT.toStack()).displayItems((params, out) -> {
                    out.accept(BLEND); out.accept(INGOT); out.accept(FURNACE_ITEM); out.accept(GENERATOR_ITEM); out.accept(CABLE_ITEM);
                }).build());
        TABS.register(bus);
        bus.addListener(this::capabilities);
    }

    private void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FURNACE_ENTITY.get(), (entity, side) -> entity.energy);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FURNACE_ENTITY.get(), (entity, side) -> entity.automation(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, GENERATOR_ENTITY.get(), (entity, side) -> entity.energy);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GENERATOR_ENTITY.get(), (entity, side) -> entity.automation(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, CABLE_ENTITY.get(), (entity, side) -> entity.energy(side));
    }
}
