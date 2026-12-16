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

package thedarkcolour.exdeorum.compat;

import com.google.common.collect.Lists;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import thedarkcolour.exdeorum.ExDeorum;
import thedarkcolour.exdeorum.config.EConfig;
import thedarkcolour.exdeorum.tag.EItemTags;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class PreferredOres {
    // Resolved lazily and invalidated whenever tags or the config change, so a value computed
    // before tags were bound (or before the config was loaded) never sticks around.
    private static final Map<TagKey<Item>, Item> PREFERRED_ORE_ITEMS = new ConcurrentHashMap<>();
    private static final Map<TagKey<Item>, Choice> CHOICES = new LinkedHashMap<>();

    private record Choice(ModConfigSpec.ConfigValue<String> config, Supplier<Item> defaultOre) {}

    static {
        CHOICES.put(EItemTags.ORES_ALUMINUM, new Choice(EConfig.COMMON.preferredAluminumOre, PreferredOres::getDefaultAluminumOre));
        CHOICES.put(EItemTags.ORES_COBALT, new Choice(EConfig.COMMON.preferredCobaltOre, PreferredOres::getDefaultCobaltOre));
        CHOICES.put(EItemTags.ORES_SILVER, new Choice(EConfig.COMMON.preferredSilverOre, PreferredOres::getDefaultSilverOre));
        CHOICES.put(EItemTags.ORES_LEAD, new Choice(EConfig.COMMON.preferredLeadOre, PreferredOres::getDefaultLeadOre));
        CHOICES.put(EItemTags.ORES_PLATINUM, new Choice(EConfig.COMMON.preferredPlatinumOre, PreferredOres::getDefaultPlatinumOre));
        CHOICES.put(EItemTags.ORES_NICKEL, new Choice(EConfig.COMMON.preferredNickelOre, PreferredOres::getDefaultNickelOre));
        CHOICES.put(EItemTags.ORES_URANIUM, new Choice(EConfig.COMMON.preferredUraniumOre, PreferredOres::getDefaultUraniumOre));
        CHOICES.put(EItemTags.ORES_OSMIUM, new Choice(EConfig.COMMON.preferredOsmiumOre, PreferredOres::getDefaultOsmiumOre));
        CHOICES.put(EItemTags.ORES_TIN, new Choice(EConfig.COMMON.preferredTinOre, PreferredOres::getDefaultTinOre));
        CHOICES.put(EItemTags.ORES_ZINC, new Choice(EConfig.COMMON.preferredZincOre, PreferredOres::getDefaultZincOre));
        CHOICES.put(EItemTags.ORES_IRIDIUM, new Choice(EConfig.COMMON.preferredIridiumOre, PreferredOres::getDefaultIridiumOre));
        CHOICES.put(EItemTags.ORES_THORIUM, new Choice(EConfig.COMMON.preferredThoriumOre, PreferredOres::getDefaultThoriumOre));
        CHOICES.put(EItemTags.ORES_MAGNESIUM, new Choice(EConfig.COMMON.preferredMagnesiumOre, PreferredOres::getDefaultMagnesiumOre));
        CHOICES.put(EItemTags.ORES_LITHIUM, new Choice(EConfig.COMMON.preferredLithiumOre, PreferredOres::getDefaultLithiumOre));
        CHOICES.put(EItemTags.ORES_BORON, new Choice(EConfig.COMMON.preferredBoronOre, PreferredOres::getDefaultBoronOre));
    }

    /**
     * Forgets every resolved choice. Called when tags are (re)bound and when the common config loads or reloads.
     */
    public static void invalidate() {
        PREFERRED_ORE_ITEMS.clear();
    }

    /**
     * @return Every ore tag that has a configurable preferred ore, in a stable order.
     */
    public static Set<TagKey<Item>> getConfigurableTags() {
        return Collections.unmodifiableSet(CHOICES.keySet());
    }

    /**
     * Determines which item should be crafted from the ore chunks of the given tag.
     * <p>
     * Order: the item named in the config (if it exists), then Ex Deorum's default choice for the
     * installed mods, then the first item of the tag in alphabetical order.
     *
     * @return The preferred ore, or {@link Items#AIR} if nothing could be resolved (for example when the tag is empty).
     */
    public static Item getPreferredOre(TagKey<Item> tag) {
        var cached = PREFERRED_ORE_ITEMS.get(tag);
        if (cached != null) {
            return cached;
        }

        var resolved = resolve(tag);
        // Don't cache AIR before tags are bound: it would hide the ore until the next reload.
        if (resolved != Items.AIR || areTagsBound()) {
            PREFERRED_ORE_ITEMS.put(tag, resolved);
            ExDeorum.LOGGER.info("Ore chunks for tag {} craft into {}", tag.location(), BuiltInRegistries.ITEM.getKey(resolved));
        }
        return resolved;
    }

    private static Item resolve(TagKey<Item> tag) {
        var choice = CHOICES.get(tag);

        if (choice != null) {
            var configured = readConfig(choice.config());
            if (configured != Items.AIR) {
                return configured;
            }
            var defaultOre = choice.defaultOre().get();
            if (defaultOre != Items.AIR) {
                return defaultOre;
            }
        }

        var collection = Lists.newArrayList(BuiltInRegistries.ITEM.getTagOrEmpty(tag));
        if (collection.isEmpty()) {
            return Items.AIR;
        }
        collection.sort(Comparator.comparing(holder -> BuiltInRegistries.ITEM.getKey(holder.value())));
        return collection.getFirst().value();
    }

    private static Item readConfig(ModConfigSpec.ConfigValue<String> config) {
        String value;
        try {
            value = config.get();
        } catch (IllegalStateException e) {
            // config not loaded yet
            return Items.AIR;
        }
        if (value == null || value.isBlank()) {
            return Items.AIR;
        }
        var id = Identifier.tryParse(value.trim());
        if (id == null) {
            ExDeorum.LOGGER.warn("Invalid preferred ore \"{}\" in config", value);
            return Items.AIR;
        }
        var item = BuiltInRegistries.ITEM.get(id).map(Holder.Reference::value).orElse(Items.AIR);
        if (item == Items.AIR) {
            ExDeorum.LOGGER.warn("Preferred ore \"{}\" in config does not exist, using the default choice", value);
        }
        return item;
    }

    private static boolean areTagsBound() {
        try {
            return BuiltInRegistries.ITEM.getTags().findAny().isPresent();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static Item getDefaultAluminumOre() {
        return defaultItem("aluminum_ore", ModIds.ALL_THE_ORES, ModIds.IMMERSIVE_ENGINEERING);
    }

    public static Item getDefaultCobaltOre() {
        return defaultItem("cobalt_ore", ModIds.TINKERS_CONSTRUCT, ModIds.NUCLEARCRAFT_NEOTERIC);
    }

    public static Item getDefaultSilverOre() {
        return defaultItem("silver_ore", ModIds.ALL_THE_ORES, ModIds.THERMAL, ModIds.OCCULTISM, ModIds.RAILCRAFT, ModIds.FACTORIUM, ModIds.NUCLEARCRAFT_NEOTERIC, ModIds.IMMERSIVE_ENGINEERING);
    }

    public static Item getDefaultLeadOre() {
        return defaultItem("lead_ore", ModIds.ALL_THE_ORES, ModIds.GREG, ModIds.MEKANISM, ModIds.RAILCRAFT, ModIds.FACTORIUM, ModIds.NUCLEARCRAFT_NEOTERIC, ModIds.IMMERSIVE_ENGINEERING);
    }

    public static Item getDefaultPlatinumOre() {
        return defaultItem("platinum_ore", ModIds.ALL_THE_ORES, ModIds.GREG, ModIds.FACTORIUM, ModIds.NUCLEARCRAFT_NEOTERIC);
    }

    public static Item getDefaultNickelOre() {
        return defaultItem("nickel_ore", ModIds.ALL_THE_ORES, ModIds.GREG, ModIds.THERMAL, ModIds.RAILCRAFT, ModIds.FACTORIUM, ModIds.IMMERSIVE_ENGINEERING);
    }

    public static Item getDefaultUraniumOre() {
        var item = defaultItem("uranium_ore", ModIds.ALL_THE_ORES, ModIds.MEKANISM, ModIds.BIGGER_REACTORS, ModIds.NUCLEARCRAFT_NEOTERIC, ModIds.IMMERSIVE_ENGINEERING);

        if (item == Items.AIR && ModList.get().isLoaded(ModIds.EXTREME_REACTORS)) {
            item = defaultItem("yellorite_ore", ModIds.EXTREME_REACTORS);
        }

        return item;
    }

    public static Item getDefaultOsmiumOre() {
        return defaultItem("osmium_ore", ModIds.ALL_THE_ORES, ModIds.MEKANISM);
    }

    public static Item getDefaultTinOre() {
        return defaultItem("tin_ore", ModIds.ALL_THE_ORES, ModIds.GREG, ModIds.THERMAL, ModIds.MEKANISM, ModIds.RAILCRAFT, ModIds.FACTORIUM, ModIds.NUCLEARCRAFT_NEOTERIC);
    }

    public static Item getDefaultZincOre() {
        return defaultItem("zinc_ore", ModIds.ALL_THE_ORES, ModIds.GREG, ModIds.CREATE, ModIds.RAILCRAFT, ModIds.FACTORIUM, ModIds.NUCLEARCRAFT_NEOTERIC);
    }

    public static Item getDefaultIridiumOre() {
        return defaultItem("iridium_ore", ModIds.ALL_THE_ORES);
    }

    public static Item getDefaultThoriumOre() {
        return defaultItem("thorium_ore", ModIds.NUCLEARCRAFT_NEOTERIC);
    }

    public static Item getDefaultMagnesiumOre() {
        return defaultItem("magnesium_ore", ModIds.NUCLEARCRAFT_NEOTERIC);
    }

    public static Item getDefaultLithiumOre() {
        return defaultItem("lithium_ore", ModIds.NUCLEARCRAFT_NEOTERIC);
    }

    public static Item getDefaultBoronOre() {
        return defaultItem("boron_ore", ModIds.NUCLEARCRAFT_NEOTERIC);
    }

    private static Item defaultItem(String path, String... modIds) {
        var modId = getFirstAvailableModId(modIds);

        if (modId != null) {
            if (modId.equals(ModIds.FACTORIUM)) {
                return BuiltInRegistries.ITEM.get(Identifier.fromNamespaceAndPath(modId, "mat_" + path)).map(reference -> reference.value()).orElse(Items.AIR);
            } else if (modId.equals(ModIds.IMMERSIVE_ENGINEERING)) {
                return BuiltInRegistries.ITEM.get(Identifier.fromNamespaceAndPath(modId, "ore_" + path.substring(0, path.length() - 4))).map(reference -> reference.value()).orElse(Items.AIR);
            } else {
                return BuiltInRegistries.ITEM.get(Identifier.fromNamespaceAndPath(modId, path)).map(reference -> reference.value()).orElse(Items.AIR);
            }
        } else {
            return Items.AIR;
        }
    }

    private static @Nullable String getFirstAvailableModId(String... modids) {
        for (var modid : modids) {
            if (ModList.get().isLoaded(modid)) {
                return modid;
            }
        }

        ExDeorum.LOGGER.debug("None of the specified mods were found: {}", Arrays.toString(modids));
        return null;
    }
}
