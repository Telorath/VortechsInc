package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class WallClimberEntity extends Entity {
    public static final int UPGRADE_SLOT_COUNT = 4;
    public static final float WIDTH = 0.90F;
    public static final float DECK_HEIGHT = 0.90F;
    private static final double WALL_OFFSET = 0.46;
    private static final double LOWER_ROLLER = 0.12;
    private static final double UPPER_ROLLER = 0.67;
    private static final double STEP = 0.10;
    private static final double MAX_TRANSFER_DOWN = 1.75;
    private static final double MAX_TRANSFER_UP = 0.75;
    private static final double MAX_TRANSFER_HORIZONTAL = 2.0;
    public static final int BASE_MOVE_POWER_COST = 32;
    private static final double DESCENT_MULTIPLIER = 3.0;
    public int currentMovePowerCost() { return BASE_MOVE_POWER_COST; }
    private static final int INPUT_TIMEOUT = 5;

    private Direction outward = Direction.NORTH;
    private @Nullable UUID owner;
    private ItemStack cell = ItemStack.EMPTY;
    private final ItemStack[] upgrades = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    private int drive;
    private long inputDeadline;
    private boolean waitingForNeutral = true;

    public WallClimberEntity(EntityType<? extends WallClimberEntity> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    void attach(BlockPos wall, Direction outward, UUID owner, ItemStack cell) {
        this.outward = outward;
        this.owner = owner;
        this.cell = validCell(cell);
        double dist = 0.5 + WALL_OFFSET;
        setPos(wall.getX() + 0.5 + outward.getStepX() * dist, wall.getY() + 0.10,
                wall.getZ() + 0.5 + outward.getStepZ() * dist);
        setYRot(outward.toYRot());
    }

    String deploymentFailure(Player player) {
        if (!hasGrip(getY())) return "invalid_wall";
        if (!clear(getBoundingBox(), null)) return "invalid_clearance";
        if (!hasNearbyBoardingLanding(player)) return "invalid_landing";
        return null;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 hit) {
        if (player.isSpectator()) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (!owns(player)) {
            status(player, "owner_only");
            return InteractionResult.FAIL;
        }
        if (player.getVehicle() == this) {
            if (player instanceof ServerPlayer server) openCellMenu(server);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (isRemoved() || isVehicle() || player.isPassenger()
                || !level().mayInteract(player, blockPosition())) {
            status(player, "need_landing");
            return InteractionResult.FAIL;
        }
        if (player.isSecondaryUseActive()) {
            ItemStack packed = VortechsInc.WALL_CLIMBER.toStack();
            PowerCells.install(packed, cell);
            installUpgrades(packed, upgrades);
            if (!WallClimberItem.returnToInventory(player, packed)) {
                status(player, "inventory_full");
                return InteractionResult.FAIL;
            }
            cell = ItemStack.EMPTY;
            discard();
        } else if (PowerCells.compatible(player.getItemInHand(hand))) {
            swapCell(player, hand);
        } else if (canBoardFrom(player) && hasGrip(getY())
                && clear(getBoundingBox(), player) && player.startRiding(this)) {
            status(player, "ride_hint", PowerCells.charge(cell));
        } else {
            status(player, "support_lost");
            return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    void openCellMenu(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, owner) -> new WallClimberMenu(id, inventory, this),
                Component.translatable("screen.vortechsinc.wall_climber")), buffer -> {
            buffer.writeByte(0);
            buffer.writeVarInt(getId());
        });
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return super.canAddPassenger(passenger) && passenger instanceof Player player && owns(player);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (hasPassenger(passenger)) move.accept(passenger, getX(), getY() + DECK_HEIGHT, getZ());
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        resetControls();
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        resetControls();
    }

    void control(Player player, byte action) {
        if (getFirstPassenger() != player || !owns(player) || !player.isAlive() || player.isSpectator()) return;
        switch (action) {
            case WallClimberControl.NEUTRAL -> {
                drive = 0;
                waitingForNeutral = false;
            }
            case WallClimberControl.UP, WallClimberControl.DOWN -> {
                if (!waitingForNeutral) {
                    drive = action;
                    inputDeadline = level().getGameTime() + INPUT_TIMEOUT;
                }
            }
            case WallClimberControl.EXIT -> {
                resetControls();
                if (findLanding(player) != null) player.stopRiding();
                else status(player, "need_landing");
            }
            default -> { }
        }
    }

    private void resetControls() {
        drive = 0;
        waitingForNeutral = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel) || !(getFirstPassenger() instanceof Player rider) || drive == 0) return;
        if (!owns(rider) || !rider.isAlive() || rider.isSpectator() || level().getGameTime() >= inputDeadline) {
            resetControls();
            return;
        }

        double dy = drive * STEP * (drive == WallClimberControl.DOWN
                ? (hasGravityUpgrade() ? DESCENT_MULTIPLIER : 1.0)
                : upwardMultiplier());
        // Preserve collision and support checks at the original step size while
        // applying the upgrade's greater total descent per game tick.
        int substeps = (int) Math.ceil(Math.abs(dy) / STEP);
        double substep = dy / substeps;
        int moveCost = drive == WallClimberControl.DOWN && hasGravityUpgrade()
                ? 0 : currentMovePowerCost();
        if (!PowerCells.hasCharge(cell, moveCost)) {
            stopWithStatus(rider, "low_power");
        } else if (!hasGrip(getY())) {
            stopWithStatus(rider, "support_lost");
        } else if (!canMove(rider, substep, substeps)) {
            stopWithStatus(rider, "end_of_travel");
        } else {
            // canMove validates and applies the complete fixed-axis movement in safe increments.
            if (moveCost > 0) PowerCells.consume(cell, moveCost);
        }
    }

    private boolean canMove(Player rider, double step, int count) {
        double y = getY();
        AABB cage = getBoundingBox();
        AABB passenger = riderBox(rider, seat());
        for (int i = 0; i < count; i++) {
            double nextY = y + step;
            if (!hasGrip(nextY) || !clear(sweepVertically(cage, step), rider)
                    || !clear(sweepVertically(passenger, step), rider)) return false;
            y = nextY;
            cage = cage.move(0, step, 0);
            passenger = passenger.move(0, step, 0);
        }
        setPos(getX(), y, getZ());
        positionRider(rider);
        return true;
    }

    private void stopWithStatus(Player rider, String reason) {
        status(rider, reason);
        resetControls();
    }

    private boolean hasGrip(double y) {
        // Rollers sit almost against the wall. Sample their actual contact points
        // against block collision shapes; block occupancy alone rejects partial
        // terrain (stairs, slabs, fences) where the roller still has support.
        return hasRollerGrip(y + LOWER_ROLLER) && hasRollerGrip(y + UPPER_ROLLER);
    }

    private double upwardMultiplier() {
        if (!hasUpgrade(VortechsInc.MULTI_WALL_ACCELERATION_MODULE.get())) return 1.0;
        int additionalWalls = 0;
        // The support wall accounts for the base speed. Check the other
        // cardinal neighbors from the climber's own column.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (direction == outward.getOpposite()) continue;
            if (hasAdjacentWall(direction, LOWER_ROLLER)
                    && hasAdjacentWall(direction, UPPER_ROLLER)) additionalWalls++;
        }
        return 1.0 + additionalWalls;
    }

    private boolean hasAdjacentWall(Direction direction, double rollerY) {
        Vec3 heightSample = position().add(0, rollerY, 0);
        BlockPos pos = BlockPos.containing(heightSample).relative(direction);
        if (!level().isInWorldBounds(pos) || !level().hasChunkAt(pos)) return false;
        BlockState state = level().getBlockState(pos);
        if (!state.getFluidState().isEmpty()) return false;
        double nearFace = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 0.0 : 1.0;
        Vec3 local = heightSample.subtract(pos.getX(), pos.getY(), pos.getZ()).with(direction.getAxis(), nearFace);
        return state.getCollisionShape(level(), pos).toAabbs().stream().anyMatch(shape ->
                local.x >= shape.minX && local.x <= shape.maxX
                        && local.y >= shape.minY && local.y <= shape.maxY
                        && local.z >= shape.minZ && local.z <= shape.maxZ);
    }

    private boolean hasUpgrade(net.minecraft.world.item.Item item) {
        for (ItemStack upgrade : upgrades) if (upgrade.is(item)) return true;
        return false;
    }

    private boolean hasRollerGrip(double rollerY) {
        double fromWall = WALL_OFFSET + 0.1;
        Vec3 contact = position().add(-outward.getStepX() * fromWall, rollerY - getY(),
                -outward.getStepZ() * fromWall);
        BlockPos pos = BlockPos.containing(contact);
        if (!level().isInWorldBounds(pos) || !level().hasChunkAt(pos)) return false;
        BlockState state = level().getBlockState(pos);
        if (!state.getFluidState().isEmpty()) return false;
        Vec3 local = contact.subtract(pos.getX(), pos.getY(), pos.getZ());
        return state.getCollisionShape(level(), pos).toAabbs().stream().anyMatch(shape ->
                switch (outward) {
                    case NORTH -> local.z >= shape.minZ && local.z <= shape.maxZ
                            && local.x >= shape.minX && local.x <= shape.maxX;
                    case SOUTH -> local.z >= shape.minZ && local.z <= shape.maxZ
                            && local.x >= shape.minX && local.x <= shape.maxX;
                    case EAST, WEST -> local.x >= shape.minX && local.x <= shape.maxX
                            && local.z >= shape.minZ && local.z <= shape.maxZ;
                    default -> false;
                });
    }

    private boolean canBoardFrom(Player player) {
        return hasNearbyBoardingLanding(player);
    }

    private boolean hasNearbyBoardingLanding(Player player) {
        BlockPos origin = BlockPos.containing(player.position());
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (!level().hasChunkAt(pos) || !level().isInWorldBounds(pos)
                            || !level().mayInteract(player, pos)) continue;
                    Vec3 landing = DismountHelper.findSafeDismountLocation(player.getType(), level(), pos, true);
                    if (landing != null && isSafeFooting(player, landing) && canTransfer(player, landing)) return true;
                }
            }
        }
        return false;
    }

    private boolean canTransfer(Player player, Vec3 landing) {
        Vec3 seat = seat();
        double dy = landing.y - seat.y;
        if (dy < -MAX_TRANSFER_DOWN || dy > MAX_TRANSFER_UP
                || seat.subtract(landing).horizontalDistanceSqr()
                        > MAX_TRANSFER_HORIZONTAL * MAX_TRANSFER_HORIZONTAL) return false;
        // Step up before moving sideways, or move sideways before stepping down.
        Vec3 corner = dy < 0 ? new Vec3(landing.x, seat.y, landing.z) : new Vec3(seat.x, landing.y, seat.z);
        AABB seatBox = riderBox(player, seat);
        AABB cornerBox = riderBox(player, corner);
        AABB landingBox = riderBox(player, landing);
        return clear(seatBox.minmax(cornerBox), player) && clear(cornerBox.minmax(landingBox), player);
    }

    private @Nullable Vec3 findLanding(Player player) {
        BlockPos atSeat = BlockPos.containing(seat());
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos pos = atSeat.relative(direction).offset(0, dy, 0);
                if (!level().hasChunkAt(pos) || !level().isInWorldBounds(pos) || !level().mayInteract(player, pos)) continue;
                Vec3 landing = DismountHelper.findSafeDismountLocation(player.getType(), level(), pos, true);
                if (landing != null && isSafeFooting(player, landing) && canTransfer(player, landing)) return landing;
            }
        }
        return null;
    }

    private boolean isSafeFooting(Player player, Vec3 feet) {
        BlockPos below = BlockPos.containing(feet.add(0, -0.01, 0));
        if (!level().isInWorldBounds(below) || !level().hasChunkAt(below)) return false;
        BlockState floor = level().getBlockState(below);
        return !player.getType().isBlockDangerous(floor) && floor.getFluidState().isEmpty()
                && floor.isFaceSturdy(level(), below, Direction.UP);
    }

    private boolean clear(AABB area, @Nullable Player rider) {
        Level level = level();
        BlockPos min = BlockPos.containing(area.minX, area.minY, area.minZ);
        BlockPos max = BlockPos.containing(area.maxX - 1e-7, area.maxY - 1e-7, area.maxZ - 1e-7);
        if (!level.isInWorldBounds(min) || !level.isInWorldBounds(max)
                || !level.hasChunksAt(min, max) || !level.getWorldBorder().isWithinBounds(area)
                || !level.noBlockCollision(rider == null ? this : rider, area, true)) return false;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (!level.getFluidState(pos).isEmpty()) return false;
        }
        return level.getEntities(this, area, other -> other != rider && other.isAlive() && !other.isSpectator()
                && (other instanceof LivingEntity || other instanceof WallClimberEntity || canCollideWith(other))).isEmpty();
    }

    private Vec3 seat() {
        return position().add(0, DECK_HEIGHT, 0);
    }

    private static AABB riderBox(Player rider, Vec3 feet) {
        return rider.getDimensions(Pose.STANDING).makeBoundingBox(feet);
    }

    private static AABB sweepVertically(AABB box, double dy) {
        return box.minmax(box.move(0, dy, 0));
    }

    private boolean owns(Player player) {
        return player.getUUID().equals(owner);
    }

    boolean ownedBy(Player player) { return owns(player); }

    ItemStack installedCell() { return cell.copy(); }

    ItemStack installedUpgrade(int slot) { return upgrades[slot].copy(); }
    boolean hasGravityUpgrade() { return hasUpgrade(VortechsInc.GRAVITY_ASSISTED_DESCENT.get()); }

    void setInstalledCell(ItemStack replacement) {
        if (!replacement.isEmpty() && (!PowerCells.compatible(replacement) || replacement.getCount() != 1)) return;
        cell = replacement.isEmpty() ? ItemStack.EMPTY : replacement.copy();
    }

    void setInstalledUpgrade(int slot, ItemStack replacement) {
        if (!replacement.isEmpty() && ((!replacement.is(VortechsInc.GRAVITY_ASSISTED_DESCENT.get())
                && !replacement.is(VortechsInc.MULTI_WALL_ACCELERATION_MODULE.get())) || replacement.getCount() != 1)) return;
        upgrades[slot] = replacement.isEmpty() ? ItemStack.EMPTY : replacement.copy();
    }

    private static void installUpgrades(ItemStack tool, ItemStack[] upgrades) {
        var contents = net.minecraft.core.NonNullList.withSize(UPGRADE_SLOT_COUNT, ItemStack.EMPTY);
        for (int i = 0; i < upgrades.length; i++) contents.set(i, upgrades[i]);
        var packed = net.minecraft.world.item.component.ItemContainerContents.fromItems(contents);
        if (packed.getSlots() == 0) tool.remove(VortechsInc.WALL_CLIMBER_UPGRADES.get());
        else tool.set(VortechsInc.WALL_CLIMBER_UPGRADES.get(), packed);
    }

    void swapCell(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!PowerCells.compatible(held)) {
            status(player, "hold_cell");
            return;
        }
        ItemStack replacement = held.copyWithCount(1);
        if (held.getCount() == 1) {
            player.setItemInHand(hand, cell);
        } else {
            if (!cell.isEmpty() && !WallClimberItem.returnToInventory(player, cell.copy())) {
                status(player, "inventory_full");
                return;
            }
            held.shrink(1);
        }
        cell = replacement;
        status(player, "cell_installed", PowerCells.charge(cell));
    }

    private static void status(Player player, String key, Object... args) {
        if (player instanceof ServerPlayer server) {
            server.sendOverlayMessage(Component.translatable("climber.vortechsinc." + key, args));
        }
    }

    private static ItemStack validCell(ItemStack cell) {
        return PowerCells.compatible(cell) && cell.getCount() == 1 ? cell.copy() : ItemStack.EMPTY;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (passenger instanceof Player player) {
            Vec3 landing = findLanding(player);
            if (landing != null) return landing;
        }
        return seat();
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public boolean canUsePortal(boolean ignorePassenger) { return false; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE_ENTITY; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.store("outward", Direction.CODEC, outward);
        output.store("cell", ItemStack.OPTIONAL_CODEC, cell);
        for (int i = 0; i < upgrades.length; i++) output.store("upgrade_" + i, ItemStack.OPTIONAL_CODEC, upgrades[i]);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        Direction saved = input.read("outward", Direction.CODEC).orElse(Direction.NORTH);
        outward = saved.getAxis().isHorizontal() ? saved : Direction.NORTH;
        cell = validCell(input.read("cell", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        ItemStack legacyUpgrade = input.read("upgrade", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        for (int i = 0; i < upgrades.length; i++) {
            ItemStack savedUpgrade = input.read("upgrade_" + i, ItemStack.OPTIONAL_CODEC).orElse(i == 0 ? legacyUpgrade : ItemStack.EMPTY);
            if ((!savedUpgrade.is(VortechsInc.GRAVITY_ASSISTED_DESCENT.get())
                    && !savedUpgrade.is(VortechsInc.MULTI_WALL_ACCELERATION_MODULE.get())) || savedUpgrade.getCount() != 1) savedUpgrade = ItemStack.EMPTY;
            upgrades[i] = savedUpgrade;
        }
        resetControls();
    }
}
