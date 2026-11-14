package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.equipment.PowerCells;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

public final class ChargingStationEntity extends BlockEntity implements MenuProvider {
    private long receiveTick = Long.MIN_VALUE;
    private int received;
    public final ItemStackHandler items = new ItemStackHandler(1) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return PowerCells.compatible(stack); }
        @Override public void setStackInSlot(int slot, ItemStack stack) {
            if (!stack.isEmpty() && (!PowerCells.compatible(stack) || stack.getCount() != 1))
                throw new IllegalArgumentException("Charging station holds exactly one cell");
            super.setStackInSlot(slot, stack);
        }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    public final IEnergyStorage energy = new IEnergyStorage() {
        public int receiveEnergy(int amount, boolean simulate) {
            if (isRemoved() || level == null) return 0;
            long tick = level.getGameTime();
            int used = receiveTick == tick ? received : 0;
            int accepted = PowerCells.receive(items.getStackInSlot(0), Math.min(amount, PowerCells.TRANSFER - used), simulate);
            if (!simulate && accepted > 0) {
                receiveTick = tick; received = used + accepted; setChanged();
            }
            return accepted;
        }
        public int extractEnergy(int amount, boolean simulate) { return 0; }
        public int getEnergyStored() { return PowerCells.charge(items.getStackInSlot(0)); }
        public int getMaxEnergyStored() { return items.getStackInSlot(0).isEmpty() ? 0 : PowerCells.CAPACITY; }
        public boolean canReceive() { return !isRemoved(); }
        public boolean canExtract() { return false; }
    };
    private final IItemHandler input = new RangedWrapper(items, 0, 1) {
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return PowerCells.compatible(stack) && PowerCells.charge(stack) < PowerCells.CAPACITY;
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isRemoved() || !isItemValid(slot, stack) ? stack : super.insertItem(slot, stack, simulate);
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
    };
    private final IItemHandler output = new RangedWrapper(items, 0, 1) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isRemoved() || PowerCells.charge(items.getStackInSlot(0)) != PowerCells.CAPACITY ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
        }
    };
    public final ContainerData data = new ContainerData() {
        public int get(int index) { return index == 0 ? energy.getEnergyStored() : status(); }
        public void set(int index, int value) {}
        public int getCount() { return 2; }
    };
    public ChargingStationEntity(BlockPos pos, BlockState state) { super(VortechsInc.CHARGER_ENTITY.get(), pos, state); }
    public IItemHandler automation(Direction side) { return side == Direction.DOWN ? output : input; }
    private boolean charging() { return level != null && receiveTick >= level.getGameTime() - 1 && received > 0; }
    private int status() { return items.getStackInSlot(0).isEmpty() ? 0 : energy.getEnergyStored() == PowerCells.CAPACITY ? 3 : charging() ? 1 : 2; }
    public static void tick(Level level, BlockPos pos, BlockState state, ChargingStationEntity entity) {
        boolean lit = entity.status() == 1;
        if (state.getValue(ChargingStationBlock.LIT) != lit)
            level.setBlock(pos, state.setValue(ChargingStationBlock.LIT, lit), 3);
    }
    public void dropContents() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(0));
        items.setStackInSlot(0, ItemStack.EMPTY);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries); tag.put("inventory", items.serializeNBT(registries));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries); items.deserializeNBT(registries, tag.getCompound("inventory"));
        ItemStack cell = items.getStackInSlot(0);
        if (!cell.isEmpty()) {
            if (!PowerCells.compatible(cell)) items.setStackInSlot(0, ItemStack.EMPTY);
            else { cell.setCount(1); PowerCells.setCharge(cell, PowerCells.charge(cell)); }
        }
    }
    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.red_copper_charging_station"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) { return new ChargingStationMenu(id, inv, this, data); }
}
