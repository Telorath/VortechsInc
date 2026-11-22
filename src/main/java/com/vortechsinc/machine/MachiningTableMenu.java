package com.vortechsinc.machine;

import com.vortechsinc.VortechsInc;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import com.vortechsinc.transfer.ItemInputRule;
import com.vortechsinc.transfer.MenuSlotTransfers;
import com.vortechsinc.transfer.ValidatedItemSlot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MachiningTableMenu extends AbstractContainerMenu {
    private static final Logger LOGGER = LoggerFactory.getLogger("VortechsInc/MachiningTable");
    public static final int CHOICES_PER_PAGE = 4;
    public static final int PREVIOUS_PAGE = 8;
    public static final int NEXT_PAGE = 9;
    private static final int FIRST_CHOICE = 2;
    private static final int FIRST_PLAYER_SLOT = FIRST_CHOICE + CHOICES_PER_PAGE;
    private static final int FIRST_HOTBAR_SLOT = FIRST_PLAYER_SLOT + 27;
    private static final int END_PLAYER_SLOTS = FIRST_HOTBAR_SLOT + 9;
    private static final int ENERGY = 0, PROGRESS = 1, DURATION = 2, REMAINING = 3, STATUS = 4,
            PAGE_FLAGS = 5, VERSION_LOW = 6, VERSION_HIGH = 7;

    private final BlockPos pos;
    private final MachiningTableEntity table;
    private final SimpleContainerData data = new SimpleContainerData(8);
    private final SimpleContainer previews = new SimpleContainer(CHOICES_PER_PAGE);
    private List<RecipeHolder<MachiningRecipe>> choices = List.of();
    private int page;
    private int version;

    public MachiningTableMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, pos, null);
    }

    MachiningTableMenu(int id, Inventory inventory, MachiningTableEntity table) {
        this(id, inventory, table.getBlockPos(), table);
    }

    private MachiningTableMenu(int id, Inventory inventory, BlockPos pos, MachiningTableEntity table) {
        super(VortechsInc.MACHINING_TABLE_MENU.get(), id);
        this.pos = pos;
        this.table = table;
        var items = table == null ? new SimpleContainer(2) : table.items;
        ItemInputRule inputRule = new ItemInputRule(
                (world, stack) -> MachiningTableEntity.acceptsInput(world, stack));
        addSlot(inputRule.createSlot(items, MachiningTableEntity.INPUT, 22, 34, inventory.player.level()));
        addSlot(ValidatedItemSlot.output(items, MachiningTableEntity.OUTPUT, 138, 34));
        for (int i = 0; i < CHOICES_PER_PAGE; i++) {
            addSlot(new Slot(previews, i, 53 + i * 18, 34) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 111 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 169));
        }
        addDataSlots(data);
    }

    public Slot choiceSlot(int index) { return getSlot(FIRST_CHOICE + index); }
    public boolean hasChoices() { return choiceSlot(0).hasItem(); }
    public int energy() { return data.get(ENERGY); }
    public int progress() { return data.get(PROGRESS); }
    public int duration() { return data.get(DURATION); }
    public int remaining() { return data.get(REMAINING); }
    public int status() { return data.get(STATUS); }
    public boolean hasPreviousPage() { return (data.get(PAGE_FLAGS) & 1) != 0; }
    public boolean hasNextPage() { return (data.get(PAGE_FLAGS) & 2) != 0; }

    public int buttonId(int action) {
        int syncedVersion = (data.get(VERSION_HIGH) << 16) | (data.get(VERSION_LOW) & 0xffff);
        return (syncedVersion << 4) | action;
    }

    @Override
    public boolean stillValid(Player player) {
        var entity = player.level().getBlockEntity(pos);
        return entity instanceof MachiningTableEntity && (table == null || entity == table) && !entity.isRemoved()
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override
    public void sendAllDataToRemote() {
        refresh();
        super.sendAllDataToRemote();
    }

    private void refresh() {
        if (table == null) return;
        var current = table.choices();
        if (!choices.equals(current)) {
            choices = current;
            page = 0;
            refreshPage();
        }
        data.set(ENERGY, table.energy.getAmountAsInt());
        data.set(PROGRESS, table.progress());
        data.set(DURATION, table.duration());
        data.set(REMAINING, table.remaining());
        data.set(STATUS, table.status());
    }

    private void refreshPage() {
        var input = new SingleRecipeInput(table.items.getItem(MachiningTableEntity.INPUT));
        for (int i = 0; i < CHOICES_PER_PAGE; i++) {
            int index = page * CHOICES_PER_PAGE + i;
            previews.setItem(i, index < choices.size() ? choices.get(index).value().assemble(input) : ItemStack.EMPTY);
        }
        int pageFlags = (page > 0 ? 1 : 0) | ((page + 1) * CHOICES_PER_PAGE < choices.size() ? 2 : 0);
        data.set(PAGE_FLAGS, pageFlags);
        // The version binds each button click to the recipe page the player actually saw.
        version = (version + 1) & 0x07ff_ffff;
        data.set(VERSION_LOW, version & 0xffff);
        data.set(VERSION_HIGH, version >>> 16);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        int requestedVersion = buttonId >>> 4;
        int action = buttonId & 15;
        if (table == null || player.isSpectator() || !stillValid(player)) {
            return false;
        }
        refresh();
        if (requestedVersion != version) {
            LOGGER.warn("Rejected stale machining table click: player={}, requestedVersion={}, currentVersion={}, action={}, pos={}",
                    player.getName().getString(), requestedVersion, version, action, pos);
            super.broadcastChanges();
            return false;
        }
        if (action == PREVIOUS_PAGE && hasPreviousPage()) {
            page--;
        } else if (action == NEXT_PAGE && hasNextPage()) {
            page++;
        } else {
            if (action >= PREVIOUS_PAGE) {
                LOGGER.warn("Rejected invalid machining table action: player={}, action={}, pos={}",
                        player.getName().getString(), action, pos);
                return false;
            }
            int index = page * CHOICES_PER_PAGE + action % CHOICES_PER_PAGE;
            if (index >= choices.size()) {
                LOGGER.warn("Rejected machining table selection with no recipe: player={}, action={}, page={}, choiceCount={}, pos={}",
                        player.getName().getString(), action, page, choices.size(), pos);
                return false;
            }
            var selected = choices.get(index);
            boolean batch = action >= CHOICES_PER_PAGE;
            return table.enqueue(selected, batch);
        }
        refreshPage();
        return true;
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (slot < FIRST_CHOICE || slot >= FIRST_PLAYER_SLOT) super.clicked(slot, button, input, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < FIRST_CHOICE) {
            if (!moveItemStackTo(stack, FIRST_PLAYER_SLOT, END_PLAYER_SLOTS, true)) return ItemStack.EMPTY;
        } else if (!getSlot(0).mayPlace(stack) || !moveItemStackTo(stack, 0, 1, false)) {
            if (index < FIRST_HOTBAR_SLOT) {
                if (!moveItemStackTo(stack, FIRST_HOTBAR_SLOT, END_PLAYER_SLOTS, false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, FIRST_PLAYER_SLOT, FIRST_HOTBAR_SLOT, false)) {
                return ItemStack.EMPTY;
            }
        }
        MenuSlotTransfers.writeRemainder(slot, stack);
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }
}
