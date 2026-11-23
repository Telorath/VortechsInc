package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.equipment.PowerCells;
import com.vortechsinc.transfer.LegacyInventory;
import com.vortechsinc.transfer.SidedInventoryHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;

/** Three-stage power-cell charger with a buffer sized for one Blue Iron cell. */
public final class BlueIronChargingStationEntity extends BlockEntity implements MenuProvider {
    private record EnergySnapshot(int energy, long tick, int transferred) {}
    public static final int CAPACITY = PowerCells.CAPACITY * 10;
    private static final int TRANSFER = RedCopperCableEntity.TRANSFER * 10;
    public final LegacyInventory items = new LegacyInventory(3,
            (slot, stack) -> PowerCells.CELL_INPUT_RULE.acceptsForStorage(stack, level),
            slot -> slot == 0 || slot == 2 ? 64 : 1, this::setChanged);
    private int storedEnergy;
    private long transferTick = Long.MIN_VALUE;
    private int transferredThisTick;
    private boolean charging;
    private final SnapshotJournal<EnergySnapshot> energyJournal = new SnapshotJournal<>() {
        @Override protected EnergySnapshot createSnapshot() { return new EnergySnapshot(storedEnergy, transferTick, transferredThisTick); }
        @Override protected void revertToSnapshot(EnergySnapshot snapshot) {
            storedEnergy = snapshot.energy(); transferTick = snapshot.tick(); transferredThisTick = snapshot.transferred();
        }
    };
    private final EnergyHandler energy = new EnergyHandler() {
        @Override public int insert(int amount, TransactionContext transaction) {
            if (isRemoved() || amount <= 0) return 0;
            long tick = level == null ? Long.MIN_VALUE : level.getGameTime();
            int used = transferTick == tick ? transferredThisTick : 0;
            int accepted = Math.min(Math.min(amount, TRANSFER - used), CAPACITY - storedEnergy);
            if (accepted > 0) {
                energyJournal.updateSnapshots(transaction);
                if (transferTick != tick) { transferTick = tick; transferredThisTick = 0; }
                transferredThisTick += accepted;
                storedEnergy += accepted;
                setChanged();
            }
            return accepted;
        }
        @Override public int extract(int amount, TransactionContext transaction) { return 0; }
        @Override public long getAmountAsLong() { return storedEnergy; }
        @Override public long getCapacityAsLong() { return CAPACITY; }
    };
    private final ResourceHandler<ItemResource> input = new SidedInventoryHandler<>(items, 0, 1, true, false,
            resource -> PowerCells.CELL_INPUT_RULE.accepts(resource.toStack()) && canAcceptInput(resource.toStack()), resource -> true);
    private final ResourceHandler<ItemResource> output = new SidedInventoryHandler<>(items, 2, 3, false, true);
    public final ContainerData data = new ContainerData() {
        @Override public int get(int index) { return index == 0 ? storedEnergy & 0xffff : index == 1 ? (storedEnergy >>> 16) & 0xffff : status(); }
        @Override public void set(int index, int value) {}
        @Override public int getCount() { return 3; }
    };

    public BlueIronChargingStationEntity(BlockPos pos, BlockState state) {
        super(VortechsInc.BLUE_IRON_CHARGER_ENTITY.get(), pos, state);
    }

