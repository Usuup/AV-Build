package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Full-inventory equipment audit and Depth-based effectiveness limits for UnboundDungeon. */
public final class DungeonEquipmentService {
    private static final Set<String> OFFENSIVE_ENCHANTMENTS = Set.of(
            "sharpness", "smite", "bane_of_arthropods", "power", "punch", "flame",
            "fire_aspect", "knockback", "sweeping_edge", "impaling", "density",
            "breach", "wind_burst", "piercing", "quick_charge", "multishot");
    private static final Set<String> DEFENSIVE_ENCHANTMENTS = Set.of(
            "protection", "fire_protection", "blast_protection", "projectile_protection",
            "thorns", "feather_falling");
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final EquipmentSlot[] ALL_EQUIPMENT_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };
    private static final Map<UUID, EquipmentAudit> LAST_AUDIT = new HashMap<>();

    private record EquipmentAudit(int scannedItems, int overTierItems, int overLevelEnchantments,
                                  int highestMaterialTier, int highestEnchantmentLevel) { }

    private DungeonEquipmentService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Set<UUID> active = new HashSet<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!player.isAlive() || !player.level().dimension().equals(DungeonDimensions.DUNGEON)) continue;
                UUID id = player.getUUID();
                active.add(id);
                LAST_AUDIT.put(id, scan(player, DungeonProgressionService.getDepth(player)));
            }
            LAST_AUDIT.keySet().removeIf(id -> !active.contains(id));
        });
    }

    /** Scans every carried inventory stack plus every equipped slot, not just currently worn/held items. */
    private static EquipmentAudit scan(ServerPlayer player, int depth) {
        int allowedTier = allowedMaterialTier(depth);
        int maxEnchant = maxCombatEnchantmentLevel(depth);
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            stacks.add(player.getInventory().getItem(slot));
        }
        for (EquipmentSlot slot : ALL_EQUIPMENT_SLOTS) stacks.add(player.getItemBySlot(slot));

        int scanned = 0;
        int overTier = 0;
        int overEnchant = 0;
        int highestTier = -1;
        int highestEnchant = 0;
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) continue;
            scanned++;
            String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            int tier = materialTier(path);
            if (tier >= 0) {
                highestTier = Math.max(highestTier, tier);
                if (isTieredGear(path) && tier > allowedTier) overTier++;
            }
            ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
            for (Holder<Enchantment> holder : enchantments.keySet()) {
                String enchantmentPath = holder.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
                int level = enchantments.getLevel(holder);
                highestEnchant = Math.max(highestEnchant, level);
                if ((OFFENSIVE_ENCHANTMENTS.contains(enchantmentPath)
                        || DEFENSIVE_ENCHANTMENTS.contains(enchantmentPath)) && level > maxEnchant) {
                    overEnchant += level - maxEnchant;
                }
            }
        }
        return new EquipmentAudit(scanned, overTier, overEnchant, highestTier, highestEnchant);
    }

    public static void sendCheckResult(ServerPlayer player) {
        if (player == null || !player.level().dimension().equals(DungeonDimensions.DUNGEON)) return;
        int depth = DungeonProgressionService.getDepth(player);
        EquipmentAudit audit = scan(player, depth);
        LAST_AUDIT.put(player.getUUID(), audit);
        String materialLimit = materialLimitLabel(allowedMaterialTier(depth));
        int enchantLimit = maxCombatEnchantmentLevel(depth);
        if (audit.overTierItems() == 0 && audit.overLevelEnchantments() == 0) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Equipment Check selesai: inventory sesuai batas Depth " + depth + " (" +
                            materialLimit + ", enchantment combat maksimal " + enchantLimit + ")."));
        } else {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Equipment Check selesai: " + audit.overTierItems() + " item gear dan " +
                            audit.overLevelEnchantments() + " level enchantment combat melewati batas. " +
                            "Efektivitas gear di atas batas dibatasi selama berada di Dungeon."));
        }
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player != null) LAST_AUDIT.remove(player.getUUID());
    }

    public static float scaleDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
        if (damage <= 0.0F || !Float.isFinite(damage)) return damage;
        float adjusted = damage;
        if (source.getEntity() instanceof ServerPlayer attacker
                && attacker.level().dimension().equals(DungeonDimensions.DUNGEON)) {
            adjusted *= (float) outgoingDamageMultiplier(attacker);
        }
        if (victim instanceof ServerPlayer defender
                && defender.level().dimension().equals(DungeonDimensions.DUNGEON)) {
            adjusted *= (float) incomingDamageMultiplier(defender);
        }
        return Math.max(0.0F, adjusted);
    }

    private static double outgoingDamageMultiplier(ServerPlayer player) {
        int depth = DungeonProgressionService.getDepth(player);
        int allowedTier = allowedMaterialTier(depth);
        int maxEnchant = maxCombatEnchantmentLevel(depth);
        ItemStack weapon = player.getMainHandItem();
        if (weapon.isEmpty()) return 1.0D;
        String path = BuiltInRegistries.ITEM.getKey(weapon.getItem()).getPath();
        int tier = materialTier(path);
        double multiplier = 1.0D;
        if (tier > allowedTier) {
            double actual = weaponDamage(path, tier);
            double allowed = weaponDamage(path, allowedTier);
            if (actual > allowed && allowed > 0.0D) multiplier *= allowed / actual;
        }
        int excessEnchantments = combatEnchantmentExcess(weapon, maxEnchant, OFFENSIVE_ENCHANTMENTS);
        if (excessEnchantments > 0) multiplier *= 1.0D / (1.0D + 0.05D * excessEnchantments);
        return Math.max(0.50D, Math.min(1.0D, multiplier));
    }

    private static double incomingDamageMultiplier(ServerPlayer player) {
        int depth = DungeonProgressionService.getDepth(player);
        int allowedTier = allowedMaterialTier(depth);
        int maxEnchant = maxCombatEnchantmentLevel(depth);
        int excessMaterial = 0;
        int excessEnchantments = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack armor = player.getItemBySlot(slot);
            if (armor == null || armor.isEmpty()) continue;
            int tier = materialTier(BuiltInRegistries.ITEM.getKey(armor.getItem()).getPath());
            if (tier > allowedTier) excessMaterial += tier - allowedTier;
            excessEnchantments += combatEnchantmentExcess(armor, maxEnchant, DEFENSIVE_ENCHANTMENTS);
        }
        double penalty = Math.min(0.45D, excessMaterial * 0.025D + excessEnchantments * 0.02D);
        return 1.0D + penalty;
    }

    private static int combatEnchantmentExcess(ItemStack stack, int allowedLevel, Set<String> relevant) {
        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        int excess = 0;
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            String path = holder.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
            if (!relevant.contains(path)) continue;
            excess += Math.max(0, enchantments.getLevel(holder) - allowedLevel);
        }
        return excess;
    }

    private static double weaponDamage(String path, int tier) {
        if (path.endsWith("_sword")) {
            return switch (tier) {
                case 0 -> 4.0D;
                case 1 -> 5.0D;
                case 2 -> 5.5D;
                case 3 -> 6.0D;
                case 4 -> 7.0D;
                case 5 -> 8.0D;
                default -> 0.0D;
            };
        }
        if (path.endsWith("_axe")) {
            return switch (tier) {
                case 0 -> 7.0D;
                case 1 -> 9.0D;
                case 2, 3, 4 -> 9.0D;
                case 5 -> 10.0D;
                default -> 0.0D;
            };
        }
        return 0.0D;
    }

    private static int materialTier(String path) {
        if (path.startsWith("netherite_")) return 5;
        if (path.startsWith("diamond_")) return 4;
        if (path.startsWith("iron_") || path.startsWith("golden_")) return 3;
        if (path.startsWith("chainmail_") || path.startsWith("copper_")) return 2;
        if (path.startsWith("stone_")) return 1;
        if (path.startsWith("wooden_") || path.startsWith("leather_")) return 0;
        return -1;
    }

    private static boolean isTieredGear(String path) {
        return path.endsWith("_helmet") || path.endsWith("_chestplate")
                || path.endsWith("_leggings") || path.endsWith("_boots")
                || path.endsWith("_sword") || path.endsWith("_axe");
    }

    static int allowedMaterialTier(int depth) {
        int safeDepth = Math.max(1, depth);
        return safeDepth <= 4 ? 3 : safeDepth <= 9 ? 4 : 5;
    }

    static int maxCombatEnchantmentLevel(int depth) {
        int safeDepth = Math.max(1, depth);
        return safeDepth <= 4 ? 2 : safeDepth <= 9 ? 3 : safeDepth <= 19 ? 4 : 5;
    }

    private static String materialLimitLabel(int tier) {
        return switch (tier) {
            case 3 -> "Iron ke bawah";
            case 4 -> "Diamond ke bawah";
            default -> "Netherite ke bawah";
        };
    }

    static int[] auditForGameTest(ServerPlayer player, int depth) {
        EquipmentAudit audit = scan(player, depth);
        return new int[]{audit.scannedItems(), audit.overTierItems(), audit.overLevelEnchantments(),
                audit.highestMaterialTier(), audit.highestEnchantmentLevel()};
    }

    static int allowedMaterialTierForGameTest(int depth) { return allowedMaterialTier(depth); }
    static int maxCombatEnchantmentLevelForGameTest(int depth) { return maxCombatEnchantmentLevel(depth); }
    static double outgoingDamageMultiplierForGameTest(ServerPlayer player) { return outgoingDamageMultiplier(player); }
    static double incomingDamageMultiplierForGameTest(ServerPlayer player) { return incomingDamageMultiplier(player); }
    static int materialTierForPathForGameTest(String path) { return materialTier(path.toLowerCase(Locale.ROOT)); }
}
