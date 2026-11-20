package com.vortechsinc.machine;

import com.mojang.serialization.Codec;
import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.LegacyInventory;
import com.vortechsinc.transfer.ItemInputRule;
import com.vortechsinc.transfer.SidedInventoryHandler;
import com.vortechsinc.transfer.TrackedEnergyHandler;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.*;

public final class GrinderEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 20_000, FE_PER_TICK = 20;
    private int progress, duration;
    private ResourceKey<Recipe<?>> activeRecipe;
    private final Map<Identifier, Integer> recipesUsed = new HashMap<>();
    public final ItemInputRule grindInput = new ItemInputRule((world, stack) -> canGrind(world, stack));
    public final LegacyInventory items = new LegacyInventory(2,
            (slot, stack) -> slot == 1 || slot == 0 && grindInput.acceptsForStorage(stack, level),
            slot -> 64, this::setChanged);
    public final TrackedEnergyHandler energy = new TrackedEnergyHandler(CAPACITY, 200, 0, 200, 0,
            () -> level == null ? 0 : level.getGameTime(), this::setChanged);
    private final ResourceHandler<ItemResource> input = new SidedInventoryHandler<>(items, 0, 1, true, false);
    private final ResourceHandler<ItemResource> output = new SidedInventoryHandler<>(items, 1, 2, false, true);
    public final ContainerData data = new ContainerData() {
        public int get(int i) { return switch (i) { case 0 -> progress; case 1 -> duration; case 2 -> energy.getAmountAsInt(); case 3 -> status(); default -> 0; }; }
        public void set(int i, int v) {}
        public int getCount() { return 4; }
    };
    public GrinderEntity(BlockPos pos, BlockState state) { super(VortechsInc.GRINDER_ENTITY.get(), pos, state); }
    public ResourceHandler<ItemResource> automation(Direction side) { return side == Direction.DOWN ? output : input; }
    public boolean canGrind(ItemStack stack) { return canGrind(level, stack); }
    static boolean canGrind(Level level, ItemStack stack) { return level != null && !stack.isEmpty()
            && level.recipeAccess() instanceof RecipeManager recipes
            && recipes.getRecipeFor(VortechsInc.GRINDING_TYPE.get(), new SingleRecipeInput(stack), level).isPresent(); }
    private Optional<RecipeHolder<GrindingRecipe>> recipe() {
        if (!(level instanceof ServerLevel server)) return Optional.empty();
        return server.recipeAccess().getRecipeFor(VortechsInc.GRINDING_TYPE.get(), new SingleRecipeInput(items.getStackInSlot(0)), server);
    }
    private boolean fits(ItemStack result) {
        ItemStack out = items.getStackInSlot(1);
        return !result.isEmpty() && (out.isEmpty() || ItemStack.isSameItemSameComponents(out, result))
                && out.getCount() + result.getCount() <= Math.min(result.getMaxStackSize(), items.getSlotLimit(1));
    }
    private int status() {
        if (level == null) return 0;
        var match = recipe(); if (match.isEmpty()) return 0;
        if (!fits(match.get().value().assemble(new SingleRecipeInput(items.getStackInSlot(0))))) return 2;
        return energy.getAmountAsInt() < FE_PER_TICK ? 3 : 1;
    }
    public static void tick(Level level, BlockPos pos, BlockState state, GrinderEntity entity) { entity.serverTick(); }
    private void serverTick() {
        var match = recipe(); boolean running = false;
        if (match.isEmpty()) { if (activeRecipe != null || progress != 0) { activeRecipe = null; progress = 0; duration = 0; setChanged(); } }
        else {
            var holder = match.get();
            if (!holder.id().equals(activeRecipe)) { progress = 0; activeRecipe = holder.id(); setChanged(); }
            duration = holder.value().processingTime();
            ItemStack result = holder.value().assemble(new SingleRecipeInput(items.getStackInSlot(0)));
            if (fits(result) && energy.getAmountAsInt() >= FE_PER_TICK) {
                energy.set(energy.getAmountAsInt() - FE_PER_TICK); running = true;
                if (++progress >= duration) {
                    items.extractItem(0, 1, false); ItemStack out = items.getStackInSlot(1);
                    if (out.isEmpty()) items.setStackInSlot(1, result.copy()); else { out.grow(result.getCount()); items.setStackInSlot(1, out); }
                    recipesUsed.merge(holder.id().identifier(), 1, Integer::sum); progress = 0;
                }
                setChanged();
            }
        }
        if (getBlockState().getValue(GrinderBlock.LIT) != running) level.setBlock(worldPosition, getBlockState().setValue(GrinderBlock.LIT, running), 3);
    }
    public void dropContents() { for (int i = 0; i < 2; i++) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(i)); }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) { super.preRemoveSideEffects(pos, state); dropContents(); }
    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output); items.save(output); output.putInt("energy", energy.getAmountAsInt()); output.putInt("progress", progress); output.putInt("duration", duration);
        if (activeRecipe != null) output.putString("recipe", activeRecipe.identifier().toString());
        output.store("recipesUsed", Codec.unboundedMap(Identifier.CODEC, Codec.INT), recipesUsed);
    }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input); items.load(input); energy.set(net.minecraft.util.Mth.clamp(input.getIntOr("energy", 0), 0, CAPACITY));
        progress = Math.max(0, input.getIntOr("progress", 0)); duration = Math.max(0, input.getIntOr("duration", 0));
        Identifier id = Identifier.tryParse(input.getStringOr("recipe", "")); activeRecipe = id == null ? null : ResourceKey.create(Registries.RECIPE, id);
        recipesUsed.clear(); input.read("recipesUsed", Codec.unboundedMap(Identifier.CODEC, Codec.INT)).ifPresent(recipesUsed::putAll);
    }
    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.grinder"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new GrinderMenu(id, inventory, this, data); }
}
