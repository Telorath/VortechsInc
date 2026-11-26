package com.vortechsinc;

import com.vortechsinc.machine.*;
import com.vortechsinc.equipment.*;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import com.vortechsinc.power.*;
import com.vortechsinc.fluid.FluidPipeBlock;
import com.vortechsinc.fluid.FluidStorageBlock;
import com.vortechsinc.fluid.FluidStorageEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.*;

@Mod(VortechsInc.ID)
public final class VortechsInc {
    public static final String ID = "vortechsinc";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredRegister<EntityType<?>> WORLD_ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> REVOLVER_FIRE_SOUND = SOUNDS.register("revolver_fire", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(ID, "revolver_fire")));
    public static final DeferredHolder<SoundEvent, SoundEvent> REVOLVER_RELOAD_SOUND = SOUNDS.register("revolver_reload", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(ID, "revolver_reload")));
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ID);
    public static final DeferredHolder<RecipeType<?>, RecipeType<GrindingRecipe>> GRINDING_TYPE = RECIPE_TYPES.register("grinding", () -> new RecipeType<>() {});
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<GrindingRecipe>> GRINDING_SERIALIZER = RECIPE_SERIALIZERS.register("grinding", () -> GrindingRecipe.SERIALIZER);
    public static final DeferredHolder<RecipeType<?>, RecipeType<MachiningRecipe>> MACHINING_TYPE =
            RECIPE_TYPES.register("machining", () -> new RecipeType<>() {});
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MachiningRecipe>> MACHINING_SERIALIZER =
            RECIPE_SERIALIZERS.register("machining", () -> MachiningRecipe.SERIALIZER);
    public static final DeferredHolder<RecipeType<?>, RecipeType<CrucibleRecipe>> CRUCIBLE_TYPE =
            RECIPE_TYPES.register("crucible", () -> new RecipeType<>() {});
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CrucibleRecipe>> CRUCIBLE_SERIALIZER =
            RECIPE_SERIALIZERS.register("crucible", () -> CrucibleRecipe.SERIALIZER);
    public static final java.util.function.Supplier<DataComponentType<Integer>> CELL_CHARGE = COMPONENTS.register("cell_charge",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final java.util.function.Supplier<DataComponentType<Integer>> FLASHLIGHT_DRAIN_REMAINDER = COMPONENTS.register("flashlight_drain_remainder",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, FlashlightItem.TARGET_TICKS - 1))
                    .networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final java.util.function.Supplier<DataComponentType<Boolean>> FLASHLIGHT_ON = COMPONENTS.register("flashlight_on",
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final java.util.function.Supplier<DataComponentType<Long>> CELL_TRANSFER_TICK = COMPONENTS.register("cell_transfer_tick",
            () -> DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
    public static final java.util.function.Supplier<DataComponentType<Integer>> CELL_TRANSFER_USED = COMPONENTS.register("cell_transfer_used",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final java.util.function.Supplier<DataComponentType<Integer>> REVOLVER_ROUNDS = COMPONENTS.register("revolver_rounds",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 6)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final java.util.function.Supplier<DataComponentType<ItemContainerContents>> DRILL_MODULES = COMPONENTS.register(
            "drill_modules", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).build());
    public static final java.util.function.Supplier<DataComponentType<ItemContainerContents>> WALL_CLIMBER_UPGRADES = COMPONENTS.register(
            "wall_climber_upgrades", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).build());
    public static final DeferredItem<Item> GRAVITY_ASSISTED_DESCENT = ITEMS.registerSimpleItem("gravity_assisted_descent");
    public static final DeferredItem<Item> MULTI_WALL_ACCELERATION_MODULE = ITEMS.registerSimpleItem("multi_wall_acceleration_module");
    public static final DeferredItem<Item> RED_COPPER_CARTRIDGE = ITEMS.registerSimpleItem("red_copper_cartridge");
    public static final DeferredItem<RedCopperRevolverItem> RED_COPPER_REVOLVER = ITEMS.register("red_copper_revolver", key ->
            new RedCopperRevolverItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key))));
    public static final DeferredItem<PowerCellItem> POWER_CELL = ITEMS.register("red_copper_power_cell", key -> new PowerCellItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key))));
    public static final DeferredItem<PowerCellItem> BLUE_IRON_POWER_CELL = ITEMS.register("blue_iron_power_cell", key -> new PowerCellItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key)), PowerCells.CAPACITY * 10, PowerCells.TRANSFER));
    public static final DeferredItem<DrillItem> DRILL = ITEMS.register("red_copper_drill", key -> new DrillItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key))));
    public static final DeferredItem<Item> BLUE_IRON_MOTOR = ITEMS.registerSimpleItem("blue_iron_motor");
    public static final DeferredItem<Item> DIAMOND_DRILL_HEAD = ITEMS.registerSimpleItem("diamond_drill_head");
    public static final DeferredItem<Item> ARCANA_MODULE = ITEMS.register("arcana_module", key -> new Item(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key)).stacksTo(1).enchantable(14)));
    public static final DeferredItem<ChainsawItem> CHAINSAW = ITEMS.register("red_copper_chainsaw", key -> new ChainsawItem(
            new Item.Properties().sword(ToolMaterial.IRON, 3.0F, -2.4F).setId(ResourceKey.create(Registries.ITEM, key))));
    public static final DeferredItem<WallClimberItem> WALL_CLIMBER = ITEMS.register("portable_wall_climber", key ->
            new WallClimberItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key))));
    public static final DeferredItem<FlashlightItem> FLASHLIGHT = ITEMS.register("red_copper_flashlight", key ->
            new FlashlightItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key))));
    public static final DeferredHolder<EntityType<?>, EntityType<WallClimberEntity>> WALL_CLIMBER_ENTITY =
            WORLD_ENTITIES.register("portable_wall_climber", key ->
                    EntityType.Builder.of(WallClimberEntity::new, MobCategory.MISC)
                            .sized(WallClimberEntity.WIDTH, WallClimberEntity.DECK_HEIGHT)
                            .passengerAttachments(WallClimberEntity.DECK_HEIGHT)
                            .updateInterval(1)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, key)));
    public static final DeferredHolder<EntityType<?>, EntityType<RevolverProjectile>> REVOLVER_PROJECTILE = WORLD_ENTITIES.register("revolver_projectile", key ->
            EntityType.Builder.<RevolverProjectile>of(RevolverProjectile::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, key)));
    public static final DeferredBlock<ChargingStationBlock> CHARGER = BLOCKS.register("red_copper_charging_station", () -> new ChargingStationBlock(
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, "red_copper_charging_station")))
                    .mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(ChargingStationBlock.LIT) ? 7 : 0)));
    public static final DeferredItem<BlockItem> CHARGER_ITEM = ITEMS.registerSimpleBlockItem(CHARGER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChargingStationEntity>> CHARGER_ENTITY = ENTITIES.register(
            "red_copper_charging_station", () -> new BlockEntityType<>(ChargingStationEntity::new, CHARGER.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<ChargingStationMenu>> CHARGER_MENU = MENUS.register(
            "red_copper_charging_station", () -> IMenuTypeExtension.create((id, inv, data) -> new ChargingStationMenu(id, inv, data.readBlockPos())));
    public static final DeferredBlock<ChargingStationBlock> BLUE_IRON_CHARGER = BLOCKS.register("blue_iron_charging_station", () -> new ChargingStationBlock(
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, "blue_iron_charging_station")))
                    .mapColor(MapColor.METAL).strength(5.0F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(ChargingStationBlock.LIT) ? 10 : 0), true));
    public static final DeferredItem<BlockItem> BLUE_IRON_CHARGER_ITEM = ITEMS.registerSimpleBlockItem(BLUE_IRON_CHARGER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlueIronChargingStationEntity>> BLUE_IRON_CHARGER_ENTITY = ENTITIES.register(
            "blue_iron_charging_station", () -> new BlockEntityType<>(BlueIronChargingStationEntity::new, BLUE_IRON_CHARGER.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<BlueIronChargingStationMenu>> BLUE_IRON_CHARGER_MENU = MENUS.register(
            "blue_iron_charging_station", () -> IMenuTypeExtension.create((id, inv, data) -> new BlueIronChargingStationMenu(id, inv, data.readBlockPos())));
    public static final DeferredHolder<MenuType<?>, MenuType<DrillMenu>> DRILL_MENU = MENUS.register(
            "red_copper_drill", () -> IMenuTypeExtension.create((id, inv, data) -> new DrillMenu(id, inv, data.readVarInt())));
    public static final DeferredHolder<MenuType<?>, MenuType<ChainsawMenu>> CHAINSAW_MENU = MENUS.register(
            "red_copper_chainsaw", () -> IMenuTypeExtension.create((id, inv, data) -> new ChainsawMenu(id, inv, data.readVarInt())));
    public static final DeferredHolder<MenuType<?>, MenuType<WallClimberMenu>> WALL_CLIMBER_MENU = MENUS.register(
            "portable_wall_climber", () -> IMenuTypeExtension.create((id, inv, data) ->
                    new WallClimberMenu(id, inv, data.readByte(), data.readVarInt())));
    public static final DeferredHolder<MenuType<?>, MenuType<FlashlightMenu>> FLASHLIGHT_MENU = MENUS.register(
            "red_copper_flashlight", () -> IMenuTypeExtension.create((id, inv, data) -> new FlashlightMenu(id, inv, data.readVarInt())));
    public static final DeferredItem<Item> BLEND = ITEMS.registerSimpleItem("red_copper_blend");
    public static final DeferredItem<Item> REDSTONE_CAKED_RAW_COPPER = ITEMS.registerSimpleItem("redstone_caked_raw_copper");
    public static final DeferredItem<Item> INGOT = ITEMS.registerSimpleItem("red_copper_ingot");
    public static final DeferredItem<Item> BLUE_IRON_INGOT = ITEMS.registerSimpleItem("blue_iron_ingot");
    public static final DeferredItem<Item> IRON_DUST = ITEMS.registerSimpleItem("iron_dust");
    public static final DeferredItem<Item> GOLD_DUST = ITEMS.registerSimpleItem("gold_dust");
    public static final DeferredItem<Item> COPPER_DUST = ITEMS.registerSimpleItem("copper_dust");
    public static final DeferredItem<Item> RED_COPPER_DUST = ITEMS.registerSimpleItem("red_copper_dust");
    public static final DeferredItem<Item> COMPRESSED_BIOMASS = ITEMS.register("compressed_biomass", key ->
            new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key))
                    .component(net.minecraft.core.component.DataComponents.COOKING_FUEL,
                            new CookingFuel(new ResolvableInt.Constant(1_200), new ResolvableFloat.Constant(1.0F)))));
    private static final List<DeferredItem<Item>> MACHINED_PARTS = registerMachinedParts();
    public static final DeferredBlock<MachiningTableBlock> MACHINING_TABLE = BLOCKS.register("machining_table", () ->
            new MachiningTableBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, "machining_table")))
                    .mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> MACHINING_TABLE_ITEM = ITEMS.registerSimpleBlockItem(MACHINING_TABLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachiningTableEntity>> MACHINING_TABLE_ENTITY =
            ENTITIES.register("machining_table", () -> new BlockEntityType<>(MachiningTableEntity::new, MACHINING_TABLE.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<MachiningTableMenu>> MACHINING_TABLE_MENU =
            MENUS.register("machining_table", () -> IMenuTypeExtension.create(
                    (id, inv, data) -> new MachiningTableMenu(id, inv, data.readBlockPos())));
    public static final DeferredBlock<CrucibleFrameBlock> CRUCIBLE_FRAME = BLOCKS.register("crucible_frame", id ->
            new CrucibleFrameBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.TERRACOTTA_BROWN).strength(3.5F).requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> CRUCIBLE_FRAME_ITEM = ITEMS.registerSimpleBlockItem(CRUCIBLE_FRAME);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrucibleFrameEntity>> CRUCIBLE_FRAME_ENTITY =
            ENTITIES.register("crucible_frame", () -> new BlockEntityType<>(CrucibleFrameEntity::new, CRUCIBLE_FRAME.get()));
    public static final DeferredBlock<CrucibleControllerBlock> CRUCIBLE_CONTROLLER = BLOCKS.register("crucible_controller", id ->
            new CrucibleControllerBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> CRUCIBLE_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(CRUCIBLE_CONTROLLER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrucibleControllerEntity>> CRUCIBLE_CONTROLLER_ENTITY =
            ENTITIES.register("crucible_controller", () -> new BlockEntityType<>(CrucibleControllerEntity::new, CRUCIBLE_CONTROLLER.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<CrucibleMenu>> CRUCIBLE_MENU =
            MENUS.register("crucible_controller", () -> new MenuType<>(CrucibleMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredBlock<ElectricFurnaceBlock> FURNACE = BLOCKS.register("electric_furnace", () -> new ElectricFurnaceBlock(
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, "electric_furnace")))
                    .mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(ElectricFurnaceBlock.LIT) ? 13 : 0)));
    public static final DeferredItem<BlockItem> FURNACE_ITEM = ITEMS.registerSimpleBlockItem(FURNACE);
    public static final DeferredBlock<GrinderBlock> GRINDER = BLOCKS.register("grinder", () -> new GrinderBlock(
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, "grinder")))
                    .mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(GrinderBlock.LIT) ? 10 : 0)));
    public static final DeferredItem<BlockItem> GRINDER_ITEM = ITEMS.registerSimpleBlockItem(GRINDER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GrinderEntity>> GRINDER_ENTITY = ENTITIES.register(
            "grinder", () -> new BlockEntityType<>(GrinderEntity::new, GRINDER.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<GrinderMenu>> GRINDER_MENU = MENUS.register(
            "grinder", () -> IMenuTypeExtension.create((id, inv, data) -> new GrinderMenu(id, inv, data.readBlockPos())));
    public static final DeferredItem<Item> STEAM_UPGRADE_KIT = ITEMS.registerSimpleItem("steam_upgrade_kit");
    public static final DeferredBlock<FluidStorageBlock> WATER_COLLECTOR =
            BLOCKS.registerBlock("water_collector", FluidStorageBlock::new,
                    properties -> properties.mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops());
    public static final DeferredBlock<FluidPipeBlock> FLUID_PIPE =
            BLOCKS.registerBlock("fluid_pipe", FluidPipeBlock::new,
                    properties -> properties.mapColor(MapColor.COLOR_ORANGE).strength(1.0F)
                            .requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredBlock<FluidStorageBlock> BLUE_IRON_TANK =
            BLOCKS.registerBlock("blue_iron_tank", FluidStorageBlock::new,
                    properties -> properties.mapColor(MapColor.COLOR_BLUE).strength(3.5F).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> WATER_COLLECTOR_ITEM = ITEMS.registerSimpleBlockItem(WATER_COLLECTOR);
    public static final DeferredItem<BlockItem> FLUID_PIPE_ITEM = ITEMS.registerSimpleBlockItem(FLUID_PIPE);
    public static final DeferredItem<BlockItem> BLUE_IRON_TANK_ITEM = ITEMS.registerSimpleBlockItem(BLUE_IRON_TANK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidStorageEntity>> FLUID_STORAGE_ENTITY =
            ENTITIES.register("fluid_storage", () -> new BlockEntityType<>(
                    FluidStorageEntity::new, WATER_COLLECTOR.get(), BLUE_IRON_TANK.get()));
    public static final DeferredBlock<FuelGeneratorBlock> GENERATOR = BLOCKS.register("fuel_generator", () -> new FuelGeneratorBlock(
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, "fuel_generator")))
                    .mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(FuelGeneratorBlock.LIT) ? 13 : 0)));
    public static final DeferredItem<BlockItem> GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(GENERATOR);
    public static final DeferredBlock<RedCopperCableBlock> CABLE = BLOCKS.register("red_copper_cable", () -> new RedCopperCableBlock(
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, "red_copper_cable")))
                    .mapColor(MapColor.METAL).strength(1.0F).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> CABLE_ITEM = ITEMS.registerSimpleBlockItem(CABLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FuelGeneratorEntity>> GENERATOR_ENTITY = ENTITIES.register(
            "fuel_generator", () -> new BlockEntityType<>(FuelGeneratorEntity::new, GENERATOR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RedCopperCableEntity>> CABLE_ENTITY = ENTITIES.register(
            "red_copper_cable", () -> new BlockEntityType<>(RedCopperCableEntity::new, CABLE.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<FuelGeneratorMenu>> GENERATOR_MENU = MENUS.register(
            "fuel_generator", () -> IMenuTypeExtension.create((id, inv, data) -> new FuelGeneratorMenu(id, inv, data.readBlockPos())));
    public static final DeferredBlock<BatteryBankBlock> BATTERY_BANK = BLOCKS.register("battery_bank", id ->
            new BatteryBankBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> BATTERY_BANK_ITEM = ITEMS.registerSimpleBlockItem(BATTERY_BANK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BatteryBankEntity>> BATTERY_BANK_ENTITY =
            ENTITIES.register("battery_bank", () -> new BlockEntityType<>(BatteryBankEntity::new, BATTERY_BANK.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<BatteryBankMenu>> BATTERY_BANK_MENU =
            MENUS.register("battery_bank", () -> new MenuType<>(BatteryBankMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricFurnaceEntity>> FURNACE_ENTITY = ENTITIES.register(
            "electric_furnace", () -> new BlockEntityType<>(ElectricFurnaceEntity::new, FURNACE.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<ElectricFurnaceMenu>> FURNACE_MENU = MENUS.register(
            "electric_furnace", () -> IMenuTypeExtension.create((id, inv, data) -> new ElectricFurnaceMenu(id, inv, data.readBlockPos())));

    private static List<DeferredItem<Item>> registerMachinedParts() {
        var parts = new ArrayList<DeferredItem<Item>>();
        for (String material : List.of("iron", "copper", "gold", "red_copper", "blue_iron")) {
            for (String shape : List.of("plate", "rod", "gear", "coil")) {
                parts.add(ITEMS.registerSimpleItem(material + "_" + shape));
            }
        }
        return List.copyOf(parts);
    }

    public VortechsInc(IEventBus bus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FlashlightItem::tick);
        COMPONENTS.register(bus);
        WORLD_ENTITIES.register(bus);
        bus.addListener(WallClimberControl::register);
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); MENUS.register(bus); SOUNDS.register(bus); RECIPE_TYPES.register(bus); RECIPE_SERIALIZERS.register(bus);
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.vortechsinc"))
                .icon(() -> INGOT.toStack()).displayItems((params, out) -> {
                    out.accept(BLEND); out.accept(INGOT); out.accept(IRON_DUST); out.accept(GOLD_DUST); out.accept(COPPER_DUST); out.accept(RED_COPPER_DUST);
                    MACHINED_PARTS.forEach(out::accept);
                    out.accept(MACHINING_TABLE_ITEM);
                    out.accept(FURNACE_ITEM); out.accept(GRINDER_ITEM); out.accept(GENERATOR_ITEM); out.accept(CABLE_ITEM);
                    out.accept(BATTERY_BANK_ITEM); out.accept(STEAM_UPGRADE_KIT);
                    out.accept(WATER_COLLECTOR_ITEM); out.accept(FLUID_PIPE_ITEM); out.accept(BLUE_IRON_TANK_ITEM);
                    out.accept(POWER_CELL); out.accept(DRILL); out.accept(CHAINSAW); out.accept(FLASHLIGHT); out.accept(CHARGER_ITEM);
                    out.accept(BLUE_IRON_POWER_CELL);
                    out.accept(BLUE_IRON_CHARGER_ITEM);
                    out.accept(BLUE_IRON_MOTOR); out.accept(DIAMOND_DRILL_HEAD); out.accept(ARCANA_MODULE);
                    out.accept(RED_COPPER_CARTRIDGE); out.accept(RED_COPPER_REVOLVER);
                    out.accept(WALL_CLIMBER);
                    out.accept(GRAVITY_ASSISTED_DESCENT);
                    out.accept(MULTI_WALL_ACCELERATION_MODULE);
                    out.accept(CRUCIBLE_FRAME_ITEM); out.accept(CRUCIBLE_CONTROLLER_ITEM); out.accept(BLUE_IRON_INGOT);
                }).build());
        TABS.register(bus);
        bus.addListener(this::capabilities);
    }

    private void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, MACHINING_TABLE_ENTITY.get(),
                (entity, side) -> entity.isRemoved() ? null : entity.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, CRUCIBLE_FRAME_ENTITY.get(),
                (entity, side) -> entity.isRemoved() ? null : entity.energy());
        event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new CellEnergy(access), POWER_CELL);
        event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new CellEnergy(access), BLUE_IRON_POWER_CELL);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, CHARGER_ENTITY.get(), (entity, side) -> entity.isRemoved() ? null : entity.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, CHARGER_ENTITY.get(), (entity, side) -> entity.isRemoved() ? null : entity.automation(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, BLUE_IRON_CHARGER_ENTITY.get(), (entity, side) -> entity.isRemoved() ? null : entity.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, BLUE_IRON_CHARGER_ENTITY.get(), (entity, side) -> entity.isRemoved() ? null : entity.automation(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, FURNACE_ENTITY.get(), (entity, side) -> entity.energy);
        event.registerBlockEntity(Capabilities.Item.BLOCK, FURNACE_ENTITY.get(), (entity, side) -> entity.automation(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, GRINDER_ENTITY.get(), (entity, side) -> entity.energy);
        event.registerBlockEntity(Capabilities.Item.BLOCK, GRINDER_ENTITY.get(), (entity, side) -> entity.automation(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, GENERATOR_ENTITY.get(), (entity, side) -> entity.energy);
        event.registerBlockEntity(Capabilities.Item.BLOCK, GENERATOR_ENTITY.get(), (entity, side) -> entity.automation(side));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, GENERATOR_ENTITY.get(), FuelGeneratorEntity::waterInput);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, FLUID_STORAGE_ENTITY.get(), FluidStorageEntity::fluidHandler);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, CABLE_ENTITY.get(), (entity, side) -> entity.energy(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, BATTERY_BANK_ENTITY.get(), BatteryBankEntity::energy);
    }
}
