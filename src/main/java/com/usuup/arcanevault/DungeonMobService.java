package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import com.usuup.arcanevault.mixin.MobExperienceRewardAccessor;
import com.usuup.arcanevault.mixin.MobGoalSelectorAccessor;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.IdentityHashMap;
import java.util.UUID;

/** Tick-budgeted UnboundDungeon mob population, progression, protection, and material loot. */
public final class DungeonMobService {
    private static final String APPLIED_TAG = "arcanevault_unbound_dungeon_mob";
    private static final String SAFE_ZONE_EVALUATED_TAG = "arcanevault_unbound_safe_zone_evaluated";
    private record MobSnapshot(long tick, List<Mob> mobs) { }
    private static final Map<ServerLevel, MobSnapshot> SNAPSHOT_CACHE = new IdentityHashMap<>();
    private static final Map<ServerLevel, Set<Mob>> TRACKED_DUNGEON_MOBS = new IdentityHashMap<>();
    private static int snapshotRefreshCount;
    private static final String LEVEL_PREFIX = "arcanevault_unbound_level_";
    private static final String LEVEL_BAND_PREFIX = "arcanevault_unbound_level_band_";
    private static final String RARITY_PREFIX = "arcanevault_unbound_rarity_";
    private static final String TRAIT_PREFIX = "arcanevault_unbound_trait_";
    private static final String DEPTH_REWARD_TAG = "arcanevault_unbound_depth_reward_claimed";
    private static final String RANGED_GOAL_TAG = "arcanevault_unbound_ranged_goal";
    private static final TagKey<Enchantment> QUEST_GATED_ENCHANTMENTS = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "quest_gated"));
    private static final int RARITY_ROLL_RANGE = 10_000;
    private static final double MAX_ATTRIBUTE_VALUE = 1_024.0D;
    private static final int[][] RARITY_WEIGHTS_BY_LEVEL_BAND = {
            {7_000, 2_000, 700, 200, 80, 20},
            {5_200, 2_500, 1_200, 600, 300, 200},
            {4_400, 2_500, 1_400, 800, 500, 400},
            {3_600, 2_400, 1_600, 1_000, 700, 700},
            {3_000, 2_200, 1_700, 1_200, 900, 1_000},
            {2_500, 2_000, 1_800, 1_300, 1_100, 1_300}
    };
    public static final int SMALL_ROOM_MIN_MOBS = 1;
    public static final int SMALL_ROOM_MAX_MOBS = 3;
    public static final int LARGE_ROOM_MIN_MOBS = 3;
    public static final int LARGE_ROOM_MAX_MOBS = 5;
    public static final int GLOBAL_MOB_CAP = 30;
    public static final int MAX_GLOBAL_MOB_CAP = 100;
    public static final int MOB_CAP_PER_DEPTH = 2;
    public static final int MAX_SPAWNS_PER_TICK = 2;
    public static final int SAFE_PLAYER_DISTANCE = 24;
    private static final int SPAWN_SEARCH_RADIUS = 4;
    private static final Map<UUID, Integer> SHIELD_DISABLED_UNTIL = new HashMap<>();
    private static int spawnedThisTick;
    private static boolean captureBaseExperienceForGameTest;
    private static int capturedBaseExperienceForGameTest = -1;

    private static final List<String> ROOM_MOB_TYPE_IDS = List.of(
            "minecraft:zombie", "minecraft:husk", "minecraft:skeleton", "minecraft:stray",
            "minecraft:bogged", "minecraft:spider", "minecraft:cave_spider", "minecraft:wither_skeleton");

    enum Rarity {
        COMMON("Common", ChatFormatting.WHITE, 1.00D, 1.00D, 0.0D, 0.0D, 0.00D),
        UNCOMMON("Uncommon", ChatFormatting.GREEN, 1.10D, 1.06D, 1.0D, 0.0D, 0.05D),
        RARE("Rare", ChatFormatting.AQUA, 1.23D, 1.13D, 2.0D, 0.5D, 0.10D),
        EPIC("Epic", ChatFormatting.LIGHT_PURPLE, 1.40D, 1.22D, 4.0D, 1.0D, 0.20D),
        LEGENDARY("Legendary", ChatFormatting.GOLD, 1.62D, 1.34D, 6.0D, 1.5D, 0.30D),
        MYTHIC("Mythic", ChatFormatting.RED, 1.90D, 1.48D, 8.0D, 2.0D, 0.40D);
        private final String label;
        private final ChatFormatting color;
        private final double healthMultiplier, damageMultiplier, armorBonus, toughnessBonus, knockbackBonus;
        Rarity(String label, ChatFormatting color, double healthMultiplier, double damageMultiplier,
               double armorBonus, double toughnessBonus, double knockbackBonus) {
            this.label = label;
            this.color = color;
            this.healthMultiplier = healthMultiplier;
            this.damageMultiplier = damageMultiplier;
            this.armorBonus = armorBonus;
            this.toughnessBonus = toughnessBonus;
            this.knockbackBonus = knockbackBonus;
        }
    }

    private enum Trait {
        SWIFT("Swift"), BRUTAL("Brutal"), RESILIENT("Resilient"),
        VENOMOUS("Venomous"), REGENERATION("Regeneration"), UNSTOPPABLE("Unstoppable");
        private final String label;
        Trait(String label) { this.label = label; }
    }

    private record RoomCandidate(int cellX, int cellZ, BlockPos origin, int size, int localCap, int distance) { }
    private record SpawnResult(int spawned, int globalCount) { }
    private record RegenerationProfile(int intervalTicks, float healAmount) { }
    private record ScaledAttributes(double health, double damage, double armor, double toughness, double knockbackResistance) { }

    private DungeonMobService() { }

    public static void register() {
        ServerTickEvents.START_SERVER_TICK.register(server -> spawnedThisTick = 0);
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!(entity instanceof Mob mob)) return;
            if (level.dimension().equals(DungeonDimensions.DUNGEON)
                    && isInsideInitialSpawnSafeZone(mob)) {
                mob.discard();
                untrackDungeonMob(mob);
                return;
            }
            trackDungeonMob(mob);
            if (isDungeonMob(mob)) evaluateSpawnSafetyOnce(mob, level.players());
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) untrackDungeonMob(mob);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            TRACKED_DUNGEON_MOBS.clear();
            SNAPSHOT_CACHE.clear();
            SHIELD_DISABLED_UNTIL.clear();
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !shouldBlockDungeonFriendlyFire(entity, source));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ServerLevel level = server.getLevel(DungeonDimensions.DUNGEON);
            if (level == null) return;
            List<ServerPlayer> activePlayers = level.players().stream().filter(ServerPlayer::isAlive).toList();
            tickTrackedDungeonMobs(level, activePlayers);
        });
        LootTableEvents.MODIFY_DROPS.register((holder, context, drops) -> {
            Entity target = context.getOptional(LootContextParams.THIS_ENTITY);
            clearVanillaLoot(target, drops);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            applyVenomousDamageEffect(entity, source.getEntity(), source.getDirectEntity(), damageTaken, blocked);
            if (blocked && entity instanceof Mob mob && source.getEntity() instanceof Player attacker
                    && attacker.getMainHandItem().is(ItemTags.AXES)) {
                SHIELD_DISABLED_UNTIL.put(mob.getUUID(), mob.tickCount + 100);
                mob.stopUsingItem();
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Mob mob && mob.level() instanceof ServerLevel level
                    && level.dimension().equals(DungeonDimensions.DUNGEON)
                    && mob.entityTags().contains(APPLIED_TAG)) {
                ServerPlayer killer = resolvePlayerKiller(source);
                if (killer != null && killer.level() == level && claimDepthReward(mob)) {
                    DungeonProgressionService.awardKillPoints(killer, depthPointsForKill(mob));
                }
                DungeonEffects.death(level, mob);
                dropUpgradeMaterial(level, mob);
                dropKarsha(level, mob);
                untrackDungeonMob(mob);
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

    static boolean maySpawnRoomMobs(List<ServerPlayer> players) {
        return players != null && !players.isEmpty() && players.stream().noneMatch(DungeonService::isChecking);
    }

    static boolean maySpawnRoomMobsForGameTest(List<ServerPlayer> players) { return maySpawnRoomMobs(players); }

    private static int spawnRoomMobsWithPlayers(ServerLevel level, BlockPos roomOrigin, int roomSize,
                                                RandomSource random, List<ServerPlayer> players) {
        if ((roomSize != DungeonGenerator.CELL_SIZE && roomSize != DungeonGenerator.LARGE_SIZE)
                || !maySpawnRoomMobs(players) || spawnedThisTick >= MAX_SPAWNS_PER_TICK) return 0;

        int desiredMin = roomSize == DungeonGenerator.LARGE_SIZE ? LARGE_ROOM_MIN_MOBS : SMALL_ROOM_MIN_MOBS;
        int desiredMax = roomSize == DungeonGenerator.LARGE_SIZE ? LARGE_ROOM_MAX_MOBS : SMALL_ROOM_MAX_MOBS;
        int desired = desiredMin + random.nextInt(desiredMax - desiredMin + 1);
        int cellCenterOffset = DungeonGenerator.CELL_SIZE / 2;
        int roomCellX = Math.floorDiv(roomOrigin.getX() - DungeonGenerator.GRID_ORIGIN.getX() + cellCenterOffset,
                DungeonGenerator.CELL_SIZE);
        int roomCellZ = Math.floorDiv(roomOrigin.getZ() - DungeonGenerator.GRID_ORIGIN.getZ() + cellCenterOffset,
                DungeonGenerator.CELL_SIZE);
        ServerPlayer nearest = players.stream().min(Comparator.comparingDouble(player ->
                player.distanceToSqr(roomOrigin.getX() + roomSize / 2.0D, roomOrigin.getY(), roomOrigin.getZ() + roomSize / 2.0D))).orElse(null);
        if (nearest == null) return 0;
        int playerCellX = Math.floorDiv(nearest.blockPosition().getX() - DungeonGenerator.GRID_ORIGIN.getX() + cellCenterOffset,
                DungeonGenerator.CELL_SIZE);
        int playerCellZ = Math.floorDiv(nearest.blockPosition().getZ() - DungeonGenerator.GRID_ORIGIN.getZ() + cellCenterOffset,
                DungeonGenerator.CELL_SIZE);
        List<RoomCandidate> candidates = new ArrayList<>();
        for (int dx = -SPAWN_SEARCH_RADIUS; dx <= SPAWN_SEARCH_RADIUS; dx++)
            for (int dz = -SPAWN_SEARCH_RADIUS; dz <= SPAWN_SEARCH_RADIUS; dz++) {
            int cx = playerCellX + dx, cz = playerCellZ + dz;
            int localCap = localRoomCap(dx, dz);
            BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, cx, cz);
            boolean currentRoom = cx == roomCellX && cz == roomCellZ;
            if (!currentRoom && DungeonSavedData.get(level).cellStamp(cx, cz) != DungeonSavedData.get(level).sessionId()) continue;
            BlockPos candidateOrigin = currentRoom ? roomOrigin : origin;
            if (!level.getChunkSource().hasChunk(Math.floorDiv(candidateOrigin.getX(), 16),
                    Math.floorDiv(candidateOrigin.getZ(), 16))) continue;
            candidates.add(new RoomCandidate(cx, cz, candidateOrigin,
                    currentRoom ? roomSize : DungeonGenerator.CELL_SIZE, localCap, Math.abs(dx) + Math.abs(dz)));
        }
        candidates.sort(Comparator.comparingInt(RoomCandidate::distance));
        int highestDepth = players.stream().mapToInt(DungeonProgressionService::getDepth).max().orElse(1);
        int cap = dynamicMobCap(players.size(), highestDepth);
        List<Mob> existingMobs = snapshotDungeonMobs(level);
        int globalCount = existingMobs.size();
        List<EntityType<? extends Mob>> availableTypes = availableRoomMobTypes();
        if (globalCount >= cap || availableTypes.isEmpty()) return 0;

        int spawned = 0;
        for (int i = 0; i < desired && spawnedThisTick < MAX_SPAWNS_PER_TICK; i++) {
            if (globalCount >= cap) break;
            EntityType<? extends Mob> type = availableTypes.get(random.nextInt(availableTypes.size()));
            SpawnResult result = spawnMobWithCopies(level, type, candidates, players, nearest, random,
                    random.nextInt(3), existingMobs, globalCount, cap);
            if (result.spawned() <= 0) break;
            globalCount = result.globalCount();
            spawned += result.spawned();
        }
        return spawned;
    }

    private static Mob spawnManagedMob(ServerLevel level, EntityType<? extends Mob> type,
                                       RoomCandidate candidate, List<ServerPlayer> players,
                                       ServerPlayer fallback, RandomSource random) {
        if (candidate.localCap() <= 0 || !maySpawnRoomMobs(players)) return null;
        BlockPos safe = findSafeLocation(level, candidate, players, random);
        if (safe == null) return null;
        Mob mob = type.spawn(level, safe, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        mob.setPersistenceRequired();
        applyProgressionAtDepth(mob, averageEncounterLevelForRoom(players, candidate, fallback), random);
        mob.addTag(APPLIED_TAG);
        trackDungeonMob(mob);
        evaluateSpawnSafetyOnce(mob, players);
        DungeonEffects.spawn(level, mob);
        return mob;
    }

    /** Spawns one base mob plus 0–2 independently progressed copies under the same caps. */
    private static SpawnResult spawnMobWithCopies(ServerLevel level, EntityType<? extends Mob> type,
                                                   List<RoomCandidate> candidates, List<ServerPlayer> players,
                                                   ServerPlayer fallback, RandomSource random, int extraCopies,
                                                   List<Mob> existingMobs, int globalCount, int globalCap) {
        int spawned = 0;
        Mob base = null;
        for (RoomCandidate candidate : candidates) {
            if (candidate.localCap() <= 0
                    || countMobsInRoom(existingMobs, candidate.origin(), candidate.size()) >= candidate.localCap()) continue;
            base = spawnManagedMob(level, type, candidate, players, fallback, random);
            if (base != null) break;
        }
        if (base == null) return new SpawnResult(0, globalCount);
        spawned++;
        globalCount++;
        spawnedThisTick++;

        for (int copy = 0; copy < Math.max(0, Math.min(2, extraCopies)); copy++) {
            if (globalCount >= globalCap || spawnedThisTick >= MAX_SPAWNS_PER_TICK) break;
            Mob duplicate = null;
            for (RoomCandidate candidate : candidates) {
                if (candidate.localCap() <= 0
                        || countMobsInRoom(existingMobs, candidate.origin(), candidate.size()) >= candidate.localCap()) continue;
                duplicate = spawnManagedMob(level, type, candidate, players, fallback, random);
                if (duplicate != null) break;
            }
            if (duplicate == null) break;
            spawned++;
            globalCount++;
            spawnedThisTick++;
        }
        return new SpawnResult(spawned, globalCount);
    }

    private static BlockPos findSafeLocation(ServerLevel level, RoomCandidate room,
                                              List<ServerPlayer> players, RandomSource random) {
        for (int attempt = 0; attempt < 48; attempt++) {
            int x = room.origin().getX() + 1 + random.nextInt(room.size() - 2);
            int z = room.origin().getZ() + 1 + random.nextInt(room.size() - 2);
            int y = room.origin().getY() + 1;
            BlockPos feet = new BlockPos(x, y, z);
            if (!isSafeFooting(level, feet)) continue;
            if (DungeonGenerator.isStaticSpawnRoomPosition(feet)) continue; // permanent 3x3 spawn core
            double spawnDx = feet.getX() + 0.5D - 0.5D;
            double spawnDz = feet.getZ() + 0.5D - 0.5D;
            if (spawnDx * spawnDx + spawnDz * spawnDz
                    < (double) SAFE_PLAYER_DISTANCE * SAFE_PLAYER_DISTANCE) continue;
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

    private static int averageEncounterLevelForRoom(List<ServerPlayer> players, RoomCandidate room, ServerPlayer fallback) {
        long total = 0L;
        int count = 0;
        double maxX = room.origin().getX() + room.size();
        double maxY = room.origin().getY() + DungeonGenerator.ROOM_HEIGHT;
        double maxZ = room.origin().getZ() + room.size();
        for (ServerPlayer player : players) {
            if (player.getX() >= room.origin().getX() && player.getX() < maxX
                    && player.getY() >= room.origin().getY() && player.getY() < maxY
                    && player.getZ() >= room.origin().getZ() && player.getZ() < maxZ) {
                total += DungeonProgressionService.getEncounterLevel(player);
                count++;
            }
        }
        return count == 0 ? DungeonProgressionService.getEncounterLevel(fallback) : (int) (total / count);
    }

    static void applyProgressionAtDepth(Mob mob, int depth, RandomSource random) {
        int level = levelForDepth(depth);
        Rarity rarity = rollRarity(random, level);
        Map<Trait, Integer> traits = selectTraitCounts(rarity, level, random);

        ScaledAttributes scaled = scaleAttributes(
                baseAttribute(mob, Attributes.MAX_HEALTH, 20.0D),
                baseAttribute(mob, Attributes.ATTACK_DAMAGE, 3.0D),
                baseAttribute(mob, Attributes.ARMOR, 0.0D),
                baseAttribute(mob, Attributes.ARMOR_TOUGHNESS, 0.0D),
                baseAttribute(mob, Attributes.KNOCKBACK_RESISTANCE, 0.0D),
                level, rarity);
        setAttribute(mob, Attributes.MAX_HEALTH, scaled.health());
        setAttribute(mob, Attributes.ATTACK_DAMAGE, scaled.damage());
        setAttribute(mob, Attributes.ARMOR, scaled.armor());
        setAttribute(mob, Attributes.ARMOR_TOUGHNESS, scaled.toughness());
        setAttribute(mob, Attributes.KNOCKBACK_RESISTANCE, scaled.knockbackResistance());
        mob.setHealth(mob.getMaxHealth());

        for (Map.Entry<Trait, Integer> trait : traits.entrySet()) applyTrait(mob, trait.getKey(), trait.getValue());
        equipRoleGear(mob, equipmentQualityIndex(level, rarity), rarity, random);

        mob.addTag(LEVEL_PREFIX + level);
        mob.addTag(LEVEL_BAND_PREFIX + levelBand(level));
        mob.addTag(RARITY_PREFIX + rarity.name().toLowerCase(Locale.ROOT));
        mob.setCustomName(formatNameplate(Component.literal(variantName(mob)), rarity, level, mob));
        // Dungeon labels are rendered by the client-side Named Loot-style renderer after line-of-sight checks.
        mob.setCustomNameVisible(false);
    }

    private static void setAttribute(Mob mob, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) instance.setBaseValue(safeAttributeValue(value, 0.0D, MAX_ATTRIBUTE_VALUE));
    }

    private static double baseAttribute(Mob mob, Holder<net.minecraft.world.entity.ai.attributes.Attribute> key, double fallback) {
        AttributeInstance attribute = mob.getAttribute(key);
        if (attribute == null || !Double.isFinite(attribute.getBaseValue())) return fallback;
        return Math.max(0.0D, attribute.getBaseValue());
    }

    private static ScaledAttributes scaleAttributes(double baseHealth, double baseDamage, double baseArmor,
                                                     double baseToughness, double baseKnockback,
                                                     int level, Rarity rarity) {
        int safeLevel = Math.max(1, level);
        double r = Math.pow(safeLevel - 1.0D, 0.85D);
        double q = Math.pow(safeLevel - 1.0D, 0.70D);
        return new ScaledAttributes(
                safeAttributeValue(baseHealth * (1.0D + 0.10D * r) * rarity.healthMultiplier, 1.0D, MAX_ATTRIBUTE_VALUE),
                safeAttributeValue(baseDamage * (1.0D + 0.045D * r) * rarity.damageMultiplier, 0.0D, MAX_ATTRIBUTE_VALUE),
                safeAttributeValue(baseArmor + 0.45D * q + rarity.armorBonus, 0.0D, MAX_ATTRIBUTE_VALUE),
                safeAttributeValue(baseToughness + 0.12D * q + rarity.toughnessBonus, 0.0D, MAX_ATTRIBUTE_VALUE),
                safeAttributeValue(baseKnockback + 0.015D * q + rarity.knockbackBonus, 0.0D, 1.0D));
    }

    private static double safeAttributeValue(double value, double min, double max) {
        if (Double.isNaN(value) || value == Double.NEGATIVE_INFINITY) return min;
        if (value == Double.POSITIVE_INFINITY) return max;
        return Math.max(min, Math.min(max, value));
    }

    private static int equipmentQualityIndex(int level, Rarity rarity) {
        int levelContribution = (levelBand(level) - 1) / 2;
        int rarityContribution = rarity.ordinal() / 2;
        return Math.min(5, levelContribution + rarityContribution);
    }

    private static int traitCountForRoll(Rarity rarity, int level, int roll) {
        int normalizedRoll = Math.floorMod(roll, RARITY_ROLL_RANGE);
        return switch (rarity) {
            case COMMON -> normalizedRoll < 5_000 ? 0 : 1;
            case UNCOMMON -> 1;
            case RARE -> normalizedRoll < 6_000 ? 1 : 2;
            case EPIC -> normalizedRoll < 5_000 ? 2 : 3;
            case LEGENDARY -> normalizedRoll < 5_000 ? 3 : 4;
            case MYTHIC -> 4 + (Math.max(1, level) - 1) / 50;
        };
    }

    /** Weighted selection with replacement; high-level counts use O(number of Trait types) apportionment. */
    private static Map<Trait, Integer> selectTraitCounts(Rarity rarity, int level, RandomSource random) {
        int requested = traitCountForRoll(rarity, level, random.nextInt(RARITY_ROLL_RANGE));
        Map<Trait, Integer> counts = new HashMap<>();
        if (requested <= 0) return counts;
        Trait[] traits = Trait.values();
        int totalWeight = 0;
        for (Trait trait : traits) totalWeight += traitWeight(trait, level);
        if (requested <= 512) {
            for (int i = 0; i < requested; i++) {
                int roll = random.nextInt(totalWeight);
                for (Trait trait : traits) {
                    int weight = traitWeight(trait, level);
                    if (roll < weight) { counts.merge(trait, 1, Integer::sum); break; }
                    roll -= weight;
                }
            }
            return counts;
        }
        int allocated = 0;
        for (Trait trait : traits) {
            int count = (int) ((long) requested * traitWeight(trait, level) / totalWeight);
            if (count > 0) counts.put(trait, count);
            allocated += count;
        }
        for (int i = allocated; i < requested; i++) {
            int roll = random.nextInt(totalWeight);
            for (Trait trait : traits) {
                int weight = traitWeight(trait, level);
                if (roll < weight) { counts.merge(trait, 1, Integer::sum); break; }
                roll -= weight;
            }
        }
        return counts;
    }

    private static int traitWeight(Trait trait, int level) {
        int safeLevel = Math.max(1, level);
        return switch (trait) {
            case SWIFT, BRUTAL, RESILIENT -> 100;
            case VENOMOUS, REGENERATION -> safeLevel <= 4 ? 10 : safeLevel <= 9 ? 60 : 100;
            case UNSTOPPABLE -> safeLevel <= 4 ? 2 : safeLevel <= 9 ? 10 : safeLevel <= 19 ? 60 : 100;
        };
    }

    static int levelForDepth(int depth) { return Math.max(1, depth); }

    private static int levelBand(int level) {
        int safeLevel = Math.max(1, level);
        return safeLevel < 10 ? 1 : (safeLevel - 10) / 10 + 2;
    }

    private static int traitCount(Mob mob, Trait trait) {
        if (mob == null) return 0;
        String prefix = TRAIT_PREFIX + trait.name().toLowerCase(Locale.ROOT);
        int count = 0;
        for (String tag : mob.entityTags()) {
            if (tag.equals(prefix)) count = Math.max(count, 1);
            else if (tag.startsWith(prefix + "_")) {
                try { count = Math.max(count, Math.max(0, Integer.parseInt(tag.substring(prefix.length() + 1)))); }
                catch (NumberFormatException ignored) { count = Math.max(count, 1); }
            }
        }
        return count;
    }

    private static void storeTraitCount(Mob mob, Trait trait, int count) {
        String prefix = TRAIT_PREFIX + trait.name().toLowerCase(Locale.ROOT);
        for (String tag : new ArrayList<>(mob.entityTags()))
            if (tag.equals(prefix) || tag.startsWith(prefix + "_")) mob.removeTag(tag);
        if (count > 0) mob.addTag(prefix + "_" + count);
    }

    private static void applyTrait(Mob mob, Trait trait, int stacks) {
        if (mob == null || stacks <= 0) return;
        int totalStacks = (int) Math.min(Integer.MAX_VALUE, (long) traitCount(mob, trait) + stacks);
        switch (trait) {
            case SWIFT -> multiplyAttribute(mob, Attributes.MOVEMENT_SPEED,
                    1.0D + (swiftMultiplier(mob) - 1.0D) * (1.0D + Math.log10(stacks)));
            case BRUTAL -> {
                multiplyAttribute(mob, Attributes.ATTACK_DAMAGE, 1.0D + 0.25D * stacks);
                if (!isRangedSpecies(mob)) multiplyAttribute(mob, Attributes.MOVEMENT_SPEED,
                        Math.max(0.10D, 0.90D - 0.10D * Math.log10(stacks)));
            }
            case RESILIENT -> addAttribute(mob, Attributes.ARMOR, 4.0D * stacks);
            case VENOMOUS, REGENERATION -> { }
            case UNSTOPPABLE -> {
                AttributeInstance attribute = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
                if (attribute != null) attribute.setBaseValue(safeAttributeValue(
                        Math.max(attribute.getBaseValue(), 0.75D + 0.05D * (stacks - 1L)), 0.0D, 1.0D));
            }
        }
        storeTraitCount(mob, trait, totalStacks);
    }

    private static double swiftMultiplier(Mob mob) {
        if (mob.getType() == EntityTypes.SPIDER || mob.getType() == EntityTypes.CAVE_SPIDER) return 1.25D;
        if (isRangedSpecies(mob)) return 1.10D;
        if (mob.getType() == EntityTypes.WITHER_SKELETON) return 1.12D;
        return 1.15D;
    }

    private static boolean isRangedSpecies(Mob mob) {
        return mob.getType() == EntityTypes.SKELETON || mob.getType() == EntityTypes.STRAY
                || mob.getType() == EntityTypes.BOGGED;
    }

    private static boolean supportsShield(Mob mob) {
        return mob.getType() != EntityTypes.SPIDER && mob.getType() != EntityTypes.CAVE_SPIDER;
    }

    private static boolean hasTrait(Mob mob, Trait trait) { return traitCount(mob, trait) > 0; }

    private static MobEffectInstance venomousEffect(Mob attacker) {
        int stacks = Math.max(1, traitCount(attacker, Trait.VENOMOUS));
        int amplifier = Math.min(255, 31 - Integer.numberOfLeadingZeros(stacks));
        if (attacker.getType() == EntityTypes.STRAY)
            return new MobEffectInstance(MobEffects.SLOWNESS, 100, Math.min(255, amplifier + 1), false, true, true);
        if (attacker.getType() == EntityTypes.WITHER_SKELETON)
            return new MobEffectInstance(MobEffects.WITHER, 100, amplifier, false, true, true);
        if (attacker.getType() == EntityTypes.CAVE_SPIDER)
            return new MobEffectInstance(MobEffects.POISON, 160, amplifier, false, true, true);
        if (attacker.getType() == EntityTypes.SPIDER)
            return new MobEffectInstance(MobEffects.POISON, 100, amplifier, false, true, true);
        return new MobEffectInstance(MobEffects.POISON, 80, amplifier, false, true, true);
    }

    private static RegenerationProfile regenerationProfile(Mob mob) {
        if (mob.getType() == EntityTypes.CAVE_SPIDER) return new RegenerationProfile(60, 0.75F);
        if (mob.getType() == EntityTypes.SPIDER) return new RegenerationProfile(45, 0.75F);
        if (mob.getType() == EntityTypes.WITHER_SKELETON) return new RegenerationProfile(60, 1.0F);
        if (isRangedSpecies(mob)) return new RegenerationProfile(60, 0.75F);
        return new RegenerationProfile(50, 1.0F);
    }

    private static void tickRegeneration(Mob mob) {
        if (!mob.isAlive() || !hasTrait(mob, Trait.REGENERATION)) return;
        RegenerationProfile profile = regenerationProfile(mob);
        if (mob.tickCount % profile.intervalTicks() != 0) return;
        applyRegenerationHeal(mob);
    }

    private static void applyRegenerationHeal(Mob mob) {
        if (mob.isAlive() && hasTrait(mob, Trait.REGENERATION)) {
            int stacks = traitCount(mob, Trait.REGENERATION);
            float healing = (float) Math.min(MAX_ATTRIBUTE_VALUE,
                    regenerationProfile(mob).healAmount() * (1.0D + Math.log10(Math.max(1, stacks))));
            mob.heal(healing);
        }
    }

    private static Mob resolveDungeonAttacker(net.minecraft.world.damagesource.DamageSource source) {
        return resolveDungeonAttacker(source.getEntity(), source.getDirectEntity());
    }

    private static Mob resolveDungeonAttacker(Entity causing, Entity direct) {
        if (causing instanceof Mob mob) return mob;
        if (direct instanceof Mob mob) return mob;
        if (direct instanceof Projectile projectile && projectile.getOwner() instanceof Mob owner) return owner;
        return null;
    }

    private static boolean shouldBlockDungeonFriendlyFire(LivingEntity victim,
                                                           net.minecraft.world.damagesource.DamageSource source) {
        return shouldBlockDungeonFriendlyFire(victim, resolveDungeonAttacker(source));
    }

    private static boolean shouldBlockDungeonFriendlyFire(LivingEntity victim, Mob attacker) {
        return isDungeonMob(victim) && attacker != null && isDungeonMob(attacker);
    }

    private static void clearFriendlyDungeonTarget(Mob mob) {
        if (mob != null && mob.getTarget() instanceof Mob target && isDungeonMob(target)) {
            mob.setTarget(null);
        }
    }

    private static void applyVenomousDamageEffect(LivingEntity victim, Entity causing, Entity direct,
                                                   float damageTaken, boolean blocked) {
        if (blocked || damageTaken <= 0.0F) return;
        Mob attacker = resolveDungeonAttacker(causing, direct);
        if (attacker == null || !isDungeonMob(attacker) || !hasTrait(attacker, Trait.VENOMOUS)) return;
        victim.addEffect(venomousEffect(attacker));
    }


    private static void multiplyAttribute(Mob mob,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> key, double multiplier) {
        AttributeInstance attribute = mob.getAttribute(key);
        if (attribute != null) attribute.setBaseValue(safeAttributeValue(attribute.getBaseValue() * multiplier, 0.0D, MAX_ATTRIBUTE_VALUE));
    }

    private static void addAttribute(Mob mob,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> key, double amount) {
        AttributeInstance attribute = mob.getAttribute(key);
        if (attribute != null) attribute.setBaseValue(safeAttributeValue(attribute.getBaseValue() + amount, 0.0D, MAX_ATTRIBUTE_VALUE));
    }

    private static boolean isDungeonMob(Entity entity) {
        // The private tag is only assigned by the Dungeon room spawner; keep loot filtering
        // compatible with GameTests and prevent vanilla drops for every managed Dungeon mob.
        return entity instanceof Mob mob && mob.entityTags().contains(APPLIED_TAG);
    }
    static boolean isDungeonMobForAreaDamage(Entity entity) { return isDungeonMob(entity); }


    private static void clearVanillaLoot(Entity entity, List<ItemStack> drops) {
        if (isDungeonMob(entity)) drops.clear();
    }

    private static void equipRoleGear(Mob mob, int qualityIndex, Rarity rarity, RandomSource random) {
        net.minecraft.world.item.Item[] helmets = {Items.LEATHER_HELMET, Items.COPPER_HELMET, Items.CHAINMAIL_HELMET,
                Items.IRON_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET};
        net.minecraft.world.item.Item[] chest = {Items.LEATHER_CHESTPLATE, Items.COPPER_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE,
                Items.IRON_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE};
        net.minecraft.world.item.Item[] legs = {Items.LEATHER_LEGGINGS, Items.COPPER_LEGGINGS, Items.CHAINMAIL_LEGGINGS,
                Items.IRON_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS};
        net.minecraft.world.item.Item[] boots = {Items.LEATHER_BOOTS, Items.COPPER_BOOTS, Items.CHAINMAIL_BOOTS,
                Items.IRON_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS};
        boolean resilient = hasTrait(mob, Trait.RESILIENT);
        boolean heavy = resilient || hasTrait(mob, Trait.UNSTOPPABLE) || hasTrait(mob, Trait.BRUTAL);
        boolean light = !heavy && (hasTrait(mob, Trait.SWIFT) || hasTrait(mob, Trait.VENOMOUS));
        int index = Math.max(0, Math.min(5, qualityIndex + (heavy ? 1 : light ? -1 : 0)));
        float headChance = heavy ? 1.0F : light ? 0.60F : 0.85F;
        float chestChance = heavy ? 0.90F : light ? 0.25F : 0.45F;
        float legsChance = heavy ? 0.80F : light ? 0.20F : 0.35F;
        float bootsChance = heavy ? 0.90F : light ? 0.45F : 0.55F;
        if (resilient) headChance = chestChance = legsChance = bootsChance = 1.0F;
        if (random.nextFloat() < headChance) mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(helmets[index]));
        if (random.nextFloat() < chestChance) mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest[index]));
        if (random.nextFloat() < legsChance) mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(legs[index]));
        if (random.nextFloat() < bootsChance) mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(boots[index]));

        if (resilient && supportsShield(mob)) mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));

        net.minecraft.world.item.Item weapon = chooseWeaponForLoadout(mob, index, rarity, random);
        if (weapon == Items.BOW || weapon == Items.CROSSBOW) {
            equipRangedWeapon(mob, weapon == Items.CROSSBOW);
        } else {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon));
        }

        if (mob.level() instanceof ServerLevel level) {
            List<Holder<Enchantment>> eligible = eligibleDungeonEnchantments(level);
            int enchantmentPower = enchantmentPower(qualityIndex, rarity,
                    hasTrait(mob, Trait.BRUTAL));
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = mob.getItemBySlot(slot);
                if (stack != null && !stack.isEmpty()) {
                    if (isArmorSlot(slot) && random.nextFloat() < 0.45F)
                        applyRandomArmorTrim(level, stack, random);
                    enchantEquipment(stack, enchantmentPower, random, eligible);
                }
            }
            if (hasTrait(mob, Trait.BRUTAL) && mob.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW))
                ensureBrutalBowPower(level, mob.getItemBySlot(EquipmentSlot.MAINHAND), qualityIndex, rarity);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) mob.setDropChance(slot, 0.0F);
    }

    private static net.minecraft.world.item.Item chooseWeaponForLoadout(Mob mob, int qualityIndex,
                                                                          Rarity rarity, RandomSource random) {
        if (isRangedSpecies(mob) && hasTrait(mob, Trait.BRUTAL)) return Items.BOW;
        float rangedChance = Math.min(0.42F, 0.25F + rarity.ordinal() * 0.025F
                + Math.min(0.06F, qualityIndex * 0.01F));
        if (random.nextFloat() < rangedChance) {
            return random.nextFloat() < 0.70F ? Items.BOW : Items.CROSSBOW;
        }
        boolean axe = hasTrait(mob, Trait.BRUTAL) || hasTrait(mob, Trait.UNSTOPPABLE)
                || random.nextFloat() < 0.20F;
        return weaponForQualityIndex(axe, qualityIndex);
    }

    private static void equipRangedWeapon(Mob mob, boolean crossbow) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(crossbow ? Items.CROSSBOW : Items.BOW));
        if ((crossbow || !isRangedSpecies(mob)) && mob.entityTags().add(RANGED_GOAL_TAG)) {
            ((MobGoalSelectorAccessor) (Object) mob).arcanevault$getGoalSelector()
                    .addGoal(1, new DungeonRangedAttackGoal(mob));
        }
    }

    private static net.minecraft.world.item.Item weaponForQualityIndex(boolean axe, int qualityIndex) {
        int index = Math.max(0, Math.min(5, qualityIndex));
        if (axe) {
            if (index >= 5) return Items.NETHERITE_AXE;
            if (index >= 4) return Items.DIAMOND_AXE;
            if (index >= 2) return Items.IRON_AXE;
            if (index >= 1) return Items.COPPER_AXE;
            return Items.STONE_AXE;
        }
        if (index >= 5) return Items.NETHERITE_SWORD;
        if (index >= 4) return Items.DIAMOND_SWORD;
        if (index >= 2) return Items.IRON_SWORD;
        if (index >= 1) return Items.COPPER_SWORD;
        return Items.STONE_SWORD;
    }

    private static boolean isArmorSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
                || slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
    }

    private static boolean applyRandomArmorTrim(ServerLevel level, ItemStack stack, RandomSource random) {
        if (level == null || stack == null || stack.isEmpty()) return false;
        List<Holder.Reference<TrimMaterial>> materials = level.registryAccess()
                .lookupOrThrow(Registries.TRIM_MATERIAL).listElements().toList();
        List<Holder.Reference<TrimPattern>> patterns = level.registryAccess()
                .lookupOrThrow(Registries.TRIM_PATTERN).listElements().toList();
        if (materials.isEmpty() || patterns.isEmpty()) return false;
        Holder<TrimMaterial> material = materials.get(random.nextInt(materials.size()));
        Holder<TrimPattern> pattern = patterns.get(random.nextInt(patterns.size()));
        stack.set(DataComponents.TRIM, new ArmorTrim(material, pattern));
        return true;
    }

    private static List<Holder<Enchantment>> eligibleDungeonEnchantments(ServerLevel level) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(holder -> holder.unwrapKey().map(key -> {
                    String namespace = key.identifier().getNamespace();
                    return namespace.equals("minecraft") || namespace.equals(ArcaneVault.MOD_ID);
                }).orElse(false))
                .filter(holder -> !holder.is(QUEST_GATED_ENCHANTMENTS))
                .map(holder -> (Holder<Enchantment>) holder)
                .toList();
    }

    private static int enchantmentPower(int qualityIndex, Rarity rarity, boolean brutal) {
        return 8 + Math.max(0, qualityIndex) * 3 + rarity.ordinal() * 2 + (brutal ? 3 : 0);
    }

    private static void enchantEquipment(ItemStack stack, int enchantmentPower, RandomSource random,
                                         List<Holder<Enchantment>> eligible) {
        List<EnchantmentInstance> selected = EnchantmentHelper.selectEnchantment(
                random, stack, enchantmentPower, eligible.stream());
        for (EnchantmentInstance enchantment : selected)
            stack.enchant(enchantment.enchantment(), enchantment.level());
    }
    static void enchantContainerEquipment(ServerLevel level, ItemStack stack, int qualityIndex,
                                           Rarity rarity, double score, RandomSource random) {
        if (random.nextFloat() >= 0.20F + 0.30F * (float) Math.max(0.0D, Math.min(1.0D, score))) return;
        int power = enchantmentPower(qualityIndex, rarity, false);
        enchantEquipment(stack, power, random, eligibleDungeonEnchantments(level));
    }

    /** Brutal ranged profiles need projectile damage, not only the unused melee Attack Damage attribute. */
    private static void ensureBrutalBowPower(ServerLevel level, ItemStack bow, int qualityIndex, Rarity rarity) {
        ResourceKey<Enchantment> powerKey = ResourceKey.create(Registries.ENCHANTMENT,
                Identifier.fromNamespaceAndPath("minecraft", "power"));
        Holder.Reference<Enchantment> power = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .get(powerKey).orElse(null);
        if (power == null || !power.value().isSupportedItem(bow)) return;
        int desiredLevel = Math.min(5, 1 + Math.max(0, qualityIndex) + rarity.ordinal() / 3);
        ItemEnchantments existing = EnchantmentHelper.getEnchantmentsForCrafting(bow);
        bow.enchant(power, Math.max(desiredLevel, existing.getLevel(power)));
    }

    private static void tickShieldGuard(Mob mob) {
        Integer disabledUntil = SHIELD_DISABLED_UNTIL.get(mob.getUUID());
        if (disabledUntil != null) {
            if (mob.tickCount < disabledUntil) {
                if (mob.isUsingItem()) mob.stopUsingItem();
                return;
            }
            SHIELD_DISABLED_UNTIL.remove(mob.getUUID());
        }
        // Alternate two seconds of guarding with two seconds of vulnerability.
        if (Math.floorMod(mob.tickCount, 80) >= 40) {
            if (mob.isUsingItem()) mob.stopUsingItem();
            return;
        }
        ItemStack offhand = mob.getItemBySlot(EquipmentSlot.OFFHAND);
        boolean usingShield = mob.isUsingItem() && mob.getUseItem().is(Items.SHIELD);
        if (offhand == null || !offhand.is(Items.SHIELD)) {
            if (usingShield) mob.stopUsingItem();
            return;
        }
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || mob.distanceToSqr(target) > 25.0D) {
            if (usingShield) mob.stopUsingItem();
            return;
        }
        double dx = target.getX() - mob.getX();
        double dz = target.getZ() - mob.getZ();
        if (dx * dx + dz * dz > 1.0E-6D) {
            float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
        }
        if (!usingShield) {
            if (mob.isUsingItem()) mob.stopUsingItem();
            mob.startUsingItem(InteractionHand.OFF_HAND);
        }
    }

    private static void dropUpgradeMaterial(ServerLevel level, Mob mob) {
        int mobLevel = readTagNumber(mob, LEVEL_PREFIX, 1);
        Rarity rarity = readRarity(mob);
        double score = lootScore(mobLevel, rarity);
        int netheriteBasis = netheriteDropChanceBasis(score); // 0.05%–1.00%
        net.minecraft.world.item.Item material;
        if (level.getRandom().nextInt(10_000) < netheriteBasis) material = Items.NETHERITE_INGOT;
        else {
            int adjusted = level.getRandom().nextInt(10_000);
            int[] weights = materialDropWeights(score);
            int diamond = weights[0], gold = weights[1], iron = weights[2], copper = weights[3];
            if (adjusted < diamond) material = Items.DIAMOND;
            else if (adjusted < diamond + gold) material = Items.GOLD_INGOT;
            else if (adjusted < diamond + gold + iron) material = Items.IRON_INGOT;
            else if (adjusted < diamond + gold + iron + copper) material = Items.COPPER_INGOT;
            else material = Items.COAL;
        }
        int count = material == Items.NETHERITE_INGOT || material == Items.DIAMOND ? 1
                : 1 + level.getRandom().nextInt(1 + Math.min(2, mobLevel / 10));
        ItemStack stack = new ItemStack(material, count);
        level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level,
                mob.getX(), mob.getY() + 0.2D, mob.getZ(), stack));
    }

    static double lootScore(int level, Rarity rarity) {
        int safeLevel = Math.max(1, level);
        double rarityScore = rarity.ordinal() * 0.20D;
        double levelScore = 1.0D - Math.exp(-(safeLevel - 1) / 25.0D);
        return Math.max(0.0D, Math.min(1.0D, 0.60D * rarityScore + 0.40D * levelScore));
    }

    private static int[] materialDropWeights(double score) {
        double safeScore = Math.max(0.0D, Math.min(1.0D, score));
        return new int[] {
                (int) Math.round(100.0D + 2100.0D * safeScore),
                (int) Math.round(500.0D + 2500.0D * safeScore),
                (int) Math.round(1800.0D + 1020.0D * safeScore),
                (int) Math.round(2330.0D - 850.0D * safeScore)
        };
    }

    private static int netheriteDropChanceBasis(double score) {
        return Math.max(5, Math.min(100,
                (int) Math.round(5.0D + 95.0D * Math.max(0.0D, Math.min(1.0D, score)))));
    }

    private static Rarity readRarity(Mob mob) {
        for (Rarity rarity : Rarity.values()) {
            if (mob.entityTags().contains(RARITY_PREFIX + rarity.name().toLowerCase(Locale.ROOT))) return rarity;
        }
        return Rarity.COMMON;
    }

    static double karshaDropChance(int level, Rarity rarity) {
        double rarityBonus = switch (rarity) {
            case COMMON -> 0.0D;
            case UNCOMMON -> 0.03D;
            case RARE -> 0.06D;
            case EPIC -> 0.10D;
            case LEGENDARY -> 0.14D;
            case MYTHIC -> 0.18D;
        };
        int safeLevel = Math.max(1, level);
        return Math.min(0.60D, 0.05D + 0.0035D * Math.pow(safeLevel - 1, 0.75D) + rarityBonus);
    }

    static int karshaQuantity(int level, Rarity rarity) {
        int quantityBonus = switch (rarity) {
            case COMMON, UNCOMMON -> 0;
            case RARE, EPIC -> 1;
            case LEGENDARY -> 2;
            case MYTHIC -> 3;
        };
        return 1 + Math.max(0, (Math.max(1, level) - 1) / 30) + quantityBonus;
    }

    private static void dropKarsha(ServerLevel level, Mob mob) {
        int mobLevel = readTagNumber(mob, LEVEL_PREFIX, 1);
        Rarity rarity = readRarity(mob);
        if (level.getRandom().nextDouble() >= karshaDropChance(mobLevel, rarity)) return;
        spawnKarshaStacks(level, mob, karshaQuantity(mobLevel, rarity));
    }

    private static void spawnKarshaStacks(ServerLevel level, Mob mob, int quantity) {
        int remaining = Math.max(0, quantity);
        while (remaining > 0) {
            int stackCount = Math.min(64, remaining);
            ItemStack stack = KarshaItem.createStack(stackCount);
            level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level,
                    mob.getX(), mob.getY() + 0.2D, mob.getZ(), stack));
            remaining -= stackCount;
        }
    }

    private static int scaledDungeonExperience(int vanillaBase, int level, Rarity rarity) {
        if (vanillaBase <= 0) return 0;
        int safeLevel = Math.max(1, level);
        double rarityMultiplier = switch (rarity) {
            case COMMON -> 1.00D;
            case UNCOMMON -> 1.15D;
            case RARE -> 1.35D;
            case EPIC -> 1.65D;
            case LEGENDARY -> 2.00D;
            case MYTHIC -> 2.50D;
        };
        double scaled = vanillaBase * 5.0D
                * (1.0D + 0.035D * Math.pow(safeLevel - 1, 0.80D))
                * rarityMultiplier;
        if (!Double.isFinite(scaled)) return Integer.MAX_VALUE;
        return (int) Math.max(1L, Math.min((long) Integer.MAX_VALUE, Math.round(scaled)));
    }

    public static boolean isDungeonMobForExperienceMixin(Mob mob) {
        return mob.entityTags().contains(APPLIED_TAG);
    }

    public static int scaleDungeonExperienceForMixin(Mob mob, int vanillaBase) {
        return scaledDungeonExperience(vanillaBase, readTagNumber(mob, LEVEL_PREFIX, 1), readRarity(mob));
    }

    private static ServerPlayer resolvePlayerKiller(net.minecraft.world.damagesource.DamageSource source) {
        Entity causing = source.getEntity();
        if (causing instanceof ServerPlayer player) return player;
        Entity direct = source.getDirectEntity();
        if (direct instanceof ServerPlayer player) return player;
        if (direct instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer player) return player;
        return null;
    }

    private static boolean claimDepthReward(Mob mob) {
        if (mob == null || mob.entityTags().contains(DEPTH_REWARD_TAG)) return false;
        mob.addTag(DEPTH_REWARD_TAG);
        return true;
    }

    private static int depthPointsForKill(Mob mob) {
        int level = readTagNumber(mob, LEVEL_PREFIX, 1);
        Rarity rarity = readRarity(mob);
        long traitTotal = java.util.Arrays.stream(Trait.values()).mapToLong(trait -> traitCount(mob, trait)).sum();
        int traits = (int) Math.min(Integer.MAX_VALUE, traitTotal);
        return depthPointsForKill(level, rarity, traits);
    }

    private static int depthPointsForKill(int level, Rarity rarity, int traitCount) {
        int base = switch (rarity) {
            case COMMON -> 1;
            case UNCOMMON -> 2;
            case RARE -> 3;
            case EPIC -> 5;
            case LEGENDARY -> 8;
            case MYTHIC -> 12;
        };
        long points = (long) base + Math.max(1, level) / 10L + Math.max(0, traitCount);
        return (int) Math.min(Integer.MAX_VALUE, points);
    }

    static int depthPointsForKillForGameTest(int level, String rarity, int traitCount) {
        Rarity parsed;
        try {
            parsed = Rarity.valueOf(rarity == null ? "COMMON" : rarity.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            parsed = Rarity.COMMON;
        }
        return depthPointsForKill(level, parsed, traitCount);
    }

    private static int readTagNumber(Mob mob, String prefix, int fallback) {
        for (String tag : mob.entityTags()) if (tag.startsWith(prefix)) {
            try { return Math.max(1, Integer.parseInt(tag.substring(prefix.length()))); }
            catch (NumberFormatException ignored) { return fallback; }
        }
        return fallback;
    }

    private static boolean evaluateSpawnSafetyOnce(Mob mob, List<ServerPlayer> players) {
        if (mob == null || !mob.isAlive() || !(mob.level() instanceof ServerLevel)) return false;
        if (mob.entityTags().contains(SAFE_ZONE_EVALUATED_TAG)) return true;
        List<ServerPlayer> activePlayers = players == null ? List.of() : players.stream()
                .filter(player -> player != null && player.isAlive() && player.level() == mob.level()).toList();
        if (!isInsideProtectedSafeZone(mob, activePlayers)) {
            mob.addTag(SAFE_ZONE_EVALUATED_TAG);
            return true;
        }
        if (!relocateOutsideProtectedSafeZone(mob, activePlayers)) return false;
        mob.addTag(SAFE_ZONE_EVALUATED_TAG);
        return true;
    }

    static boolean auditInitialSpawnArea(ServerLevel level) {
        if (level == null) return false;
        List<ServerPlayer> players = level.players().stream().filter(ServerPlayer::isAlive).toList();
        for (Mob mob : new ArrayList<>(snapshotDungeonMobs(level))) evaluateSpawnSafetyOnce(mob, players);
        return snapshotDungeonMobs(level).stream().noneMatch(DungeonMobService::isInsideInitialSpawnSafeZone);
    }

    private static boolean isInsideInitialSpawnSafeZone(Entity entity) {
        double dx = entity.getX() - 0.5D;
        double dz = entity.getZ() - 0.5D;
        return dx * dx + dz * dz < (double) SAFE_PLAYER_DISTANCE * SAFE_PLAYER_DISTANCE;
    }

    /** Protect every Mob in Spawn Safe Room, including unmanaged vanilla entities. */
    private static void purgeMobsFromInitialSpawnSafeZone(ServerLevel level) {
        AABB bounds = new AABB(-SAFE_PLAYER_DISTANCE, level.getMinY(), -SAFE_PLAYER_DISTANCE,
                SAFE_PLAYER_DISTANCE + 1.0D, level.getMaxY() + 1.0D, SAFE_PLAYER_DISTANCE + 1.0D);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, bounds,
                DungeonMobService::isInsideInitialSpawnSafeZone)) {
            mob.discard();
            untrackDungeonMob(mob);
        }
    }

    static boolean auditInitialSpawnAreaForGameTest(ServerLevel level) {
        return auditInitialSpawnArea(level);
    }

    private static void tickTrackedDungeonMobs(ServerLevel level, List<ServerPlayer> activePlayers) {
        purgeMobsFromInitialSpawnSafeZone(level);
        List<AABB> playerAreas = activePlayers.stream()
                .map(player -> player.getBoundingBox().inflate(64.0D)).toList();
        AABB initialSpawnSafeArea = new AABB(-24.0D, level.getMinY(), -24.0D,
                25.0D, level.getMaxY() + 1.0D, 25.0D);
        for (Mob mob : new ArrayList<>(snapshotDungeonMobs(level))) {
            if (mob == null || mob.isRemoved() || !mob.isAlive()) {
                untrackDungeonMob(mob);
                continue;
            }
            if (isFartherThan100BlocksFromEveryPlayer(mob, activePlayers)) {
                mob.discard();
                untrackDungeonMob(mob);
                continue;
            }
            // Permanent spawn protection is enforced continuously, not only at spawn/load time.
            if (isInsideInitialSpawnSafeZone(mob)) {
                mob.discard();
                untrackDungeonMob(mob);
                continue;
            }
            if (!mob.entityTags().contains(SAFE_ZONE_EVALUATED_TAG)) {
                boolean insideSafeZoneAtEvaluation = isInsideProtectedSafeZone(mob, activePlayers);
                evaluateSpawnSafetyOnce(mob, activePlayers);
                if (insideSafeZoneAtEvaluation || !mob.entityTags().contains(SAFE_ZONE_EVALUATED_TAG)) {
                    clearFriendlyDungeonTarget(mob);
                    continue;
                }
            }

            AABB mobBounds = mob.getBoundingBox();
            boolean relevant = initialSpawnSafeArea.intersects(mobBounds);
            for (int i = 0; !relevant && i < playerAreas.size(); i++) {
                relevant = playerAreas.get(i).intersects(mobBounds);
            }
            if (!relevant) continue;
            clearFriendlyDungeonTarget(mob);
            tickRegeneration(mob);
            tickShieldGuard(mob);
        }
    }

    static void tickTrackedDungeonMobsForGameTest(ServerLevel level, List<ServerPlayer> activePlayers) {
        tickTrackedDungeonMobs(level, activePlayers);
    }

    private static boolean isFartherThan100BlocksFromEveryPlayer(Mob mob, List<ServerPlayer> players) {
        if (mob == null) return true;
        if (players == null || players.isEmpty()) return true;
        double maximumDistanceSquared = 100.0D * 100.0D;
        for (ServerPlayer player : players) {
            if (player != null && player.isAlive() && player.level() == mob.level()
                    && mob.distanceToSqr(player) <= maximumDistanceSquared) return false;
        }
        return true;
    }

    static boolean isFartherThan100BlocksFromEveryPlayerForGameTest(Mob mob, List<ServerPlayer> players) {
        return isFartherThan100BlocksFromEveryPlayer(mob, players);
    }

    private static boolean isInsideProtectedSafeZone(Mob mob, List<ServerPlayer> players) {
        if (mob == null || !mob.isAlive()) return false;
        if (mob.level() instanceof ServerLevel level
                && DungeonSafeAreaService.isInsideSafeArea(level, mob.blockPosition())) return true;
        double spawnDx = mob.getX() - 0.5D;
        double spawnDz = mob.getZ() - 0.5D;
        if (spawnDx * spawnDx + spawnDz * spawnDz
                < (double) SAFE_PLAYER_DISTANCE * SAFE_PLAYER_DISTANCE) return true;
        return players.stream().anyMatch(player -> player.distanceToSqr(mob)
                < (double) SAFE_PLAYER_DISTANCE * SAFE_PLAYER_DISTANCE);
    }

    /**
     * Moves a managed Dungeon mob out of the 24-block spawn/player safety radius.
     * The entity and its managed identity are retained; if no loaded safe room exists,
     * it stays tracked and the next server tick retries rather than deleting it.
     */
    private static boolean relocateOutsideProtectedSafeZone(Mob mob, List<ServerPlayer> players) {
        if (mob == null || !mob.isAlive() || !(mob.level() instanceof ServerLevel level)
                || !isInsideProtectedSafeZone(mob, players)) return false;

        ServerPlayer nearest = players.stream().filter(player -> player.isAlive() && player.level() == level)
                .min(Comparator.comparingDouble(player -> player.distanceToSqr(mob))).orElse(null);
        int anchorCellX = nearest == null ? 0 : Math.floorDiv(
                nearest.blockPosition().getX() - DungeonGenerator.GRID_ORIGIN.getX() + DungeonGenerator.CELL_SIZE / 2,
                DungeonGenerator.CELL_SIZE);
        int anchorCellZ = nearest == null ? 0 : Math.floorDiv(
                nearest.blockPosition().getZ() - DungeonGenerator.GRID_ORIGIN.getZ() + DungeonGenerator.CELL_SIZE / 2,
                DungeonGenerator.CELL_SIZE);

        List<Mob> existing = new ArrayList<>(snapshotDungeonMobs(level));
        existing.remove(mob);
        DungeonSavedData saved = DungeonSavedData.get(level);
        List<RoomCandidate> candidates = new ArrayList<>();
        for (int dx = -SPAWN_SEARCH_RADIUS; dx <= SPAWN_SEARCH_RADIUS; dx++) {
            for (int dz = -SPAWN_SEARCH_RADIUS; dz <= SPAWN_SEARCH_RADIUS; dz++) {
                int localCap = localRoomCap(dx, dz);
                if (localCap <= 0) continue;
                int cellX = anchorCellX + dx;
                int cellZ = anchorCellZ + dz;
                BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, cellX, cellZ);
                if (DungeonGenerator.isStaticSpawnRoomPosition(origin)
                        || DungeonSafeAreaService.isGridCellProtected(level, cellX, cellZ)
                        || saved.cellStamp(cellX, cellZ) != saved.sessionId()) continue;
                int groupX = Math.floorDiv(cellX, 2) * 2;
                int groupZ = Math.floorDiv(cellZ, 2) * 2;
                if (!DungeonGenerator.allChunksLoaded(level, groupX, groupZ)) continue;
                if (countMobsInRoom(existing, origin, DungeonGenerator.CELL_SIZE) >= localCap) continue;
                candidates.add(new RoomCandidate(cellX, cellZ, origin, DungeonGenerator.CELL_SIZE,
                        localCap, Math.abs(dx) + Math.abs(dz)));
            }
        }
        candidates.sort(Comparator.comparingInt(RoomCandidate::distance));
        for (RoomCandidate candidate : candidates) {
            BlockPos safe = findSafeLocation(level, candidate, nearest == null ? List.of() : List.of(nearest),
                    mob.getRandom());
            if (safe == null) continue;
            mob.setPos(safe.getX() + 0.5D, safe.getY(), safe.getZ() + 0.5D);
            mob.setDeltaMovement(Vec3.ZERO);
            mob.addTag(APPLIED_TAG);
            mob.setPersistenceRequired();
            trackDungeonMob(mob);
            return true;
        }
        return false;
    }

    static boolean relocateIfInsideProtectedSafeZoneForGameTest(Mob mob, List<ServerPlayer> players) {
        return relocateOutsideProtectedSafeZone(mob, players);
    }

    static boolean evaluateSpawnSafetyOnceForGameTest(Mob mob, List<ServerPlayer> players) {
        return evaluateSpawnSafetyOnce(mob, players);
    }

    static boolean hasSpawnSafetyEvaluationTagForGameTest(Mob mob) {
        return mob != null && mob.entityTags().contains(SAFE_ZONE_EVALUATED_TAG);
    }

    static String relocationDebugForGameTest(ServerLevel level, Mob mob, List<ServerPlayer> players) {
        if (level == null || mob == null) return "missing level/mob";
        List<ServerPlayer> active = players == null ? List.of() : players;
        ServerPlayer nearest = active.stream().filter(player -> player.isAlive() && player.level() == level)
                .min(Comparator.comparingDouble(player -> player.distanceToSqr(mob))).orElse(null);
        int anchorX = nearest == null ? 0 : Math.floorDiv(
                nearest.blockPosition().getX() - DungeonGenerator.GRID_ORIGIN.getX() + DungeonGenerator.CELL_SIZE / 2,
                DungeonGenerator.CELL_SIZE);
        int anchorZ = nearest == null ? 0 : Math.floorDiv(
                nearest.blockPosition().getZ() - DungeonGenerator.GRID_ORIGIN.getZ() + DungeonGenerator.CELL_SIZE / 2,
                DungeonGenerator.CELL_SIZE);
        DungeonSavedData saved = DungeonSavedData.get(level);
        StringBuilder result = new StringBuilder("inside=").append(isInsideProtectedSafeZone(mob, active))
                .append(", anchor=").append(anchorX).append(',').append(anchorZ)
                .append(", session=").append(saved.sessionId());
        List<Mob> existing = new ArrayList<>(snapshotDungeonMobs(level));
        existing.remove(mob);
        for (int dx = -SPAWN_SEARCH_RADIUS; dx <= SPAWN_SEARCH_RADIUS; dx++) {
            for (int dz = -SPAWN_SEARCH_RADIUS; dz <= SPAWN_SEARCH_RADIUS; dz++) {
                int cap = localRoomCap(dx, dz);
                if (cap <= 0) continue;
                int cellX = anchorX + dx, cellZ = anchorZ + dz;
                BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, cellX, cellZ);
                BlockPos feet = origin.offset(1, 1, 1);
                boolean stamped = saved.cellStamp(cellX, cellZ) == saved.sessionId();
                boolean loaded = DungeonGenerator.allChunksLoaded(level,
                        Math.floorDiv(cellX, 2) * 2, Math.floorDiv(cellZ, 2) * 2);
                boolean outsideSpawn = feet.distToCenterSqr(0.5D,
                        DungeonGenerator.GRID_ORIGIN.getY() + 1.0D, 0.5D)
                        >= (double) SAFE_PLAYER_DISTANCE * SAFE_PLAYER_DISTANCE;
                boolean outsidePlayer = active.stream().noneMatch(player ->
                        player.distanceToSqr(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D)
                                < (double) SAFE_PLAYER_DISTANCE * SAFE_PLAYER_DISTANCE);
                result.append(" [").append(cellX).append(',').append(cellZ)
                        .append(" stamp=").append(stamped).append(" loaded=").append(loaded)
                        .append(" static=").append(DungeonGenerator.isStaticSpawnRoomPosition(origin))
                        .append(" footing=").append(isSafeFooting(level, feet))
                        .append(" spawnSafe=").append(outsideSpawn).append(" playerSafe=").append(outsidePlayer)
                        .append(" count=").append(countMobsInRoom(existing, origin, DungeonGenerator.CELL_SIZE))
                        .append('/').append(cap).append(']');
            }
        }
        return result.toString();
    }

    private static Set<Mob> trackedDungeonMobs(ServerLevel level) {
        return TRACKED_DUNGEON_MOBS.computeIfAbsent(level, ignored -> new HashSet<>());
    }

    private static void trackDungeonMob(Mob mob) {
        if (mob != null && mob.level() instanceof ServerLevel level && isDungeonMob(mob)) {
            if (trackedDungeonMobs(level).add(mob)) {
                MobSnapshot cached = SNAPSHOT_CACHE.get(level);
                if (cached != null && cached.tick() == level.getGameTime()) cached.mobs().add(mob);
            }
        }
    }

    private static void untrackDungeonMob(Mob mob) {
        if (mob != null && mob.level() instanceof ServerLevel level) {
            Set<Mob> tracked = TRACKED_DUNGEON_MOBS.get(level);
            if (tracked != null && tracked.remove(mob)) {
                MobSnapshot cached = SNAPSHOT_CACHE.get(level);
                if (cached != null && cached.tick() == level.getGameTime()) cached.mobs().remove(mob);
            }
        }
    }

    private static List<Mob> snapshotDungeonMobs(ServerLevel level) {
        long tick = level.getGameTime();
        MobSnapshot cached = SNAPSHOT_CACHE.get(level);
        if (cached != null && cached.tick() == tick) return cached.mobs();
        Set<Mob> tracked = trackedDungeonMobs(level);
        tracked.removeIf(mob -> mob.isRemoved() || !mob.isAlive() || mob.level() != level
                || !mob.entityTags().contains(APPLIED_TAG));
        List<Mob> mobs = new ArrayList<>(tracked);
        SNAPSHOT_CACHE.put(level, new MobSnapshot(tick, mobs));
        snapshotRefreshCount++;
        return mobs;
    }

    static void clearSnapshotCacheForGameTest(ServerLevel level) {
        SNAPSHOT_CACHE.remove(level);
    }

    static int snapshotRefreshCountForGameTest() {
        return snapshotRefreshCount;
    }

    static List<Mob> snapshotDungeonMobsForGameTest(ServerLevel level) {
        return snapshotDungeonMobs(level);
    }

    private static int countMobsInRoom(List<Mob> mobs, BlockPos origin, int size) {
        double maxX = origin.getX() + size, maxY = origin.getY() + DungeonGenerator.ROOM_HEIGHT, maxZ = origin.getZ() + size;
        int count = 0;
        for (Mob mob : mobs) if (mob.getX() >= origin.getX() && mob.getX() < maxX
                && mob.getY() >= origin.getY() && mob.getY() < maxY
                && mob.getZ() >= origin.getZ() && mob.getZ() < maxZ) count++;
        return count;
    }

    private static int countMobsInRoom(ServerLevel level, BlockPos origin, int size) {
        return countMobsInRoom(snapshotDungeonMobs(level), origin, size);
    }



    static int dynamicMobCap(int players, int highestDepth) {
        if (players <= 0) return 0;
        long cap = GLOBAL_MOB_CAP + (long) Math.max(0, highestDepth - 1) * MOB_CAP_PER_DEPTH;
        return (int) Math.min(MAX_GLOBAL_MOB_CAP, cap);
    }

    private static List<EntityType<? extends Mob>> availableRoomMobTypes() {
        return List.of(EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.SKELETON,
                EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.SPIDER,
                EntityTypes.CAVE_SPIDER, EntityTypes.WITHER_SKELETON);
    }

    static int localRoomCap(int dx, int dz) {
        int distance = Math.max(Math.abs(dx), Math.abs(dz));
        if (distance == 0) return 3;
        if (distance == 1) return dx == 0 || dz == 0 ? 1 : 0;
        // Keep the approved 3x3 core at seven mobs while placing new groups outside the 24-block safety radius.
        return distance == SPAWN_SEARCH_RADIUS ? 1 : 0;
    }

    static Rarity rollRarity(RandomSource random, int level) {
        int bandIndex = Math.min(RARITY_WEIGHTS_BY_LEVEL_BAND.length - 1, levelBand(level) - 1);
        int[] weights = RARITY_WEIGHTS_BY_LEVEL_BAND[bandIndex];
        int roll = random.nextInt(RARITY_ROLL_RANGE);
        int cumulative = 0;
        Rarity[] rarities = Rarity.values();
        for (int i = 0; i < rarities.length; i++) {
            cumulative += weights[i];
            if (roll < cumulative) return rarities[i];
        }
        return Rarity.MYTHIC;
    }

    private static String variantName(Mob mob) {
        List<String> names = new ArrayList<>();
        for (Trait trait : Trait.values()) {
            int stacks = traitCount(mob, trait);
            if (stacks > 0) names.add(variantNameFor(mob.getType(), trait)
                    + (stacks > 1 ? " ×" + stacks : ""));
        }
        return names.isEmpty() ? baseSpeciesIdentity(mob.getType()) : String.join(" + ", names);
    }

    private static String variantNameFor(EntityType<?> type, Trait trait) {
        if (type == EntityTypes.ZOMBIE) return switch (trait) {
            case SWIFT -> "Riftstalker"; case BRUTAL -> "Oathbreaker"; case RESILIENT -> "Vaultwarden";
            case VENOMOUS -> "Blightbound"; case REGENERATION -> "Hollowbound"; case UNSTOPPABLE -> "Unbound Juggernaut";
        };
        if (type == EntityTypes.HUSK) return switch (trait) {
            case SWIFT -> "Dune Stalker"; case BRUTAL -> "Dune Reaver"; case RESILIENT -> "Dune Bastion";
            case VENOMOUS -> "Sandblight"; case REGENERATION -> "Sandwrought"; case UNSTOPPABLE -> "Dune Colossus";
        };
        if (type == EntityTypes.SKELETON) return switch (trait) {
            case SWIFT -> "Riftshot"; case BRUTAL -> "Oathpiercer"; case RESILIENT -> "Vault Sentinel";
            case VENOMOUS -> "Blight Archer"; case REGENERATION -> "Graveweaver"; case UNSTOPPABLE -> "Unbound Marksman";
        };
        if (type == EntityTypes.STRAY) return switch (trait) {
            case SWIFT -> "Froststep"; case BRUTAL -> "Hailbreaker"; case RESILIENT -> "Permafrost Guard";
            case VENOMOUS -> "Rimepiercer"; case REGENERATION -> "Glacial Reclaimer"; case UNSTOPPABLE -> "Whiteout Stalker";
        };
        if (type == EntityTypes.BOGGED) return switch (trait) {
            case SWIFT -> "Mirestalker"; case BRUTAL -> "Fenbreaker"; case RESILIENT -> "Bog Bastion";
            case VENOMOUS -> "Mireblight"; case REGENERATION -> "Mirecaller"; case UNSTOPPABLE -> "Mire Colossus";
        };
        if (type == EntityTypes.SPIDER) return switch (trait) {
            case SWIFT -> "Silkstalker"; case BRUTAL -> "Broodcrusher"; case RESILIENT -> "Carapace Warden";
            case VENOMOUS -> "Venomspitter"; case REGENERATION -> "Broodweaver"; case UNSTOPPABLE -> "Unbound Weaver";
        };
        if (type == EntityTypes.CAVE_SPIDER) return switch (trait) {
            case SWIFT -> "Deepstalker"; case BRUTAL -> "Gloomfang"; case RESILIENT -> "Chitin Bastion";
            case VENOMOUS -> "Toximancer"; case REGENERATION -> "Deep Broodmother"; case UNSTOPPABLE -> "Unbound Skitter";
        };
        if (type == EntityTypes.WITHER_SKELETON) return switch (trait) {
            case SWIFT -> "Ashen Runner"; case BRUTAL -> "Cinder Reaver"; case RESILIENT -> "Ashen Guard";
            case VENOMOUS -> "Witherbound"; case REGENERATION -> "Ember Reclaimer"; case UNSTOPPABLE -> "Unbound Executioner";
        };
        return baseSpeciesIdentity(type) + " " + trait.label;
    }

    private static String baseSpeciesIdentity(EntityType<?> type) {
        if (type == EntityTypes.HUSK) return "Dune Revenant";
        if (type == EntityTypes.STRAY) return "Frostbound Archer";
        if (type == EntityTypes.BOGGED) return "Mireborn";
        if (type == EntityTypes.WITHER_SKELETON) return "Ashen Knight";
        if (type == EntityTypes.CAVE_SPIDER) return "Cave Spider";
        if (type == EntityTypes.SPIDER) return "Spider";
        if (type == EntityTypes.SKELETON) return "Skeleton";
        return "Zombie";
    }

    private static Component formatNameplate(Component name, Rarity rarity, int level) {
        return formatNameplate(name, rarity, level, null);
    }

    private static Component formatNameplate(Component name, Rarity rarity, int level, Mob mob) {
        MutableComponent result = Component.empty().append(name.copy().withStyle(rarity.color))
                .append(Component.literal(" | " + rarity.label).withStyle(rarity.color))
                .append(Component.literal(" | Level " + level).withStyle(ChatFormatting.GRAY));
        String tooltip = hoverTooltip(mob);
        if (!tooltip.isEmpty()) {
            result = result.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.literal(tooltip))));
        }
        return result;
    }

    private static String traitLabels(Mob mob) {
        if (mob == null) return "";
        return java.util.Arrays.stream(Trait.values())
                .map(trait -> Map.entry(trait, traitCount(mob, trait)))
                .filter(entry -> entry.getValue() > 0)
                .map(entry -> entry.getKey().label + (entry.getValue() > 1 ? " ×" + entry.getValue() : ""))
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private static String hoverTooltip(Mob mob) {
        if (mob == null) return "";
        List<String> lines = new ArrayList<>();
        String traits = traitLabels(mob);
        if (!traits.isEmpty()) lines.add("Traits: " + traits);
        List<String> equipment = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = mob.getItemBySlot(slot);
            if (stack == null || stack.isEmpty()) continue;
            String entry = slot.name().toLowerCase(Locale.ROOT) + ": " + stack.getHoverName().getString();
            ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
            if (!enchantments.isEmpty()) {
                String enchantmentNames = enchantments.keySet().stream()
                        .map(holder -> Enchantment.getFullname(holder, enchantments.getLevel(holder)).getString())
                        .collect(java.util.stream.Collectors.joining(", "));
                entry += " [" + enchantmentNames + "]";
            }
            equipment.add(entry);
        }
        if (!equipment.isEmpty()) lines.add("Equipment:\n" + String.join("\n", equipment));
        return String.join("\n", lines);
    }

    /** True only for mobs owned by the UnboundDungeon encounter system. */
    public static boolean isManagedDungeonMob(Entity entity) { return isDungeonMob(entity); }

    /** Current health and armor row rendered beneath the managed Dungeon nameplate. */
    public static Component formatNameplateStats(Mob mob) {
        if (mob == null) return Component.empty();
        String health = String.format(Locale.ROOT, "%.1f", mob.getHealth());
        return Component.literal("♥ " + health).withStyle(ChatFormatting.RED)
                .append(Component.literal("  ⛨ " + mob.getArmorValue()).withStyle(ChatFormatting.GRAY));
    }

    static String formatNameplateStatsForGameTest(Mob mob) {
        return formatNameplateStats(mob).getString();
    }

    /** Vanilla's own name text is allowed only for the mob currently targeted by the crosshair. */
    public static boolean shouldShowVanillaNameplateForDungeonMob(Mob mob, boolean crosshairTargeted) {
        return mob != null && crosshairTargeted;
    }

    /** Shared server/client nameplate occlusion check; vanilla renderer still owns normal label distance rules. */
    public static boolean canViewerSeeNameplate(Entity viewer, Mob mob) {
        if (viewer == null || mob == null || viewer.level() != mob.level()
                || viewer.distanceToSqr(mob) > 64.0D * 64.0D) return false;
        Vec3 mobCenter = mob.position().add(0.0D, mob.getBbHeight() * 0.5D, 0.0D);
        BlockHitResult hit = viewer.level().clip(new ClipContext(viewer.getEyePosition(), mobCenter,
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.MISS;
    }

    static void clearDungeonMobsForGameTest(ServerLevel level) {
        if (level == null) return;
        SNAPSHOT_CACHE.remove(level);
        for (Mob mob : new ArrayList<>(snapshotDungeonMobs(level))) mob.discard();
        SNAPSHOT_CACHE.remove(level);
        spawnedThisTick = 0;
    }
    static int spawnMobWithCopiesForGameTest(ServerLevel level, RandomSource random,
                                               ServerPlayer player, EntityType<? extends Mob> type,
                                               int extraCopies) {
        if (level == null || player == null || type == null) return 0;
        SNAPSHOT_CACHE.remove(level);
        spawnedThisTick = 0;
        int centerOffset = DungeonGenerator.CELL_SIZE / 2;
        int anchorX = Math.floorDiv(player.blockPosition().getX() - DungeonGenerator.GRID_ORIGIN.getX() + centerOffset,
                DungeonGenerator.CELL_SIZE);
        int anchorZ = Math.floorDiv(player.blockPosition().getZ() - DungeonGenerator.GRID_ORIGIN.getZ() + centerOffset,
                DungeonGenerator.CELL_SIZE);
        DungeonSavedData saved = DungeonSavedData.get(level);
        List<RoomCandidate> candidates = new ArrayList<>();
        for (int dx = -SPAWN_SEARCH_RADIUS; dx <= SPAWN_SEARCH_RADIUS; dx++) {
            for (int dz = -SPAWN_SEARCH_RADIUS; dz <= SPAWN_SEARCH_RADIUS; dz++) {
                int localCap = localRoomCap(dx, dz);
                if (localCap <= 0) continue;
                int cellX = anchorX + dx, cellZ = anchorZ + dz;
                if (saved.cellStamp(cellX, cellZ) != saved.sessionId()) continue;
                int groupX = Math.floorDiv(cellX, 2) * 2, groupZ = Math.floorDiv(cellZ, 2) * 2;
                if (!DungeonGenerator.allChunksLoaded(level, groupX, groupZ)) continue;
                BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, cellX, cellZ);
                candidates.add(new RoomCandidate(cellX, cellZ, origin, DungeonGenerator.CELL_SIZE,
                        localCap, Math.abs(dx) + Math.abs(dz)));
            }
        }
        candidates.sort(Comparator.comparingInt(RoomCandidate::distance));
        List<Mob> existing = snapshotDungeonMobs(level);
        int cap = dynamicMobCap(1, DungeonProgressionService.getDepth(player));
        return spawnMobWithCopies(level, type, candidates, List.of(player), player, random,
                extraCopies, existing, existing.size(), cap).spawned();
    }

    static int mobLevelForGameTest(Mob mob) { return readTagNumber(mob, LEVEL_PREFIX, 0); }
    static String mobRarityForGameTest(Mob mob) { return readRarity(mob).name(); }
    static boolean claimDepthRewardForGameTest(Mob mob) { return claimDepthReward(mob); }
    static boolean hasClaimedDepthRewardForGameTest(Mob mob) {
        return mob != null && mob.entityTags().contains(DEPTH_REWARD_TAG);
    }

    static int spawnRoomMobsForGameTest(ServerLevel level, BlockPos roomOrigin, int roomSize,
                                        RandomSource random, ServerPlayer testPlayer) {
        if (testPlayer == null) return 0;
        // GameTests can reuse a ServerLevel without advancing its game time between fixtures.
        SNAPSHOT_CACHE.remove(level);
        spawnedThisTick = 0;
        return spawnRoomMobsWithPlayers(level, roomOrigin, roomSize, random, List.of(testPlayer));
    }
    static int countMobsInRoomForGameTest(ServerLevel level, BlockPos origin, int size) {
        return countMobsInRoom(level, origin, size);
    }
    static boolean isSupportedMobTypeForGameTest(EntityType<?> type) { return availableRoomMobTypes().contains(type); }
    static int roomMobTypeCountForGameTest() { return ROOM_MOB_TYPE_IDS.size(); }
    static int availableRoomMobTypeCountForGameTest() { return availableRoomMobTypes().size(); }
    static int dynamicMobCapForGameTest(int players, int depth) { return dynamicMobCap(players, depth); }
    static double lootScoreForGameTest(int level, String rarity) {
        return lootScore(level, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)));
    }
    static int[] materialDropWeightsForGameTest(int level, String rarity) {
        return materialDropWeights(lootScore(level, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT))));
    }
    static int netheriteDropChanceBasisForGameTest(int level, String rarity) {
        return netheriteDropChanceBasis(lootScore(level, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT))));
    }
    static double karshaDropChanceForGameTest(int level, String rarity) {
        return karshaDropChance(level, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)));
    }
    static int karshaQuantityForGameTest(int level, String rarity) {
        return karshaQuantity(level, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)));
    }
    static int experienceDropForGameTest(int vanillaBase, int level, String rarity) {
        return scaledDungeonExperience(vanillaBase, level, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)));
    }
    static int baseExperienceForGameTest(Mob mob, ServerLevel level) {
        return ((MobExperienceRewardAccessor) (Object) mob).arcanevault$getBaseExperienceReward(level);
    }
    static void beginBaseExperienceCaptureForGameTest() {
        captureBaseExperienceForGameTest = true;
        capturedBaseExperienceForGameTest = -1;
    }
    static int endBaseExperienceCaptureForGameTest() {
        captureBaseExperienceForGameTest = false;
        int captured = capturedBaseExperienceForGameTest;
        capturedBaseExperienceForGameTest = -1;
        return captured;
    }
    public static void captureBaseExperienceForGameTest(int vanillaBase) {
        if (captureBaseExperienceForGameTest) capturedBaseExperienceForGameTest = vanillaBase;
    }
    static void dropKarshaForGameTest(ServerLevel level, Mob mob, double roll) {
        int mobLevel = readTagNumber(mob, LEVEL_PREFIX, 1);
        Rarity rarity = readRarity(mob);
        if (roll < karshaDropChance(mobLevel, rarity))
            spawnKarshaStacks(level, mob, karshaQuantity(mobLevel, rarity));
    }
    static void applyProgressionForGameTest(Mob mob, int depth, RandomSource random) { applyProgressionAtDepth(mob, depth, random); }
    static void dropUpgradeMaterialForGameTest(ServerLevel level, Mob mob) { dropUpgradeMaterial(level, mob); }
    static void spawnEffectForGameTest(ServerLevel level, Mob mob) { DungeonEffects.spawn(level, mob); }
    static void deathEffectForGameTest(ServerLevel level, Mob mob) { DungeonEffects.death(level, mob); }
    static int localRoomCapForGameTest(int dx, int dz) { return localRoomCap(dx, dz); }
    static boolean safeFootingForGameTest(ServerLevel level, BlockPos feet) { return isSafeFooting(level, feet); }
    static boolean canViewerSeeNameplateForGameTest(ServerPlayer viewer, Mob mob) { return canViewerSeeNameplate(viewer, mob); }
    static Component formatNameplateForGameTest(String name, int level, String rarity) {
        return formatNameplate(Component.literal(name), Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)), level);
    }
    static Component formatNameplateForGameTest(String name, String ignoredType, int level, String rarity) {
        return formatNameplate(Component.literal(name), Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)), level);
    }
    static void applyTraitForGameTest(Mob mob, String trait) {
        applyTrait(mob, Trait.valueOf(trait.toUpperCase(Locale.ROOT)), 1);
    }
    static void applyTraitForGameTest(Mob mob, String trait, int stacks) {
        applyTrait(mob, Trait.valueOf(trait.toUpperCase(Locale.ROOT)), stacks);
    }
    static int traitCountForGameTest(Mob mob, String trait) {
        return traitCount(mob, Trait.valueOf(trait.toUpperCase(Locale.ROOT)));
    }
    static Map<String, Integer> selectTraitCountsForGameTest(String rarity, int level, RandomSource random) {
        Map<String, Integer> result = new HashMap<>();
        selectTraitCounts(Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)), level, random)
                .forEach((trait, count) -> result.put(trait.name(), count));
        return result;
    }
    static boolean hasVanillaNameplateForGameTest(Mob mob) { return mob != null && mob.isCustomNameVisible(); }
    static void tickRegenerationForGameTest(Mob mob) { applyRegenerationHeal(mob); }
    static int regenerationIntervalForGameTest(Mob mob) { return regenerationProfile(mob).intervalTicks(); }
    static float regenerationHealAmountForGameTest(Mob mob) { return regenerationProfile(mob).healAmount(); }
    static Mob resolveDungeonAttackerForGameTest(Entity causing, Entity direct) {
        return resolveDungeonAttacker(causing, direct);
    }
    static boolean shouldBlockDungeonFriendlyFireForGameTest(LivingEntity victim, Entity causing, Entity direct) {
        return shouldBlockDungeonFriendlyFire(victim, resolveDungeonAttacker(causing, direct));
    }
    static void clearFriendlyDungeonTargetForGameTest(Mob mob) { clearFriendlyDungeonTarget(mob); }
    static void markDungeonMobForGameTest(Mob mob) {
        if (mob != null) { mob.addTag(APPLIED_TAG); trackDungeonMob(mob); }
    }
    static void unmarkDungeonMobForGameTest(Mob mob) {
        if (mob != null) {
            mob.removeTag(APPLIED_TAG);
            mob.removeTag(SAFE_ZONE_EVALUATED_TAG);
            untrackDungeonMob(mob);
        }
    }
    static int trackedDungeonMobCountForGameTest(ServerLevel level) { return trackedDungeonMobs(level).size(); }
    static void applyVenomousDamageForGameTest(LivingEntity victim, Entity causing, Entity direct,
                                                float damageTaken, boolean blocked) {
        applyVenomousDamageEffect(victim, causing, direct, damageTaken, blocked);
    }
    static void tickShieldGuardForGameTest(Mob mob) { tickShieldGuard(mob); }
    static String shieldGuardDiagnosticForGameTest(Mob mob) {
        ItemStack offhand = mob.getItemBySlot(EquipmentSlot.OFFHAND);
        LivingEntity target = mob.getTarget();
        return "offhand=" + (offhand == null ? "null" : offhand.getItem())
                + ", hand=" + mob.getItemInHand(InteractionHand.OFF_HAND).getItem()
                + ", target=" + (target != null)
                + ", targetAlive=" + (target != null && target.isAlive())
                + ", distance=" + (target == null ? -1.0D : mob.distanceToSqr(target))
                + ", using=" + mob.isUsingItem()
                + ", useItem=" + mob.getUseItem().getItem()
                + ", ticksUsing=" + mob.getTicksUsingItem()
                + ", remainingTicks=" + mob.getUseItemRemainingTicks()
                + ", blockingItem=" + (mob.getItemBlockingWith() != null)
                + ", yaw=" + mob.getYRot()
                + ", headYaw=" + mob.getYHeadRot()
                + ", bodyYawAligned=" + mob.getYRot()
                + ", tickCount=" + mob.tickCount
                + ", shieldDisabledUntil=" + SHIELD_DISABLED_UNTIL.get(mob.getUUID());
    }
    static void equipRoleGearForGameTest(Mob mob, int qualityIndex, String rarity, RandomSource random) {
        equipRoleGear(mob, qualityIndex, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)), random);
    }
    static net.minecraft.world.item.Item chooseWeaponForGameTest(Mob mob, int qualityIndex, String rarity,
                                                                  RandomSource random) {
        return chooseWeaponForLoadout(mob, qualityIndex, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)), random);
    }
    static void equipRangedWeaponForGameTest(Mob mob, boolean crossbow) { equipRangedWeapon(mob, crossbow); }
    static boolean hasRangedGoalForGameTest(Mob mob) { return mob.entityTags().contains(RANGED_GOAL_TAG); }
    static boolean usesVanillaBowAIForGameTest(Mob mob) { return isRangedSpecies(mob); }

    static net.minecraft.world.item.Item armorForQualityIndexForGameTest(EquipmentSlot slot, int qualityIndex) {
        int index = Math.max(0, Math.min(5, qualityIndex));
        return switch (slot) {
            case HEAD -> new net.minecraft.world.item.Item[]{Items.LEATHER_HELMET, Items.COPPER_HELMET,
                    Items.CHAINMAIL_HELMET, Items.IRON_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET}[index];
            case CHEST -> new net.minecraft.world.item.Item[]{Items.LEATHER_CHESTPLATE, Items.COPPER_CHESTPLATE,
                    Items.CHAINMAIL_CHESTPLATE, Items.IRON_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE}[index];
            case LEGS -> new net.minecraft.world.item.Item[]{Items.LEATHER_LEGGINGS, Items.COPPER_LEGGINGS,
                    Items.CHAINMAIL_LEGGINGS, Items.IRON_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS}[index];
            case FEET -> new net.minecraft.world.item.Item[]{Items.LEATHER_BOOTS, Items.COPPER_BOOTS,
                    Items.CHAINMAIL_BOOTS, Items.IRON_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS}[index];
            default -> Items.AIR;
        };
    }
    static net.minecraft.world.item.Item weaponForQualityIndexForGameTest(boolean axe, int qualityIndex) {
        return weaponForQualityIndex(axe, qualityIndex);
    }
    static boolean applyRandomArmorTrimForGameTest(ServerLevel level, ItemStack stack, RandomSource random) {
        return applyRandomArmorTrim(level, stack, random);
    }
    static boolean isQuestGatedEnchantmentForGameTest(ServerLevel level, String namespace, String path) {
        ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT,
                Identifier.fromNamespaceAndPath(namespace, path));
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key)
                .map(holder -> holder.is(QUEST_GATED_ENCHANTMENTS)).orElse(false);
    }
    static boolean equipmentHasQuestGatedEnchantForGameTest(Mob mob) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = mob.getItemBySlot(slot);
            if (stack == null || stack.isEmpty()) continue;
            ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
            if (enchantments.keySet().stream().anyMatch(holder -> holder.is(QUEST_GATED_ENCHANTMENTS))) return true;
        }
        return false;
    }
    static boolean shouldReplaceVanillaLootForGameTest(Mob mob) { return isDungeonMob(mob); }
    static void clearVanillaLootForGameTest(Mob mob, List<ItemStack> drops) { clearVanillaLoot(mob, drops); }
    static boolean isVenomousForGameTest(Mob mob) { return hasTrait(mob, Trait.VENOMOUS); }
    static String traitLabelsForGameTest(Mob mob) { return traitLabels(mob); }
    static ChatFormatting colorForRarityForGameTest(String rarity) {
        return Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)).color;
    }
    static int levelForDepthForGameTest(int depth) { return levelForDepth(depth); }
    static int traitWeightForGameTest(String trait, int level) {
        return traitWeight(Trait.valueOf(trait.toUpperCase(Locale.ROOT)), level);
    }
    static int enchantmentPowerForGameTest(int quality, String rarity, boolean brutal) {
        return enchantmentPower(quality, Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)), brutal);
    }
    static int levelBandForGameTest(int level) { return levelBand(level); }
    static int[] rarityWeightsForGameTest(int level) {
        int index = Math.min(RARITY_WEIGHTS_BY_LEVEL_BAND.length - 1, levelBand(level) - 1);
        return RARITY_WEIGHTS_BY_LEVEL_BAND[index].clone();
    }
    static int traitCountForGameTest(String rarity, int level, int roll) {
        return traitCountForRoll(Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)), level, roll);
    }
    static double[] scaledAttributesForGameTest(double health, double damage, double armor, double toughness,
                                                 double knockback, int level, String rarity) {
        ScaledAttributes result = scaleAttributes(health, damage, armor, toughness, knockback, level,
                Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)));
        return new double[]{result.health(), result.damage(), result.armor(), result.toughness(), result.knockbackResistance()};
    }
    static String variantNameForGameTest(Mob mob) { return variantName(mob); }
}
