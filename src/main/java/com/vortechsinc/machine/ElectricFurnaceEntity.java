package com.vortechsinc.machine;

import com.mojang.serialization.Codec;
import com.vortechsinc.VortechsInc;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import com.vortechsinc.transfer.LegacyInventory;
import com.vortechsinc.transfer.ItemInputRule;
import com.vortechsinc.transfer.SidedInventoryHandler;
import com.vortechsinc.transfer.TrackedEnergyHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import java.util.*;

public final class ElectricFurnaceEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 20_000, FE_PER_TICK = 20;
    private int progress, duration;
    private ResourceKey<Recipe<?>> activeRecipe;
    private final Map<Identifier, Integer> recipesUsed = new HashMap<>();
    public final ItemInputRule smeltInput = new ItemInputRule((world, stack) -> canSmelt(world, stack));
    public final LegacyInventory items = new LegacyInventory(2,
            (slot, stack) -> slot == 0 ? smeltInput.acceptsForStorage(stack, level) : slot == 1,
            slot -> 64, this::setChanged);
    public final TrackedEnergyHandler energy = new TrackedEnergyHandler(CAPACITY, 200, 0, 200, 0,
            () -> level == null ? 0 : level.getGameTime(), this::setChanged);
    private final ResourceHandler<ItemResource> input = new SidedInventoryHandler<>(items, 0, 1, true, false);
    private final ResourceHandler<ItemResource> output = new SidedInventoryHandler<>(items, 1, 2, false, true);
    public final ContainerData data = new ContainerData() {
        public int get(int index) { return switch(index) {
            case 0 -> progress; case 1 -> duration; case 2 -> energy.getAmountAsInt(); case 3 -> status(); default -> 0;
        }; }
        public void set(int index, int value) {}
        public int getCount() { return 4; }
    };
    public ElectricFurnaceEntity(BlockPos pos, BlockState state) { super(VortechsInc.FURNACE_ENTITY.get(), pos, state); }
    public ResourceHandler<ItemResource> automation(Direction side) { return side == Direction.DOWN ? output : input; }
    public boolean canSmelt(ItemStack stack) { return canSmelt(level, stack); }
    static boolean canSmelt(Level level, ItemStack stack) {
        return level != null && !stack.isEmpty() && level.recipeAccess() instanceof RecipeManager recipes
                && recipes.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level).isPresent();
    }
    private Optional<RecipeHolder<SmeltingRecipe>> recipe() {
        if (!(level instanceof ServerLevel server)) return Optional.empty();
        return server.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(items.getStackInSlot(0)), server);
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
        if (!fits(recipe.get().value().assemble(new SingleRecipeInput(items.getStackInSlot(0))))) return 2;
        return energy.getAmountAsInt() < FE_PER_TICK ? 3 : 1;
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
            duration = Math.max(1, (int) (holder.value().cookingTime() * 0.8));
            ItemStack result = holder.value().assemble(new SingleRecipeInput(items.getStackInSlot(0)));
            if (fits(result) && energy.getAmountAsInt() >= FE_PER_TICK) {
                energy.set(energy.getAmountAsInt() - FE_PER_TICK);
                running = true;
                if (++progress >= duration) {
                    items.extractItem(0, 1, false);
                    ItemStack out = items.getStackInSlot(1);
                    if (out.isEmpty()) items.setStackInSlot(1, result.copy()); else { out.grow(result.getCount()); items.setStackInSlot(1, out); }
                    recipesUsed.merge(holder.id().identifier(), 1, Integer::sum);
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
        recipesUsed.forEach((id, count) -> server.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, id)).ifPresent(holder -> {
            if (holder.value() instanceof AbstractCookingRecipe cooking) {
                float total = count * cooking.experience();
                int xp = Mth.floor(total);
                if (server.getRandom().nextFloat() < total - xp) xp++;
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
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        dropContentsAndExperience();
    }
    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.save(output); output.putInt("energy", energy.getAmountAsInt());
        output.putInt("progress", progress); output.putInt("duration", duration);
        if (activeRecipe != null) output.putString("recipe", activeRecipe.identifier().toString());
        output.store("recipesUsed", Codec.unboundedMap(Identifier.CODEC, Codec.INT), recipesUsed);
    }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.load(input);
        energy.set(Mth.clamp(input.getIntOr("energy", 0), 0, CAPACITY));
        progress = Math.max(0, input.getIntOr("progress", 0)); duration = Math.max(0, input.getIntOr("duration", 0));
        Identifier recipeId = Identifier.tryParse(input.getStringOr("recipe", ""));
        activeRecipe = recipeId == null ? null : ResourceKey.create(Registries.RECIPE, recipeId);
        recipesUsed.clear();
        input.read("recipesUsed", Codec.unboundedMap(Identifier.CODEC, Codec.INT)).ifPresent(recipesUsed::putAll);
    }
    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.electric_furnace"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new ElectricFurnaceMenu(id, inventory, this, data); }
}


