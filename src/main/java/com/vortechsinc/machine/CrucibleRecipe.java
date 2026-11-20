package com.vortechsinc.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vortechsinc.VortechsInc;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

public record CrucibleRecipe(Recipe.CommonInfo commonInfo, Ingredient first, Ingredient second,
                             ItemStackTemplate result, int processingTime) implements Recipe<CrucibleRecipe.Input> {
    static final int MAX_PROCESSING_TIME = 30_000;

    private static final MapCodec<CrucibleRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(CrucibleRecipe::commonInfo),
            Ingredient.CODEC.fieldOf("first").forGetter(CrucibleRecipe::first),
            Ingredient.CODEC.fieldOf("second").forGetter(CrucibleRecipe::second),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(CrucibleRecipe::result),
            Codec.intRange(1, MAX_PROCESSING_TIME).fieldOf("processing_time").forGetter(CrucibleRecipe::processingTime)
    ).apply(instance, CrucibleRecipe::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, CrucibleRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, CrucibleRecipe::commonInfo,
            Ingredient.CONTENTS_STREAM_CODEC, CrucibleRecipe::first,
            Ingredient.CONTENTS_STREAM_CODEC, CrucibleRecipe::second,
            ItemStackTemplate.STREAM_CODEC, CrucibleRecipe::result,
            ByteBufCodecs.VAR_INT, CrucibleRecipe::processingTime,
            CrucibleRecipe::new);

    public static final RecipeSerializer<CrucibleRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM_CODEC);

    public record Input(ItemStack first, ItemStack second) implements RecipeInput {
        @Override public int size() { return 2; }
        @Override public ItemStack getItem(int index) {
            return switch (index) {
                case 0 -> first;
                case 1 -> second;
                default -> throw new IndexOutOfBoundsException(index);
            };
        }
    }

    @Override
    public boolean matches(Input input, Level level) {
        if (input.first().isEmpty() || input.second().isEmpty()) return false;
        return (first.test(input.first()) && second.test(input.second()))
                || (first.test(input.second()) && second.test(input.first()));
    }

    @Override public ItemStack assemble(Input input) { return result.create(); }
    @Override public boolean isSpecial() { return true; }
    @Override public boolean showNotification() { return commonInfo.showNotification(); }
    @Override public String group() { return ""; }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
    @Override public RecipeSerializer<CrucibleRecipe> getSerializer() { return VortechsInc.CRUCIBLE_SERIALIZER.get(); }
    @Override public RecipeType<CrucibleRecipe> getType() { return VortechsInc.CRUCIBLE_TYPE.get(); }

    @Override
    public List<RecipeDisplay> display() {
        return List.of(new ShapelessCraftingRecipeDisplay(List.of(first.display(), second.display()),
                new SlotDisplay.ItemStackSlotDisplay(result),
                new SlotDisplay.ItemSlotDisplay(VortechsInc.CRUCIBLE_CONTROLLER_ITEM.get())));
    }
}
