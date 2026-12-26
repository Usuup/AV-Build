package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

import java.util.Locale;

/** Vanilla mob rarity, elite label, and distance-level presentation for the UnboundDungeon. */
public final class DungeonMobService {
    private static final String APPLIED_TAG = "arcanevault_unbound_dungeon_mob";
    private static final int RARITY_ROLL_RANGE = 10_000;
    public static final int LEVEL_DISTANCE_BLOCKS = 256;
    public static final int ELITE_CHANCE_PERCENT = 8;

    private enum Rarity {
        COMMON(ChatFormatting.WHITE),
        UNCOMMON(ChatFormatting.GREEN),
        RARE(ChatFormatting.AQUA),
        EPIC(ChatFormatting.LIGHT_PURPLE),
        LEGENDARY(ChatFormatting.GOLD),
        MYTHIC(ChatFormatting.RED);

        private final ChatFormatting color;
        Rarity(ChatFormatting color) { this.color = color; }
    }

    private DungeonMobService() { }

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(DungeonMobService::onLevelTick);
    }

    private static void onLevelTick(ServerLevel level) {
        if (!level.dimension().equals(DungeonDimensions.DUNGEON) || level.getGameTime() % 5 != 0) return;
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Mob mob) applyNameplate(mob, level);
        }
    }

    private static void applyNameplate(Mob mob, ServerLevel level) {
        if (mob.entityTags().contains(APPLIED_TAG) || mob.getCustomName() != null) return;

        RandomSource random = level.getRandom();
        Rarity rarity = rollRarity(random);
        String eliteName = rollEliteName(mob, random);
        boolean elite = eliteName != null;
        int mobLevel = levelForPosition(mob.blockPosition());

        Component mobName = elite ? Component.literal(eliteName) : mob.getDisplayName();
        mob.setCustomName(formatNameplate(mobName, elite ? "Elite" : "Normal", mobLevel, rarity));
        mob.setCustomNameVisible(true);
        mob.addTag(APPLIED_TAG);
        mob.addTag("arcanevault_unbound_rarity_" + rarity.name().toLowerCase(Locale.ROOT));
        mob.addTag("arcanevault_unbound_type_" + (elite ? "elite" : "normal"));
        mob.addTag("arcanevault_unbound_level_" + mobLevel);
    }

    private static Rarity rollRarity(RandomSource random) {
        int roll = random.nextInt(RARITY_ROLL_RANGE);
        if (roll < 6_000) return Rarity.COMMON;
        if (roll < 8_400) return Rarity.UNCOMMON;
        if (roll < 9_400) return Rarity.RARE;
        if (roll < 9_800) return Rarity.EPIC;
        if (roll < 9_950) return Rarity.LEGENDARY;
        return Rarity.MYTHIC;
    }

    private static String rollEliteName(Mob mob, RandomSource random) {
        if (random.nextInt(100) >= ELITE_CHANCE_PERCENT) return null;
        EntityType<?> type = mob.getType();
        if (type == EntityTypes.ZOMBIE || type == EntityTypes.HUSK) return "Armored Zombie";
        if (type == EntityTypes.SKELETON || type == EntityTypes.STRAY || type == EntityTypes.BOGGED)
            return "Hunter Skeleton";
        if (type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) return "Stalker Spider";
        if (type == EntityTypes.CREEPER) return "Volatile Creeper";
        return null;
    }

    private static int levelForPosition(BlockPos pos) {
        double distance = Math.hypot(pos.getX(), pos.getZ());
        return 1 + (int) Math.floor(distance / LEVEL_DISTANCE_BLOCKS);
    }

    private static Component formatNameplate(Component mobName, String type, int level, Rarity rarity) {
        return Component.empty()
                .append(mobName.copy().withStyle(rarity.color))
                .append(Component.literal(" | " + type + " | Level " + level).withStyle(ChatFormatting.GRAY));
    }

    static Component formatNameplateForGameTest(String mobName, String type, int level, String rarity) {
        return formatNameplate(Component.literal(mobName), type, level,
                Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)));
    }

    static ChatFormatting colorForRarityForGameTest(String rarity) {
        return Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)).color;
    }

    static int levelForPositionForGameTest(BlockPos pos) {
        return levelForPosition(pos);
    }
}
