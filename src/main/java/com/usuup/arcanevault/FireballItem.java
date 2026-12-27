package com.usuup.arcanevault;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** A single-use area-damage projectile reserved for UnboundDungeon rewards. */
public final class FireballItem extends Item {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "fireball");
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);
    public static final float DAMAGE = 10.0F;
    public static final double RADIUS = 3.5D;
    private static final double BLOCK_BREAK_RADIUS = 2.0D;
    public static final FireballItem INSTANCE = Registry.register(
            BuiltInRegistries.ITEM, ID,
            new FireballItem(new Item.Properties().setId(ITEM_KEY).stacksTo(8).rarity(Rarity.RARE)
                    .component(DataComponents.CUSTOM_NAME, Component.translatable("item.arcanevault.fireball")
                            .withStyle(ChatFormatting.GOLD))
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("lore.arcanevault.fireball.1").withStyle(ChatFormatting.GRAY),
                            Component.translatable("lore.arcanevault.fireball.2").withStyle(ChatFormatting.DARK_GRAY),
                            Component.translatable("lore.arcanevault.fireball.3").withStyle(ChatFormatting.GOLD))))));

    private FireballItem(Item.Properties properties) { super(properties); }

    public static void register() {}

    public static ItemStack createStack() { return new ItemStack(INSTANCE); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel) {
            LargeFireball projectile = new LargeFireball(serverLevel, player, player.getLookAngle(), 0);
            projectile.setItem(held.copyWithCount(1));
            projectile.setPos(player.getX(), player.getEyeY() - 0.15D, player.getZ());
            serverLevel.addFreshEntity(projectile);
            if (!player.hasInfiniteMaterials()) held.shrink(1);
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResult.SUCCESS;
    }

    public static void detonate(LargeFireball projectile, HitResult hitResult) {
        if (!(projectile.level() instanceof ServerLevel level)) return;
        Vec3 center = hitResult.getLocation();
        Entity owner = projectile.getOwner();
        DamageSource source = level.damageSources().fireball(projectile, owner);
        AABB area = new AABB(center.x - RADIUS, center.y - RADIUS, center.z - RADIUS,
                center.x + RADIUS, center.y + RADIUS, center.z + RADIUS);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity.isAlive() && entity != owner
                        && !DungeonMobService.isDungeonMobForAreaDamage(entity))) {
            double distance = target.position().distanceTo(center);
            if (distance > RADIUS) continue;
            float damage = (float) (DAMAGE * (1.0D - 0.65D * (distance / RADIUS)));
            if (target.hurtServer(level, source, Math.max(2.0F, damage))) target.igniteForSeconds(2.0F);
        }

        BlockPos centerPos = BlockPos.containing(center);
        int range = (int) Math.ceil(BLOCK_BREAK_RADIUS);
        for (BlockPos pos : BlockPos.betweenClosed(centerPos.offset(-range, -range, -range),
                centerPos.offset(range, range, range))) {
            if (new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D).distanceToSqr(center) > BLOCK_BREAK_RADIUS * BLOCK_BREAK_RADIUS) continue;
            // Deliberately narrow whitelist: ordinary dungeon structure blocks are never destroyed.
            if (level.getBlockState(pos).is(Blocks.BRICKS)) level.destroyBlock(pos, true, owner);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z, 14, 0.35D, 0.35D, 0.35D, 0.035D);
        projectile.discard();
    }

    static void detonateForGameTest(LargeFireball projectile, Vec3 center) {
        detonate(projectile, new net.minecraft.world.phys.BlockHitResult(center,
                net.minecraft.core.Direction.UP, BlockPos.containing(center), false));
    }
}
