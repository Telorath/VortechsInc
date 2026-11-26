package com.vortechsinc;

import com.vortechsinc.equipment.WallClimberGameTests;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers the 26.3 function-based equivalents of the former annotation-discovered GameTests. */
@EventBusSubscriber(modid = VortechsInc.ID)
public final class GameTestRegistration {
    private record Test(String id, Consumer<GameTestHelper> function, int timeout, String structure) {}

    private static final List<Test> TESTS = List.of(
            climberTest("wall_climber_brake_and_battery", WallClimberGameTests::brakeAndBattery),
            climberTest("wall_climber_powered_movement_and_free_descent", WallClimberGameTests::poweredMovementAndFreeDescent),
            climberTest("wall_climber_terrain_contact", WallClimberGameTests::terrainContact),
            climberTest("wall_climber_cardinal_acceleration", WallClimberGameTests::cardinalAcceleration),
            climberTest("wall_climber_clearance_and_landing", WallClimberGameTests::clearanceAndLanding),
            climberTest("wall_climber_ownership_and_storage", WallClimberGameTests::ownershipAndStorage),
            climberTest("wall_climber_input_timeout", WallClimberGameTests::inputTimeout),
            test("cell_states_and_energy_capability", EquipmentGameTests::cellStatesAndEnergyCapability),
            test("station_single_cell_and_sided_automation", EquipmentGameTests::stationSingleCellAndSidedAutomation),
            test("station_shared_budget_and_persistence", EquipmentGameTests::stationSharedBudgetAndPersistence),
            test("drill_menu_transfers_and_locking", EquipmentGameTests::drillMenuTransfersAndLocking),
            test("drill_mining_and_persistence", EquipmentGameTests::drillMiningAndPersistence),
            test("flashlight_hands_and_cells", EquipmentGameTests::flashlightHandsAndCells),
            test("flashlight_runtime", EquipmentGameTests::flashlightRuntime),
            test("generator_cable_charges_cell", EquipmentGameTests::generatorCableChargesCell, 2650),
            test("charging_hoppers_never_buffer_cells", EquipmentGameTests::chargingHoppersNeverBufferCells, 2650),
            test("failed_mining_conserves_charge", EquipmentGameTests::failedMiningConservesCharge),
            test("exact_charging_rates", EquipmentGameTests::exactChargingRates, 340),
            test("equipment_recipes", EquipmentGameTests::equipmentRecipes),
            test("station_menus_share_one_cell", EquipmentGameTests::stationMenusShareOneCell),
            test("offhand_menu_and_close_preserve_cells", EquipmentGameTests::offhandMenuAndClosePreserveCells),
            test("alloy_recipes", FurnaceGameTests::alloyRecipes),
            test("machining_all_parts", MachiningTableGameTests::allParts),
            test("machining_batch_persistence", MachiningTableGameTests::batchPersistenceAndStaleClick),
            test("grinder_recipes_and_processing", GrinderGameTests::recipesAndProcessing),
            test("grinder_pauses_and_automation", GrinderGameTests::pausesAndAutomation),
            test("grinder_persistence_and_hoppers", GrinderGameTests::persistenceAndHoppers, 180),
            test("crucible_shape_and_frame_ports", CrucibleGameTests::shapeAndFramePorts),
            test("crucible_shared_power", CrucibleGameTests::sharedPower),
            test("crucible_processing_and_persistence", CrucibleGameTests::processingAndPersistence),
            test("crucible_generator_cable_processing", CrucibleGameTests::generatorCableProcessing, 480),
            test("crucible_crafting", CrucibleGameTests::crafting),
            test("exact_energy_and_timing", FurnaceGameTests::exactEnergyAndTiming),
            test("pause_resume_and_reset", FurnaceGameTests::pauseResumeAndReset),
            test("capabilities_and_simulation", FurnaceGameTests::capabilitiesAndSimulation),
            test("persistence_and_break", FurnaceGameTests::persistenceAndBreak),
            test("hopper_automation", FurnaceGameTests::hopperAutomation, 160),
            test("datapack_recipe_and_insufficient_energy", FurnaceGameTests::datapackRecipeAndInsufficientEnergy),
            test("two_menus_shift_click_and_experience", FurnaceGameTests::twoMenusShiftClickAndExperience),
            test("receiving_limit_across_faces", FurnaceGameTests::receivingLimitAcrossFaces),
            test("fuel_generation_and_full_buffer", PowerGameTests::fuelGenerationAndFullBuffer),
            test("fuel_remainder_and_rejected_fuel", PowerGameTests::fuelRemainderAndRejectedFuel),
            test("generator_persistence_and_drop", PowerGameTests::generatorPersistenceAndDrop),
            test("steam_upgraded_installation_and_relocation", PowerGameTests::steamUpgradedInstallationAndRelocation),
            test("water_assisted_generation", PowerGameTests::waterAssistedGeneration),
            test("fluid_tank_capacity_buckets_and_save", FluidGameTests::tankStorage),
            test("fluid_collector_pipe_and_reconnect", FluidGameTests::collectorAndPipes, 120),
            test("fluid_tank_pipe_feeds_steam_generator", FluidGameTests::tankFeedsGenerator),
            test("generator_output_limits", PowerGameTests::generatorOutputLimits),
            test("standalone_generator_cable_furnace", PowerGameTests::standaloneGeneratorCableFurnace, 180),
            test("branches_supply_two_furnaces", PowerGameTests::branchesSupplyTwoFurnaces, 200),
            test("cable_simulation_loops_and_shared_limit", PowerGameTests::cableSimulationLoopsAndSharedLimit),
            test("cable_removal_and_reconnect", PowerGameTests::cableRemovalAndReconnect),
            test("power_crafting_recipes", PowerGameTests::powerCraftingRecipes),
            test("hopper_fuel_automation", PowerGameTests::hopperFuelAutomation, 160),
            test("two_generators_share_cable_budget", PowerGameTests::twoGeneratorsShareCableBudget),
            test("merging_networks_preserves_transfer_budget", PowerGameTests::mergingNetworksPreservesTransferBudget),
            test("generator_menu_and_remainder_automation", PowerGameTests::generatorMenuAndRemainderAutomation),
            test("cable_connection_geometry_updates", PowerGameTests::cableConnectionGeometryUpdates)
    );

    private GameTestRegistration() {}

    private static Test test(String id, Consumer<GameTestHelper> function) {
        return test(id, function, 100);
    }

    private static Test test(String id, Consumer<GameTestHelper> function, int timeout) {
        return new Test(id, function, timeout, "empty");
    }

    private static Test climberTest(String id, Consumer<GameTestHelper> function) {
        return new Test(id, function, 100, "wall_climber_test_space");
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VortechsInc.ID, path);
    }

    private static ResourceKey<Consumer<GameTestHelper>> functionKey(Test test) {
        return ResourceKey.create(Registries.TEST_FUNCTION, id(test.id));
    }

    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        if (!Registries.TEST_FUNCTION.equals(event.getRegistryKey())) return;
        event.register(Registries.TEST_FUNCTION, helper -> TESTS.forEach(test ->
                helper.register(functionKey(test), test.function)));
    }

    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
                id("default_test_environment"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (Test test : TESTS) {
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(
                    environment, id(test.structure), test.timeout, 0, true, Rotation.NONE);
            event.registerTest(id(test.id), info -> new FunctionGameTestInstance(functionKey(test), info), data);
        }
    }
}
