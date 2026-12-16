package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.timeline.Timelines;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class OathboundRemnantService {
    public static final int BASE_SPAWN_CHANCE_PERCENT = 10;
    public static final int SPAWN_PITY_INCREMENT_PERCENT = 10;
    public static final int MAX_SPAWN_CHANCE_PERCENT = 100;
    public static final long DAMAGED_HEIRLOOM_COOLDOWN_TICKS = 168_000L;
    private static final int FULL_MOON_PERIOD_DAYS = 8;
    private static final double MIN_SPAWN_RADIUS = 12.0D, MAX_SPAWN_RADIUS = 24.0D;
    private static final int SPAWN_POSITION_ATTEMPTS = 32;
    private static final double WEAPON_SWITCH_DISTANCE = 7.5D;
    private static final int CROSSBOW_SHOT_INTERVAL_TICKS = 40;
    private static final Map<UUID, Long> NEXT_SHOT_TICK = new HashMap<>();

    private OathboundRemnantService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(OathboundRemnantService::tickServer);
        ServerLivingEntityEvents.AFTER_DEATH.register(OathboundRemnantService::onEntityDeath);
    }

    public static boolean isRemnant(Entity entity) {
        if (!(entity instanceof Husk husk) || !(husk.level() instanceof ServerLevel level)) return false;
        UUID activeBoss = OathboundRemnantSavedData.get(level.getServer()).getActiveBossUuid();
        return husk.getUUID().equals(activeBoss);
    }

    public static boolean hasOathstrikeII(ItemStack stack) {
        return OathstrikeEnchantment.getLevel(stack) >= 2;
    }

    public static float getStrikeCriticalBonus() { return 12.0F; }

    public static int getNextSpawnChance(int current, boolean spawned) {
        if (spawned) return BASE_SPAWN_CHANCE_PERCENT;
        return Math.min(MAX_SPAWN_CHANCE_PERCENT,
                Math.max(BASE_SPAWN_CHANCE_PERCENT, current) + SPAWN_PITY_INCREMENT_PERCENT);
    }

    public static boolean isFullMoonDay(long day) {
        return day >= 0L && Math.floorMod(day, FULL_MOON_PERIOD_DAYS) == 0L;
    }

    public static long getNextDropAvailableGameTime(long now) {
        return Math.max(0L, now) + DAMAGED_HEIRLOOM_COOLDOWN_TICKS;
    }

    static void prepareRemnant(Husk husk, ServerLevel level) {
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150.0D);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.28D);
        husk.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(40.0D);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.45D);
        husk.setHealth(150.0F);
        husk.addTag("arcanevault:oathbound_remnant");
        husk.setCustomName(Component.literal("The Oathbound Remnant"));
        husk.setCustomNameVisible(true);
        husk.setPersistenceRequired();
        husk.setCanPickUpLoot(false);

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        addEnchantment(level, sword, OathstrikeEnchantment.KEY, 2);
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        addEnchantment(level, crossbow, vanillaEnchantment("multishot"), 1);
        addEnchantment(level, crossbow, vanillaEnchantment("flame"), 1);
        husk.setItemSlot(EquipmentSlot.MAINHAND, sword);
        husk.setItemSlot(EquipmentSlot.OFFHAND, crossbow);
        husk.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        husk.setDropChance(EquipmentSlot.OFFHAND, 0.0F);

        equipArmor(level, husk, EquipmentSlot.HEAD, Items.IRON_HELMET);
        equipArmor(level, husk, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
        equipArmor(level, husk, EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
        equipArmor(level, husk, EquipmentSlot.FEET, Items.IRON_BOOTS);
    }

    private static void equipArmor(ServerLevel level, Husk husk, EquipmentSlot slot, Item item) {
        ItemStack armor = new ItemStack(item);
        addEnchantment(level, armor, vanillaEnchantment("protection"), 5);
        addEnchantment(level, armor, vanillaEnchantment("unbreaking"), 5);
        husk.setItemSlot(slot, armor);
        husk.setDropChance(slot, 0.0F);
    }

    private static ResourceKey<Enchantment> vanillaEnchantment(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static void addEnchantment(ServerLevel level, ItemStack stack,
                                       ResourceKey<Enchantment> key, int enchantmentLevel) {
        Holder<Enchantment> holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        mutable.set(holder, enchantmentLevel);
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
    }

    private static void tickServer(MinecraftServer server) {
        ServerLevel level = server.overworld();
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(server);
        java.util.UUID active = data.getActiveBossUuid();

        if (active != null) {
            Entity entity = level.getEntity(active);
            if (entity instanceof Husk husk && husk.isAlive() && isRemnant(husk)) tickRemnant(husk, level);
            long activeDay = getOverworldDayCount(level);
            if (isFullMoonDay(activeDay)) data.markFullMoonProcessedWithoutPity(activeDay);
            return;
        }

        long day = getOverworldDayCount(level);
        if (!isFullMoonDay(day) || data.getLastFullMoonDay() == day) return;
        List<ServerPlayer> players = server.getPlayerList().getPlayers().stream()
                .filter(p -> p.isAlive() && p.level() == level).toList();
        if (players.isEmpty()) return;

        ServerPlayer anchor = players.get(level.getRandom().nextInt(players.size()));
        boolean spawned = false;
        if (level.getRandom().nextInt(100) < data.getSpawnChancePercent()) {
            BlockPos pos = findSurfaceLandPosition(level, anchor);
            if (pos != null) {
                Husk husk = net.minecraft.world.entity.EntityTypes.HUSK.create(level, EntitySpawnReason.EVENT);
                if (husk != null) {
                    husk.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
                    husk.setYRot(level.getRandom().nextFloat() * 360.0F);
                    prepareRemnant(husk, level);
                    if (level.addFreshEntity(husk)) {
                        data.setActiveBoss(husk.getUUID());
                        spawned = true;
                    }
                }
            }
        }
        data.recordFullMoonAttempt(day, spawned);
    }

    private static BlockPos findSurfaceLandPosition(ServerLevel level, ServerPlayer anchor) {
        for (int i = 0; i < SPAWN_POSITION_ATTEMPTS; i++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
            double radius = MIN_SPAWN_RADIUS + level.getRandom().nextDouble() * (MAX_SPAWN_RADIUS - MIN_SPAWN_RADIUS);
            int x = anchor.blockPosition().getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = anchor.blockPosition().getZ() + (int) Math.round(Math.sin(angle) * radius);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (y <= level.getMinY() || y + 2 >= level.getMaxY()) continue;
            if (level.getBiome(pos).is(BiomeTags.IS_OCEAN)) continue;
            if (!level.getFluidState(pos).isEmpty() || !level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir() || level.getBlockState(pos.below()).isAir()
                    || !level.getFluidState(pos.below()).isEmpty()) continue;
            return pos;
        }
        return null;
    }

    private static void tickRemnant(Husk husk, ServerLevel level) {
        var target = husk.getTarget();
        if (target == null || !target.isAlive()) return;
        double distance = Math.sqrt(husk.distanceToSqr(target));
        selectWeaponForDistance(husk, distance);
        if (distance <= WEAPON_SWITCH_DISTANCE || !husk.hasLineOfSight(target)) return;
        long now = level.getGameTime();
        if (now < getNextShotTick(husk)) return;
        fireCrossbowVolley(husk, target, level);
        setNextShotTick(husk, now + CROSSBOW_SHOT_INTERVAL_TICKS);
    }

    static void selectWeaponForDistance(Husk husk, double distance) {
        ItemStack main = husk.getMainHandItem(), off = husk.getOffhandItem();
        boolean ranged = distance > WEAPON_SWITCH_DISTANCE;
        if (ranged && main.is(Items.IRON_SWORD) && off.is(Items.CROSSBOW)) {
            husk.setItemSlot(EquipmentSlot.MAINHAND, off);
            husk.setItemSlot(EquipmentSlot.OFFHAND, main);
        } else if (!ranged && main.is(Items.CROSSBOW) && off.is(Items.IRON_SWORD)) {
            husk.setItemSlot(EquipmentSlot.MAINHAND, off);
            husk.setItemSlot(EquipmentSlot.OFFHAND, main);
        }
    }

    private static void fireCrossbowVolley(Husk husk, net.minecraft.world.entity.LivingEntity target, ServerLevel level) {
        ItemStack crossbow = husk.getMainHandItem();
        ItemStack arrows = new ItemStack(Items.ARROW);
        double dx = target.getX() - husk.getX(), dz = target.getZ() - husk.getZ();
        double horizontal = Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));
        for (int i = -1; i <= 1; i++) {
            AbstractArrow arrow = ProjectileUtil.getMobArrow(husk, arrows, 1.0F, crossbow);
            double dy = target.getY(0.3333333333333333D) - arrow.getY();
            double spread = i * 0.08D;
            arrow.igniteForSeconds(5.0F);
            Projectile.spawnProjectileUsingShoot(arrow, level, arrows,
                    dx - dz * spread, dy + horizontal * 0.2D, dz + dx * spread, 1.6F, 0.0F);
        }
        husk.playSound(SoundEvents.CROSSBOW_SHOOT, 1.0F, 1.0F);
    }

    private static long getNextShotTick(Husk husk) {
        return NEXT_SHOT_TICK.getOrDefault(husk.getUUID(), 0L);
    }

    private static void setNextShotTick(Husk husk, long nextTick) {
        NEXT_SHOT_TICK.put(husk.getUUID(), nextTick);
    }

    private static long getOverworldDayCount(ServerLevel level) {
        return level.registryAccess().get(Timelines.OVERWORLD_DAY)
                .map(timeline -> timeline.value().getPeriodCount(level.clockManager()))
                .orElse((int) (level.getGameTime() / 24_000L));
    }

    private static void onEntityDeath(Entity entity, DamageSource source) {
        if (!(entity instanceof Husk husk) || !isRemnant(husk)
                || !(husk.level() instanceof ServerLevel level)) return;
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(level.getServer());
        data.clearActiveBoss(husk.getUUID());
        NEXT_SHOT_TICK.remove(husk.getUUID());
        if (!data.claimDamagedHeirloomDrop(level.getGameTime())) return;
        ItemEntity drop = new ItemEntity(level, husk.getX(), husk.getY() + 0.25D, husk.getZ(),
                DamagedHeirloomItem.createStack());
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
    }
}
