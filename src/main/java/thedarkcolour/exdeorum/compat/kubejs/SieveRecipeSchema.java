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

package thedarkcolour.exdeorum.compat.kubejs;

import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.component.BooleanComponent;
import dev.latvian.mods.kubejs.recipe.component.IngredientComponent;
import dev.latvian.mods.kubejs.recipe.component.ItemStackComponent;
import dev.latvian.mods.kubejs.recipe.component.RecipeComponentType;
import dev.latvian.mods.kubejs.recipe.component.SimpleRecipeComponent;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.rhino.type.TypeInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.NumberProviders;
import thedarkcolour.exdeorum.ExDeorum;

// Used by both exdeorum:sieve and exdeorum:compressed_sieve, which share the same JSON format.
// Usage: event.recipes.exdeorum.sieve(result, ingredient, mesh).resultAmount({...}).byHandOnly(true)
public interface SieveRecipeSchema {
    ResourceKey<RecipeComponentType<?>> NUMBER_PROVIDER_TYPE = RecipeComponentType.key(Identifier.fromNamespaceAndPath(ExDeorum.ID, "number_provider"));
    SimpleRecipeComponent<NumberProvider> NUMBER_PROVIDER = new SimpleRecipeComponent<>(NUMBER_PROVIDER_TYPE, NumberProviders.CODEC, TypeInfo.of(NumberProvider.class));

    RecipeKey<ItemStack> RESULT = ItemStackComponent.ITEM_STACK.outputKey("result");
    RecipeKey<Ingredient> INGREDIENT = IngredientComponent.INGREDIENT.inputKey("ingredient");
    // Not an input: replacing the input of a sieve recipe should not replace its mesh
    RecipeKey<Ingredient> MESH = IngredientComponent.INGREDIENT.otherKey("mesh");
    RecipeKey<NumberProvider> RESULT_AMOUNT = NUMBER_PROVIDER.otherKey("result_amount").optional(ConstantValue.exactly(1.0f)).alwaysWrite();
    RecipeKey<Boolean> BY_HAND_ONLY = BooleanComponent.BOOLEAN.otherKey("by_hand_only").optional(false);

    RecipeSchema SCHEMA = new RecipeSchema(RESULT, INGREDIENT, MESH, RESULT_AMOUNT, BY_HAND_ONLY).uniqueId(RESULT);
}
