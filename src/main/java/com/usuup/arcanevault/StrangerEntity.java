package com.usuup.arcanevault;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class StrangerEntity extends Monster {
    private final ServerBossEvent bossEvent = new ServerBossEvent(UUID.randomUUID(),
            Component.translatable("entity.arcanevault.the_stranger"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private UUID summonerId;
    private UUID parryCounterTarget;
    private int idleTicks;
    private int iaidoCooldown;
    private int swirlCooldown;
    private int parryCooldown;
    private boolean despawnEffectPlayed;

    public StrangerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        bossEvent.setPlayBossMusic(false);
        bossEvent.setCreateWorldFog(false);
        bossEvent.setDarkenScreen(false);
        equipBossSword();
    }

    private void equipBossSword() {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        var registry = level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(registry.getOrThrow(CombatEnchantmentKeys.IAIDO), 3);
        enchantments.set(registry.getOrThrow(CombatEnchantmentKeys.SWIRL), 1);
        enchantments.set(registry.getOrThrow(CombatEnchantmentKeys.AFTERIMAGE), 1);
        enchantments.set(registry.getOrThrow(Enchantments.SHARPNESS), 10);
        sword.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        setItemSlot(EquipmentSlot.MAINHAND, sword);
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // Basic attacks, cooldowns, hit timing and path-following are vanilla mob behavior.
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void setSummonerId(UUID id) { summonerId = id; }
    public UUID getSummonerId() { return summonerId; }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    public void playSummonEffect(ServerLevel level, BlockPos glassBase) {
        level.sendParticles(ParticleTypes.END_ROD, glassBase.getX() + 0.5D, glassBase.getY() + 1.0D,
                glassBase.getZ() + 0.5D, 28, 0.22D, 0.55D, 0.22D, 0.012D);
        level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.0D, getZ(),
                12, 0.18D, 0.45D, 0.18D, 0.02D);
        level.playSound(null, glassBase, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.8F, 0.55F);
        level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE, 0.65F, 0.6F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0F) return false;
        // Soul Sand is its own arena mechanic: it cannot hurt its creator,
        // and the boss gains 75% mitigation while standing on its trail.
        if (level.getBlockState(blockPosition().below()).is(Blocks.SOUL_SAND)) amount *= 0.25F;
        return super.hurtServer(level, source, Math.min(amount, getMaxHealth() * 0.20F));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(level() instanceof ServerLevel level)) return;
        if (!level.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            playDespawnEffect(level);
            discard();
            return;
        }
        if (isDeadOrDying()) {
            playDespawnEffect(level);
            return;
        }

        Player target = getTarget() instanceof Player player && player.isAlive() && player.level() == level
                ? player : null;
        if (target == null) {
            boolean nearby = level.players().stream().anyMatch(player -> player.distanceToSqr(this) <= 64.0D * 64.0D);
            idleTicks = nearby ? 0 : idleTicks + 1;
            getNavigation().stop();
            if (idleTicks >= 6000) {
                playDespawnEffect(level);
                discard();
            }
            return;
        }

        idleTicks = 0;
        bossEvent.setProgress((float)Math.max(0.0D, Math.min(1.0D, getHealth() / getMaxHealth())));
        tickCombat(level, target);
    }

    private void tickCombat(ServerLevel level, Player target) {
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (iaidoCooldown > 0) iaidoCooldown--;
        if (swirlCooldown > 0) swirlCooldown--;
        if (parryCooldown > 0) parryCooldown--;
        if (parryCooldown <= 0 && OathstrikeService.activateBossParry(this, 10)) parryCooldown = 180;

        if (parryCounterTarget != null) {
            Entity attacker = level.getEntity(parryCounterTarget);
            parryCounterTarget = null;
            if (attacker instanceof Player player && player.isAlive()) {
                Vec3 dir = player.position().subtract(position()).multiply(1, 0, 1).normalize();
                getNavigation().stop();
                dashToward(level, player, dir, 3.5D, 9.0F);
                return;
            }
        }

        Vec3 offset = target.position().subtract(position());
        double distance = offset.horizontalDistance();
        if (distance <= 3.2D && swirlCooldown <= 0) {
            getNavigation().stop();
            SoulSandTrailManager.createSwirlTrail(level, position(), 3.0D);
            for (Player victim : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3.0D), Player::isAlive)) {
                if (victim.distanceToSqr(this) <= 9.0D)
                    victim.hurtServer(level, damageSources().mobAttack(this), 5.0F);
            }
            swirlCooldown = 55;
            return;
        }
        if (distance > 3.2D && iaidoCooldown <= 0 && distance > 0.01D) {
            Vec3 direction = new Vec3(offset.x, 0.0D, offset.z).normalize();
            getNavigation().stop();
            dashToward(level, target, direction, Math.min(9.0D, distance), 8.0F);
            iaidoCooldown = 70;
        }
        // No manual moveTo or manual melee damage here. MeleeAttackGoal owns pursuit,
        // facing, attack reach, cooldown and the normal mobAttack call.
    }

    private void dashToward(ServerLevel level, Player target, Vec3 direction, double distance, float damage) {
        Vec3 start = position();
        Vec3 movement = direction.scale(distance);
        int steps = Math.max(1, (int)Math.ceil(distance / 0.45D));
        boolean hit = false;
        for (int i = 1; i <= steps; i++) {
            Vec3 next = start.add(movement.scale((double)i / steps));
            if (!level.noCollision(this, getBoundingBox().move(next.subtract(position())))) break;
            Vec3 previous = position();
            setPos(next.x, next.y, next.z);
            SoulSandTrailManager.createIaidoTrail(level, previous, next);
            AABB sweep = new AABB(Math.min(previous.x, next.x) - 0.8D, getY(),
                    Math.min(previous.z, next.z) - 0.8D, Math.max(previous.x, next.x) + 0.8D,
                    getY() + getBbHeight(), Math.max(previous.z, next.z) + 0.8D);
            for (Player victim : level.getEntitiesOfClass(Player.class, sweep, Player::isAlive)) {
                if (victim.hurtServer(level, damageSources().mobAttack(this), damage)) {
                    hit = true;
                    level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + 0.8D,
                            victim.getZ(), 6, 0.15D, 0.2D, 0.15D, 0.02D);
                }
            }
        }
        setDeltaMovement(Vec3.ZERO);
        if (!hit) level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.HOSTILE, 1.1F, 0.8F);
    }

    public void onParrySuccess(LivingEntity attacker) {
        if (attacker instanceof Player player && player.isAlive()) parryCounterTarget = player.getUUID();
    }

    private void playDespawnEffect(ServerLevel level) {
        if (despawnEffectPlayed) return;
        despawnEffectPlayed = true;
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.9D, getZ(),
                24, 0.35D, 0.7D, 0.35D, 0.018D);
        level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.8D, getZ(),
                10, 0.22D, 0.4D, 0.22D, 0.018D);
        level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.7F, 0.5F);
        bossEvent.removeAllPlayers();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("stranger_idle_ticks", idleTicks);
        output.putString("stranger_summoner", summonerId == null ? "" : summonerId.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        idleTicks = Math.max(0, input.getIntOr("stranger_idle_ticks", 0));
        String id = input.getStringOr("stranger_summoner", "");
        if (!id.isBlank()) {
            try { summonerId = UUID.fromString(id); }
            catch (IllegalArgumentException ignored) { summonerId = null; }
        }
        equipBossSword();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (reason != Entity.RemovalReason.UNLOADED_TO_CHUNK
                && reason != Entity.RemovalReason.UNLOADED_WITH_PLAYER
                && summonerId != null && level() instanceof ServerLevel serverLevel) {
            StrangerEncounterSavedData.get(serverLevel.getServer()).clear(summonerId, getUUID());
        }
        bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public boolean canPickUpLoot() { return false; }
}