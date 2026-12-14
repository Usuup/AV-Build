package com.usuup.arcanevault;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
public final class OathstrikeService {
 public static final int PARRY_WINDOW_TICKS=3,PARRY_STUN_TICKS=40;
 private static final Map<UUID,Long> REQUESTS=new HashMap<>(),COOLDOWNS=new HashMap<>();
 private static final Map<UUID,LungeChargeState> LUNGE_CHARGES=new HashMap<>();
 private static final int LUNGE_MAX_CHARGES=3,LUNGE_USE_DELAY_TICKS=10,LUNGE_RECHARGE_TICKS=30;
 private static final Map<UUID,Long> LAST_SWEEP_ATTACK_TICKS=new HashMap<>();
 private static final Map<UUID,UUID> PARRY_STUN_OWNERS=new HashMap<>(),STRIKE_CRIT_OWNERS=new HashMap<>();
 private static final Map<UUID,HealingState> SAMSARA_HEALING=new HashMap<>();
 private static final ThreadLocal<Boolean> WHIRLWIND_DAMAGE=ThreadLocal.withInitial(()->false);
 private OathstrikeService(){}
 public static void register(){ServerLivingEntityEvents.ALLOW_DAMAGE.register(OathstrikeService::allowDamage);ServerTickEvents.END_SERVER_TICK.register(OathstrikeService::tickServer);
  ServerLivingEntityEvents.AFTER_DEATH.register(OathstrikeService::onEntityDeath);
  ServerLivingEntityEvents.AFTER_DAMAGE.register((entity,source,baseDamage,damageTaken,blocked)->{if(entity instanceof ServerPlayer player)tryActivateSamsara(player);});}
 public static void requestParry(ServerPlayer p){if(p!=null&&p.isAlive()&&OathstrikeEnchantment.getLevel(p.getMainHandItem())>0)REQUESTS.put(p.getUUID(),p.level().getGameTime());}
 public static void onDisconnect(ServerPlayer p){if(p!=null){REQUESTS.remove(p.getUUID());COOLDOWNS.remove(p.getUUID());LUNGE_CHARGES.remove(p.getUUID());LAST_SWEEP_ATTACK_TICKS.remove(p.getUUID());SAMSARA_HEALING.remove(p.getUUID());}}
 public static boolean isWithinParryWindow(long now,long start){return now>=start&&now-start<=PARRY_WINDOW_TICKS;}
 public static int getParryCooldownTicks(double speed){if(!Double.isFinite(speed)||speed<=0)return 1;return Math.max(1,(int)Math.ceil(10.0D/speed));}
 public static boolean rollStrikeCritical(float roll){return roll>=0.0F&&roll<0.75F;}
 public static float getStrikeCriticalBonus(float swordBaseDamage){return Math.max(0.0F,swordBaseDamage)*2.0F;}
 public static float applyStrikeCritical(LivingEntity target,ServerLevel level,DamageSource source,float damage){
  if(!(source.getEntity() instanceof ServerPlayer p)||source.getDirectEntity()!=p||target==p||damage<=0.0F
    ||OathstrikeEnchantment.getLevel(p.getMainHandItem())<2||WHIRLWIND_DAMAGE.get()||!rollStrikeCritical(p.getRandom().nextFloat()))return damage;
  ItemStack weapon=p.getMainHandItem();
  float baseDamage=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE);
  if(baseDamage<=0.0F)return damage;
  weapon.hurtAndBreak(25,level,p,stack->p.onEquippedItemBroken(stack,EquipmentSlot.MAINHAND));
  level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,1.5F,0.9F);
  level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,1.2F,1.1F);
  level.sendParticles(ParticleTypes.ENCHANTED_HIT,target.getX(),target.getY()+target.getBbHeight()*0.5D,target.getZ(),15,0.3D,0.3D,0.3D,0.08D);
  level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+target.getBbHeight()*0.5D,target.getZ(),1,0.0D,0.0D,0.0D,0.0D);
  if(isVanillaCritical(p)){
   level.playSound(null,target.blockPosition(),SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),SoundSource.PLAYERS,0.9F,1.6F);
   level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,target.getX(),target.getY()+target.getBbHeight()*0.5D,target.getZ(),20,0.5D,0.5D,0.5D,0.04D);
  }
  return damage+getStrikeCriticalBonus(baseDamage);
 }
 private static boolean isVanillaCritical(ServerPlayer p){
  return p.fallDistance>0.0F&&!p.isInWater()&&!p.isSprinting()&&!p.isPassenger()&&!p.hasEffect(MobEffects.BLINDNESS);
 }

 // Kept as a no-op for the existing attack mixin; Lunge no longer tracks Sword cooldown timing.
 public static void onNormalSwordAttack(ServerPlayer p){}
 public static boolean isSweepCandidate(ServerPlayer p,net.minecraft.world.entity.Entity target){return p!=null&&target instanceof LivingEntity&&OathstrikeEnchantment.getLevel(p.getMainHandItem())>=4&&p.getAttackStrengthScale(0.5F)>0.9F&&p.onGround()&&!p.isSprinting()&&!p.isInWater()&&!p.isPassenger()&&!p.hasEffect(MobEffects.BLINDNESS);}
 // Legacy helper retained for compatibility with existing tests; requestLunge no longer uses Sword timing.
 public static boolean isLungeTimingSuccess(long elapsed,float cooldown){return Float.isFinite(cooldown)&&cooldown>0.0F&&elapsed>=cooldown-2.0F&&elapsed<=cooldown+2.0F;}
 public static float getLungeSuccessPitch(int streak){return 0.8F+Math.min(Math.max(0,streak),100)*0.01F;}
 public static int getLungeStreak(int current,boolean success){return success?Math.max(0,current)+1:0;}
 public static void requestLunge(ServerPlayer p){
  if(p==null||!p.isAlive()||OathstrikeEnchantment.getLevel(p.getMainHandItem())<3)return;
  UUID id=p.getUUID();long now=p.level().getGameTime();
  LungeChargeState charges=LUNGE_CHARGES.computeIfAbsent(id,ignored->new LungeChargeState());
  charges.update(now);
  if(!charges.canUse(now)){
   p.sendSystemMessage(Component.literal("Lunge can be used again after 0.5 seconds."),true);return;
  }
  if(charges.charges<=0){
   p.sendSystemMessage(Component.literal("No Lunge Charges available. Recharge: 1 Charge every 1.5 seconds."),true);return;
  }
  if(!LeylineSavedData.get(p.level().getServer()).spend(id,4)){
   p.sendSystemMessage(Component.literal("Lunge requires 4 Leyline XP."),true);return;
  }
  charges.consume(now);
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(id);int streak=getLungeStreak(progress.lungeStreak,true);progress.lungeStreak=streak;progress.bestLungeStreak=Math.max(progress.bestLungeStreak,streak);data.markDirty();
  Vec3 look=p.getLookAngle();
  p.setDeltaMovement(p.getDeltaMovement().scale(0.15D).add(look.scale(1.25D)));
  p.connection.send(new ClientboundSetEntityMotionPacket(p));
  if(p.level() instanceof ServerLevel l){
   for(int i=0;i<9;i++){
    double x=p.getX()-look.x*(0.35D+i*0.18D),y=p.getY()+0.25D-look.y*(0.35D+i*0.18D),z=p.getZ()-look.z*(0.35D+i*0.18D);
    l.sendParticles(ParticleTypes.CLOUD,x,y,z,1,0.08D,0.06D,0.08D,0.04D);
   }
   l.sendParticles(ParticleTypes.SWEEP_ATTACK,p.getX()+look.x,p.getY()+p.getBbHeight()*0.55D+look.y,p.getZ()+look.z,1,0,0,0,0);
   l.playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1.2F,1.5F);
   l.playSound(null,p.blockPosition(),SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,0.75F,getLungeSuccessPitch(streak));
  }
  p.sendSystemMessage(Component.literal("Lunge Charge: "+charges.charges+"/"+LUNGE_MAX_CHARGES),true);
  if(streak>=100)p.sendSystemMessage(Component.literal("Lunge Mastery: 100 consecutive Lunges!"),true);
 }

 public static float getWhirlwindDamage(float baseDamage,int sweepingEdgeLevel){int level=Math.max(0,Math.min(3,sweepingEdgeLevel));return Math.max(0.0F,baseDamage)*0.6F*(1.0F+(level/(float)(level+1)));}
 public static double getWhirlwindRadius(int sweepingEdgeLevel){return 3.0D+Math.max(0,Math.min(3,sweepingEdgeLevel))*0.5D;}
 public static boolean isSamsaraReady(float health,float maxHealth,int karma,long now,long cooldownUntil){return maxHealth>0&&health>0&&health<=maxHealth*0.2F&&karma>=100&&now>=cooldownUntil;}
 public static int capKarma(int karma,int amount){return Math.min(100,Math.max(0,karma+amount));}
 public static void onVanillaSweepAttack(ServerPlayer p){
  if(p==null||OathstrikeEnchantment.getLevel(p.getMainHandItem())<4)return;
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(p.getUUID());long now=p.level().getGameTime();
  if(now<progress.whirlwindCooldownUntil)return;
  progress.sweepAttackCount++;data.markDirty();
  if(progress.sweepAttackCount>=3){
   if(!LeylineSavedData.get(p.level().getServer()).spend(p.getUUID(),8)){p.sendSystemMessage(Component.literal("Whirlwind requires 8 Leyline XP."),true);return;}
   progress.sweepAttackCount=0;progress.whirlwindCooldownUntil=now+160;data.markDirty();performWhirlwind(p,progress);
  }
 }
 private static int getSweepingEdgeLevel(ServerPlayer p){
  Holder<Enchantment> edge=p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SWEEPING_EDGE);
  return p.getMainHandItem().getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY).getLevel(edge);
 }
 private static void performWhirlwind(ServerPlayer p,OathstrikeSavedData.PlayerProgress progress){
  if(!(p.level() instanceof ServerLevel level))return;
  int edge=getSweepingEdgeLevel(p);double radius=getWhirlwindRadius(edge);
  float base=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE),damage=getWhirlwindDamage(base,edge);
  Set<UUID> hit=new HashSet<>();int hitCount=0;
  for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),e->e!=p&&e.isAlive()&&p.distanceToSqr(e)<=radius*radius)){
   if(!hit.add(target.getUUID()))continue;
   WHIRLWIND_DAMAGE.set(true);
   boolean didHit;
   try{didHit=target.hurtServer(level,p.damageSources().playerAttack(p),damage);}finally{WHIRLWIND_DAMAGE.set(false);}
   if(didHit)hitCount++;
  }
  for(int i=0;i<8;i++){double angle=Math.PI*2.0D*i/8.0D;double x=p.getX()+Math.cos(angle)*radius,y=p.getY()+p.getBbHeight()*0.55D,z=p.getZ()+Math.sin(angle)*radius;level.sendParticles(ParticleTypes.SWEEP_ATTACK,x,y,z,1,0,0,0,0);level.sendParticles(ParticleTypes.CLOUD,x,y,z,3,0.08D,0.08D,0.08D,0.02D);}
  level.playSound(null,p.blockPosition(),SoundEvents.TRIDENT_RIPTIDE_2.value(),SoundSource.PLAYERS,1.4F,1.15F);
  level.playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1.3F,0.75F);
  if(hitCount>=3){progress.whirlwindMastery++;OathstrikeSavedData.get(p.level().getServer()).markDirty();if(progress.whirlwindMastery>=100)p.sendSystemMessage(Component.literal("Master of Blades: 100 Whirlwind activations hit 3+ enemies!"),true);}
 }
 private static void onEntityDeath(LivingEntity entity,DamageSource source){
  if(!(source.getEntity() instanceof ServerPlayer killer))return;
  UUID killerId=killer.getUUID();OathstrikeSavedData data=OathstrikeSavedData.get(killer.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(killerId);
  UUID parryOwner=PARRY_STUN_OWNERS.remove(entity.getUUID());if(killerId.equals(parryOwner)){progress.parryStunKills++;if(progress.parryStunKills>=100)killer.sendSystemMessage(Component.literal("Parry quest: 100 enemies defeated while stunned!"),true);}
  UUID strikeOwner=STRIKE_CRIT_OWNERS.remove(entity.getUUID());if(killerId.equals(strikeOwner)){progress.strikeCritKills++;if(progress.strikeCritKills>=700)killer.sendSystemMessage(Component.literal("Strike quest: 700 Strike Critical final blows!"),true);}
  if(OathstrikeEnchantment.getLevel(killer.getMainHandItem())>=5){
   progress.karma=capKarma(progress.karma,1);
   long now=killer.level().getGameTime();
   if(progress.activeCycleDeadline>0&&now<=progress.activeCycleDeadline&&progress.activeCycleKills<10){progress.activeCycleKills++;if(progress.activeCycleKills>=10){progress.samsaraQuestCycles++;progress.activeCycleDeadline=0;progress.activeCycleKills=0;if(progress.samsaraQuestCycles>=5)killer.sendSystemMessage(Component.literal("Cycle of Rebirth: 5 Samsara cycles completed!"),true);}}
  }
  data.markDirty();
 }
 private static void tryActivateSamsara(ServerPlayer p){
  if(OathstrikeEnchantment.getLevel(p.getMainHandItem())<5)return;
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(p.getUUID());long now=p.level().getGameTime();
  if(!isSamsaraReady(p.getHealth(),p.getMaxHealth(),progress.karma,now,progress.samsaraCooldownUntil))return;
  progress.karma=0;progress.samsaraCooldownUntil=now+1800;progress.activeCycleKills=0;progress.activeCycleDeadline=now+600;data.markDirty();
  SAMSARA_HEALING.put(p.getUUID(),new HealingState(now+10,0));
  for(MobEffectInstance effect:List.copyOf(p.getActiveEffects()))if(!effect.getEffect().value().isBeneficial())p.removeEffect(effect.getEffect());
  if(p.level() instanceof ServerLevel level){
   for(LivingEntity enemy:level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(5.0D),e->e!=p&&e.isAlive()))enemy.knockback(1.0D,p.getX()-enemy.getX(),p.getZ()-enemy.getZ(),p.damageSources().playerAttack(p),0.0F);
   for(int i=0;i<48;i++){double angle=Math.PI*2.0D*i/48.0D;double x=p.getX()+Math.cos(angle)*5.0D,z=p.getZ()+Math.sin(angle)*5.0D;level.sendParticles(i%2==0?ParticleTypes.TOTEM_OF_UNDYING:ParticleTypes.SOUL_FIRE_FLAME,x,p.getY()+0.45D,z,1,0,0,0,0);}
   for(int i=0;i<8;i++)level.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+0.5D+i*0.55D,p.getZ(),2,0.12D,0.12D,0.12D,0.02D);
   level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH,0xFFD76A),p.getX(),p.getY()+1.0D,p.getZ(),1,0,0,0,0);
   level.playSound(null,p.blockPosition(),SoundEvents.TOTEM_USE,SoundSource.PLAYERS,1.25F,1.25F);
   level.playSound(null,p.blockPosition(),SoundEvents.BELL_RESONATE,SoundSource.PLAYERS,1.35F,1.4F);
   level.playSound(null,p.blockPosition(),SoundEvents.GENERIC_EXPLODE.value(),SoundSource.PLAYERS,0.9F,1.1F);
  }
  p.sendSystemMessage(Component.literal("SAMSARA — rebirth activated!"),true);
 }
 private static void tickServer(MinecraftServer server){
  expireRequests(server);
  for(ServerPlayer p:server.getPlayerList().getPlayers()){
   long now=p.level().getGameTime();LungeChargeState lunge=LUNGE_CHARGES.get(p.getUUID());if(lunge!=null)lunge.update(now);HealingState healing=SAMSARA_HEALING.get(p.getUUID());
   if(healing!=null&&now>=healing.nextPulse){p.heal(p.getMaxHealth()*0.05F);healing.pulses++;healing.nextPulse+=10;if(healing.pulses>=10)SAMSARA_HEALING.remove(p.getUUID());}
   tryActivateSamsara(p);
   OathstrikeSavedData.PlayerProgress progress=OathstrikeSavedData.get(server).get(p.getUUID());
   if(progress.activeCycleDeadline>0&&now>progress.activeCycleDeadline){progress.activeCycleDeadline=0;progress.activeCycleKills=0;OathstrikeSavedData.get(server).markDirty();}
  }
 }
 static final class LungeChargeState{
  private int charges=LUNGE_MAX_CHARGES;
  private long lastUseTick=Long.MIN_VALUE;
  private long nextRechargeTick;
  int charges(){return charges;}
  boolean canUse(long now){return lastUseTick==Long.MIN_VALUE||now-lastUseTick>=LUNGE_USE_DELAY_TICKS;}
  void consume(long now){
   boolean wasFull=charges==LUNGE_MAX_CHARGES;
   charges--;
   lastUseTick=now;
   if(wasFull)nextRechargeTick=now+LUNGE_RECHARGE_TICKS;
  }
  void update(long now){
   while(charges<LUNGE_MAX_CHARGES&&nextRechargeTick>0&&now>=nextRechargeTick){
    charges++;
    if(charges<LUNGE_MAX_CHARGES)nextRechargeTick+=LUNGE_RECHARGE_TICKS;
    else nextRechargeTick=0;
   }
  }
 }
 private static final class HealingState{private long nextPulse;private int pulses;private HealingState(long nextPulse,int pulses){this.nextPulse=nextPulse;this.pulses=pulses;}}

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
   l.playSound(null,p.blockPosition(),OathstrikeSounds.PARRY,SoundSource.PLAYERS,1.6F,.95F+p.getRandom().nextFloat()*.10F);
   l.playSound(null,p.blockPosition(),SoundEvents.ANVIL_PLACE,SoundSource.PLAYERS,.65F,1.8F);
  }
  p.sendSystemMessage(Component.literal("PARRY!"),true);
  PARRY_STUN_OWNERS.put(a.getUUID(),p.getUUID());
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(p.getUUID());progress.parryCount++;if(OathstrikeEnchantment.getLevel(p.getMainHandItem())>=5)progress.karma=capKarma(progress.karma,2);data.markDirty();
 }
}
