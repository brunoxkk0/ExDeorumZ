/*
 * Ex Deorum
 * Copyright (c) 2025 thedarkcolour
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

import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.filter.RecipeFilter;
import dev.latvian.mods.kubejs.recipe.filter.RecipeMatchContext;
import dev.latvian.mods.kubejs.recipe.match.ItemMatch;
import dev.latvian.mods.kubejs.recipe.match.ReplacementMatchInfo;
import net.minecraft.world.item.crafting.Ingredient;
import thedarkcolour.exdeorum.recipe.sieve.SieveRecipe;

public record SieveMeshFilter(ReplacementMatchInfo info) implements RecipeFilter {
    @Override
    public boolean test(RecipeMatchContext ctx) {
        if (!(ctx.recipe() instanceof KubeRecipe recipe) || !(this.info.match() instanceof ItemMatch match)) {
            return false;
        }
        Ingredient mesh = null;
        // Read the mesh from the KubeJS value map when the recipe uses our schema, so that
        // recipes added or modified earlier in the same script are also matched.
        if (recipe.type.schemaType.schema.keys.contains(SieveRecipeSchema.MESH)) {
            mesh = recipe.getValue(SieveRecipeSchema.MESH);
        }
        if (mesh == null && recipe.getOriginalRecipe() instanceof SieveRecipe sieveRecipe) {
            mesh = sieveRecipe.mesh;
        }
        return mesh != null && match.matches(ctx, mesh, false);
    }
}
