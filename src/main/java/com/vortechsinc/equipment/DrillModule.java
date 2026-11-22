package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.ItemInputRule;
import java.util.function.Supplier;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.ItemContainerContents;

enum DrillModule {
    MOTOR(0, () -> VortechsInc.BLUE_IRON_MOTOR.get()),
    HEAD(1, () -> VortechsInc.DIAMOND_DRILL_HEAD.get()),
    ARCANA(2, () -> VortechsInc.ARCANA_MODULE.get());

    private static final int SLOT_COUNT = 3;
    private final int componentSlot;
    private final Supplier<Item> item;
    final ItemInputRule inputRule;

    DrillModule(int componentSlot, Supplier<Item> item) {
        this.componentSlot = componentSlot;
        this.item = item;
        this.inputRule = new ItemInputRule(stack -> stack.is(item.get()));
    }

    private static ItemContainerContents contents(ItemInstance drill) {
        return drill.getOrDefault(VortechsInc.DRILL_MODULES.get(), ItemContainerContents.EMPTY);
    }

    ItemStackTemplate installedTemplate(ItemInstance drill) {
        ItemContainerContents contents = contents(drill);
        if (componentSlot >= contents.getSlots()) return null;
        return contents.getTemplateInSlot(componentSlot)
                .filter(template -> template.count() == 1 && template.typeHolder().value() == item.get())
                .orElse(null);
    }

    boolean isInstalled(ItemInstance drill) {
        return installedTemplate(drill) != null;
    }

    ItemStack installed(ItemInstance drill) {
        ItemStackTemplate template = installedTemplate(drill);
        return template == null ? ItemStack.EMPTY : template.create();
    }

    void install(ItemStack drill, ItemStack module) {
        var modules = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        contents(drill).copyInto(modules);
        modules.set(componentSlot, module);
        ItemContainerContents contents = ItemContainerContents.fromItems(modules);
        if (contents.getSlots() == 0) drill.remove(VortechsInc.DRILL_MODULES.get());
        else drill.set(VortechsInc.DRILL_MODULES.get(), contents);
    }
}
