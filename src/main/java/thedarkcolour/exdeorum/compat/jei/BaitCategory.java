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
package thedarkcolour.exdeorum.compat.jei;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import org.jetbrains.annotations.Nullable;
import thedarkcolour.exdeorum.block.BaitType;
import thedarkcolour.exdeorum.data.TranslationKeys;
import thedarkcolour.exdeorum.recipe.BaitRecipe;
import thedarkcolour.exdeorum.registry.EItems;

import java.util.List;

class BaitCategory implements IRecipeCategory<BaitRecipe> {
    private static final int WIDTH = 140;
    private static final int HEIGHT = 50;
    private static final int TEXT_COLOR = 0xff808080;

    private final IDrawable icon;
    private final IDrawable arrow;
    private final IDrawable slot;
    private final Component title;

    BaitCategory(IGuiHelper helper, IDrawable arrow) {
        this.icon = helper.createDrawableItemStack(new ItemStack(EItems.BAITS.get(BaitType.COW).get()));
        this.arrow = arrow;
        this.slot = helper.getSlotDrawable();
        this.title = Component.translatable(TranslationKeys.BAIT_CATEGORY_TITLE);
    }

    @Override
    public IRecipeType<BaitRecipe> getRecipeType() {
        return ExDeorumJeiPlugin.BAIT;
    }

    @Override
    public @Nullable Identifier getIdentifier(BaitRecipe recipe) {
        return ClientJeiUtil.recipeId(recipe);
    }

    @Override
    public Component getTitle() {
        return this.title;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BaitRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 1, 1).add(new ItemStack(recipe.bait()));

        // The spawn egg stands for the attracted mob, when the mob has one
        var spawnEgg = SpawnEggItem.byId(recipe.entity());
        spawnEgg.ifPresent(egg -> builder.addSlot(RecipeIngredientRole.OUTPUT, 51, 1).add(new ItemStack(egg)));

        var environment = environmentItems(recipe);
        if (!environment.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, 1, 33).addItemStacks(environment);
        }
    }

    private static List<ItemStack> environmentItems(BaitRecipe recipe) {
        if (recipe.environment().isEmpty()) {
            return List.of();
        }
        return recipe.environment().get().possibleStates()
                .map(state -> state.getBlock().asItem())
                .filter(item -> item != Items.AIR)
                .distinct()
                .map(ItemStack::new)
                .toList();
    }

    @Override
    public void draw(BaitRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;

        this.slot.draw(graphics, 0, 0);
        this.arrow.draw(graphics, 24, 1);
        if (SpawnEggItem.byId(recipe.entity()).isPresent()) {
            this.slot.draw(graphics, 50, 0);
        }
        graphics.text(font, Component.translatable(TranslationKeys.BAIT_CATEGORY_ATTRACTS, recipe.entity().getDescription()), 0, 22, TEXT_COLOR, false);

        if (recipe.environment().isPresent()) {
            this.slot.draw(graphics, 0, 32);
            graphics.text(font, Component.translatable(TranslationKeys.BAIT_CATEGORY_PLACE_ON), 22, 37, TEXT_COLOR, false);
        } else if (recipe.requiresWater()) {
            graphics.text(font, Component.translatable(TranslationKeys.BAIT_CATEGORY_REQUIRES_WATER), 0, 37, TEXT_COLOR, false);
        } else {
            graphics.text(font, Component.translatable(TranslationKeys.BAIT_CATEGORY_ANY_BLOCK), 0, 37, TEXT_COLOR, false);
        }
    }
}
