package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/** Tick-budgeted UnboundDungeon mob population, progression, protection, and material loot. */
public final class DungeonMobService {
    private static final String APPLIED_TAG = "arcanevault_unbound_dungeon_mob";
    private static final String LEVEL_PREFIX = "arcanevault_unbound_level_";
    private static final String TIER_PREFIX = "arcanevault_unbound_tier_";
    private static final String ELITE_TAG = "arcanevault_unbound_elite";
    private static final String TRAIT_PREFIX = "arcanevault_unbound_trait_";
    private static final int RARITY_ROLL_RANGE = 10_000;
    public static final int ELITE_CHANCE_PERCENT = 8;
    public static final int SMALL_ROOM_MIN_MOBS = 1;
    public static final int SMALL_ROOM_MAX_MOBS = 3;
    public static final int LARGE_ROOM_MIN_MOBS = 3;
    public static final int LARGE_ROOM_MAX_MOBS = 5;
    public static final int GLOBAL_MOB_CAP = 30;
    public static final int MAX_GLOBAL_MOB_CAP = 100;
    public static final int MOB_CAP_PER_DEPTH = 2;
    public static final int MAX_SPAWNS_PER_TICK = 4;
    public static final int SAFE_PLAYER_DISTANCE = 12;
    private static final int REGENERATION_INTERVAL_TICKS = 50;
    private static final float REGENERATION_HEAL_AMOUNT = 1.0F;
    private static int spawnedThisTick;

    private static final List<String> ROOM_MOB_TYPE_IDS = List.of(
            "minecraft:zombie", "minecraft:husk", "minecraft:skeleton", "minecraft:stray",
            "minecraft:bogged", "minecraft:spider", "minecraft:cave_spider", "minecraft:wither_skeleton");

    private enum Rarity {
        COMMON("Common", ChatFormatting.WHITE), UNCOMMON("Uncommon", ChatFormatting.GREEN),
        RARE("Rare", ChatFormatting.AQUA), EPIC("Epic", ChatFormatting.LIGHT_PURPLE),
        LEGENDARY("Legendary", ChatFormatting.GOLD), MYTHIC("Mythic", ChatFormatting.RED);
        private final String label;
        private final ChatFormatting color;
        Rarity(String label, ChatFormatting color) { this.label = label; this.color = color; }
    }

    private enum Trait {
        SWIFT("Swift"), BRUTAL("Brutal"), RESILIENT("Resilient"),
        VENOMOUS("Venomous"), REGENERATION("Regeneration"), UNSTOPPABLE("Unstoppable");
        private final String label;
        Trait(String label) { this.label = label; }
    }

    private record RoomCandidate(int cellX, int cellZ, BlockPos origin, int size, int localCap, int distance) { }

    private DungeonMobService() { }

