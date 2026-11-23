package com.vortechsinc;

import com.mojang.authlib.GameProfile;
import com.vortechsinc.fluid.FluidStorageEntity;
import com.vortechsinc.power.FuelGeneratorBlock;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class FluidGameTests {
    private static final FluidResource WATER = FluidResource.of(Fluids.WATER);
    private static final FluidResource LAVA = FluidResource.of(Fluids.LAVA);

    private FluidGameTests() {}

    static void tankStorage(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, VortechsInc.BLUE_IRON_TANK.get());
        var entity = h.getBlockEntity(pos, FluidStorageEntity.class);
        var tank = port(h, pos, Direction.UP);
        try (var transaction = Transaction.openRoot()) {
            h.assertTrue(tank.insert(WATER, 33_000, transaction) == 32_000, "Tank is capped at exactly 32,000 mB");
        }
        h.assertTrue(tank.getAmountAsInt(0) == 0, "Aborted fills leave the tank empty");

        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "TankBucketTest"));
        player.setGameMode(GameType.SURVIVAL);
        var absolute = h.absolutePos(pos);
        player.setPos(Vec3.atCenterOf(absolute.above()));
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        player.setItemInHand(hand, new ItemStack(Items.LAVA_BUCKET));
        entity.getBlockState().useItemOn(player.getItemInHand(hand), level, player, hand, hit);
        h.assertTrue(player.getItemInHand(hand).is(Items.BUCKET) && tank.getAmountAsInt(0) == 1_000
                && tank.getResource(0).equals(LAVA), "A lava bucket fills the tank");

        try (var transaction = Transaction.openRoot()) {
            h.assertTrue(tank.insert(WATER, 1_000, transaction) == 0, "Different fluids cannot mix");
            h.assertTrue(tank.insert(LAVA, 30_999, transaction) == 30_999, "Automation fills the remaining capacity");
            transaction.commit();
        }
        player.setItemInHand(hand, new ItemStack(Items.LAVA_BUCKET));
        entity.getBlockState().useItemOn(player.getItemInHand(hand), level, player, hand, hit);
        h.assertTrue(player.getItemInHand(hand).is(Items.LAVA_BUCKET) && tank.getAmountAsInt(0) == 31_999,
                "A bucket fill with insufficient space leaves both stacks intact");

        var loaded = new FluidStorageEntity(absolute, entity.getBlockState());
        var registries = level.registryAccess();
        loaded.loadWithComponents(GameTestSupport.valueInput(registries, entity.saveWithoutMetadata(registries)));
        var restored = loaded.fluidHandler(Direction.NORTH);
        h.assertTrue(restored.getAmountAsInt(0) == 31_999 && restored.getResource(0).equals(LAVA),
                "Fluid amount and type survive a save round trip");

        player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        entity.getBlockState().useItemOn(player.getItemInHand(hand), level, player, hand, hit);
        h.assertTrue(player.getItemInHand(hand).is(Items.LAVA_BUCKET) && tank.getAmountAsInt(0) == 30_999,
                "An empty bucket drains exactly 1,000 mB");
        h.succeed();
    }

    static void collectorAndPipes(GameTestHelper h) {
        BlockPos collector = new BlockPos(0, 2, 0);
        BlockPos pipe = collector.east();
        BlockPos corner = pipe.south();
        BlockPos tankPos = corner.east();
        h.setBlock(collector, VortechsInc.WATER_COLLECTOR.get());
        h.setBlock(pipe, VortechsInc.FLUID_PIPE.get());
        h.setBlock(corner, VortechsInc.FLUID_PIPE.get());
        h.setBlock(tankPos, VortechsInc.BLUE_IRON_TANK.get());
        var tank = port(h, tankPos, Direction.WEST);
        var collectorStorage = port(h, collector, Direction.UP);
        try (var transaction = Transaction.openRoot()) {
            h.assertTrue(tank.insert(WATER, 31_500, transaction) == 31_500, "Tank starts with 500 mB of free space");
            transaction.commit();
        }
        h.assertTrue(h.getBlockState(corner).getValue(PipeBlock.EAST), "Pipe connects when the tank is placed");

        h.runAfterDelay(21, () -> {
            h.assertTrue(tank.getAmountAsInt(0) == 31_500, "A dry collector produces no water");
            h.setBlock(collector.below(), Blocks.WATER);
        });
        h.runAfterDelay(41, () -> {
            h.assertTrue(tank.getAmountAsInt(0) == 32_000 && tank.getResource(0).equals(WATER)
                    && collectorStorage.getAmountAsInt(0) == 500,
                    "A partial transfer preserves the collector's remaining water");
            h.assertTrue(h.getLevel().getFluidState(h.absolutePos(collector.below())).isSource(),
                    "Collection leaves the source block in place");
            try (var transaction = Transaction.openRoot()) {
                h.assertTrue(tank.extract(WATER, 500, transaction) == 500, "Free half a bucket of tank space");
                transaction.commit();
            }
            h.setBlock(corner, Blocks.AIR);
            h.assertTrue(!h.getBlockState(pipe).getValue(PipeBlock.SOUTH), "Removing a pipe retracts the connection");
        });
        h.runAfterDelay(64, () -> {
            h.assertTrue(tank.getAmountAsInt(0) == 31_500, "A disconnected tank receives no water");
            h.setBlock(corner, VortechsInc.FLUID_PIPE.get());
        });
        h.runAfterDelay(85, () -> {
            h.assertTrue(tank.getAmountAsInt(0) == 32_000 && collectorStorage.getAmountAsInt(0) == 0,
                    "Reconnecting transfers only the collector's remaining water without creating more");
            h.succeed();
        });
    }

    static void tankFeedsGenerator(GameTestHelper h) {
        BlockPos tankPos = new BlockPos(0, 2, 0);
        BlockPos pipe = tankPos.below();
        BlockPos generator = pipe.east(2).below();
        h.setBlock(tankPos, VortechsInc.BLUE_IRON_TANK.get());
        h.setBlock(pipe, VortechsInc.FLUID_PIPE.get());
        h.setBlock(pipe.east(), VortechsInc.FLUID_PIPE.get());
        h.setBlock(pipe.east(2), VortechsInc.FLUID_PIPE.get());
        h.setBlock(pipe.south(), VortechsInc.FLUID_PIPE.get());
        h.setBlock(pipe.south().east(), VortechsInc.FLUID_PIPE.get());
        h.setBlock(generator, VortechsInc.GENERATOR.get().defaultBlockState()
                .setValue(FuelGeneratorBlock.STEAM_UPGRADED, true));
        var tank = port(h, tankPos, Direction.UP);
        try (var transaction = Transaction.openRoot()) {
            int inserted = tank.insert(WATER, 9_000, transaction);
            h.assertTrue(inserted == 9_000, "Tank accepts water for export");
            transaction.commit();
        }
        var generatorInput = port(h, generator, Direction.UP);
        h.runAfterDelay(21, () -> {
            h.assertTrue(generatorInput.getAmountAsInt(0) > 0, "Tank supplies the generator's top port through a pipe loop");
            h.assertTrue(tank.getAmountAsInt(0) + generatorInput.getAmountAsInt(0) == 9_000,
                    "Tank output and generator input conserve fluid");
            h.succeed();
        });
    }

    private static ResourceHandler<FluidResource> port(GameTestHelper h, BlockPos pos, Direction side) {
        return h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(pos), side);
    }
}
