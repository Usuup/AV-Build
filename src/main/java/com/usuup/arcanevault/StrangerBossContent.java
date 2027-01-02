package com.usuup.arcanevault;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;

public final class StrangerBossContent {
    public static final ResourceKey<EntityType<?>> STRANGER_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "the_stranger"));
    public static final EntityType<StrangerEntity> THE_STRANGER = EntityType.Builder
            .of(StrangerEntity::new, MobCategory.MONSTER)
            .sized(0.6F, 1.95F).clientTrackingRange(10).build(STRANGER_KEY);

    private StrangerBossContent() {}

    public static void register() {
        StrangerSigilItem.register();
        Registry.register(BuiltInRegistries.ENTITY_TYPE, STRANGER_KEY, THE_STRANGER);
        FabricDefaultAttributeRegistry.register(THE_STRANGER, Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 220.0D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.ARMOR, 14.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D));
        StrangerSummoningService.register();
    }
}