    public static void register() {
        ServerTickEvents.START_SERVER_TICK.register(server -> spawnedThisTick = 0);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerLevel level : server.getAllLevels()) {
                if (!level.dimension().equals(DungeonDimensions.DUNGEON)) continue;
                for (Entity entity : level.getAllEntities()) {
                    if (entity instanceof Mob mob && isDungeonMob(mob)) tickRegeneration(mob);
                }
            }
        });
        LootTableEvents.MODIFY_DROPS.register((holder, context, drops) -> {
            Entity target = context.getOptional(LootContextParams.THIS_ENTITY);
            clearVanillaLoot(target, drops);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (blocked || damageTaken <= 0.0F || !(entity instanceof ServerPlayer victim)
                    || !(source.getEntity() instanceof Mob attacker)
                    || source.getDirectEntity() != attacker
                    || !isDungeonMob(attacker)
                    || !attacker.entityTags().contains(TRAIT_PREFIX + "venomous")) return;
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, false, true, true));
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
        int highestDepth = players.stream().mapToInt(DungeonProgressionService::getDepth).max().orElse(1);
        int cap = dynamicMobCap(players.size(), highestDepth);
        List<Mob> existingMobs = snapshotDungeonMobs(level);
        int globalCount = existingMobs.size();
        List<EntityType<? extends Mob>> availableTypes = availableRoomMobTypes();
        if (globalCount >= cap || availableTypes.isEmpty()) return 0;

        int spawned = 0;
        for (int i = 0; i < desired && spawned < MAX_SPAWNS_PER_TICK - spawnedThisTick; i++) {
            if (globalCount >= cap) break;
            boolean placed = false;
            for (RoomCandidate candidate : candidates) {
                if (countMobsInRoom(existingMobs, candidate.origin(), candidate.size()) >= candidate.localCap()) continue;
                BlockPos safe = findSafeLocation(level, candidate, players, random);
                if (safe == null) continue;
                EntityType<? extends Mob> type = availableTypes.get(random.nextInt(availableTypes.size()));
                Mob mob = type.spawn(level, safe, EntitySpawnReason.EVENT);
                if (mob == null) continue;
                mob.setPersistenceRequired();
                applyProgressionAtDepth(mob, averageDepthForRoom(players, candidate, nearest), random);
                mob.addTag(APPLIED_TAG);
                DungeonEffects.spawn(level, mob);
                existingMobs.add(mob);
                globalCount++;
                spawned++;
                spawnedThisTick++;
                placed = true;
                break;
            }
            if (!placed) break;
        }
        return spawned;
    }

    private static BlockPos findSafeLocation(ServerLevel level, RoomCandidate room,
                                              List<ServerPlayer> players, RandomSource random) {
        for (int attempt = 0; attempt < 48; attempt++) {
            int x = room.origin().getX() + 1 + random.nextInt(room.size() - 2);
            int z = room.origin().getZ() + 1 + random.nextInt(room.size() - 2);
            int y = room.origin().getY() + 1 + random.nextInt(DungeonGenerator.ROOM_HEIGHT - 2);
            BlockPos feet = new BlockPos(x, y, z);
            if (!isSafeFooting(level, feet)) continue;
            if (DungeonGenerator.isStaticSpawnRoomPosition(feet)) continue; // permanent 3x3 spawn core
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

    private static int averageDepthForRoom(List<ServerPlayer> players, RoomCandidate room, ServerPlayer fallback) {
        long total = 0L;
        int count = 0;
        double maxX = room.origin().getX() + room.size();
        double maxY = room.origin().getY() + DungeonGenerator.ROOM_HEIGHT;
        double maxZ = room.origin().getZ() + room.size();
        for (ServerPlayer player : players) {
            if (player.getX() >= room.origin().getX() && player.getX() < maxX
                    && player.getY() >= room.origin().getY() && player.getY() < maxY
                    && player.getZ() >= room.origin().getZ() && player.getZ() < maxZ) {
                total += DungeonProgressionService.getDepth(player);
                count++;
            }
        }
        return count == 0 ? DungeonProgressionService.getDepth(fallback) : (int) (total / count);
    }

    static void applyProgressionAtDepth(Mob mob, int depth, RandomSource random) {
        int level = Math.max(1, depth);
        int tier = Math.min(6, 1 + (level - 1) / 5);
        double scale = 1.0D + Math.min(2.5D, (level - 1) * 0.035D) + (tier - 1) * 0.12D;
        setAttribute(mob, Attributes.MAX_HEALTH, 20.0D * scale);
        mob.setHealth((float) Math.min(mob.getMaxHealth(), 20.0D * scale));
        setAttribute(mob, Attributes.ATTACK_DAMAGE, baseAttack(mob) * (1.0D + (level - 1) * 0.025D + (tier - 1) * 0.12D));
        setAttribute(mob, Attributes.MOVEMENT_SPEED, baseSpeed(mob) * (1.0D + Math.min(0.35D, (tier - 1) * 0.05D)));
        setAttribute(mob, Attributes.ARMOR, (tier - 1) * 2.0D);
        equipTierGear(mob, tier, random);
        Rarity rarity = rollRarity(random);
        String eliteName = rollEliteName(mob, random, level);
        if (eliteName != null) {
            mob.addTag(ELITE_TAG);
            applyEliteTraits(mob, level, random);
        }
        Component mobName = Component.literal(eliteName == null ? mob.getDisplayName().getString() : eliteName);
        mob.setCustomName(formatNameplate(mobName, rarity, level, mob));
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
        AttributeInstance attribute = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        return attribute == null ? 3.0D : Math.max(0.0D, attribute.getBaseValue());
    }

    private static double baseSpeed(Mob mob) {
        AttributeInstance attribute = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        return attribute == null ? 0.23D : Math.max(0.0D, attribute.getBaseValue());
    }

    private static void applyEliteTraits(Mob mob, int depth, RandomSource random) {
        List<Trait> available = new ArrayList<>(List.of(Trait.values()));
        int traitCount = depth >= 25 ? 2 : depth >= 10 && random.nextFloat() < 0.35F ? 2 : 1;
        for (int i = 0; i < traitCount && !available.isEmpty(); i++) {
            Trait trait = available.remove(random.nextInt(available.size()));
            applyTrait(mob, trait);
        }
    }

    private static void applyTrait(Mob mob, Trait trait) {
        switch (trait) {
            case SWIFT -> multiplyAttribute(mob, Attributes.MOVEMENT_SPEED, 1.15D);
            case BRUTAL -> multiplyAttribute(mob, Attributes.ATTACK_DAMAGE, 1.25D);
            case RESILIENT -> addAttribute(mob, Attributes.ARMOR, 4.0D);
            case VENOMOUS -> mob.addTag(TRAIT_PREFIX + "venomous");
            case REGENERATION -> { }
            case UNSTOPPABLE -> {
                AttributeInstance attribute = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
                if (attribute != null) attribute.setBaseValue(Math.max(attribute.getBaseValue(), 0.75D));
            }
        }
        mob.addTag(TRAIT_PREFIX + trait.name().toLowerCase(Locale.ROOT));
    }

    private static void tickRegeneration(Mob mob) {
        if (!mob.isAlive() || mob.tickCount % REGENERATION_INTERVAL_TICKS != 0) return;
        applyRegenerationHeal(mob);
    }

    private static void applyRegenerationHeal(Mob mob) {
        if (mob.isAlive() && mob.entityTags().contains(TRAIT_PREFIX + "regeneration"))
            mob.heal(REGENERATION_HEAL_AMOUNT);
    }


    private static void multiplyAttribute(Mob mob,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> key, double multiplier) {
        AttributeInstance attribute = mob.getAttribute(key);
        if (attribute != null) attribute.setBaseValue(attribute.getBaseValue() * multiplier);
    }

    private static void addAttribute(Mob mob,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> key, double amount) {
        AttributeInstance attribute = mob.getAttribute(key);
        if (attribute != null) attribute.setBaseValue(attribute.getBaseValue() + amount);
    }

    private static int eliteChancePercent(int depth) {
        return Math.min(20, ELITE_CHANCE_PERCENT + Math.max(0, depth - 1) / 4);
    }

    private static boolean isDungeonMob(Entity entity) {
        // The private tag is only assigned by the Dungeon room spawner; keep loot filtering
        // compatible with GameTests and prevent vanilla drops for every managed Dungeon mob.
        return entity instanceof Mob mob && mob.entityTags().contains(APPLIED_TAG);
    }

    private static void clearVanillaLoot(Entity entity, List<ItemStack> drops) {
        if (isDungeonMob(entity)) drops.clear();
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

    private static List<Mob> snapshotDungeonMobs(ServerLevel level) {
        List<Mob> mobs = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Mob mob && mob.isAlive() && mob.entityTags().contains(APPLIED_TAG)) mobs.add(mob);
        }
        return mobs;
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

    private static String rollEliteName(Mob mob, RandomSource random, int depth) {
        if (random.nextInt(100) >= eliteChancePercent(depth)) return null;
        if (mob.getType() == EntityTypes.ZOMBIE) return "Armored Zombie";
        if (mob.getType() == EntityTypes.HUSK) return "Desert Stalker";
        if (mob.getType() == EntityTypes.SKELETON || mob.getType() == EntityTypes.STRAY
                || mob.getType() == EntityTypes.BOGGED || mob.getType() == EntityTypes.WITHER_SKELETON)
            return "Hunter Skeleton";
        if (mob.getType() == EntityTypes.SPIDER) return "Silk Hunter";
        if (mob.getType() == EntityTypes.CAVE_SPIDER) return "Venom Weaver";
        return null;
    }

    private static Component formatNameplate(Component name, Rarity rarity, int level) {
        return formatNameplate(name, rarity, level, null);
    }

    private static Component formatNameplate(Component name, Rarity rarity, int level, Mob mob) {
        MutableComponent result = Component.empty().append(name.copy().withStyle(rarity.color))
                .append(Component.literal(" | " + rarity.label).withStyle(rarity.color))
                .append(Component.literal(" | " + level).withStyle(ChatFormatting.GRAY));
        String traits = traitLabels(mob);
        if (!traits.isEmpty()) {
            result = result.withStyle(style -> style.withHoverEvent(
                    new HoverEvent.ShowText(Component.literal("Traits: " + traits))));
        }
        return result;
    }

    private static String traitLabels(Mob mob) {
        if (mob == null) return "";
        return java.util.Arrays.stream(Trait.values())
                .filter(trait -> mob.entityTags().contains(TRAIT_PREFIX + trait.name().toLowerCase(Locale.ROOT)))
                .map(trait -> trait.label).collect(java.util.stream.Collectors.joining(", "));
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
    static boolean isSupportedMobTypeForGameTest(EntityType<?> type) { return availableRoomMobTypes().contains(type); }
    static int roomMobTypeCountForGameTest() { return ROOM_MOB_TYPE_IDS.size(); }
    static int availableRoomMobTypeCountForGameTest() { return availableRoomMobTypes().size(); }
    static int dynamicMobCapForGameTest(int players, int depth) { return dynamicMobCap(players, depth); }
    static int netheriteDropChanceBasisForGameTest(int tier, int level) { return Math.min(100, Math.max(1, tier) * 10 + Math.max(1, level) * 2); }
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
        applyTrait(mob, Trait.valueOf(trait.toUpperCase(Locale.ROOT)));
    }
    static void tickRegenerationForGameTest(Mob mob) { applyRegenerationHeal(mob); }
    static boolean shouldReplaceVanillaLootForGameTest(Mob mob) { return isDungeonMob(mob); }
    static void clearVanillaLootForGameTest(Mob mob, List<ItemStack> drops) { clearVanillaLoot(mob, drops); }
    static boolean isVenomousForGameTest(Mob mob) { return mob.entityTags().contains(TRAIT_PREFIX + "venomous"); }
    static String traitLabelsForGameTest(Mob mob) { return traitLabels(mob); }
    static int eliteChanceForGameTest(int depth) { return eliteChancePercent(depth); }
    static ChatFormatting colorForRarityForGameTest(String rarity) {
        return Rarity.valueOf(rarity.toUpperCase(Locale.ROOT)).color;
    }
    static int levelForDepthForGameTest(int depth) { return Math.max(1, depth); }
}
