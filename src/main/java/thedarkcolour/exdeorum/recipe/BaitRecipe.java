/*
 * Ex Deorum
 * Copyright (c) 2024 thedarkcolour
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package thedarkcolour.exdeorum.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import thedarkcolour.exdeorum.registry.ERecipeSerializers;
import thedarkcolour.exdeorum.registry.ERecipeTypes;

import java.util.Optional;

/**
 * Describes what a placed bait attracts.
 *
 * @param bait          The bait item (its block is what gets placed in the world)
 * @param entity        The entity spawned once the bait is triggered
 * @param environment   If present, the block below the bait must match this predicate
 * @param requiresWater Whether the bait only works when placed underwater (waterlogged)
 */
public record BaitRecipe(Item bait, EntityType<?> entity, Optional<BlockPredicate> environment, boolean requiresWater) implements Recipe<RecipeInput> {
    public static final MapCodec<BaitRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("bait").forGetter(BaitRecipe::bait),
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entity").forGetter(BaitRecipe::entity),
            BlockPredicate.CODEC.optionalFieldOf("environment").forGetter(BaitRecipe::environment),
            Codec.BOOL.optionalFieldOf("requires_water", false).forGetter(BaitRecipe::requiresWater)
    ).apply(instance, BaitRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, BaitRecipe> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.registry(Registries.ITEM), BaitRecipe::bait,
            ByteBufCodecs.registry(Registries.ENTITY_TYPE), BaitRecipe::entity,
            ByteBufCodecs.optional(BlockPredicate.STREAM_CODEC), BaitRecipe::environment,
            ByteBufCodecs.BOOL, BaitRecipe::requiresWater,
            BaitRecipe::new
    );

    /**
     * @param below The block state below the bait
     * @return Whether the block below satisfies this recipe's environment
     */
    public boolean isValidEnvironment(BlockState below) {
        return this.environment.isEmpty() || this.environment.get().test(below);
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    public RecipeSerializer<BaitRecipe> getSerializer() {
        return ERecipeSerializers.BAIT.get();
    }

    @Override
    public RecipeType<BaitRecipe> getType() {
        return ERecipeTypes.BAIT.get();
    }
}
