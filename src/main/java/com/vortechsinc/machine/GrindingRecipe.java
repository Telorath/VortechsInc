package com.vortechsinc.machine;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vortechsinc.VortechsInc;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;
import java.util.List;

public final class GrindingRecipe extends SingleItemRecipe {
    public static final MapCodec<GrindingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(o -> o.commonInfo),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(GrindingRecipe::input),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(GrindingRecipe::result),
            com.mojang.serialization.Codec.INT.optionalFieldOf("processing_time", 100).forGetter(GrindingRecipe::processingTime)
    ).apply(instance, GrindingRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, GrindingRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, o -> o.commonInfo,
            Ingredient.CONTENTS_STREAM_CODEC, GrindingRecipe::input,
            ItemStackTemplate.STREAM_CODEC, GrindingRecipe::result,
            net.minecraft.network.codec.ByteBufCodecs.VAR_INT, GrindingRecipe::processingTime,
            GrindingRecipe::new);
    public static final RecipeSerializer<GrindingRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM_CODEC);

    private final int processingTime;

    public GrindingRecipe(Recipe.CommonInfo commonInfo, Ingredient ingredient, ItemStackTemplate result, int processingTime) {
        super(commonInfo, ingredient, result);
        this.processingTime = Math.max(1, processingTime);
    }
    public int processingTime() { return processingTime; }
    @Override public String group() { return ""; }
    @Override public net.minecraft.world.item.crafting.RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
    @Override public List<RecipeDisplay> display() {
        return List.of(new StonecutterRecipeDisplay(input().display(), new SlotDisplay.ItemStackSlotDisplay(result()),
                new SlotDisplay.ItemSlotDisplay(VortechsInc.GRINDER_ITEM.get())));
    }
    @Override public RecipeSerializer<GrindingRecipe> getSerializer() { return SERIALIZER; }
    @Override public RecipeType<GrindingRecipe> getType() { return VortechsInc.GRINDING_TYPE.get(); }
}
