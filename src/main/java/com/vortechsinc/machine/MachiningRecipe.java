package com.vortechsinc.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vortechsinc.VortechsInc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

public final class MachiningRecipe extends SingleItemRecipe {
    private static final int MAX_PROCESSING_TIME = 30_000;
    private static final MapCodec<MachiningRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(MachiningRecipe::input),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(MachiningRecipe::result),
            Codec.intRange(1, 64).fieldOf("input_count").forGetter(MachiningRecipe::inputCount),
            Codec.intRange(1, MAX_PROCESSING_TIME).fieldOf("processing_time").forGetter(MachiningRecipe::processingTime)
    ).apply(instance, MachiningRecipe::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, MachiningRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
            Ingredient.CONTENTS_STREAM_CODEC, MachiningRecipe::input,
            ItemStackTemplate.STREAM_CODEC, MachiningRecipe::result,
            ByteBufCodecs.VAR_INT, MachiningRecipe::inputCount,
            ByteBufCodecs.VAR_INT, MachiningRecipe::processingTime,
            MachiningRecipe::new);

    public static final RecipeSerializer<MachiningRecipe> SERIALIZER = new RecipeSerializer<>(
            CODEC, STREAM_CODEC);

    private final int inputCount;
    private final int processingTime;

    public MachiningRecipe(Recipe.CommonInfo commonInfo, Ingredient ingredient, ItemStackTemplate result,
                           int inputCount, int processingTime) {
        super(commonInfo, ingredient, result);
        this.inputCount = inputCount;
        this.processingTime = processingTime;
    }

    public int inputCount() { return inputCount; }
    public int processingTime() { return processingTime; }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return input.item().getCount() >= inputCount && super.matches(input, level);
    }

    @Override public boolean isSpecial() { return true; }
    @Override public String group() { return ""; }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
    @Override public RecipeSerializer<MachiningRecipe> getSerializer() { return SERIALIZER; }
    @Override public RecipeType<MachiningRecipe> getType() { return VortechsInc.MACHINING_TYPE.get(); }
}
