package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class WallClimberGameTests {
    private static final BlockPos WALL = new BlockPos(2, 1, 1);
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private WallClimberGameTests() {}

    public static void brakeAndBattery(GameTestHelper h) {
        Player owner = setup(h);
        WallClimberEntity cage = deploy(h, owner, 16);
        board(h, cage, owner);
        double start = cage.getY();
        step(cage, owner, WallClimberControl.UP);
        h.assertTrue(cage.getY() == start, "Fresh mount requires released controls");
        cage.control(owner, WallClimberControl.NEUTRAL);
        step(cage, owner, WallClimberControl.UP);
        h.assertTrue(cage.getY() > start && owner.getY() > cage.getY(), "Cage carries the rider");
        double released = cage.getY();
        step(cage, owner, WallClimberControl.NEUTRAL);
        h.assertTrue(cage.getY() == released, "Released controls stop immediately");
        step(cage, owner, WallClimberControl.UP);
        double depleted = cage.getY();
        step(cage, owner, WallClimberControl.UP);
        h.assertTrue(depleted > released && cage.getY() == depleted && owner.getVehicle() == cage,
                "Depletion holds the cage and passenger");
        owner.setItemInHand(HAND, chargedCell(73));
        cage.swapCell(owner, HAND);
        h.assertTrue(PowerCells.compatible(owner.getItemInHand(HAND))
                && PowerCells.charge(owner.getItemInHand(HAND)) == 0, "Swap returns the physical depleted cell");
        cage.control(owner, WallClimberControl.NEUTRAL);
        step(cage, owner, WallClimberControl.DOWN);
        h.assertTrue(cage.getY() < depleted && savedCharge(h, cage) == 65, "Descent spends power from the replacement");
        for (int i = 0; i < 5; i++) step(cage, owner, WallClimberControl.DOWN);
        double floor = h.absolutePos(WALL).getY();
        h.assertTrue(cage.getY() >= floor - 1e-7 && cage.getY() < floor + 0.11, "Bottom of the wall stops descent");
        cage.control(owner, WallClimberControl.EXIT);
        h.assertTrue(!owner.isPassenger() && Math.abs(owner.getY() - floor) < 0.01, "Rider can exit onto the floor");
        h.succeed();
    }

    public static void poweredMovementAndFreeDescent(GameTestHelper h) {
        Player owner = setup(h);
        WallClimberEntity cage = deploy(h, owner, 0);
        board(h, cage, owner);
        double start = cage.getY();
        cage.control(owner, WallClimberControl.NEUTRAL);
        step(cage, owner, WallClimberControl.UP);
        h.assertTrue(cage.getY() == start, "Unpowered first movement press cannot move the climber");

        cage.setInstalledUpgrade(0, VortechsInc.GRAVITY_ASSISTED_DESCENT.toStack());
        cage.control(owner, WallClimberControl.NEUTRAL);
        step(cage, owner, WallClimberControl.DOWN);
        h.assertTrue(cage.getY() < start && savedCharge(h, cage) == 0,
                "Gravity-assisted descent works with an empty cell at zero cost");
        h.succeed();
    }

    public static void terrainContact(GameTestHelper h) {
        Player owner = setup(h);
        h.setBlock(WALL, Blocks.COBBLESTONE);
        for (int y = 1; y < 5; y++) h.setBlock(WALL.above(y), Blocks.COBBLESTONE);
        owner.setPos(Vec3.atBottomCenterOf(h.absolutePos(WALL.south().south().south())));
        owner.setOnGround(true);
        WallClimberEntity cage = deploy(h, owner, 800);
        h.assertTrue(!cage.isRemoved(), "Cobblestone pillar accepts climber placement");
        h.succeed();
    }

    public static void cardinalAcceleration(GameTestHelper h) {
        Player owner = setup(h);
        WallClimberEntity cage = deploy(h, owner, 800);
        board(h, cage, owner);
        cage.setInstalledUpgrade(0, VortechsInc.MULTI_WALL_ACCELERATION_MODULE.toStack());
        cage.control(owner, WallClimberControl.NEUTRAL);

        BlockPos cageColumn = WALL.south();
        for (int y = 0; y < 3; y++) {
            h.setBlock(WALL.east().above(y), Blocks.SANDSTONE);
            h.setBlock(WALL.west().above(y), Blocks.SANDSTONE);
        }
        assertRise(h, cage, owner, 0.10, "A flat wall with diagonal blocks grants no speed bonus");

        for (int y = 0; y < 3; y++) h.setBlock(cageColumn.east().above(y), Blocks.SANDSTONE);
        assertRise(h, cage, owner, 0.20, "One cardinal wall adds one speed bonus");

        for (int y = 0; y < 3; y++) {
            h.setBlock(cageColumn.west().above(y), Blocks.SANDSTONE);
            h.setBlock(cageColumn.south().above(y), Blocks.SANDSTONE);
        }
        assertRise(h, cage, owner, 0.40, "All four cardinal walls count, including the support wall");
        h.succeed();
    }

    public static void clearanceAndLanding(GameTestHelper h) {
        Player owner = setup(h);
        WallClimberEntity cage = deploy(h, owner, 800);
        board(h, cage, owner);
        cage.control(owner, WallClimberControl.NEUTRAL);
        step(cage, owner, WallClimberControl.UP);
        double start = cage.getY();
        int before = savedCharge(h, cage);
        h.setBlock(WALL.south().above(3), Blocks.STONE);
        step(cage, owner, WallClimberControl.UP);
        // The overhang clears the cage itself but blocks the rider within two steps.
        step(cage, owner, WallClimberControl.UP);
        h.assertTrue(cage.getY() <= start + 0.101 && savedCharge(h, cage) >= before - 8,
                "Rider clearance stops travel without spending FE on the blocked step");
        h.setBlock(WALL.south().above(3), Blocks.AIR);

        cage.control(owner, WallClimberControl.NEUTRAL);
        for (int i = 0; i < 20; i++) step(cage, owner, WallClimberControl.UP);
        cage.control(owner, WallClimberControl.EXIT);
        h.assertTrue(owner.getVehicle() == cage, "Unsafe voluntary exit leaves the rider seated");

        double midwall = cage.getY();
        h.setBlock(WALL.above(2), Blocks.AIR);
        cage.control(owner, WallClimberControl.NEUTRAL);
        step(cage, owner, WallClimberControl.DOWN);
        h.assertTrue(cage.getY() == midwall && owner.getVehicle() == cage, "Loss of support holds the cage");
        h.setBlock(WALL.above(2), Blocks.STONE);

        cage.control(owner, WallClimberControl.NEUTRAL);
        for (int i = 0; i < 35; i++) step(cage, owner, WallClimberControl.UP);
        double lip = h.absolutePos(WALL).getY() + 4;
        h.assertTrue(cage.getY() < lip && owner.getY() >= lip, "Cliff lip stops the rollers below the landing");
        cage.control(owner, WallClimberControl.EXIT);
        h.assertTrue(!owner.isPassenger() && Math.abs(owner.getY() - lip) < 0.01, "Rider can step onto the cliff lip");
        h.succeed();
    }

    public static void ownershipAndStorage(GameTestHelper h) {
        var owner = (ServerPlayer) h.makeMockServerPlayer(GameType.SURVIVAL);
        setup(h, owner);
        // Run server-side menu opening without a connected client.
        new ServerGamePacketListenerImpl(h.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND), owner,
                CommonListenerCookie.createInitial(owner.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet, ChannelFutureListener listener) {}
        };
        WallClimberEntity cage = deploy(h, owner, 321);
        Player stranger = h.makeMockPlayer(GameType.SURVIVAL);
        stranger.setPos(owner.position());
        stranger.setOnGround(true);
        cage.interact(stranger, HAND, Vec3.ZERO);
        h.assertTrue(!stranger.isPassenger() && !stranger.startRiding(cage), "Non-owners cannot board");
        var level = h.getLevel();
        var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        cage.saveWithoutId(saved);
        cage.discard();
        var restored = new WallClimberEntity(VortechsInc.WALL_CLIMBER_ENTITY.get(), level);
        restored.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
        h.assertTrue(level.addFreshEntity(restored), "Unoccupied cage reloads");
        stranger.setShiftKeyDown(true);
        restored.interact(stranger, HAND, Vec3.ZERO);
        h.assertTrue(!restored.isRemoved(), "Non-owners cannot retrieve the cage");
        owner.setShiftKeyDown(true);
        restored.interact(owner, HAND, Vec3.ZERO);
        ItemStack packed = owner.getItemInHand(HAND);
        h.assertTrue(restored.isRemoved() && packed.is(VortechsInc.WALL_CLIMBER.get())
                && PowerCells.charge(PowerCells.installed(packed)) == 321, "Shift-use reclaims one packed device with its cell");
        packed.getItem().use(level, owner, HAND);
        h.assertTrue(owner.containerMenu instanceof WallClimberMenu, "Sneak-use opens the packed climber cell menu");
        var menu = (WallClimberMenu) owner.containerMenu;
        h.assertTrue(menu.stillValid(owner) && PowerCells.charge(menu.getSlot(0).getItem()) == 321,
                "The opened menu exposes the stored cell with its charge");
        menu.quickMoveStack(owner, 0);
        h.assertTrue(PowerCells.installed(packed).isEmpty() && owner.getInventory().contains(chargedCell(321)),
                "Shift-click moves the charged cell out of the packed climber");
        owner.closeContainer();
        h.succeed();
    }

    public static void inputTimeout(GameTestHelper h) {
        Player owner = setup(h);
        WallClimberEntity cage = deploy(h, owner, 800);
        board(h, cage, owner);
        cage.control(owner, WallClimberControl.NEUTRAL);
        cage.control(owner, WallClimberControl.UP);
        h.runAfterDelay(7, () -> {
            double stopped = cage.getY();
            h.assertTrue(stopped > h.absolutePos(WALL).getY() + 0.10, "A live command starts travel");
            h.runAfterDelay(3, () -> {
                h.assertTrue(cage.getY() == stopped && owner.getVehicle() == cage, "Stale input brakes without ejecting");
                step(cage, owner, WallClimberControl.UP);
                h.assertTrue(cage.getY() == stopped, "Stale direction cannot restart the cage without a release");
                h.succeed();
            });
        });
    }

    private static Player setup(GameTestHelper h) {
        Player owner = h.makeMockPlayer(GameType.SURVIVAL);
        setup(h, owner);
        return owner;
    }

    private static void setup(GameTestHelper h, Player owner) {
        for (int y = 0; y < 4; y++) h.setBlock(WALL.above(y), Blocks.STONE);
        h.setBlock(WALL.south().below(), Blocks.STONE);
        h.setBlock(WALL.south().south().below(), Blocks.STONE);
        owner.setPos(Vec3.atBottomCenterOf(h.absolutePos(WALL.south().south())));
        owner.setOnGround(true);
    }

    private static WallClimberEntity deploy(GameTestHelper h, Player owner, int charge) {
        ItemStack packed = VortechsInc.WALL_CLIMBER.toStack();
        PowerCells.install(packed, chargedCell(charge));
        owner.setItemInHand(HAND, packed);
        BlockPos wall = h.absolutePos(WALL);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(wall).add(0, 0, 0.5), Direction.SOUTH, wall, false);
        var result = packed.getItem().useOn(new UseOnContext(owner, HAND, hit));
        h.assertTrue(result.consumesAction() && packed.isEmpty(), "Deployment transfers the packed item into the world");
        return h.findOneEntity(VortechsInc.WALL_CLIMBER_ENTITY.get());
    }

    private static void board(GameTestHelper h, WallClimberEntity cage, Player owner) {
        cage.interact(owner, HAND, Vec3.ZERO);
        h.assertTrue(owner.getVehicle() == cage && !cage.isClientAuthoritative(), "Owner boards a server-controlled cage");
    }

    private static void step(WallClimberEntity cage, Player owner, byte action) {
        cage.control(owner, action);
        cage.tick();
    }

    private static void assertRise(GameTestHelper h, WallClimberEntity cage, Player owner, double expected,
            String message) {
        double start = cage.getY();
        step(cage, owner, WallClimberControl.UP);
        double rise = cage.getY() - start;
        h.assertTrue(Math.abs(rise - expected) < 1e-7, message + " (moved " + rise + " blocks)");
    }

    private static ItemStack chargedCell(int charge) {
        ItemStack cell = VortechsInc.POWER_CELL.toStack();
        PowerCells.setCharge(cell, charge);
        return cell;
    }

    private static int savedCharge(GameTestHelper h, WallClimberEntity cage) {
        var registries = h.getLevel().registryAccess();
        var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        cage.saveWithoutId(saved);
        return PowerCells.charge(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved.buildResult())
                .read("cell", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
    }
}
