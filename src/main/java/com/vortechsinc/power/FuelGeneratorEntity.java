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
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.block.state.BlockState;
import com.vortechsinc.transfer.LegacyInventory;
import com.vortechsinc.transfer.ItemInputRule;
import com.vortechsinc.transfer.SidedInventoryHandler;
import com.vortechsinc.transfer.TrackedEnergyHandler;
import com.vortechsinc.transfer.EnergyTransfers;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

public final class FuelGeneratorEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 20_000, GENERATION = 20, OUTPUT = 200;
    private int burnRemaining, burnTotal;
    public final ItemInputRule fuelInput = new ItemInputRule(stack -> fuelTime(stack) > 0);
    public final LegacyInventory items = new LegacyInventory(2,
            (slot, stack) -> slot == 0 ? fuelInput.acceptsForStorage(stack, level) : slot == 1,
            slot -> slot == 1 ? 1 : 64, this::setChanged);
    public final TrackedEnergyHandler energy = new TrackedEnergyHandler(CAPACITY, 0, OUTPUT, 0, OUTPUT,
            () -> level == null ? 0 : level.getGameTime(), this::setChanged);
    private final ResourceHandler<ItemResource> input = new SidedInventoryHandler<>(items, 0, 1, true, false);
    private final ResourceHandler<ItemResource> remainder = new SidedInventoryHandler<>(items, 1, 2, false, true);
    public final ContainerData data = new ContainerData() {
        public int get(int i) { return switch (i) {
            case 0 -> burnRemaining; case 1 -> burnTotal; case 2 -> energy.getAmountAsInt();
            case 3 -> energy.getAmountAsInt() > CAPACITY - GENERATION ? 2 : burnRemaining > 0 ? 1
                    : fuelTime(items.getStackInSlot(0)) <= 0 ? 0 : remainderFits(craftingRemainder(items.getStackInSlot(0))) ? 1 : 3;
            default -> 0;
        }; }
        public void set(int i, int value) {}
        public int getCount() { return 4; }
    };
    public FuelGeneratorEntity(BlockPos pos, BlockState state) { super(VortechsInc.GENERATOR_ENTITY.get(), pos, state); }
    public static int fuelTime(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        CookingFuel fuel = stack.get(DataComponents.COOKING_FUEL);
        if (fuel == null) return 0;
        if (fuel.burnTime() instanceof ResolvableInt.Constant constant) return Math.max(0, constant.value());
        String id = stack.getItem().builtInRegistryHolder().unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        return switch (id) {
            case "lava_bucket" -> 20_000;
            case "coal_block" -> 16_000;
            case "blaze_rod" -> 2_400;
            case "coal", "charcoal" -> 1_600;
            default -> 300;
        };
    }
    private static ItemStack craftingRemainder(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStackTemplate remainder = stack.getItem().getCraftingRemainder();
        return remainder == null ? ItemStack.EMPTY : remainder.create();
    }
    public ResourceHandler<ItemResource> automation(Direction side) { return side == Direction.DOWN ? remainder : input; }
    public static void tick(Level level, BlockPos pos, BlockState state, FuelGeneratorEntity entity) { entity.serverTick(); }
    private boolean startFuel() {
        ItemStack fuel = items.getStackInSlot(0);
        int time = fuelTime(fuel);
        if (time <= 0) return false;
        ItemStack leftover = craftingRemainder(fuel);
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
        if (energy.getAmountAsInt() <= CAPACITY - GENERATION && (burnRemaining > 0 || startFuel())) {
            energy.set(energy.getAmountAsInt() + GENERATION);
            burnRemaining--; running = true; setChanged();
        }
        // Rotate the first face each tick so one adjacent consumer cannot permanently starve another.
        Direction[] faces = Direction.values();
        int offset = (int) Math.floorMod(level.getGameTime(), faces.length);
        for (int i = 0; i < faces.length; i++) {
            int available = energy.getAmountAsInt();
            if (available == 0) break;
            Direction side = faces[(i + offset) % faces.length];
            BlockPos target = worldPosition.relative(side);
            if (!level.hasChunkAt(target)) continue;
            EnergyHandler receiver = level.getCapability(Capabilities.Energy.BLOCK, target, side.getOpposite());
            if (receiver != null && receiver.getAmountAsLong() < receiver.getCapacityAsLong()) {
                try (var transaction = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                    int accepted = receiver.insert(available, transaction);
                    int extracted = energy.extract(accepted, transaction);
                    if (accepted == extracted && accepted > 0) transaction.commit();
                }
            }
        }
        if (getBlockState().getValue(FuelGeneratorBlock.LIT) != running)
            level.setBlock(worldPosition, getBlockState().setValue(FuelGeneratorBlock.LIT, running), 3);
    }
    public void dropContents() {
        for (int i = 0; i < 2; i++) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(i));
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        dropContents();
    }
    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.save(output); output.putInt("energy", energy.getAmountAsInt());
        output.putInt("burnRemaining", burnRemaining); output.putInt("burnTotal", burnTotal);
    }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.load(input);
        energy.set(Mth.clamp(input.getIntOr("energy", 0), 0, CAPACITY));
        burnTotal = Math.max(0, input.getIntOr("burnTotal", 0));
        burnRemaining = Mth.clamp(input.getIntOr("burnRemaining", 0), 0, burnTotal);
    }
    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.fuel_generator"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) { return new FuelGeneratorMenu(id, inv, this, data); }
}
