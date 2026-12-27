package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Tick-budgeted UnboundDungeon mob population, progression, protection, and material loot. */
public final class DungeonMobService {
    private static final String APPLIED_TAG = "arcanevault_unbound_dungeon_mob";
    private static final String LEVEL_PREFIX = "arcanevault_unbound_level_";
    private static final String TIER_PREFIX = "arcanevault_unbound_tier_";
    private static final int RARITY_ROLL_RANGE = 10_000;
    public static final int LEVEL_DISTANCE_BLOCKS = 256;
    public static final int ELITE_CHANCE_PERCENT = 8;
    public static final int SMALL_ROOM_MIN_MOBS = 1;
    public static final int SMALL_ROOM_MAX_MOBS = 3;
    public static final int LARGE_ROOM_MIN_MOBS = 3;
    public static final int LARGE_ROOM_MAX_MOBS = 5;
    public static final int MOB_CAP_PER_PLAYER = 50;
    public static final int MAX_SPAWNS_PER_TICK = 4;
    public static final int SAFE_PLAYER_DISTANCE = 5;
    private static int spawnedThisTick;

    private static final List<EntityType<? extends Mob>> ROOM_MOB_TYPES = List.of(
            EntityTypes.ZOMBIE, EntityTypes.HUSK,
            EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED,
            EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER
    );

    private enum Rarity {
        COMMON(ChatFormatting.WHITE), UNCOMMON(ChatFormatting.GREEN), RARE(ChatFormatting.AQUA),
        EPIC(ChatFormatting.LIGHT_PURPLE), LEGENDARY(ChatFormatting.GOLD), MYTHIC(ChatFormatting.RED);
        private final ChatFormatting color;
        Rarity(ChatFormatting color) { this.color = color; }
    }

    private record RoomCandidate(int cellX, int cellZ, BlockPos origin, int size, int localCap, int distance) { }

    private DungeonMobService() { }

