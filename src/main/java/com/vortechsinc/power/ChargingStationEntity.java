package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.equipment.PowerCells;
import com.vortechsinc.transfer.LegacyInventory;
import com.vortechsinc.transfer.ItemInputRule;
import com.vortechsinc.transfer.SidedInventoryHandler;
import com.vortechsinc.equipment.CellEnergy;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;

public final class ChargingStationEntity extends BlockEntity implements MenuProvider {
    private record TransferBudget(long tick, int used) {}
    public final ItemInputRule cellInput = PowerCells.CELL_INPUT_RULE;
    public final LegacyInventory items = new LegacyInventory(1,
            (slot, stack) -> cellInput.acceptsForStorage(stack, level), slot -> 1, this::setChanged);
    private CellEnergy cellEnergy;
    private Item cellEnergyItem;
    private final TransferBudgetJournal transferBudget = new TransferBudgetJournal();
    private final EnergyHandler energyPort = new EnergyHandler() {
        private CellEnergy delegate() { return cellEnergyForInsertedCell(); }
        public int insert(int amount, TransactionContext transaction) {
            CellEnergy handler = delegate();
            if (handler == null) return 0;
            long tick = level == null ? Long.MIN_VALUE : level.getGameTime();
            ItemStack cell = items.getStackInSlot(0);
            int used = transferBudget.value.tick() == tick ? transferBudget.value.used() : 0;
            int offered = Math.min(amount, Math.max(0, PowerCells.transferRate(cell) - used));
            int inserted = handler.insert(offered, transaction);
            if (inserted > 0) {
                transferBudget.updateSnapshots(transaction);
                transferBudget.value = new TransferBudget(tick, used + inserted);
            }
            return inserted;
        }
        public int extract(int amount, TransactionContext transaction) {
            CellEnergy handler = delegate();
            return handler == null ? 0 : handler.extract(amount, transaction);
        }
        public long getAmountAsLong() {
            CellEnergy handler = delegate();
            return handler == null ? 0 : handler.getAmountAsLong();
        }
        public long getCapacityAsLong() { return cellCapacity(); }
    };
    private final ResourceHandler<ItemResource> input = new SidedInventoryHandler<>(items, 0, 1, true, false,
            resource -> PowerCells.charge(resource.toStack()) < PowerCells.capacity(resource.toStack()), resource -> true);
    private final ResourceHandler<ItemResource> output = new SidedInventoryHandler<>(items, 0, 1, false, true,
            resource -> true, resource -> PowerCells.charge(resource.toStack()) == PowerCells.capacity(resource.toStack()));
    public final ContainerData data = new ContainerData() {
        public int get(int index) { return index == 0 ? energyAmount() : status(); }
        public void set(int index, int value) {}
        public int getCount() { return 2; }
    };
    public ChargingStationEntity(BlockPos pos, BlockState state) { super(VortechsInc.CHARGER_ENTITY.get(), pos, state); }
    private CellEnergy cellEnergyForInsertedCell() {
        ItemStack cell = items.getStackInSlot(0);
        if (isRemoved() || !PowerCells.compatible(cell) || cell.getCount() != 1) return null;
        if (cellEnergy == null || cellEnergyItem != cell.getItem()) {
            cellEnergy = new CellEnergy(ItemAccess.forHandlerIndex(items, 0));
            cellEnergyItem = cell.getItem();
        }
        return cellEnergy;
    }
    public EnergyHandler energy() { return energyPort; }
    @Override public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide())
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock(), null);
    }
    private int energyAmount() { return PowerCells.charge(items.getStackInSlot(0)); }
    private int cellCapacity() { return PowerCells.capacity(items.getStackInSlot(0)); }
    public ResourceHandler<ItemResource> automation(Direction side) { return side == Direction.DOWN ? output : input; }
    private boolean charging() {
        return level != null && transferBudget.value.tick() == level.getGameTime() && transferBudget.value.used() > 0;
    }
    private int status() { return items.getStackInSlot(0).isEmpty() ? 0 : energyAmount() == cellCapacity() ? 3 : charging() ? 1 : 2; }
    public static void tick(Level level, BlockPos pos, BlockState state, ChargingStationEntity entity) {
        boolean lit = entity.status() == 1;
        if (state.getValue(ChargingStationBlock.LIT) != lit)
            level.setBlock(pos, state.setValue(ChargingStationBlock.LIT, lit), 3);
    }
    public void dropContents() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(0));
        items.setStackInSlot(0, ItemStack.EMPTY);
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        dropContents();
    }
    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output); items.save(output);
    }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input); items.load(input);
        ItemStack cell = items.getStackInSlot(0);
        if (!cell.isEmpty()) {
            if (!PowerCells.compatible(cell)) items.setStackInSlot(0, ItemStack.EMPTY);
            else { cell.setCount(1); PowerCells.setCharge(cell, PowerCells.charge(cell)); }
        }
    }
    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.red_copper_charging_station"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) { return new ChargingStationMenu(id, inv, this, data); }

    private final class TransferBudgetJournal extends SnapshotJournal<TransferBudget> {
        private TransferBudget value = new TransferBudget(Long.MIN_VALUE, 0);
        @Override protected TransferBudget createSnapshot() { return value; }
        @Override protected void revertToSnapshot(TransferBudget snapshot) { value = snapshot; }
    }
}
