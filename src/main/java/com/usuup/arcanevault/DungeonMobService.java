package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

import java.util.List;
import java.util.Locale;

/** Vanilla mob rarity, elite label, and distance-level presentation for the UnboundDungeon. */
public final class DungeonMobService {
    private static final String APPLIED_TAG = "arcanevault_unbound_dungeon_mob";
    private static final int RARITY_ROLL_RANGE = 10_000;
    public static final int LEVEL_DISTANCE_BLOCKS = 256;
    public static final int ELITE_CHANCE_PERCENT = 8;
    public static final int SMALL_ROOM_MIN_MOBS = 1;
    public static final int SMALL_ROOM_MAX_MOBS = 3;
    public static final int LARGE_ROOM_MIN_MOBS = 3;
    public static final int LARGE_ROOM_MAX_MOBS = 5;
    private static final int SPAWN_POSITION_ATTEMPTS_PER_MOB = 24;
    private static final List<EntityType<? extends Mob>> ROOM_MOB_TYPES = List.of(
            EntityTypes.ZOMBIE, EntityTypes.HUSK,
            EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED,
            EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER, EntityTypes.CREEPER
    );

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
            if (entity instanceof Mob mob) applyNameplate(mob, level, level.getRandom());
        }
    }

    private static void applyNameplate(Mob mob, ServerLevel level, RandomSource random) {
        if (mob.entityTags().contains(APPLIED_TAG) || mob.getCustomName() != null) return;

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


    /**
     * Populates one already-placed room. Small rooms receive 1-3 mobs and large rooms
     * receive 3-5. Positions must have a solid support block and two clear blocks.
     */
    static int spawnRoomMobs(ServerLevel level, BlockPos roomOrigin, int roomSize, RandomSource random) {
        if (roomSize != DungeonGenerator.CELL_SIZE && roomSize != DungeonGenerator.LARGE_SIZE) return 0;
        int min = roomSize == DungeonGenerator.LARGE_SIZE ? LARGE_ROOM_MIN_MOBS : SMALL_ROOM_MIN_MOBS;
        int max = roomSize == DungeonGenerator.LARGE_SIZE ? LARGE_ROOM_MAX_MOBS : SMALL_ROOM_MAX_MOBS;
        int target = min + random.nextInt(max - min + 1);
        int spawned = 0;
        int attempts = target * SPAWN_POSITION_ATTEMPTS_PER_MOB;
        for (int attempt = 0; attempt < attempts && spawned < target; attempt++) {
            int x = roomOrigin.getX() + 1 + random.nextInt(roomSize - 2);
            int z = roomOrigin.getZ() + 1 + random.nextInt(roomSize - 2);
            int y = roomOrigin.getY() + 1 + random.nextInt(DungeonGenerator.ROOM_HEIGHT - 2);
            BlockPos spawnPos = new BlockPos(x, y, z);
            if (!level.getBlockState(spawnPos.below()).isSolidRender()
                    || !level.getBlockState(spawnPos).isAir()
                    || !level.getBlockState(spawnPos.above()).isAir()) continue;

            EntityType<? extends Mob> type = ROOM_MOB_TYPES.get(random.nextInt(ROOM_MOB_TYPES.size()));
            Mob mob = type.spawn(level, spawnPos, EntitySpawnReason.EVENT);
            if (mob == null) continue;
            mob.setPersistenceRequired();
            applyNameplate(mob, level, random);
            spawned++;
        }
        return spawned;
    }

    static int spawnRoomMobsForGameTest(ServerLevel level, BlockPos roomOrigin, int roomSize, RandomSource random) {
        return spawnRoomMobs(level, roomOrigin, roomSize, random);
    }

    static boolean isSupportedMobTypeForGameTest(EntityType<?> type) {
        return ROOM_MOB_TYPES.contains(type);
    }

    static int roomMobTypeCountForGameTest() {
        return ROOM_MOB_TYPES.size();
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
