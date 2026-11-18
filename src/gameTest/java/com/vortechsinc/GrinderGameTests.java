package com.vortechsinc;

import com.mojang.authlib.GameProfile;
import com.vortechsinc.machine.GrinderEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class GrinderGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 2);
    private static GrinderEntity grinder(GameTestHelper h) {
        h.setBlock(POS, VortechsInc.GRINDER.get());
        return h.getBlockEntity(POS, GrinderEntity.class);
    }
    private static void ticks(GameTestHelper h, GrinderEntity g, int count) {
        for (int i=0;i<count;i++) GrinderEntity.tick(h.getLevel(), g.getBlockPos(), g.getBlockState(), g);
    }

    public static void recipesAndProcessing(GameTestHelper h) {
        var recipes=h.getLevel().recipeAccess();
        assertGrinding(h, Items.RAW_IRON, VortechsInc.IRON_DUST.get(), 2);
        assertGrinding(h, Items.IRON_ORE, VortechsInc.IRON_DUST.get(), 2);
        assertGrinding(h, Items.DEEPSLATE_IRON_ORE, VortechsInc.IRON_DUST.get(), 2);
        assertGrinding(h, Items.RAW_GOLD, VortechsInc.GOLD_DUST.get(), 2);
        assertGrinding(h, Items.GOLD_ORE, VortechsInc.GOLD_DUST.get(), 2);
        assertGrinding(h, Items.RAW_COPPER, VortechsInc.COPPER_DUST.get(), 2);
        assertGrinding(h, Items.COPPER_ORE, VortechsInc.COPPER_DUST.get(), 2);
        assertGrinding(h, VortechsInc.INGOT.get(), VortechsInc.RED_COPPER_DUST.get(), 1);
        assertGrinding(h, VortechsInc.BLEND.get(), VortechsInc.RED_COPPER_DUST.get(), 1);
        var iron=recipes.getRecipeFor(VortechsInc.GRINDING_TYPE.get(),new SingleRecipeInput(new ItemStack(Items.RAW_IRON)),h.getLevel()).orElseThrow();
        h.assertTrue(iron.value().display().size()==1
                && iron.value().display().getFirst() instanceof net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay,
                "Grinding recipe exposes a registered recipe viewer display");
        var g=grinder(h); GameTestSupport.seed(g.energy,2000); g.items.setStackInSlot(0,new ItemStack(Items.RAW_IRON,2)); ticks(h,g,99);
        h.assertTrue(g.items.getStackInSlot(1).isEmpty() && GameTestSupport.amount(g.energy)==20,"No early output; consumes 20 FE/tick");
        ticks(h,g,1); h.assertTrue(g.items.getStackInSlot(1).is(VortechsInc.IRON_DUST.get()) && g.items.getStackInSlot(1).getCount()==2,"Produces dust at recipe completion");
        h.assertTrue(g.items.getStackInSlot(0).getCount()==1 && GameTestSupport.amount(g.energy)==0,"Consumes one input and exact energy");
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "GrinderMenuTest"));
        var inventory = player.getInventory();
        inventory.setItem(9, new ItemStack(Items.RAW_IRON, 64));
        var menu = g.createMenu(1, inventory, player);
        menu.quickMoveStack(player, 2);
        h.assertTrue(g.items.getStackInSlot(0).getCount() == 64 && inventory.getItem(9).getCount() == 1,
                "Shift-clicking into an existing input stack preserves all items");
        h.succeed();
    }

    private static void assertGrinding(GameTestHelper h, net.minecraft.world.item.Item input, net.minecraft.world.item.Item output, int count) {
        var stack=new ItemStack(input);
        var match=h.getLevel().recipeAccess().getRecipeFor(VortechsInc.GRINDING_TYPE.get(),new SingleRecipeInput(stack),h.getLevel()).orElseThrow();
        var result=match.value().assemble(new SingleRecipeInput(stack));
        h.assertTrue(result.is(output) && result.getCount()==count,"Grinding recipe for "+input);
    }

    public static void pausesAndAutomation(GameTestHelper h) {
        var g=grinder(h); g.items.setStackInSlot(0,new ItemStack(Items.RAW_COPPER));
        GameTestSupport.seed(g.energy,19); ticks(h,g,1); h.assertTrue(GameTestSupport.amount(g.energy)==19 && g.data.get(0)==0,"Insufficient power does not consume FE");
        GameTestSupport.seed(g.energy,200); g.items.setStackInSlot(1,new ItemStack(Items.STONE)); ticks(h,g,3);
        h.assertTrue(g.data.get(0)==0 && GameTestSupport.amount(g.energy)==200,"Incompatible output blocks without spending power");
        g.items.setStackInSlot(1,ItemStack.EMPTY);
        var top=h.getLevel().getCapability(Capabilities.Item.BLOCK,g.getBlockPos(),Direction.UP);
        h.assertTrue(!GameTestSupport.insert(top,0,new ItemStack(Items.RAW_IRON),true).isEmpty() && g.items.getStackInSlot(0).is(Items.RAW_COPPER),"Top insertion simulation is read only");
        h.assertTrue(GameTestSupport.extract(top,0,1,false).isEmpty(),"Input cannot be extracted by automation");
        var bottom=h.getLevel().getCapability(Capabilities.Item.BLOCK,g.getBlockPos(),Direction.DOWN);
        h.assertTrue(!GameTestSupport.insert(bottom,0,new ItemStack(Items.RAW_IRON),false).isEmpty(),"Bottom rejects insertion");
        h.succeed();
    }

    public static void persistenceAndHoppers(GameTestHelper h) {
        var g=grinder(h); GameTestSupport.seed(g.energy,3000); g.items.setStackInSlot(0,new ItemStack(Items.RAW_GOLD,2)); ticks(h,g,125);
        var tag=g.saveWithoutMetadata(h.getLevel().registryAccess()); var restored=new GrinderEntity(g.getBlockPos(),g.getBlockState());
        restored.loadWithComponents(GameTestSupport.valueInput(h.getLevel().registryAccess(),tag));
        restored.setLevel(h.getLevel());
        h.assertTrue(GameTestSupport.amount(restored.energy)==500 && restored.data.get(0)==25,"Energy and partial progress survive save/load");
        ticks(h,restored,75); h.assertTrue(restored.items.getStackInSlot(1).is(VortechsInc.GOLD_DUST.get()) && restored.items.getStackInSlot(1).getCount()==2,"Resumes and completes after load");
        g.items.setStackInSlot(0,ItemStack.EMPTY); g.items.setStackInSlot(1,ItemStack.EMPTY); GameTestSupport.seed(g.energy,5000);
        h.setBlock(POS.above(),Blocks.HOPPER); HopperBlockEntity input=h.getBlockEntity(POS.above(),HopperBlockEntity.class); input.setItem(0,new ItemStack(Items.RAW_IRON));
        h.setBlock(POS.below(),Blocks.HOPPER);
        h.succeedWhen(()->h.assertTrue(h.getBlockEntity(POS.below(),HopperBlockEntity.class).getItem(0).is(VortechsInc.IRON_DUST.get()),"Hoppers automate grinder input and output"));
    }
}
