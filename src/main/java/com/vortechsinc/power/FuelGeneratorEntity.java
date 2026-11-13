package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

public final class FuelGeneratorEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 20_000, GENERATION = 40, OUTPUT = 200;
    private int burnRemaining, burnTotal;
    public final ItemStackHandler items = new ItemStackHandler(2) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && fuelTime(stack) > 0; }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    public final EnergyStorage energy = new EnergyStorage(CAPACITY, 0, OUTPUT) {
        private long lastExtractTick = Long.MIN_VALUE;
        private int extractedThisTick;
        @Override public int extractEnergy(int amount, boolean simulate) {
            long tick = level == null ? 0 : level.getGameTime();
            int used = tick == lastExtractTick ? extractedThisTick : 0;
            int extracted = super.extractEnergy(Math.min(amount, OUTPUT - used), simulate);
            if (!simulate && extracted > 0) {
                lastExtractTick = tick; extractedThisTick = used + extracted; setChanged();
            }
            return extracted;
        }
    };
    private final IItemHandler input = new RangedWrapper(items, 0, 1) {
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
    };
    private final IItemHandler remainder = new RangedWrapper(items, 1, 2) {
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
    };
    public final ContainerData data = new ContainerData() {
        public int get(int i) { return switch (i) {
            case 0 -> burnRemaining; case 1 -> burnTotal; case 2 -> energy.getEnergyStored();
            case 3 -> energy.getEnergyStored() > CAPACITY - GENERATION ? 2 : burnRemaining > 0 ? 1
                    : fuelTime(items.getStackInSlot(0)) <= 0 ? 0 : remainderFits(items.getStackInSlot(0).getCraftingRemainingItem()) ? 1 : 3;
            default -> 0;
        }; }
        public void set(int i, int value) {}
        public int getCount() { return 4; }
    };
    public FuelGeneratorEntity(BlockPos pos, BlockState state) { super(VortechsInc.GENERATOR_ENTITY.get(), pos, state); }
    public static int fuelTime(ItemStack stack) { return stack.isEmpty() ? 0 : Math.max(0, stack.getBurnTime(RecipeType.SMELTING)); }
    public IItemHandler automation(Direction side) { return side == Direction.DOWN ? remainder : input; }
    public static void tick(Level level, BlockPos pos, BlockState state, FuelGeneratorEntity entity) { entity.serverTick(); }
    private boolean startFuel() {
        ItemStack fuel = items.getStackInSlot(0);
        int time = fuelTime(fuel);
        if (time <= 0) return false;
        ItemStack leftover = fuel.getCraftingRemainingItem();
        ItemStack existing = items.getStackInSlot(1);
        if (!remainderFits(leftover)) return false;
        items.extractItem(0, 1, false);
        if (!leftover.isEmpty()) {
            if (existing.isEmpty()) items.setStackInSlot(1, leftover.copy());
            else { existing.grow(leftover.getCount()); items.setStackInSlot(1, existing); }
        }
        burnRemaining = burnTotal = time;
        return true;
    }
    private boolean remainderFits(ItemStack leftover) {
        ItemStack existing = items.getStackInSlot(1);
        return leftover.isEmpty() || ((existing.isEmpty() || ItemStack.isSameItemSameComponents(leftover, existing))
                && existing.getCount() + leftover.getCount() <= Math.min(leftover.getMaxStackSize(), items.getSlotLimit(1)));
    }
    private void serverTick() {
        boolean running = false;
        if (energy.getEnergyStored() <= CAPACITY - GENERATION && (burnRemaining > 0 || startFuel())) {
            energy.deserializeNBT(level.registryAccess(), IntTag.valueOf(energy.getEnergyStored() + GENERATION));
            burnRemaining--; running = true; setChanged();
        }
        // Rotate the first face each tick so one adjacent consumer cannot permanently starve another.
        Direction[] faces = Direction.values();
        int offset = (int) Math.floorMod(level.getGameTime(), faces.length);
        for (int i = 0; i < faces.length; i++) {
            int available = energy.extractEnergy(OUTPUT, true);
            if (available == 0) break;
            Direction side = faces[(i + offset) % faces.length];
            BlockPos target = worldPosition.relative(side);
            if (!level.hasChunkAt(target)) continue;
            var receiver = level.getCapability(Capabilities.EnergyStorage.BLOCK, target, side.getOpposite());
            if (receiver != null && receiver.canReceive()) {
                int accepted = Mth.clamp(receiver.receiveEnergy(available, false), 0, available);
                energy.extractEnergy(accepted, false);
            }
        }
        if (getBlockState().getValue(FuelGeneratorBlock.LIT) != running)
            level.setBlock(worldPosition, getBlockState().setValue(FuelGeneratorBlock.LIT, running), 3);
    }
    public void dropContents() {
        for (int i = 0; i < 2; i++) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(i));
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", items.serializeNBT(registries)); tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("burnRemaining", burnRemaining); tag.putInt("burnTotal", burnTotal);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("inventory"));
        energy.deserializeNBT(registries, IntTag.valueOf(Mth.clamp(tag.getInt("energy"), 0, CAPACITY)));
        burnTotal = Math.max(0, tag.getInt("burnTotal"));
        burnRemaining = Mth.clamp(tag.getInt("burnRemaining"), 0, burnTotal);
    }
    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.fuel_generator"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) { return new FuelGeneratorMenu(id, inv, this, data); }
}
