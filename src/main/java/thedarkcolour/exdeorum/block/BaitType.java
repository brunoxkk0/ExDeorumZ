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
package thedarkcolour.exdeorum.block;

import net.minecraft.util.StringRepresentable;

/**
 * The baits shipped with Ex Deorum. Which mob a bait attracts and where it works is decided by
 * {@link thedarkcolour.exdeorum.recipe.BaitRecipe bait recipes}, so data packs can change it. This enum only holds
 * what has to exist at registration time: the block/item name and the two tint colors of the model.
 */
public enum BaitType implements StringRepresentable {
    COW(0x443626, 0xA1A1A1),
    PIG(0xF0A5A2, 0xDB635F),
    CHICKEN(0xA1A1A1, 0xFF0000),
    SHEEP(0xE7E7E7, 0xFFB5B5),
    RABBIT(0x995F40, 0x734831),
    HORSE(0xC09E7D, 0xEEE500),
    DONKEY(0x534539, 0x867566),
    LLAMA(0xC09E7D, 0x995F40),
    MOOSHROOM(0xA00F10, 0xB7B7B7),
    WOLF(0xD7D3D3, 0xCEAF96),
    CAT(0xEFDE7D, 0x564434),
    OCELOT(0xEFDE7D, 0x2E8B57),
    FOX(0xD5B69F, 0xCC6920),
    PANDA(0xE7E7E7, 0x1B1B22),
    PARROT(0x0DA70B, 0xFF0000),
    BEE(0xEDC343, 0x43241B),
    TURTLE(0xE7E7E7, 0x00AFAF),
    FROG(0xD07444, 0xFFC77C),
    AXOLOTL(0xFBC1E3, 0xA62D74),
    SQUID(0x223B4D, 0x708899),
    GLOW_SQUID(0x095656, 0x85F1BC),
    COD(0xC6A271, 0xE5C48B),
    SALMON(0xA00F10, 0x0E8474),
    TROPICAL_FISH(0xEF6915, 0xFFF9EF);

    private final String name;
    private final int primaryColor;
    private final int secondaryColor;

    BaitType(int primaryColor, int secondaryColor) {
        this.name = name().toLowerCase(java.util.Locale.ROOT);
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
    }

    /** @return The registry path of this bait's block and item, ex. {@code cow_bait}. */
    public String getId() {
        return this.name + "_bait";
    }

    public int getPrimaryColor() {
        return this.primaryColor;
    }

    public int getSecondaryColor() {
        return this.secondaryColor;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
