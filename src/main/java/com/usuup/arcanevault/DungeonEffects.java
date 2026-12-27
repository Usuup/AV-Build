package com.usuup.arcanevault;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/** Original ArcaneVault UnboundDungeon audiovisual cues. */
public final class DungeonEffects {
    public static final Identifier SPAWN_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon.mob_spawn");
    public static final Identifier DEATH_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon.mob_death");
    public static final SoundEvent MOB_SPAWN = SoundEvent.createVariableRangeEvent(SPAWN_ID);
    public static final SoundEvent MOB_DEATH = SoundEvent.createVariableRangeEvent(DEATH_ID);

    private DungeonEffects() { }

    public static void register() {
        Registry.register(BuiltInRegistries.SOUND_EVENT, SPAWN_ID, MOB_SPAWN);
        Registry.register(BuiltInRegistries.SOUND_EVENT, DEATH_ID, MOB_DEATH);
    }

    public static void spawn(ServerLevel level, Mob mob) {
        var pos = mob.position();
        level.sendParticles(ParticleTypes.SCULK_SOUL, pos.x, pos.y + 0.8D, pos.z, 18, 0.35D, 0.45D, 0.35D, 0.015D);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.x, pos.y + 0.4D, pos.z, 10, 0.25D, 0.35D, 0.25D, 0.01D);
        level.playSound(null, mob.blockPosition(), MOB_SPAWN, SoundSource.HOSTILE, 0.85F, 0.92F + level.getRandom().nextFloat() * 0.16F);
    }

    public static void death(ServerLevel level, Mob mob) {
        var pos = mob.position();
        level.sendParticles(ParticleTypes.SOUL, pos.x, pos.y + 0.5D, pos.z, 22, 0.4D, 0.45D, 0.4D, 0.02D);
        level.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.45D, pos.z, 12, 0.3D, 0.35D, 0.3D, 0.025D);
        level.playSound(null, mob.blockPosition(), MOB_DEATH, SoundSource.HOSTILE, 0.9F, 0.8F + level.getRandom().nextFloat() * 0.12F);
    }

    static boolean soundEventsRegisteredForGameTest() {
        return BuiltInRegistries.SOUND_EVENT.getOptional(SPAWN_ID).isPresent()
                && BuiltInRegistries.SOUND_EVENT.getOptional(DEATH_ID).isPresent();
    }
}