    public EnergyHandler energy() { return energy; }
    public ResourceHandler<ItemResource> automation(Direction side) { return side == Direction.DOWN ? output : input; }
    private ItemStack chargingCell() { return items.getStackInSlot(1); }
    private int status() {
        if (!chargingCell().isEmpty()) {
            if (PowerCells.charge(chargingCell()) >= PowerCells.capacity(chargingCell())) return 3;
            return charging ? 1 : 2;
        }
        return items.getStackInSlot(0).isEmpty() ? 0 : 2;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, BlueIronChargingStationEntity entity) {
        entity.charging = false;
        ItemStack active = entity.chargingCell();
        if (active.isEmpty() && !entity.items.getStackInSlot(0).isEmpty()) {
            ItemStack output = entity.items.getStackInSlot(2);
            ItemStack incoming = entity.items.getStackInSlot(0);
            boolean incomingFull = PowerCells.charge(incoming) >= PowerCells.capacity(incoming);
            boolean outputAccepts = output.isEmpty() || ItemStack.isSameItemSameComponents(output, incoming)
                    && output.getCount() < output.getMaxStackSize();
            if (!incomingFull || outputAccepts) {
                ItemStack one = entity.items.extractItem(0, 1, false);
                if (!one.isEmpty()) {
                    if (PowerCells.charge(one) >= PowerCells.capacity(one)) {
                        entity.items.insertItem(2, one, false);
                    } else {
                        entity.items.setStackInSlot(1, one);
                    }
                }
            }
            active = entity.chargingCell();
        }
        if (!active.isEmpty() && PowerCells.charge(active) < PowerCells.capacity(active) && entity.storedEnergy > 0) {
            long tick = level.getGameTime();
            int used = entity.transferTick == tick ? entity.transferredThisTick : 0;
            int amount = Math.min(Math.min(TRANSFER - used, entity.storedEnergy), PowerCells.capacity(active) - PowerCells.charge(active));
            if (amount > 0) {
                PowerCells.setCharge(active, PowerCells.charge(active) + amount);
                entity.items.setStackInSlot(1, active);
                entity.storedEnergy -= amount;
                if (entity.transferTick != tick) { entity.transferTick = tick; entity.transferredThisTick = 0; }
                entity.transferredThisTick += amount;
                entity.charging = true;
            }
        }
        active = entity.chargingCell();
        if (!active.isEmpty() && PowerCells.charge(active) >= PowerCells.capacity(active)) {
            ItemStack output = entity.items.getStackInSlot(2);
            if (output.isEmpty() || ItemStack.isSameItemSameComponents(output, active) && output.getCount() < output.getMaxStackSize()) {
                ItemStack complete = entity.items.extractItem(1, 1, false);
                entity.items.insertItem(2, complete, false);
            }
        }
        boolean lit = entity.charging;
        if (state.getValue(ChargingStationBlock.LIT) != lit)
            level.setBlock(pos, state.setValue(ChargingStationBlock.LIT, lit), 3);
    }

    public boolean canAcceptInput(ItemStack stack) {
        if (!PowerCells.compatible(stack)) return false;
        ItemStack outputStack = items.getStackInSlot(2);
        boolean outputBlocked = !outputStack.isEmpty() && (!ItemStack.isSameItemSameComponents(outputStack, stack)
                || outputStack.getCount() >= outputStack.getMaxStackSize());
        return !outputBlocked || PowerCells.charge(stack) < PowerCells.capacity(stack);
    }

    public void dropContents() {
        for (int slot = 0; slot < items.getContainerSize(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (!stack.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) { super.preRemoveSideEffects(pos, state); dropContents(); }
    @Override protected void saveAdditional(ValueOutput output) { super.saveAdditional(output); items.save(output); output.putInt("energy", storedEnergy); }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input); items.load(input); storedEnergy = Math.clamp(input.getIntOr("energy", 0), 0, CAPACITY);
        for (int slot = 0; slot < 3; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            if (!PowerCells.compatible(stack)) items.setStackInSlot(slot, ItemStack.EMPTY);
            else if (slot == 1) { stack.setCount(1); PowerCells.setCharge(stack, PowerCells.charge(stack)); items.setStackInSlot(1, stack); }
            else if (slot == 0 && PowerCells.charge(stack) >= PowerCells.capacity(stack)) { stack.setCount(1); items.setStackInSlot(0, stack); }
        }
    }
    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.blue_iron_charging_station"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) { return new BlueIronChargingStationMenu(id, inv, this, data); }
}
