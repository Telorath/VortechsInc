package com.vortechsinc;

import com.mojang.authlib.GameProfile;
import com.vortechsinc.machine.MachiningTableEntity;
import com.vortechsinc.machine.MachiningTableMenu;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class MachiningTableGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 2);

    private static MachiningTableEntity table(GameTestHelper helper) {
        helper.setBlock(POS, VortechsInc.MACHINING_TABLE.get());
        return helper.getBlockEntity(POS, MachiningTableEntity.class);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "MachiningTest"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(POS)));
        return player;
    }

    private static void tick(GameTestHelper helper, MachiningTableEntity table, int count) {
        for (int i = 0; i < count; i++) {
            MachiningTableEntity.tick(helper.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    public static void allParts(GameTestHelper helper) {
        var table = table(helper);
        var player = player(helper);
        var menu = (MachiningTableMenu) table.createMenu(1, player.getInventory(), player);
        Item[] ingots = {Items.IRON_INGOT, Items.COPPER_INGOT, Items.GOLD_INGOT, VortechsInc.INGOT.get()};
        String[] materials = {"iron", "copper", "gold", "red_copper"};
        String[] shapes = {"coil", "gear", "plate", "rod"};
        for (int material = 0; material < materials.length; material++) {
            for (int choice = 0; choice < shapes.length; choice++) {
                menu.getSlot(0).set(new ItemStack(ingots[material], 2));
                menu.getSlot(1).set(ItemStack.EMPTY);
                GameTestSupport.seed(table.energy, 400);
                menu.broadcastChanges();

                var id = Identifier.fromNamespaceAndPath(VortechsInc.ID, materials[material] + "_" + shapes[choice]);
                helper.assertTrue(id.equals(BuiltInRegistries.ITEM.getKey(menu.choiceSlot(choice).getItem().getItem())),
                        "Expected preview for " + id);
                helper.assertTrue(menu.clickMenuButton(player, menu.buttonId(choice)), "Can queue " + id);
                tick(helper, table, 19);
                helper.assertTrue(menu.getSlot(1).getItem().isEmpty() && table.energy.getAmountAsInt() == 20,
                        "Takes 20 processing ticks at 20 FE per tick");
                tick(helper, table, 1);
                ItemStack output = menu.getSlot(1).getItem();
                helper.assertTrue(id.equals(BuiltInRegistries.ITEM.getKey(output.getItem())) && output.getCount() == 1,
                        "Produced one " + id);
                helper.assertTrue(menu.getSlot(0).getItem().getCount() == 1 && table.energy.getAmountAsInt() == 0,
                        "Consumes one ingot and 400 FE");
            }
        }
        helper.succeed();
    }

    public static void batchPersistenceAndStaleClick(GameTestHelper helper) {
        var table = table(helper);
        var player = player(helper);
        var menu = (MachiningTableMenu) table.createMenu(1, player.getInventory(), player);
        menu.getSlot(0).set(new ItemStack(Items.IRON_INGOT, 3));
        menu.broadcastChanges();
        int staleClick = menu.buttonId(0);
        menu.getSlot(0).set(new ItemStack(Items.COPPER_INGOT, 3));
        helper.assertTrue(!menu.clickMenuButton(player, staleClick), "Rejects selection from a stale recipe page");

        menu.getSlot(1).set(new ItemStack(Items.STONE));
        GameTestSupport.seed(table.energy, 1200);
        helper.assertTrue(!menu.clickMenuButton(player, menu.buttonId(0)), "Rejects a single operation with blocked output");
        tick(helper, table, 1);
        menu.broadcastChanges();
        helper.assertTrue(menu.remaining() == 0 && table.energy.getAmountAsInt() == 1200,
                "Blocked output leaves the queue empty and spends no FE");

        ItemStack coilStack = menu.choiceSlot(0).getItem();
        menu.getSlot(1).set(coilStack.copyWithCount(coilStack.getMaxStackSize() - 1));
        helper.assertTrue(menu.clickMenuButton(player, menu.buttonId(MachiningTableMenu.CHOICES_PER_PAGE)),
                "Accepts a batch with room for one part");
        menu.broadcastChanges();
        helper.assertTrue(menu.remaining() == 1, "Batch queues only what fits in the output slot");

        menu.getSlot(1).set(ItemStack.EMPTY);
        helper.assertTrue(menu.clickMenuButton(player, menu.buttonId(MachiningTableMenu.CHOICES_PER_PAGE)),
                "Expanding the batch uses the remaining input and keeps the existing operation");
        tick(helper, table, 25);

        var registries = helper.getLevel().registryAccess();
        var saved = table.saveWithoutMetadata(registries);
        var restored = new MachiningTableEntity(table.getBlockPos(), table.getBlockState());
        restored.loadWithComponents(GameTestSupport.valueInput(registries, saved));
        restored.setLevel(helper.getLevel());
        var restoredMenu = (MachiningTableMenu) restored.createMenu(2, player.getInventory(), player);
        restoredMenu.broadcastChanges();
        helper.assertTrue(restoredMenu.remaining() == 2 && restoredMenu.progress() == 5 && restoredMenu.energy() == 700,
                "Restores queue, partial progress, and FE before the level is attached");
        tick(helper, restored, 35);
        ItemStack output = restoredMenu.getSlot(1).getItem();
        var coil = Identifier.fromNamespaceAndPath(VortechsInc.ID, "copper_coil");
        helper.assertTrue(coil.equals(BuiltInRegistries.ITEM.getKey(output.getItem())) && output.getCount() == 3
                && restoredMenu.getSlot(0).getItem().isEmpty() && restored.energy.getAmountAsInt() == 0,
                "Finishes exactly the saved batch");
        helper.succeed();
    }
}
