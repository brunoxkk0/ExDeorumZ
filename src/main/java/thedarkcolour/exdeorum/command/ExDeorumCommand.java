/*
 * Ex Deorum
 * Copyright (c) 2026 thedarkcolour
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

package thedarkcolour.exdeorum.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import thedarkcolour.exdeorum.compat.PreferredOres;

/**
 * {@code /exdeorum ores}: lists, for every ore chunk tag, which item the chunks craft into.
 * Read-only, so it needs no permission level.
 */
public final class ExDeorumCommand {
    private ExDeorumCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("exdeorum")
                .then(Commands.literal("ores").executes(ctx -> listOres(ctx.getSource()))));
    }

    private static int listOres(CommandSourceStack source) {
        int active = 0;
        for (var tag : PreferredOres.getConfigurableTags()) {
            int size = 0;
            for (var ignored : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                size++;
            }
            var ore = PreferredOres.getPreferredOre(tag);
            final int tagSize = size;
            Component line;
            if (ore == Items.AIR) {
                line = Component.literal("#" + tag.location() + " (" + tagSize + ") -> none").withStyle(ChatFormatting.GRAY);
            } else {
                active++;
                line = Component.literal("#" + tag.location() + " (" + tagSize + ") -> " + BuiltInRegistries.ITEM.getKey(ore)).withStyle(ChatFormatting.GREEN);
            }
            source.sendSuccess(() -> line, false);
        }
        final int total = active;
        source.sendSuccess(() -> Component.literal(total + " ore chunk recipes active"), false);
        return total;
    }
}
