package com.vortechsinc;

import com.mojang.authlib.GameProfile;
import com.vortechsinc.machine.CrucibleControllerEntity;
import com.vortechsinc.power.FuelGeneratorEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;

public final class CrucibleGameTests {
    private static final BlockPos CENTER = new BlockPos(2, 2, 2);
    private static final BlockPos CONTROLLER = CENTER.north();

    private CrucibleGameTests() {}

    public static void shapeAndFramePorts(GameTestHelper helper) {
        for (BlockPos controller : cube(CENTER)) {
            if (controller.equals(CENTER)) continue;
            assemble(helper, CENTER, controller);
            for (BlockPos position : cube(CENTER)) {
                if (position.equals(CENTER)) continue;
                var port = port(helper, position);
                if (position.equals(controller)) {
                    helper.assertTrue(port == null, "The controller is never a power inlet");
                } else {
                    helper.assertTrue(GameTestSupport.receive(port, 1, true) == 1,
                            "Every frame can receive for controller at " + controller + ", frame at " + position);
                }
            }
        }

        assemble(helper, CENTER, CONTROLLER);
        var endpoint = port(helper, CENTER.south());
        helper.setBlock(CENTER, Blocks.WATER);
        helper.assertTrue(GameTestSupport.receive(endpoint, 1, false) == 0, "A filled center invalidates a held port");
        helper.setBlock(CENTER, Blocks.AIR);
        helper.setBlock(CENTER.above(), VortechsInc.CRUCIBLE_CONTROLLER.get());
        helper.assertTrue(GameTestSupport.receive(endpoint, 1, false) == 0, "A second controller invalidates the shell");
        helper.setBlock(CENTER.above(), Blocks.AIR);
        helper.assertTrue(GameTestSupport.receive(endpoint, 1, false) == 0, "Missing frame invalidates the shell");
        helper.setBlock(CENTER.above(), VortechsInc.CRUCIBLE_FRAME.get());
        helper.assertTrue(GameTestSupport.receive(endpoint, 1, false) == 1, "The held port works after repair");
        helper.setBlock(CENTER.south(), Blocks.AIR);
        helper.assertTrue(GameTestSupport.receive(endpoint, 1, false) == 0, "A removed port cannot accept energy");
        helper.succeed();
    }

    public static void sharedPower(GameTestHelper helper) {
        BlockPos west = CENTER.west();
        BlockPos east = CENTER.east();
        assemble(helper, west, west.west());
        assemble(helper, east, east.east());
        var player = player(helper);
        var first = controller(helper, west.west()).createMenu(1, player.getInventory(), player);
        var second = controller(helper, east.east()).createMenu(2, player.getInventory(), player);
        var westPort = port(helper, west.north());
        var eastPort = port(helper, east.north());
        var sharedPort = port(helper, CENTER);

        helper.assertTrue(GameTestSupport.receive(westPort, 150, false) == 150, "First frame deposits 150 FE");
        helper.assertTrue(GameTestSupport.receive(sharedPort, 200, true) == 200
                        && first.energy() == 150 && second.energy() == 0,
                "Simulation across two controllers rolls back both deposits");
        helper.assertTrue(GameTestSupport.receive(sharedPort, 200, false) == 200
                        && first.energy() == 200 && second.energy() == 150,
                "Only the unaccepted remainder reaches the second controller");
        helper.assertTrue(GameTestSupport.receive(westPort, 1, false) == 0
                        && GameTestSupport.receive(eastPort, 200, false) == 50 && second.energy() == 200,
                "All frames of a Crucible share the 200 FE/t receive limit");
        helper.assertTrue(GameTestSupport.extract(sharedPort, 100, false) == 0, "Frames do not export energy");

        helper.setBlock(west.west(), VortechsInc.CRUCIBLE_FRAME.get());
        helper.setBlock(east.east(), VortechsInc.CRUCIBLE_FRAME.get());
        helper.setBlock(CENTER, VortechsInc.CRUCIBLE_CONTROLLER.get());
        var ambiguous = controller(helper, CENTER);
        tick(helper, ambiguous, 1);
        var ambiguousMenu = ambiguous.createMenu(3, player.getInventory(), player);
        helper.assertTrue(ambiguousMenu.status() == 1 && GameTestSupport.receive(westPort, 1, false) == 0,
                "One controller cannot power or process two possible chambers");
        helper.setBlock(east.east(), Blocks.AIR);
        helper.assertTrue(GameTestSupport.receive(westPort, 200, false) == 200,
                "Power reaches the controller when only one complete chamber remains");
        helper.succeed();
    }

