package com.usuup.arcanevault;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
public final class OathstrikeSounds {
 public static final Identifier PARRY_ID=Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"enchantment.oathstrike.parry");
 public static final SoundEvent PARRY=SoundEvent.createVariableRangeEvent(PARRY_ID);
 private OathstrikeSounds(){}
 public static void register(){Registry.register(BuiltInRegistries.SOUND_EVENT,PARRY_ID,PARRY);}
}
