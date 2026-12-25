package com.usuup.arcanevault;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared Oathstrike tooltip cleanup.
 *
 * This utility is intentionally free of client-only classes so dedicated-server
 * GameTests can exercise the exact same filtering logic used by the client tooltip.
 */
public final class OathstrikeTooltipLines {
    private OathstrikeTooltipLines() {
    }

    public static void removeDuplicateLines(ItemStack stack, List<Component> lines) {
        if (OathstrikeEnchantment.getLevel(stack) <= 0 || lines == null || lines.size() < 2) {
            return;
        }

        Set<String> seen = new HashSet<>();
        for (int i = 0; i < lines.size();) {
            String plain = lines.get(i).getString();
            if (plain.matches("Oathstrike (I|II|III|IV|V|[0-9]+)")) {
                lines.remove(i);
            } else if (!plain.isBlank() && !seen.add(plain)) {
                lines.remove(i);
            } else {
                i++;
            }
        }
    }
}