    public static void processingAndPersistence(GameTestHelper helper) {
        assemble(helper, CENTER, CONTROLLER);
        var controller = controller(helper, CONTROLLER);
        var player = player(helper);
        var menu = controller.createMenu(1, player.getInventory(), player);
        player.getInventory().setItem(9, new ItemStack(Items.LAPIS_LAZULI, 2));
        player.getInventory().setItem(10, new ItemStack(Items.IRON_INGOT, 2));
        menu.quickMoveStack(player, 3);
        menu.quickMoveStack(player, 4);
        helper.assertTrue(inputsRemain(controller, 2) && !menu.getSlot(2).mayPlace(new ItemStack(Items.STONE)),
                "Shift-click fills both inputs and output is read-only");

        var level = helper.getLevel();
        var tag = controller.saveWithoutMetadata(level.registryAccess());
        tag.putInt("energy", 8_040);
        controller.loadWithComponents(GameTestSupport.valueInput(level.registryAccess(), tag));
        tick(helper, controller, 1);
        helper.setBlock(CENTER.above(), Blocks.AIR);
        tick(helper, controller, 1);
        helper.assertTrue(menu.progress() == 0 && menu.energy() == 8_000 && inputsRemain(controller, 2),
                "Breaking the shell resets progress without spending more energy or ingredients");
        helper.setBlock(CENTER.above(), VortechsInc.CRUCIBLE_FRAME.get());
        tick(helper, controller, 199);
        helper.assertTrue(menu.progress() == 199 && menu.energy() == 40 && inputsRemain(controller, 2)
                        && controller.items.getItem(2).isEmpty(),
                "Exactly 199 ticks have elapsed and both ingredients remain");

        controller.items.setItem(2, VortechsInc.BLUE_IRON_INGOT.toStack(64));
        var saved = controller.saveWithoutMetadata(level.registryAccess());
        controller.items.clearContent();
        controller.loadWithComponents(GameTestSupport.valueInput(level.registryAccess(), saved));
        tick(helper, controller, 1);
        helper.assertTrue(menu.progress() == 199 && menu.energy() == 40 && inputsRemain(controller, 2)
                        && controller.items.getItem(2).getCount() == 64,
                "Saved progress and ingredients resume without spending energy while output is full");

        controller.items.setItem(2, ItemStack.EMPTY);
        tick(helper, controller, 1);
        helper.assertTrue(controller.items.getItem(2).is(VortechsInc.BLUE_IRON_INGOT.get())
                        && controller.items.getItem(2).getCount() == 1 && inputsRemain(controller, 1)
                        && menu.energy() == 0 && menu.progress() == 0,
                "Completion consumes one iron and one lapis, pays the final 40 FE, and produces one Blue Iron");
        tick(helper, controller, 1);
        helper.assertTrue(menu.status() == 5 && inputsRemain(controller, 1), "No power means no second craft");
        menu.quickMoveStack(player, 2);
        helper.assertTrue(controller.items.getItem(2).isEmpty()
                        && player.getInventory().getItem(8).is(VortechsInc.BLUE_IRON_INGOT.get()),
                "Shift-click takes the completed output");
        helper.succeed();
    }

    public static void generatorCableProcessing(GameTestHelper helper) {
        BlockPos center = CENTER.east();
        assemble(helper, center, center.east());
        var controller = controller(helper, center.east());
        controller.items.setItem(0, new ItemStack(Items.IRON_INGOT));
        controller.items.setItem(1, new ItemStack(Items.LAPIS_LAZULI));

        BlockPos generator = center.west(3);
        helper.setBlock(center.west(2), VortechsInc.CABLE.get());
        helper.setBlock(generator, VortechsInc.GENERATOR.get());
        helper.getBlockEntity(generator, FuelGeneratorEntity.class).items.setItem(0, new ItemStack(Items.COAL));
        helper.succeedWhen(() -> helper.assertTrue(controller.items.getItem(2).is(VortechsInc.BLUE_IRON_INGOT.get()),
                "A live Tier 1 generator supplies the Crucible through a cable and a frame"));
    }

    public static void crafting(GameTestHelper helper) {
        var brick = new ItemStack(Items.BRICK);
        var redCopper = VortechsInc.INGOT.toStack();
        var frameGrid = CraftingInput.of(3, 3, List.of(
                brick, brick, brick, brick, redCopper, brick, brick, brick, brick));
        var frames = craft(helper, frameGrid);
        helper.assertTrue(frames.is(VortechsInc.CRUCIBLE_FRAME_ITEM.get()) && frames.getCount() == 5,
                "Eight bricks and one Red Copper Ingot craft five frames");

        var plate = item("iron_plate");
        var rod = item("iron_rod");
        var controllerGrid = CraftingInput.of(3, 3, List.of(
                plate, redCopper, plate, rod, item("copper_coil"), rod, plate, redCopper, plate));
        var controller = craft(helper, controllerGrid);
        helper.assertTrue(controller.is(VortechsInc.CRUCIBLE_CONTROLLER_ITEM.get()) && controller.getCount() == 1,
                "Tier 1 machined parts and Red Copper craft the controller");
        helper.succeed();
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(VortechsInc.ID, id)));
    }

    private static ItemStack craft(GameTestHelper helper, CraftingInput input) {
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .orElseThrow().value().assemble(input);
    }

    private static Iterable<BlockPos> cube(BlockPos center) {
        return BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1));
    }

    private static void assemble(GameTestHelper helper, BlockPos center, BlockPos controller) {
        for (BlockPos pos : cube(center)) {
            if (pos.equals(center)) helper.setBlock(pos, Blocks.AIR);
            else if (pos.equals(controller)) helper.setBlock(pos, VortechsInc.CRUCIBLE_CONTROLLER.get());
            else helper.setBlock(pos, VortechsInc.CRUCIBLE_FRAME.get());
        }
    }

    private static EnergyHandler port(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.UP);
    }

    private static CrucibleControllerEntity controller(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, CrucibleControllerEntity.class);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "CrucibleTest"));
    }

    private static void tick(GameTestHelper helper, CrucibleControllerEntity controller, int ticks) {
        for (int i = 0; i < ticks; i++) {
            CrucibleControllerEntity.tick(helper.getLevel(), controller.getBlockPos(), controller.getBlockState(), controller);
        }
    }

    private static boolean inputsRemain(CrucibleControllerEntity controller, int count) {
        return controller.items.getItem(0).is(Items.LAPIS_LAZULI) && controller.items.getItem(0).getCount() == count
                && controller.items.getItem(1).is(Items.IRON_INGOT) && controller.items.getItem(1).getCount() == count;
    }
}
