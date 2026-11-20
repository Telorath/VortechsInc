package com.vortechsinc.machine;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.ItemInputRule;
import com.vortechsinc.transfer.LegacyInventory;
import com.vortechsinc.transfer.TrackedEnergyHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class CrucibleControllerEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 20_000;
    static final int RECEIVE_PER_TICK = 200;
    static final int FE_PER_TICK = 40;
    static final int FIRST_INPUT = 0;
    static final int SECOND_INPUT = 1;
    static final int OUTPUT = 2;
    static final int SLOT_COUNT = 3;
    static final int DATA_COUNT = 4;

    private enum Status { INCOMPLETE, AMBIGUOUS, IDLE, PROCESSING, OUTPUT_BLOCKED, NEEDS_POWER }

    final ItemInputRule inputRule = new ItemInputRule((world, stack) -> acceptsInput(world, stack));
    public final LegacyInventory items = new LegacyInventory(SLOT_COUNT,
            (slot, stack) -> slot == OUTPUT || slot < OUTPUT && inputRule.acceptsForStorage(stack, level),
            slot -> 64, this::setChanged);
    private final TrackedEnergyHandler energy = new TrackedEnergyHandler(CAPACITY, RECEIVE_PER_TICK, 0,
            RECEIVE_PER_TICK, 0, () -> level == null ? 0 : level.getGameTime(), this::setChanged);

    private ResourceKey<Recipe<?>> activeRecipe;
    private int progress;
    private int duration;
    private Status status = Status.INCOMPLETE;

    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> duration;
                case 2 -> energy.getAmountAsInt();
                case 3 -> status.ordinal();
                default -> 0;
            };
        }
        @Override public void set(int index, int value) {}
        @Override public int getCount() { return DATA_COUNT; }
    };

    public CrucibleControllerEntity(BlockPos pos, BlockState state) {
        super(VortechsInc.CRUCIBLE_CONTROLLER_ENTITY.get(), pos, state);
    }

    static boolean acceptsInput(Level level, ItemStack stack) {
        return level != null && !stack.isEmpty() && level.recipeAccess() instanceof net.minecraft.world.item.crafting.RecipeManager recipes
                && recipes.recipeMap().byType(VortechsInc.CRUCIBLE_TYPE.get()).stream()
                .anyMatch(holder -> holder.value().first().test(stack) || holder.value().second().test(stack));
    }

    private boolean acceptsInput(ItemStack stack) { return inputRule.accepts(level, stack); }

    int receiveEnergy(int amount, TransactionContext transaction) {
        return energy.insert(amount, transaction);
    }

    boolean hasOtherCenter(ServerLevel level, BlockPos center) {
        return findCenter(level, center) != null;
    }

    private BlockPos findCenter(ServerLevel level, BlockPos excluded) {
        for (BlockPos center : CrucibleStructure.around(worldPosition)) {
            if (!center.equals(excluded) && CrucibleStructure.controllerAt(level, center, worldPosition) == this) {
                return center.immutable();
            }
        }
        return null;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CrucibleControllerEntity entity) {
        if (level instanceof ServerLevel server) entity.process(server);
    }

    private void process(ServerLevel level) {
        BlockPos center = findCenter(level, null);
        if (center == null || hasOtherCenter(level, center)) {
            resetProgress();
            status = center == null ? Status.INCOMPLETE : Status.AMBIGUOUS;
            return;
        }

        var input = new CrucibleRecipe.Input(items.getItem(FIRST_INPUT), items.getItem(SECOND_INPUT));
        var match = level.recipeAccess().getRecipeFor(VortechsInc.CRUCIBLE_TYPE.get(), input, level);
        if (match.isEmpty()) {
            resetProgress();
            status = Status.IDLE;
            return;
        }

        var holder = match.get();
        if (!holder.id().equals(activeRecipe)) {
            progress = 0;
            activeRecipe = holder.id();
            setChanged();
        }
        duration = holder.value().processingTime();
        ItemStack result = holder.value().assemble(input);
        if (!fitsOutput(result)) {
            status = Status.OUTPUT_BLOCKED;
            return;
        }
        if (energy.getAmountAsInt() < FE_PER_TICK) {
            status = Status.NEEDS_POWER;
            return;
        }

        if (progress + 1 >= duration) {
            if (!finishRecipe(input, result)) {
                status = Status.OUTPUT_BLOCKED;
                return;
            }
            progress = 0;
        } else {
            progress++;
        }
        energy.set(energy.getAmountAsInt() - FE_PER_TICK);
        status = Status.PROCESSING;
        setChanged();
    }

    private boolean fitsOutput(ItemStack result) {
        ItemStack output = items.getItem(OUTPUT);
        return !result.isEmpty() && (output.isEmpty() || ItemStack.isSameItemSameComponents(output, result))
                && output.getCount() + result.getCount() <= Math.min(result.getMaxStackSize(), items.getSlotLimit(OUTPUT));
    }

    private boolean finishRecipe(CrucibleRecipe.Input input, ItemStack result) {
        try (Transaction transaction = Transaction.openRoot()) {
            if (items.extract(FIRST_INPUT, ItemResource.of(input.first()), 1, transaction) != 1
                    || items.extract(SECOND_INPUT, ItemResource.of(input.second()), 1, transaction) != 1
                    || items.insert(OUTPUT, ItemResource.of(result), result.getCount(), transaction) != result.getCount()) {
                return false;
            }
            transaction.commit();
            return true;
        }
    }

    private void resetProgress() {
        if (activeRecipe != null || progress != 0) {
            activeRecipe = null;
            progress = 0;
            setChanged();
        }
        duration = 0;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) Containers.dropContents(server, pos, items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.save(output);
        output.putInt("energy", energy.getAmountAsInt());
        output.putInt("progress", progress);
        if (activeRecipe != null) output.store("recipe", Recipe.KEY_CODEC, activeRecipe);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.load(input);
        energy.set(Math.clamp(input.getIntOr("energy", 0), 0, CAPACITY));
        activeRecipe = input.read("recipe", Recipe.KEY_CODEC).orElse(null);
        progress = activeRecipe == null ? 0
                : Math.clamp(input.getIntOr("progress", 0), 0, CrucibleRecipe.MAX_PROCESSING_TIME - 1);
    }

    @Override public Component getDisplayName() { return Component.translatable("block.vortechsinc.crucible_controller"); }

    @Override
    public CrucibleMenu createMenu(int id, Inventory inventory, Player player) {
        return new CrucibleMenu(id, inventory, this, data);
    }
}
