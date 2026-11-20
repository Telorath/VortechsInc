package com.vortechsinc.machine;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.TrackedEnergyHandler;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MachiningTableEntity extends BlockEntity implements MenuProvider {
    private static final Logger LOGGER = LoggerFactory.getLogger("VortechsInc/MachiningTable");
    public static final int CAPACITY = 20_000;
    private static final int FE_PER_TICK = 20;
    static final int INPUT = 0;
    static final int OUTPUT = 1;

    final SimpleContainer items = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            MachiningTableEntity.this.setChanged();
        }
    };
    public final TrackedEnergyHandler energy = new TrackedEnergyHandler(CAPACITY, 200, 0, 200, 0,
            () -> level == null ? 0 : level.getGameTime(), this::setChanged);

    private Job job;
    private int remaining;
    private int progress;

    private record Job(ResourceKey<Recipe<?>> recipe, ItemStack input, ItemStack output, int duration) {}

    public MachiningTableEntity(BlockPos pos, BlockState state) {
        super(VortechsInc.MACHINING_TABLE_ENTITY.get(), pos, state);
    }

    static boolean acceptsInput(Level level, ItemStack stack) {
        return level instanceof ServerLevel server && !stack.isEmpty()
                && server.recipeAccess().recipeMap().byType(VortechsInc.MACHINING_TYPE.get()).stream()
                        .anyMatch(holder -> holder.value().input().test(stack));
    }

    boolean acceptsInput(ItemStack stack) { return acceptsInput(level, stack); }

    List<RecipeHolder<MachiningRecipe>> choices() {
        if (!(level instanceof ServerLevel server)) return List.of();
        var input = recipeInput();
        return server.recipeAccess().recipeMap()
                .getRecipesFor(VortechsInc.MACHINING_TYPE.get(), input, server)
                .filter(holder -> canProduce(holder.value().assemble(input), server))
                .sorted(Comparator.comparing(holder -> holder.id().identifier().toString()))
                .toList();
    }

    private SingleRecipeInput recipeInput() {
        return new SingleRecipeInput(items.getItem(INPUT));
    }

    boolean enqueue(RecipeHolder<MachiningRecipe> holder, boolean batch) {
        if (!(level instanceof ServerLevel server)) {
            LOGGER.warn("Cannot queue machining recipe {}: table has no server level, pos={}", holder.id(), worldPosition);
            return false;
        }
        var input = recipeInput();
        var recipe = holder.value();
        if (!recipe.matches(input, server)) {
            LOGGER.info("Cannot queue machining recipe {}: input does not match; input={}, requiredCount={}, pos={}",
                    holder.id(), input.item(), recipe.inputCount(), worldPosition);
            return false;
        }
        ItemStack result = recipe.assemble(input);
        if (!canProduce(result, server)) {
            LOGGER.info("Cannot queue machining recipe {}: result is empty, oversized, or feature-disabled; result={}, pos={}",
                    holder.id(), result, worldPosition);
            return false;
        }

        if (job != null && !validJob(server)) {
            LOGGER.warn("Clearing invalid machining job {} before selecting {}; input={}, remaining={}, pos={}",
                    job.recipe(), holder.id(), items.getItem(INPUT), remaining, worldPosition);
            clearJob();
        }
        if (job != null && !job.recipe().equals(holder.id())) {
            LOGGER.info("Cannot queue machining recipe {}: different job {} is already queued; remaining={}, pos={}",
                    holder.id(), job.recipe(), remaining, worldPosition);
            return false;
        }

        int maxOperations = input.item().getCount() / recipe.inputCount();
        // Each queued operation must have room in the output slot. Otherwise later
        // output changes could strand work that was accepted while the slot was blocked.
        int outputCapacity = outputSpace(result) / result.getCount();
        int additional = batch
                ? Math.min(maxOperations, outputCapacity) - remaining
                : Math.min(1, Math.min(maxOperations, outputCapacity) - remaining);
        if (additional <= 0) {
            LOGGER.info("Cannot queue machining recipe {}: no additional operations available; batch={}, inputCount={}, inputPerOperation={}, remaining={}, outputSpace={}, outputLimit={}, pos={}",
                    holder.id(), batch, input.item().getCount(), recipe.inputCount(), remaining,
                    outputSpace(result), outputLimit(result), worldPosition);
            return false;
        }

        if (job == null) {
            job = new Job(holder.id(), input.item().copyWithCount(recipe.inputCount()), result, recipe.processingTime());
        }
        remaining += additional;
        setChanged();
        LOGGER.info("Queued machining recipe {}: added={}, batch={}, remaining={}, input={}, output={}, energy={}, pos={}",
                holder.id(), additional, batch, remaining, items.getItem(INPUT), items.getItem(OUTPUT),
                energy.getAmountAsInt(), worldPosition);
        return true;
    }

    private boolean canProduce(ItemStack result, ServerLevel server) {
        return !result.isEmpty() && result.getCount() <= outputLimit(result) && result.isItemEnabled(server.enabledFeatures());
    }

    private int outputLimit(ItemStack result) {
        return items.getMaxStackSize(result);
    }

    private int outputSpace(ItemStack result) {
        ItemStack output = items.getItem(OUTPUT);
        return output.isEmpty() || ItemStack.isSameItemSameComponents(output, result)
                ? outputLimit(result) - output.getCount() : 0;
    }

    private boolean validJob(ServerLevel level) {
        var holder = level.recipeAccess().byKey(job.recipe()).orElse(null);
        if (holder == null || !(holder.value() instanceof MachiningRecipe recipe)) return false;

        var input = recipeInput();
        return recipe.matches(input, level)
                && (long) remaining * job.input().getCount() <= input.item().getCount()
                && ItemStack.isSameItemSameComponents(job.input(), input.item())
                && job.input().getCount() == recipe.inputCount()
                && job.duration() == recipe.processingTime()
                && job.output().isItemEnabled(level.enabledFeatures())
                && ItemStack.matches(job.output(), recipe.assemble(input));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MachiningTableEntity entity) {
        if (level instanceof ServerLevel server) entity.process(server);
    }

    private void process(ServerLevel server) {
        if (job == null) return;
        if (!validJob(server)) {
            LOGGER.warn("Cancelling invalid machining job {}: input={}, remaining={}, progress={}, pos={}",
                    job.recipe(), items.getItem(INPUT), remaining, progress, worldPosition);
            clearJob();
            return;
        }
        ItemStack result = job.output();
        if (outputSpace(result) < result.getCount() || energy.getAmountAsInt() < FE_PER_TICK) return;

        energy.set(energy.getAmountAsInt() - FE_PER_TICK);
        if (++progress >= job.duration()) {
            items.removeItem(INPUT, job.input().getCount());
            ItemStack output = items.getItem(OUTPUT);
            items.setItem(OUTPUT, result.copyWithCount(output.getCount() + result.getCount()));
            LOGGER.info("Completed machining operation {}: produced={}, inputRemaining={}, queuedRemaining={}, energy={}, pos={}",
                    job.recipe(), result, items.getItem(INPUT), remaining - 1, energy.getAmountAsInt(), worldPosition);
            progress = 0;
            if (--remaining == 0) clearJob();
        }
        setChanged();
    }

    private void clearJob() {
        job = null;
        remaining = 0;
        progress = 0;
        setChanged();
    }

    int progress() { return progress; }
    int duration() { return job == null ? 0 : job.duration(); }
    int remaining() { return remaining; }

    int status() {
        if (job == null) return 0;
        if (outputSpace(job.output()) < job.output().getCount()) return 2;
        return energy.getAmountAsInt() < FE_PER_TICK ? 3 : 1;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) Containers.dropContents(server, pos, items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items.getItems());
        output.putInt("energy", energy.getAmountAsInt());
        if (job == null) return;
        output.putString("recipe", job.recipe().identifier().toString());
        output.store("job_input", ItemStack.CODEC, job.input());
        output.store("job_output", ItemStack.CODEC, job.output());
        output.putInt("duration", job.duration());
        output.putInt("progress", progress);
        output.putInt("remaining", remaining);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clearContent();
        ContainerHelper.loadAllItems(input, items.getItems());
        energy.set(Math.clamp(input.getIntOr("energy", 0), 0, CAPACITY));

        job = null;
        remaining = 0;
        progress = 0;
        Identifier id = Identifier.tryParse(input.getStringOr("recipe", ""));
        ItemStack jobInput = input.read("job_input", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        ItemStack jobOutput = input.read("job_output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        int savedDuration = input.getIntOr("duration", 0);
        int savedRemaining = input.getIntOr("remaining", 0);
        if (id == null || jobInput.isEmpty() || jobOutput.isEmpty() || savedDuration <= 0
                || savedRemaining <= 0 || savedRemaining > outputLimit(jobOutput) / jobOutput.getCount()) return;
        job = new Job(ResourceKey.create(Registries.RECIPE, id), jobInput, jobOutput, savedDuration);
        remaining = savedRemaining;
        progress = Math.clamp(input.getIntOr("progress", 0), 0, savedDuration - 1);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.vortechsinc.machining_table");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachiningTableMenu(id, inventory, this);
    }
}
