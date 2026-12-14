package com.usuup.arcanevault;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
public final class OathstrikeService {
 public static final int PARRY_WINDOW_TICKS=3,PARRY_STUN_TICKS=40;
 private static final Map<UUID,Long> REQUESTS=new HashMap<>(),COOLDOWNS=new HashMap<>();
 private OathstrikeService(){}
 public static void register(){ServerLivingEntityEvents.ALLOW_DAMAGE.register(OathstrikeService::allowDamage);ServerTickEvents.END_SERVER_TICK.register(OathstrikeService::expireRequests);}
 public static void requestParry(ServerPlayer p){if(p!=null&&p.isAlive()&&OathstrikeEnchantment.getLevel(p.getMainHandItem())>0)REQUESTS.put(p.getUUID(),p.level().getGameTime());}
 public static void onDisconnect(ServerPlayer p){if(p!=null){REQUESTS.remove(p.getUUID());COOLDOWNS.remove(p.getUUID());}}
 public static boolean isWithinParryWindow(long now,long start){return now>=start&&now-start<=PARRY_WINDOW_TICKS;}
 public static int getParryCooldownTicks(double speed){if(!Double.isFinite(speed)||speed<=0)return 1;return Math.max(1,(int)Math.ceil(10.0D/speed));}
 public static boolean rollStrikeCritical(float roll){return roll>=0.0F&&roll<0.75F;}
 public static float getStrikeCriticalBonus(float swordBaseDamage){return Math.max(0.0F,swordBaseDamage)*2.0F;}
 public static float applyStrikeCritical(LivingEntity target,ServerLevel level,DamageSource source,float damage){
  if(!(source.getEntity() instanceof ServerPlayer p)||source.getDirectEntity()!=p||target==p||damage<=0.0F
    ||OathstrikeEnchantment.getLevel(p.getMainHandItem())<=0||!rollStrikeCritical(p.getRandom().nextFloat()))return damage;
  ItemStack weapon=p.getMainHandItem();
  float baseDamage=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE);
  if(baseDamage<=0.0F)return damage;
  weapon.hurtAndBreak(25,level,p,stack->p.onEquippedItemBroken(stack,EquipmentSlot.MAINHAND));
  level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,1.0F,0.9F);
  level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,0.8F,1.1F);
  level.sendParticles(ParticleTypes.ENCHANTED_HIT,target.getX(),target.getY()+target.getBbHeight()*0.5D,target.getZ(),15,0.3D,0.3D,0.3D,0.08D);
  level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+target.getBbHeight()*0.5D,target.getZ(),1,0.0D,0.0D,0.0D,0.0D);
  if(isVanillaCritical(p)){
   level.playSound(null,target.blockPosition(),SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),SoundSource.PLAYERS,0.45F,1.6F);
   level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,target.getX(),target.getY()+target.getBbHeight()*0.5D,target.getZ(),20,0.5D,0.5D,0.5D,0.04D);
  }
  return damage+getStrikeCriticalBonus(baseDamage);
 }
 private static boolean isVanillaCritical(ServerPlayer p){
  return p.fallDistance>0.0F&&!p.isInWater()&&!p.isSprinting()&&!p.isPassenger()&&!p.hasEffect(MobEffects.BLINDNESS);
 }
 private static void expireRequests(MinecraftServer s){Iterator<Map.Entry<UUID,Long>> i=REQUESTS.entrySet().iterator();while(i.hasNext()){Map.Entry<UUID,Long> e=i.next();ServerPlayer p=s.getPlayerList().getPlayer(e.getKey());if(p==null||p.level().getGameTime()-e.getValue()>PARRY_WINDOW_TICKS)i.remove();}}
 private static boolean allowDamage(LivingEntity victim,DamageSource src,float amount){if(!(victim instanceof ServerPlayer p)||!(src.getEntity() instanceof LivingEntity a)||src.getDirectEntity()!=a||a==p||!a.isAlive()||OathstrikeEnchantment.getLevel(p.getMainHandItem())<=0)return true;long now=p.level().getGameTime();Long start=REQUESTS.get(p.getUUID());if(start==null||!isWithinParryWindow(now,start)||COOLDOWNS.getOrDefault(p.getUUID(),Long.MIN_VALUE)>now)return true;REQUESTS.remove(p.getUUID());COOLDOWNS.put(p.getUUID(),now+getParryCooldownTicks(p.getAttributeValue(Attributes.ATTACK_SPEED)));performParry(p,a,src,amount);return false;}
 private static void performParry(ServerPlayer p,LivingEntity a,DamageSource source,float incomingDamage){
  a.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,PARRY_STUN_TICKS,255,false,true,true));
  a.knockback(1.0D,p.getX()-a.getX(),p.getZ()-a.getZ(),source,incomingDamage);
  if(p.level() instanceof ServerLevel l){
   double x=(p.getX()+a.getX())*.5D,y=(p.getY()+a.getY()+a.getBbHeight()*.5D)*.5D,z=(p.getZ()+a.getZ())*.5D;
   l.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH,0xFFFFFFFF),x,y,z,1,0.0D,0.0D,0.0D,0.0D);
   l.sendParticles(ParticleTypes.CRIT,x,y,z,15,.35D,.35D,.35D,.12D);
   l.sendParticles(ParticleTypes.WAX_OFF,a.getX(),a.getY()+a.getBbHeight()+.25D,a.getZ(),1,0.0D,0.0D,0.0D,0.0D);
   l.playSound(null,p.blockPosition(),OathstrikeSounds.PARRY,SoundSource.PLAYERS,1.0F,.95F+p.getRandom().nextFloat()*.10F);
   l.playSound(null,p.blockPosition(),SoundEvents.ANVIL_PLACE,SoundSource.PLAYERS,.3F,1.8F);
  }
  p.sendSystemMessage(Component.literal("PARRY!"),true);
 }
}
