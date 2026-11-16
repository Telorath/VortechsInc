package com.vortechsinc;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class GameTestSupport {
    private GameTestSupport() {}

    static int amount(EnergyHandler energy) {
        return energy == null ? 0 : energy.getAmountAsInt();
    }

    static void seed(EnergyHandler energy, int amount) {
        if (!(energy instanceof SimpleEnergyHandler simple)) {
            throw new IllegalArgumentException("Test energy handler does not support direct setup");
        }
        simple.set(amount);
    }

    static int receive(EnergyHandler energy, int amount, boolean simulate) {
        if (energy == null) return 0;
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = energy.insert(amount, transaction);
            if (!simulate) transaction.commit();
            return inserted;
        }
    }

    static int extract(EnergyHandler energy, int amount, boolean simulate) {
        if (energy == null) return 0;
        try (Transaction transaction = Transaction.openRoot()) {
            int extracted = energy.extract(amount, transaction);
            if (!simulate) transaction.commit();
            return extracted;
        }
    }

    static ItemStack insert(ResourceHandler<ItemResource> handler, int slot, ItemStack stack, boolean simulate) {
        if (handler == null || stack.isEmpty()) return stack;
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = handler.insert(slot, ItemResource.of(stack), stack.getCount(), transaction);
            if (!simulate) transaction.commit();
            return stack.copyWithCount(stack.getCount() - inserted);
        }
    }

    static ItemStack extract(ResourceHandler<ItemResource> handler, int slot, int amount, boolean simulate) {
        if (handler == null || amount <= 0) return ItemStack.EMPTY;
        ItemResource resource = handler.getResource(slot);
        if (resource.isEmpty()) return ItemStack.EMPTY;
        try (Transaction transaction = Transaction.openRoot()) {
            int extracted = handler.extract(slot, resource, amount, transaction);
            if (!simulate) transaction.commit();
            return resource.toStack(extracted);
        }
    }

    static ValueInput valueInput(HolderLookup.Provider registries, CompoundTag tag) {
        return TagValueInput.create(ProblemReporter.DISCARDING, registries, tag);
    }

    static ItemStack copy(ItemStack stack, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        var tag = ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).getOrThrow();
        return ItemStack.OPTIONAL_CODEC.parse(ops, tag).getOrThrow();
    }
}
