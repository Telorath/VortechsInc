package com.vortechsinc.machine;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import java.util.*;

public final class ElectricFurnaceEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 20_000, FE_PER_TICK = 20;
    private int progress, duration;
    private ResourceLocation activeRecipe;
    private final Map<ResourceLocation, Integer> recipesUsed = new HashMap<>();
    public final ItemStackHandler items = new ItemStackHandler(2) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && canSmelt(stack); }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    public final EnergyStorage energy = new EnergyStorage(CAPACITY, 200, 0) {
        private long lastReceiveTick = Long.MIN_VALUE;
        private int receivedThisTick;
        @Override public int receiveEnergy(int amount, boolean simulate) {
            long tick = level == null ? 0 : level.getGameTime();
            int alreadyReceived = tick == lastReceiveTick ? receivedThisTick : 0;
            int received = super.receiveEnergy(Math.min(amount, 200 - alreadyReceived), simulate);
            if (!simulate && received > 0) {
                lastReceiveTick = tick;
                receivedThisTick = alreadyReceived + received;
                setChanged();
            }
            return received;
        }
    };
    private final IItemHandler input = new RangedWrapper(items, 0, 1) {
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
    };
    private final IItemHandler output = new RangedWrapper(items, 1, 2) {
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
    };
    public final ContainerData data = new ContainerData() {
        public int get(int index) { return switch(index) {
            case 0 -> progress; case 1 -> duration; case 2 -> energy.getEnergyStored(); case 3 -> status(); default -> 0;
        }; }
        public void set(int index, int value) {}
        public int getCount() { return 4; }
    };
    public ElectricFurnaceEntity(BlockPos pos, BlockState state) { super(VortechsInc.FURNACE_ENTITY.get(), pos, state); }
    public IItemHandler automation(Direction side) { return side == Direction.DOWN ? output : input; }
    public boolean canSmelt(ItemStack stack) { return level != null && !stack.isEmpty() && level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level).isPresent(); }
    private Optional<RecipeHolder<SmeltingRecipe>> recipe() {
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(items.getStackInSlot(0)), level);
    }
    private boolean fits(ItemStack result) {
        ItemStack out = items.getStackInSlot(1);
        return !result.isEmpty() && (out.isEmpty() || ItemStack.isSameItemSameComponents(out, result))
                && out.getCount() + result.getCount() <= Math.min(result.getMaxStackSize(), items.getSlotLimit(1));
    }
    private int status() {
        if (level == null) return 0;
        var recipe = recipe();
        if (recipe.isEmpty()) return 0;
        if (!fits(recipe.get().value().assemble(new SingleRecipeInput(items.getStackInSlot(0)), level.registryAccess()))) return 2;
        return energy.getEnergyStored() < FE_PER_TICK ? 3 : 1;
    }
    public static void tick(Level level, BlockPos pos, BlockState state, ElectricFurnaceEntity entity) { entity.serverTick(); }
    private void serverTick() {
        var match = recipe();
        boolean running = false;
        if (match.isEmpty()) {
            if (activeRecipe != null || progress != 0) { activeRecipe = null; progress = 0; duration = 0; setChanged(); }
        } else {
            var holder = match.get();
            if (!holder.id().equals(activeRecipe)) { progress = 0; activeRecipe = holder.id(); setChanged(); }
            duration = Math.max(1, (holder.value().getCookingTime() + 1) / 2);
            ItemStack result = holder.value().assemble(new SingleRecipeInput(items.getStackInSlot(0)), level.registryAccess());
            if (fits(result) && energy.getEnergyStored() >= FE_PER_TICK) {
                energy.deserializeNBT(level.registryAccess(), IntTag.valueOf(energy.getEnergyStored() - FE_PER_TICK));
                running = true;
                if (++progress >= duration) {
                    items.extractItem(0, 1, false);
                    ItemStack out = items.getStackInSlot(1);
                    if (out.isEmpty()) items.setStackInSlot(1, result.copy()); else { out.grow(result.getCount()); items.setStackInSlot(1, out); }
                    recipesUsed.merge(holder.id(), 1, Integer::sum);
                    progress = 0;
                }
                setChanged();
            }
        }
        if (getBlockState().getValue(ElectricFurnaceBlock.LIT) != running)
            level.setBlock(worldPosition, getBlockState().setValue(ElectricFurnaceBlock.LIT, running), 3);
    }
    public void awardExperience(ServerPlayer player) {
        if (!(level instanceof ServerLevel server)) return;
        recipesUsed.forEach((id, count) -> server.getRecipeManager().byKey(id).ifPresent(holder -> {
            if (holder.value() instanceof AbstractCookingRecipe cooking) {
                float total = count * cooking.getExperience();
                int xp = Mth.floor(total);
                if (server.random.nextFloat() < total - xp) xp++;
                ExperienceOrb.award(server, player == null ? Vec3.atCenterOf(worldPosition) : player.position(), xp);
                if (player != null) player.awardRecipes(List.of(holder));
            }
        }));
        recipesUsed.clear(); setChanged();
    }
    public void dropContentsAndExperience() {
        for (int i = 0; i < 2; i++) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(i));
        awardExperience(null);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", items.serializeNBT(registries)); tag.put("energy", energy.serializeNBT(registries));
        tag.putInt("progress", progress); tag.putInt("duration", duration);
        if (activeRecipe != null) tag.putString("recipe", activeRecipe.toString());
        CompoundTag used = new CompoundTag(); recipesUsed.forEach((id, count) -> used.putInt(id.toString(), count)); tag.put("recipesUsed", used);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("inventory"));
        energy.deserializeNBT(registries, IntTag.valueOf(Mth.clamp(tag.getInt("energy"), 0, CAPACITY)));
        progress = Math.max(0, tag.getInt("progress")); duration = Math.max(0, tag.getInt("duration"));
        activeRecipe = ResourceLocation.tryParse(tag.getString("recipe"));
        recipesUsed.clear(); CompoundTag used = tag.getCompound("recipesUsed");
        for (String key : used.getAllKeys()) { ResourceLocation id = ResourceLocation.tryParse(key); if (id != null && used.getInt(key) > 0) recipesUsed.put(id, used.getInt(key)); }
    }
    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.electric_furnace"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new ElectricFurnaceMenu(id, inventory, this, data); }
}