    public static void register() {
        ServerTickEvents.START_SERVER_TICK.register(server -> spawnedThisTick = 0);
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.dimension().equals(DungeonDimensions.DUNGEON)) discardCreepers(level);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Mob mob && mob.level() instanceof ServerLevel level
                    && level.dimension().equals(DungeonDimensions.DUNGEON)
                    && mob.entityTags().contains(APPLIED_TAG)) {
                DungeonEffects.death(level, mob);
                dropUpgradeMaterial(level, mob);
            }
        });
    }

    /** Called by the room builder after templates are placed. The scheduler enforces global, room, and tick caps. */
    static int spawnRoomMobs(ServerLevel level, BlockPos roomOrigin, int roomSize, RandomSource random) {
        if (!level.dimension().equals(DungeonDimensions.DUNGEON)) return 0;
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers().stream()
                .filter(player -> player.isAlive() && player.level() == level).toList();
        return spawnRoomMobsWithPlayers(level, roomOrigin, roomSize, random, players);
    }

    private static int spawnRoomMobsWithPlayers(ServerLevel level, BlockPos roomOrigin, int roomSize,
                                                RandomSource random, List<ServerPlayer> players) {
        if ((roomSize != DungeonGenerator.CELL_SIZE && roomSize != DungeonGenerator.LARGE_SIZE)
                || players.isEmpty() || spawnedThisTick >= MAX_SPAWNS_PER_TICK) return 0;

        int desiredMin = roomSize == DungeonGenerator.LARGE_SIZE ? LARGE_ROOM_MIN_MOBS : SMALL_ROOM_MIN_MOBS;
        int desiredMax = roomSize == DungeonGenerator.LARGE_SIZE ? LARGE_ROOM_MAX_MOBS : SMALL_ROOM_MAX_MOBS;
        int desired = desiredMin + random.nextInt(desiredMax - desiredMin + 1);
        int roomCellX = Math.floorDiv(roomOrigin.getX() - DungeonGenerator.GRID_ORIGIN.getX(), DungeonGenerator.CELL_SIZE);
        int roomCellZ = Math.floorDiv(roomOrigin.getZ() - DungeonGenerator.GRID_ORIGIN.getZ(), DungeonGenerator.CELL_SIZE);
        ServerPlayer nearest = players.stream().min(Comparator.comparingDouble(player ->
                player.distanceToSqr(roomOrigin.getX() + roomSize / 2.0D, roomOrigin.getY(), roomOrigin.getZ() + roomSize / 2.0D))).orElse(null);
        if (nearest == null) return 0;
        int playerCellX = Math.floorDiv(nearest.blockPosition().getX() - DungeonGenerator.GRID_ORIGIN.getX(), DungeonGenerator.CELL_SIZE);
        int playerCellZ = Math.floorDiv(nearest.blockPosition().getZ() - DungeonGenerator.GRID_ORIGIN.getZ(), DungeonGenerator.CELL_SIZE);
        List<RoomCandidate> candidates = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int cx = playerCellX + dx, cz = playerCellZ + dz;
            int localCap = localRoomCap(dx, dz);
            BlockPos origin = DungeonGenerator.GRID_ORIGIN.offset(cx * DungeonGenerator.CELL_SIZE, 0, cz * DungeonGenerator.CELL_SIZE);
            boolean currentRoom = cx == roomCellX && cz == roomCellZ;
            if (!currentRoom && DungeonSavedData.get(level).cellStamp(cx, cz) != DungeonSavedData.get(level).sessionId()) continue;
            BlockPos candidateOrigin = currentRoom ? roomOrigin : origin;
            if (!level.getChunkSource().hasChunk(Math.floorDiv(candidateOrigin.getX(), 16),
                    Math.floorDiv(candidateOrigin.getZ(), 16))) continue;
            candidates.add(new RoomCandidate(cx, cz, candidateOrigin,
                    currentRoom ? roomSize : DungeonGenerator.CELL_SIZE, localCap, Math.abs(dx) + Math.abs(dz)));
        }
        candidates.sort(Comparator.comparingInt(RoomCandidate::distance));
        int cap = dynamicMobCap(players.size(), countLoadedDiscoveredRooms(level));
        if (countDungeonMobs(level) >= cap) return 0;

        int spawned = 0;
        for (int i = 0; i < desired && spawned < MAX_SPAWNS_PER_TICK - spawnedThisTick; i++) {
            if (countDungeonMobs(level) >= cap) break;
            boolean placed = false;
            for (RoomCandidate candidate : candidates) {
                if (countMobsInRoom(level, candidate.origin(), candidate.size()) >= candidate.localCap()) continue;
                BlockPos safe = findSafeLocation(level, candidate, players, random);
                if (safe == null) continue;
                EntityType<? extends Mob> type = ROOM_MOB_TYPES.get(random.nextInt(ROOM_MOB_TYPES.size()));
                Mob mob = type.spawn(level, safe, EntitySpawnReason.EVENT);
                if (mob == null) continue;
                mob.setPersistenceRequired();
                applyProgression(mob, nearest, random);
                mob.addTag(APPLIED_TAG);
                DungeonEffects.spawn(level, mob);
                spawned++;
                spawnedThisTick++;
                placed = true;
                break;
            }
            if (!placed) break;
        }
        return spawned;
    }

    private static void discardCreepers(ServerLevel level) {
        List<Entity> creepers = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity.getType() == EntityTypes.CREEPER) creepers.add(entity);
        }
        for (Entity creeper : creepers) creeper.discard();
    }

    private static BlockPos findSafeLocation(ServerLevel level, RoomCandidate room,
                                              List<ServerPlayer> players, RandomSource random) {
        for (int attempt = 0; attempt < 28; attempt++) {
            int x = room.origin().getX() + 1 + random.nextInt(room.size() - 2);
            int z = room.origin().getZ() + 1 + random.nextInt(room.size() - 2);
            int y = room.origin().getY() + 1 + random.nextInt(DungeonGenerator.ROOM_HEIGHT - 2);
            BlockPos feet = new BlockPos(x, y, z);
            if (!isSafeFooting(level, feet)) continue;
            if (Math.abs(x) <= 6 && Math.abs(z) <= 6) continue; // arrival/barrier perimeter safety radius
            boolean tooClose = players.stream().anyMatch(player ->
                    player.distanceToSqr(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D)
                            < (double) SAFE_PLAYER_DISTANCE * SAFE_PLAYER_DISTANCE);
            if (tooClose) continue;
            return feet;
        }
        return null;
    }

    private static boolean isSafeFooting(ServerLevel level, BlockPos feet) {
        var floor = level.getBlockState(feet.below());
        var body = level.getBlockState(feet);
        var head = level.getBlockState(feet.above());
        if (!floor.isSolidRender() || !floor.getFluidState().isEmpty()
                || !body.isAir() || !head.isAir()
                || !body.getFluidState().isEmpty() || !head.getFluidState().isEmpty()) return false;
        if (floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE)
                || floor.is(Blocks.CACTUS) || floor.is(Blocks.FIRE) || floor.is(Blocks.SOUL_FIRE)
                || floor.is(Blocks.POWDER_SNOW) || floor.is(Blocks.SWEET_BERRY_BUSH)) return false;
        return body.getCollisionShape(level, feet).isEmpty()
                && head.getCollisionShape(level, feet.above()).isEmpty();
    }

    private static void applyProgression(Mob mob, ServerPlayer player, RandomSource random) {
        applyProgressionAtDepth(mob, DungeonProgressionService.getDepth(player), random);
    }

    static void applyProgressionAtDepth(Mob mob, int depth, RandomSource random) {
        double distance = Math.hypot(mob.getX(), mob.getZ());
        int level = Math.max(1, depth + (int) Math.floor(distance / LEVEL_DISTANCE_BLOCKS));
        int tier = Math.min(6, 1 + (depth - 1) / 5 + (int) Math.floor(distance / 1024.0D));
        double scale = 1.0D + Math.min(2.5D, (level - 1) * 0.035D) + (tier - 1) * 0.12D;
        setAttribute(mob, Attributes.MAX_HEALTH, 20.0D * scale);
        mob.setHealth((float) Math.min(mob.getMaxHealth(), 20.0D * scale));
        setAttribute(mob, Attributes.ATTACK_DAMAGE, baseAttack(mob) * (1.0D + (level - 1) * 0.025D + (tier - 1) * 0.12D));
        setAttribute(mob, Attributes.MOVEMENT_SPEED, baseSpeed(mob) * (1.0D + Math.min(0.35D, (tier - 1) * 0.05D)));
        setAttribute(mob, Attributes.ARMOR, (tier - 1) * 2.0D);
        equipTierGear(mob, tier, random);
        Rarity rarity = rollRarity(random);
        String eliteName = rollEliteName(mob, random);
        Component mobName = Component.literal(eliteName == null ? mob.getDisplayName().getString() : eliteName);
        mob.setCustomName(formatNameplate(mobName, tier, level, rarity));
        mob.setCustomNameVisible(true);
        mob.addTag("arcanevault_unbound_tier_" + tier);
        mob.addTag(LEVEL_PREFIX + level);
        mob.addTag("arcanevault_unbound_rarity_" + rarity.name().toLowerCase(Locale.ROOT));
    }

    private static void setAttribute(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) instance.setBaseValue(value);
    }

    private static double baseAttack(Mob mob) {
        if (mob.getType() == EntityTypes.SKELETON || mob.getType() == EntityTypes.STRAY
                || mob.getType() == EntityTypes.BOGGED) return 2.0D;
        if (mob.getType() == EntityTypes.SPIDER || mob.getType() == EntityTypes.CAVE_SPIDER) return 2.0D;
        return 3.0D;
    }

    private static double baseSpeed(Mob mob) {
        return mob.getType() == EntityTypes.SPIDER || mob.getType() == EntityTypes.CAVE_SPIDER ? 0.3D : 0.23D;
    }

    private static void equipTierGear(Mob mob, int tier, RandomSource random) {
        net.minecraft.world.item.Item[] helmets = {Items.LEATHER_HELMET, Items.CHAINMAIL_HELMET, Items.IRON_HELMET,
                Items.GOLDEN_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET};
        net.minecraft.world.item.Item[] chest = {Items.LEATHER_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE, Items.IRON_CHESTPLATE,
                Items.GOLDEN_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE};
        net.minecraft.world.item.Item[] legs = {Items.LEATHER_LEGGINGS, Items.CHAINMAIL_LEGGINGS, Items.IRON_LEGGINGS,
                Items.GOLDEN_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS};
        net.minecraft.world.item.Item[] boots = {Items.LEATHER_BOOTS, Items.CHAINMAIL_BOOTS, Items.IRON_BOOTS,
                Items.GOLDEN_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS};
        int index = Math.max(0, Math.min(5, tier - 1));
        if (random.nextFloat() < 0.85F) mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(helmets[index]));
        if (random.nextFloat() < 0.45F) mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest[index]));
        if (random.nextFloat() < 0.35F) mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(legs[index]));
        if (random.nextFloat() < 0.55F) mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(boots[index]));
        if (mob.getType() == EntityTypes.ZOMBIE || mob.getType() == EntityTypes.HUSK) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(index >= 4 ? Items.DIAMOND_SWORD : index >= 2 ? Items.IRON_SWORD : Items.STONE_SWORD));
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) mob.setDropChance(slot, 0.0F);
    }

    private static void dropUpgradeMaterial(ServerLevel level, Mob mob) {
        int tier = readTagNumber(mob, TIER_PREFIX, 1);
        int mobLevel = readTagNumber(mob, LEVEL_PREFIX, 1);
        int netheriteBasis = netheriteDropChanceBasisForGameTest(tier, mobLevel); // <=1.00%
        int roll = level.getRandom().nextInt(10_000);
        net.minecraft.world.item.Item material;
        if (roll < netheriteBasis) material = Items.NETHERITE_INGOT;
        else {
            int adjusted = level.getRandom().nextInt(10_000);
            int diamond = Math.min(2200, 100 + tier * 230 + mobLevel * 3);
            int gold = Math.min(3000, 500 + tier * 260 + mobLevel * 4);
            int iron = Math.min(4000, 1800 + tier * 170);
            int copper = Math.min(3500, 2500 - tier * 170);
            if (adjusted < diamond) material = Items.DIAMOND;
            else if (adjusted < diamond + gold) material = Items.GOLD_INGOT;
            else if (adjusted < diamond + gold + iron) material = Items.IRON_INGOT;
            else if (adjusted < diamond + gold + iron + copper) material = Items.COPPER_INGOT;
            else material = Items.COAL;
        }
        int count = material == Items.NETHERITE_INGOT || material == Items.DIAMOND ? 1 : 1 + level.getRandom().nextInt(1 + Math.min(2, mobLevel / 10));
        ItemStack stack = new ItemStack(material, count);
        level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, mob.getX(), mob.getY() + 0.2D, mob.getZ(), stack));
    }

    private static int readTagNumber(Mob mob, String prefix, int fallback) {
        for (String tag : mob.entityTags()) if (tag.startsWith(prefix)) {
            try { return Math.max(1, Integer.parseInt(tag.substring(prefix.length()))); }
            catch (NumberFormatException ignored) { return fallback; }
        }
        return fallback;
    }

    private static int countDungeonMobs(ServerLevel level) {
        int count = 0;
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Mob mob && mob.isAlive() && mob.entityTags().contains(APPLIED_TAG)) count++;
        }
        return count;
    }

    private static int countMobsInRoom(ServerLevel level, BlockPos origin, int size) {
        AABB area = new AABB(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + size, origin.getY() + DungeonGenerator.ROOM_HEIGHT, origin.getZ() + size);
        return level.getEntities((Entity) null, area, entity -> entity instanceof Mob mob
                && mob.isAlive() && mob.entityTags().contains(APPLIED_TAG)).size();
    }

    private static int countLoadedDiscoveredRooms(ServerLevel level) {
        DungeonSavedData saved = DungeonSavedData.get(level);
        int count = 0;
        for (long packed : saved.cellSessionStamps().keySet()) {
            int x = DungeonSavedData.unpackCellX(packed), z = DungeonSavedData.unpackCellZ(packed);
            if (saved.cellStamp(x, z) != saved.sessionId()) continue;
            BlockPos origin = DungeonGenerator.GRID_ORIGIN.offset(x * DungeonGenerator.CELL_SIZE, 0, z * DungeonGenerator.CELL_SIZE);
            if (level.getChunkSource().hasChunk(Math.floorDiv(origin.getX(), 16), Math.floorDiv(origin.getZ(), 16))) count++;
        }
        return Math.max(1, count);
    }

    static int dynamicMobCap(int players, int loadedRooms) {
        if (players <= 0 || loadedRooms <= 0) return 0;
        return Math.min(players * MOB_CAP_PER_PLAYER, loadedRooms * 3);
    }

    static int localRoomCap(int dx, int dz) {
        int distance = Math.max(Math.abs(dx), Math.abs(dz));
        if (distance == 0) return 3;
        return distance == 1 && (dx == 0 || dz == 0) ? 2 : 1;
    }

    private static int rollRarityValue(RandomSource random) { return random.nextInt(RARITY_ROLL_RANGE); }
    private static Rarity rollRarity(RandomSource random) {
        int roll = rollRarityValue(random);
        if (roll < 6_000) return Rarity.COMMON;
        if (roll < 8_400) return Rarity.UNCOMMON;
        if (roll < 9_400) return Rarity.RARE;
        if (roll < 9_800) return Rarity.EPIC;
        if (roll < 9_950) return Rarity.LEGENDARY;
        return Rarity.MYTHIC;
    }

    private static String rollEliteName(Mob mob, RandomSource random) {
        if (random.nextInt(100) >= ELITE_CHANCE_PERCENT) return null;
        if (mob.getType() == EntityTypes.ZOMBIE || mob.getType() == EntityTypes.HUSK) return "Armored Zombie";
        if (mob.getType() == EntityTypes.SKELETON || mob.getType() == EntityTypes.STRAY || mob.getType() == EntityTypes.BOGGED)
            return "Hunter Skeleton";
        if (mob.getType() == EntityTypes.SPIDER || mob.getType() == EntityTypes.CAVE_SPIDER) return "Stalker Spider";
        return null;
    }

    private static Component formatNameplate(Component name, int tier, int level, Rarity rarity) {
        return Component.empty().append(name.copy().withStyle(rarity.color))
                .append(Component.literal(" | Tier " + tier + " | Level " + level).withStyle(ChatFormatting.GRAY));
    }

    /** Vanilla entity name rendering supplies distance clipping and depth-tested wall occlusion. */
    static boolean canViewerSeeNameplate(ServerPlayer viewer, Mob mob) {
        if (viewer == null || mob == null || viewer.level() != mob.level()
                || viewer.distanceToSqr(mob) > 64.0D * 64.0D) return false;
        BlockHitResult hit = viewer.level().clip(new ClipContext(viewer.getEyePosition(), mob.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.MISS;
    }

    static int spawnRoomMobsForGameTest(ServerLevel level, BlockPos roomOrigin, int roomSize,
                                        RandomSource random, ServerPlayer testPlayer) {
        spawnedThisTick = 0;
        return testPlayer == null ? 0 : spawnRoomMobsWithPlayers(level, roomOrigin, roomSize, random, List.of(testPlayer));
    }
    static int countMobsInRoomForGameTest(ServerLevel level, BlockPos origin, int size) {
        return countMobsInRoom(level, origin, size);
    }
    static void discardCreepersForGameTest(ServerLevel level) { discardCreepers(level); }
    static boolean isSupportedMobTypeForGameTest(EntityType<?> type) { return ROOM_MOB_TYPES.contains(type); }
    static int roomMobTypeCountForGameTest() { return ROOM_MOB_TYPES.size(); }
    static int dynamicMobCapForGameTest(int players, int rooms) { return dynamicMobCap(players, rooms); }
    static int netheriteDropChanceBasisForGameTest(int tier, int level) { return Math.min(100, Math.max(1, tier) * 10 + Math.max(1, level) * 2); }
    static void applyProgressionForGameTest(Mob mob, int depth, RandomSource random) { applyProgressionAtDepth(mob, depth, random); }
    static void dropUpgradeMaterialForGameTest(ServerLevel level, Mob mob) { dropUpgradeMaterial(level, mob); }
    static boolean blocksCreeperForGameTest(EntityType<?> type) { return type == EntityTypes.CREEPER; }
    static void spawnEffectForGameTest(ServerLevel level, Mob mob) { DungeonEffects.spawn(level, mob); }
    static void deathEffectForGameTest(ServerLevel level, Mob mob) { DungeonEffects.death(level, mob); }
    static int localRoomCapForGameTest(int dx, int dz) { return localRoomCap(dx, dz); }
    static boolean safeFootingForGameTest(ServerLevel level, BlockPos feet) { return isSafeFooting(level, feet); }
    static boolean canViewerSeeNameplateForGameTest(ServerPlayer viewer, Mob mob) { return canViewerSeeNameplate(viewer, mob); }
    static Component formatNameplateForGameTest(String name, int tier, int level, String rarity) {
        return formatNameplate(Component.literal(name), tier, level, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)));
    }
    static Component formatNameplateForGameTest(String name, String type, int level, String rarity) {
        Rarity value = Rarity.valueOf(rarity.toUpperCase(Locale.ROOT));
        return Component.literal(name + " | " + type + " | Level " + level).withStyle(value.color);
    }
    static ChatFormatting colorForRarityForGameTest(String rarity) {
        return Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)).color;
    }
    static int levelForPositionForGameTest(BlockPos pos) {
        return 1 + (int) Math.floor(Math.hypot(pos.getX(), pos.getZ()) / LEVEL_DISTANCE_BLOCKS);
    }
}
