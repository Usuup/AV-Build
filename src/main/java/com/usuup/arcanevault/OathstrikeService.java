package com.usuup.arcanevault;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.Locale;
public final class OathstrikeService {
 public static final int PARRY_WINDOW_TICKS=3,PARRY_STUN_TICKS=40;
 public static final int SAMSARA_MAX_KARMA=100,SAMSARA_PARRY_KARMA=15,SAMSARA_STRIKE_KARMA=10,SAMSARA_WHIRLWIND_KARMA=10,SAMSARA_KILL_KARMA=5,SAMSARA_ORB_XP_PER_KARMA=5,SAMSARA_COOLDOWN_TICKS=1800;
 private static final int SAMSARA_STATUS_SYNC_INTERVAL_TICKS=5,SAMSARA_AURA_INTERVAL_TICKS=4;
 private static final int[] SAMSARA_AURA_COLORS={0xE53935,0x145A32,0x8E44AD};
 private static final Map<UUID,Long> REQUESTS=new HashMap<>(),COOLDOWNS=new HashMap<>();
 private static final Map<UUID,LungeChargeState> LUNGE_CHARGES=new HashMap<>();
 private static final Map<UUID,FallMitigationState> FALL_MITIGATIONS=new HashMap<>();
 private static final Map<UUID,LungeDashState> LUNGE_DASHES=new HashMap<>();
 private static final Map<UUID,Boolean> LUNGE_HUD_VISIBLE=new HashMap<>();
 public static final int STRIKE_CRITICAL_EXTRA_DURABILITY=5;
 public static final int LUNGE_XP_COST=15;
 private static final int LUNGE_MAX_CHARGES=3,LUNGE_USE_DELAY_TICKS=10,LUNGE_RECHARGE_TICKS=30;
 private static final double LUNGE_DASH_DISTANCE=2.5D,LUNGE_DASH_HIT_RADIUS=0.45D,LUNGE_TARGET_RANGE=7.0D,LUNGE_MIN_TARGET_DISTANCE=2.5D,LUNGE_SAFE_STOP_GAP=2.75D,LUNGE_TARGET_SPEED=1.15D;
 private static final Map<UUID,Long> LAST_SWEEP_ATTACK_TICKS=new HashMap<>();
 private static final Map<UUID,UUID> PARRY_STUN_OWNERS=new HashMap<>(),STRIKE_CRIT_OWNERS=new HashMap<>();
 private static final ThreadLocal<Boolean> WHIRLWIND_DAMAGE=ThreadLocal.withInitial(()->false);
 private static final ThreadLocal<Boolean> LUNGE_DAMAGE=ThreadLocal.withInitial(()->false);
 private OathstrikeService(){}
 public static void register(){ServerLivingEntityEvents.ALLOW_DAMAGE.register(OathstrikeService::allowDamage);ServerTickEvents.END_SERVER_TICK.register(OathstrikeService::tickServer);
  ServerLivingEntityEvents.AFTER_DEATH.register(OathstrikeService::onEntityDeath);
  ServerLivingEntityEvents.AFTER_DAMAGE.register((entity,source,baseDamage,damageTaken,blocked)->{if(entity instanceof ServerPlayer player)tryActivateSamsara(player);});}
 public static void requestParry(ServerPlayer p){if(p!=null&&p.isAlive()&&OathstrikeEnchantment.getLevel(p.getMainHandItem())>0)REQUESTS.put(p.getUUID(),p.level().getGameTime());}
 public static void onDisconnect(ServerPlayer p){if(p!=null){UUID id=p.getUUID();REQUESTS.remove(id);COOLDOWNS.remove(id);LUNGE_CHARGES.remove(id);LUNGE_DASHES.remove(id);FALL_MITIGATIONS.remove(id);LUNGE_HUD_VISIBLE.remove(id);LAST_SWEEP_ATTACK_TICKS.remove(id);}}
 public static boolean isWithinParryWindow(long now,long start){return now>=start&&now-start<=PARRY_WINDOW_TICKS;}
 public static int getParryCooldownTicks(double speed){if(!Double.isFinite(speed)||speed<=0)return 1;return Math.max(1,(int)Math.ceil(10.0D/speed));}
 public static boolean rollStrikeCritical(float roll){return roll>=0.0F&&roll<0.75F;}
 public static float getStrikeCriticalBonus(float swordBaseDamage){return Math.max(0.0F,swordBaseDamage)*2.0F;}
 public static float applyStrikeCritical(LivingEntity target,ServerLevel level,DamageSource source,float damage){
  if(!(source.getEntity() instanceof ServerPlayer p)||source.getDirectEntity()!=p||target==p||damage<=0.0F
    ||OathstrikeEnchantment.getLevel(p.getMainHandItem())<2||!shouldApplyStrikeCritical(WHIRLWIND_DAMAGE.get(),LUNGE_DAMAGE.get())||!rollStrikeCritical(p.getRandom().nextFloat()))return damage;
  ItemStack weapon=p.getMainHandItem();
  float baseDamage=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE);
  if(baseDamage<=0.0F)return damage;
  applyStrikeCriticalDurability(weapon,p);
  if(OathstrikeEnchantment.getLevel(p.getMainHandItem())>=5)addKarma(p,SAMSARA_STRIKE_KARMA);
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

 public static int getStrikeCriticalDurabilityCost(){return STRIKE_CRITICAL_EXTRA_DURABILITY;}
 private static void applyStrikeCriticalDurability(ItemStack weapon,ServerPlayer player){
  if(weapon.isEmpty()||!weapon.isDamageableItem()||player.getAbilities().instabuild)return;
  int newDamage=weapon.getDamageValue()+STRIKE_CRITICAL_EXTRA_DURABILITY;
  weapon.setDamageValue(newDamage);
  if(weapon.isBroken()){
   ItemStack broken=weapon.copy();
   weapon.shrink(1);
   player.onEquippedItemBroken(broken,EquipmentSlot.MAINHAND);
  }
 }
 // Kept as a no-op for the existing attack mixin; Lunge no longer tracks Sword cooldown timing.
 public static void onNormalSwordAttack(ServerPlayer p){}
 public static boolean isSweepCandidate(ServerPlayer p,net.minecraft.world.entity.Entity target){return p!=null&&target instanceof LivingEntity&&OathstrikeEnchantment.getLevel(p.getMainHandItem())>=4&&p.getAttackStrengthScale(0.5F)>0.9F&&p.onGround()&&!p.isSprinting()&&!p.isInWater()&&!p.isPassenger()&&!p.hasEffect(MobEffects.BLINDNESS);}
 // Legacy helper retained for compatibility with existing tests; requestLunge no longer uses Sword timing.
 public static boolean isLungeTimingSuccess(long elapsed,float cooldown){return Float.isFinite(cooldown)&&cooldown>0.0F&&elapsed>=cooldown-2.0F&&elapsed<=cooldown+2.0F;}
 public static float getLungeSuccessPitch(int streak){return 0.8F+Math.min(Math.max(0,streak),100)*0.01F;}
 public static int getLungeStreak(int current,boolean success){return success?Math.max(0,current)+1:0;}
 public static int getLungeXpCost(){return LUNGE_XP_COST;}
 public static double getLungeSafeStopGap(){return LUNGE_SAFE_STOP_GAP;}
 public static boolean isLungeTargetWithinRange(double surfaceGap){return Double.isFinite(surfaceGap)&&surfaceGap>LUNGE_MIN_TARGET_DISTANCE&&surfaceGap<=LUNGE_TARGET_RANGE;}
 public static double getLungeTargetRange(){return LUNGE_TARGET_RANGE;}
 public static boolean hasTargetedLungeDash(ServerPlayer player){return player!=null&&LUNGE_DASHES.containsKey(player.getUUID());}
 public static int getLungeFallMitigationTicks(){return 40;}
 public static long getLungeFallMitigationExpiry(long now){return now+getLungeFallMitigationTicks();}
 public static boolean shouldApplyStrikeCritical(boolean whirlwindDamage,boolean lungeDamage){return !whirlwindDamage&&!lungeDamage;}
 public static float getLungeFallDamageMultiplier(){return 0.30F;}
 public static boolean isFallMitigationActive(long now,long expiresAt){return now<=expiresAt;}
 public static float applyFallDamageMitigation(LivingEntity victim,DamageSource source,float damage){
  if(!(victim instanceof ServerPlayer player)||!source.is(DamageTypeTags.IS_FALL))return damage;
  FallMitigationState state=FALL_MITIGATIONS.get(player.getUUID());if(state==null)return damage;
  if(!isFallMitigationActive(player.level().getGameTime(),state.expiresAt)){FALL_MITIGATIONS.remove(player.getUUID());return damage;}
  FALL_MITIGATIONS.remove(player.getUUID());
  return Math.max(0.0F,damage*getLungeFallDamageMultiplier());
 }
 static float getWhirlwindEnchantmentDamageBonus(float baseDamage,float enchantedDamage){return Math.max(0.0F,enchantedDamage-baseDamage)*0.5F;}
 public static int getWhirlwindFireAspectDurationTicks(int level){return Math.max(0,level)*40;}
 public static double getWhirlwindKnockbackStrength(int level){return Math.max(0,level)*0.25D;}
 public static boolean isWhirlwindReady(long now,long cooldownUntil){return now>=cooldownUntil;}
 static int getLungeChargeCount(ServerPlayer player){if(player==null)return 0;LungeChargeState state=LUNGE_CHARGES.get(player.getUUID());return state==null?LUNGE_MAX_CHARGES:state.charges();}
 public static boolean isLungeTargetTooClose(double surfaceDistance){return !Double.isFinite(surfaceDistance)||surfaceDistance<=LUNGE_MIN_TARGET_DISTANCE;}
 public static int getSamsaraOrbKarma(int accumulatedXp){return Math.max(0,accumulatedXp)/SAMSARA_ORB_XP_PER_KARMA;}
 public static int getSamsaraOrbRemainder(int accumulatedXp){return Math.max(0,accumulatedXp)%SAMSARA_ORB_XP_PER_KARMA;}
 private static void addKarma(ServerPlayer player,int amount){if(player==null||amount<=0||OathstrikeEnchantment.getLevel(player.getMainHandItem())<5)return;OathstrikeSavedData data=OathstrikeSavedData.get(player.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(player.getUUID());int updated=capKarma(progress.karma,amount);if(updated!=progress.karma){progress.karma=updated;data.markDirty();}}
 public static void onSamsaraOrbAbsorbed(ServerPlayer player,int baseOrbXp){if(player==null||baseOrbXp<=0||OathstrikeEnchantment.getLevel(player.getMainHandItem())<5)return;OathstrikeSavedData data=OathstrikeSavedData.get(player.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(player.getUUID());if(progress.karma>=SAMSARA_MAX_KARMA)return;int total=progress.samsaraOrbXpRemainder+baseOrbXp;int gained=getSamsaraOrbKarma(total);progress.samsaraOrbXpRemainder=getSamsaraOrbRemainder(total);if(gained>0)progress.karma=capKarma(progress.karma,gained);data.markDirty();}
 public static boolean isLungeAllowed(boolean alive,boolean fallFlying,int oathstrikeLevel){return alive&&!fallFlying&&oathstrikeLevel>=3;}
 public static float getLungeWeaponBaseDamage(ItemStack weapon){
  if(weapon==null||weapon.isEmpty())return 0.0F;
  ItemAttributeModifiers modifiers=weapon.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,ItemAttributeModifiers.EMPTY);
  return (float)Math.max(0.0D,modifiers.compute(Attributes.ATTACK_DAMAGE,0.0D,EquipmentSlot.MAINHAND));
 }
 public static float getLungeDashDamage(ItemStack weapon){return getLungeWeaponBaseDamage(weapon)*0.5F;}
 public static boolean isWithinDashSegment(Vec3 point,Vec3 start,Vec3 end,double radius){
  if(point==null||start==null||end==null||!Double.isFinite(radius)||radius<0.0D)return false;
  Vec3 segment=end.subtract(start);double lengthSquared=segment.lengthSqr();
  if(lengthSquared<=1.0E-8D)return point.distanceToSqr(start)<=radius*radius;
  double t=Math.max(0.0D,Math.min(1.0D,point.subtract(start).dot(segment)/lengthSquared));
  return point.distanceToSqr(start.add(segment.scale(t)))<=radius*radius;
 }
 public static String formatLungeDuration(int ticks){return String.format(Locale.ROOT,"%.1fs",Math.max(0,ticks)/20.0D);}
 public static void requestLunge(ServerPlayer p){
  if(p==null||!isLungeAllowed(p.isAlive(),p.isFallFlying(),OathstrikeEnchantment.getLevel(p.getMainHandItem())))return;
  UUID id=p.getUUID();long now=p.level().getGameTime();
  LungeChargeState charges=LUNGE_CHARGES.computeIfAbsent(id,ignored->new LungeChargeState());
  charges.update(now);
  if(!charges.canUse(now)||charges.charges<=0)return;
  Vec3 look=p.getLookAngle().normalize();
  LivingEntity target=findLungeTarget(p,look);
  if(target!=null){
   double surfaceGap=target.distanceTo(p)-(target.getBbWidth()+p.getBbWidth())*0.5D;
   if(isLungeTargetTooClose(surfaceGap))return;
   if(surfaceGap>LUNGE_TARGET_RANGE||!p.hasLineOfSight(target))target=null;
  }
  if(!LeylineSavedData.get(p.level().getServer()).spend(id,LUNGE_XP_COST))return;
  charges.consume(now);
  FALL_MITIGATIONS.put(id,new FallMitigationState(getLungeFallMitigationExpiry(now)));
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(id);int streak=getLungeStreak(progress.lungeStreak,true);progress.lungeStreak=streak;progress.bestLungeStreak=Math.max(progress.bestLungeStreak,streak);data.markDirty();
  if(target!=null){
   Vec3 toward=target.position().subtract(p.position()).normalize();
   LUNGE_DASHES.put(id,new LungeDashState(target.getUUID(),now+40));
   /* Targeted Lunge applies its single hit only when the safe-stop gap is reached. */
   p.setDeltaMovement(toward.scale(LUNGE_TARGET_SPEED));
  }else{
   if(p.level() instanceof ServerLevel level)damageEnemiesAlongDash(p,level,look,LUNGE_DASH_DISTANCE);
   p.setDeltaMovement(p.getDeltaMovement().scale(0.15D).add(look.scale(1.25D)));
  }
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

 }

 public static float getWhirlwindDamage(float baseDamage,int sweepingEdgeLevel){int level=Math.max(0,Math.min(3,sweepingEdgeLevel));return Math.max(0.0F,baseDamage)*0.6F*(1.0F+(level/(float)(level+1)));}
 public static float getWhirlwindDamage(float baseDamage,int sweepingEdgeLevel,float halfEnchantmentBonus){return getWhirlwindDamage(baseDamage,sweepingEdgeLevel)+Math.max(0.0F,halfEnchantmentBonus);}
 public static double getWhirlwindRadius(int sweepingEdgeLevel){return 3.0D+Math.max(0,Math.min(3,sweepingEdgeLevel))*0.5D;}
 public static boolean isSamsaraChargeReady(int karma,long now,long cooldownUntil){return karma>=SAMSARA_MAX_KARMA&&now>=cooldownUntil;}
 public static boolean isSamsaraReady(float health,float maxHealth,int karma,long now,long cooldownUntil){return maxHealth>0&&health>0&&health<=maxHealth*0.2F&&isSamsaraChargeReady(karma,now,cooldownUntil);}
 public static int getSamsaraCooldownRemainingTicks(long now,long cooldownUntil){return (int)Math.min(Integer.MAX_VALUE,Math.max(0L,cooldownUntil-now));}
 public static String formatSamsaraDuration(int ticks){return String.format(Locale.ROOT,"%.1fs",Math.max(0,ticks)/20.0D);}
 public static int capKarma(int karma,int amount){return Math.min(SAMSARA_MAX_KARMA,Math.max(0,karma+amount));}
 public static int getSamsaraParryKarma(){return SAMSARA_PARRY_KARMA;}
 public static int getSamsaraStrikeKarma(){return SAMSARA_STRIKE_KARMA;}
 public static int getSamsaraWhirlwindKarma(){return SAMSARA_WHIRLWIND_KARMA;}
 public static int getSamsaraKillKarma(){return SAMSARA_KILL_KARMA;}
 public static int getSamsaraOrbXpPerKarma(){return SAMSARA_ORB_XP_PER_KARMA;}
 public static int getSamsaraInvulnerabilityTicks(){return 40;}
 public static int getSamsaraResistanceAmplifier(){return 4;}
 public static int getSamsaraAuraColor(int index){return SAMSARA_AURA_COLORS[Math.floorMod(index,SAMSARA_AURA_COLORS.length)];}
 public static void onVanillaSweepAttack(ServerPlayer p){
  if(p==null||OathstrikeEnchantment.getLevel(p.getMainHandItem())<4)return;
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(p.getUUID());long now=p.level().getGameTime();
  if(!isWhirlwindReady(now,progress.whirlwindCooldownUntil))return;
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
  ItemStack weapon=p.getMainHandItem();
  float base=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE);
  Holder<Enchantment> fireAspectHolder=level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FIRE_ASPECT);
  Holder<Enchantment> knockbackHolder=level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK);
  ItemEnchantments weaponEnchantments=weapon.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY);
  int fireAspectLevel=weaponEnchantments.getLevel(fireAspectHolder),knockbackLevel=weaponEnchantments.getLevel(knockbackHolder);
  DamageSource attackSource=p.damageSources().playerAttack(p);
  Set<UUID> hit=new HashSet<>();int hitCount=0;
  for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),e->e!=p&&e.isAlive()&&p.distanceToSqr(e)<=radius*radius)){
   if(!hit.add(target.getUUID()))continue;
   boolean didHit;
   float enchantedDamage=EnchantmentHelper.modifyDamage(level,weapon,target,attackSource,base);
   float targetDamage=getWhirlwindDamage(base,edge,getWhirlwindEnchantmentDamageBonus(base,enchantedDamage));
   WHIRLWIND_DAMAGE.set(true);
   try{didHit=target.hurtServer(level,attackSource,targetDamage);}finally{WHIRLWIND_DAMAGE.set(false);}
   if(didHit){
    hitCount++;
    int fireTicks=getWhirlwindFireAspectDurationTicks(fireAspectLevel);
    if(fireTicks>0)target.igniteForTicks(fireTicks);
    double knockback=getWhirlwindKnockbackStrength(knockbackLevel);
    if(knockback>0.0D)target.knockback(knockback,p.getX()-target.getX(),p.getZ()-target.getZ(),attackSource,targetDamage);
    if(OathstrikeEnchantment.getLevel(p.getMainHandItem())>=5)addKarma(p,SAMSARA_WHIRLWIND_KARMA);
   }
  }
  for(int i=0;i<8;i++){double angle=Math.PI*2.0D*i/8.0D;double x=p.getX()+Math.cos(angle)*radius,y=p.getY()+p.getBbHeight()*0.55D,z=p.getZ()+Math.sin(angle)*radius;level.sendParticles(ParticleTypes.SWEEP_ATTACK,x,y,z,1,0,0,0,0);level.sendParticles(ParticleTypes.CLOUD,x,y,z,3,0.08D,0.08D,0.08D,0.02D);}
  level.playSound(null,p.blockPosition(),SoundEvents.TRIDENT_RIPTIDE_2.value(),SoundSource.PLAYERS,1.4F,1.15F);
  level.playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1.3F,0.75F);
  if(hitCount>=3){progress.whirlwindMastery++;OathstrikeSavedData.get(p.level().getServer()).markDirty();if(progress.whirlwindMastery>=100)p.sendSystemMessage(Component.literal("Master of Blades: 100 Whirlwind activations hit 3+ enemies!"),true);}
 }
 private static void damageTargetedLunge(ServerPlayer player,ServerLevel level,LivingEntity target){
  float damage=getLungeDashDamage(player.getMainHandItem());if(damage<=0.0F||!target.isAlive())return;
  boolean didHit;LUNGE_DAMAGE.set(true);
  try{didHit=target.hurtServer(level,player.damageSources().playerAttack(player),damage);}finally{LUNGE_DAMAGE.set(false);}
  if(didHit){
   level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+target.getBbHeight()*0.55D,target.getZ(),1,0.0D,0.0D,0.0D,0.0D);
   level.sendParticles(ParticleTypes.CRIT,target.getX(),target.getY()+target.getBbHeight()*0.55D,target.getZ(),5,0.18D,0.18D,0.18D,0.02D);
   level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,0.85F,1.25F);
  }
 }
 private static void damageEnemiesAlongDash(ServerPlayer player,ServerLevel level,Vec3 look,double dashDistance){
  float damage=getLungeDashDamage(player.getMainHandItem());
  if(damage<=0.0F||dashDistance<=0.0D)return;
  Vec3 start=player.position().add(0.0D,player.getBbHeight()*0.5D,0.0D);
  Vec3 end=start.add(look.scale(dashDistance));
  AABB search=player.getBoundingBox().expandTowards(look.scale(dashDistance)).inflate(LUNGE_DASH_HIT_RADIUS);
  for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,search,e->e!=player&&e.isAlive()
    &&!player.isAlliedTo(e)&&(e instanceof Enemy||e instanceof ServerPlayer))){
   Vec3 center=target.position().add(0.0D,target.getBbHeight()*0.5D,0.0D);
   double radius=LUNGE_DASH_HIT_RADIUS+target.getBbWidth()*0.5D;
   if(!isWithinDashSegment(center,start,end,radius))continue;
   LUNGE_DAMAGE.set(true);
   try{target.hurtServer(level,player.damageSources().playerAttack(player),damage);}
   finally{LUNGE_DAMAGE.set(false);}
  }
 }
 private static LivingEntity findLungeTarget(ServerPlayer player,Vec3 look){
  if(!(player.level() instanceof ServerLevel level))return null;
  AABB search=player.getBoundingBox().expandTowards(look.scale(LUNGE_TARGET_RANGE+2.0D)).inflate(1.5D);
  LivingEntity best=null;double bestProjection=LUNGE_TARGET_RANGE+2.0D;
  for(LivingEntity candidate:level.getEntitiesOfClass(LivingEntity.class,search,e->e!=player&&e.isAlive()&&!player.isAlliedTo(e)&&(e instanceof Enemy||e instanceof ServerPlayer))){
   Vec3 offset=candidate.position().add(0,candidate.getBbHeight()*0.5D,0).subtract(player.position().add(0,player.getBbHeight()*0.5D,0));
   double projection=offset.dot(look);if(projection<=0||projection>bestProjection)continue;
   double perpendicular=offset.subtract(look.scale(projection)).length();
   if(perpendicular>candidate.getBbWidth()*0.5D+0.65D)continue;
   best=candidate;bestProjection=projection;
  }
  return best;
 }
 static void tickLungeDash(ServerPlayer player,long now){
  LungeDashState dash=LUNGE_DASHES.get(player.getUUID());if(dash==null)return;
  if(now>=dash.expiresAt||!(player.level() instanceof ServerLevel level)){LUNGE_DASHES.remove(player.getUUID());player.setDeltaMovement(player.getDeltaMovement().multiply(0,1,0));player.connection.send(new ClientboundSetEntityMotionPacket(player));return;}
  net.minecraft.world.entity.Entity found=level.getEntity(dash.targetId);
  if(!(found instanceof LivingEntity target)||!target.isAlive()||player.isFallFlying()||OathstrikeEnchantment.getLevel(player.getMainHandItem())<3){LUNGE_DASHES.remove(player.getUUID());player.setDeltaMovement(player.getDeltaMovement().multiply(0,1,0));player.connection.send(new ClientboundSetEntityMotionPacket(player));return;}
  double surfaceGap=target.distanceTo(player)-(target.getBbWidth()+player.getBbWidth())*0.5D;
  if(surfaceGap>LUNGE_TARGET_RANGE||!player.hasLineOfSight(target)){
   LUNGE_DASHES.remove(player.getUUID());player.setDeltaMovement(player.getDeltaMovement().multiply(0,1,0));player.connection.send(new ClientboundSetEntityMotionPacket(player));return;
  }
  if(surfaceGap<=LUNGE_SAFE_STOP_GAP){
   damageTargetedLunge(player,level,target);
   LUNGE_DASHES.remove(player.getUUID());player.setDeltaMovement(player.getDeltaMovement().multiply(0,1,0));player.connection.send(new ClientboundSetEntityMotionPacket(player));return;
  }
  Vec3 direction=target.position().subtract(player.position()).normalize();double remaining=Math.max(0.0D,surfaceGap-LUNGE_SAFE_STOP_GAP);player.setDeltaMovement(direction.scale(Math.min(LUNGE_TARGET_SPEED,remaining)));player.connection.send(new ClientboundSetEntityMotionPacket(player));
 }
 private static final class LungeDashState{private final UUID targetId;private final long expiresAt;private LungeDashState(UUID targetId,long expiresAt){this.targetId=targetId;this.expiresAt=expiresAt;}}
 static void onEntityDeath(LivingEntity entity,DamageSource source){
  if(entity instanceof ServerPlayer dead){FALL_MITIGATIONS.remove(dead.getUUID());LUNGE_DASHES.remove(dead.getUUID());}
  if(!(source.getEntity() instanceof ServerPlayer killer))return;
  UUID killerId=killer.getUUID();OathstrikeSavedData data=OathstrikeSavedData.get(killer.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(killerId);
  UUID parryOwner=PARRY_STUN_OWNERS.remove(entity.getUUID());if(killerId.equals(parryOwner)){progress.parryStunKills++;if(progress.parryStunKills>=100)killer.sendSystemMessage(Component.literal("Parry quest: 100 enemies defeated while stunned!"),true);}
  UUID strikeOwner=STRIKE_CRIT_OWNERS.remove(entity.getUUID());if(killerId.equals(strikeOwner)){progress.strikeCritKills++;if(progress.strikeCritKills>=700)killer.sendSystemMessage(Component.literal("Strike quest: 700 Strike Critical final blows!"),true);}
  if(OathstrikeEnchantment.getLevel(killer.getMainHandItem())>=1){LungeChargeState charges=LUNGE_CHARGES.computeIfAbsent(killerId,ignored->new LungeChargeState());charges.update(killer.level().getGameTime());charges.grantCharge(killer.level().getGameTime());}
  if(OathstrikeEnchantment.getLevel(killer.getMainHandItem())>=5){
   progress.karma=capKarma(progress.karma,SAMSARA_KILL_KARMA);
   long now=killer.level().getGameTime();
   if(progress.activeCycleDeadline>0&&now<=progress.activeCycleDeadline&&progress.activeCycleKills<10){progress.activeCycleKills++;if(progress.activeCycleKills>=10){progress.samsaraQuestCycles++;progress.activeCycleDeadline=0;progress.activeCycleKills=0;if(progress.samsaraQuestCycles>=5)killer.sendSystemMessage(Component.literal("Cycle of Rebirth: 5 Samsara cycles completed!"),true);}}
  }
  data.markDirty();
 }
 private static void emitSamsaraReadyAura(ServerPlayer player,long now){
  if(!(player.level() instanceof ServerLevel level))return;
  double rotation=(now%360L)*0.12D;
  for(int i=0;i<6;i++){
   double angle=rotation+i*(Math.PI/3.0D);
   double radius=0.68D;
   double x=player.getX()+Math.cos(angle)*radius;
   double z=player.getZ()+Math.sin(angle)*radius;
   double y=player.getY()+0.28D+(i%2)*0.72D;
   DustParticleOptions dust=new DustParticleOptions(getSamsaraAuraColor(i),1.15F);
   level.sendParticles(dust,x,y,z,1,0.015D,0.025D,0.015D,0.0D);
  }
 }
 static void tryActivateSamsara(ServerPlayer p){
  if(OathstrikeEnchantment.getLevel(p.getMainHandItem())<5)return;
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(p.getUUID());long now=p.level().getGameTime();
  if(!isSamsaraReady(p.getHealth(),p.getMaxHealth(),progress.karma,now,progress.samsaraCooldownUntil))return;
  emitSamsaraReadyAura(p,now);
  progress.karma=0;progress.samsaraCooldownUntil=now+SAMSARA_COOLDOWN_TICKS;progress.activeCycleKills=0;progress.activeCycleDeadline=now+600;data.markDirty();
  p.heal(p.getMaxHealth());p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(20.0F);p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,getSamsaraInvulnerabilityTicks(),getSamsaraResistanceAmplifier(),true,true,true));
  for(MobEffectInstance effect:List.copyOf(p.getActiveEffects()))if(!effect.getEffect().value().isBeneficial())p.removeEffect(effect.getEffect());
  if(p.level() instanceof ServerLevel level){
   for(LivingEntity enemy:level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(5.0D),e->e!=p&&e.isAlive()))enemy.knockback(1.0D,p.getX()-enemy.getX(),p.getZ()-enemy.getZ(),p.damageSources().playerAttack(p),0.0F);
   for(int i=0;i<48;i++){double angle=Math.PI*2.0D*i/48.0D;double x=p.getX()+Math.cos(angle)*5.0D,z=p.getZ()+Math.sin(angle)*5.0D;level.sendParticles(i%2==0?ParticleTypes.TOTEM_OF_UNDYING:ParticleTypes.SOUL_FIRE_FLAME,x,p.getY()+0.45D,z,1,0,0,0,0);}
   for(int i=0;i<8;i++)level.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+0.5D+i*0.55D,p.getZ(),2,0.12D,0.12D,0.12D,0.02D);
   level.sendParticles(new DustParticleOptions(0xE53935,2.2F),p.getX(),p.getY()+1.0D,p.getZ(),36,0.65D,0.75D,0.65D,0.08D);
   level.sendParticles(new DustParticleOptions(0x145A32,2.2F),p.getX(),p.getY()+1.0D,p.getZ(),36,0.65D,0.75D,0.65D,0.08D);
   level.sendParticles(new DustParticleOptions(0x8E44AD,2.2F),p.getX(),p.getY()+1.0D,p.getZ(),36,0.65D,0.75D,0.65D,0.08D);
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
   long now=p.level().getGameTime();UUID id=p.getUUID();
   tickLungeDash(p,now);
   FallMitigationState fallState=FALL_MITIGATIONS.get(id);
   if(fallState!=null&&now>fallState.expiresAt)FALL_MITIGATIONS.remove(id);
   boolean showLungeHud=OathstrikeEnchantment.getLevel(p.getMainHandItem())>=3;
   boolean wasVisible=LUNGE_HUD_VISIBLE.getOrDefault(id,false);
   if(showLungeHud){
    LungeChargeState lunge=LUNGE_CHARGES.computeIfAbsent(id,ignored->new LungeChargeState());lunge.update(now);
    if(!wasVisible||(now&1L)==0L){
     ServerPlayNetworking.send(p,new OathstrikeHudSyncPayload(true,lunge.charges(),lunge.maxCharges(),lunge.refillTicks(now),lunge.cooldownTicks(now)));
    }
    LUNGE_HUD_VISIBLE.put(id,true);
   }else if(wasVisible){
    ServerPlayNetworking.send(p,new OathstrikeHudSyncPayload(false,0,LUNGE_MAX_CHARGES,0,0));
    LUNGE_HUD_VISIBLE.put(id,false);
   }
   tryActivateSamsara(p);
   OathstrikeSavedData.PlayerProgress progress=OathstrikeSavedData.get(server).get(id);
   int samsaraCooldown=getSamsaraCooldownRemainingTicks(now,progress.samsaraCooldownUntil);
   boolean samsaraChargeReady=isSamsaraChargeReady(progress.karma,now,progress.samsaraCooldownUntil);
   if(now%SAMSARA_STATUS_SYNC_INTERVAL_TICKS==0L){
    ServerPlayNetworking.send(p,new SamsaraStatusSyncPayload(progress.karma,samsaraCooldown,samsaraChargeReady));
   }
   if(samsaraChargeReady&&OathstrikeEnchantment.getLevel(p.getMainHandItem())>=5&&now%SAMSARA_AURA_INTERVAL_TICKS==0L){
    emitSamsaraReadyAura(p,now);
   }
   if(progress.activeCycleDeadline>0&&now>progress.activeCycleDeadline){progress.activeCycleDeadline=0;progress.activeCycleKills=0;OathstrikeSavedData.get(server).markDirty();}
  }
 }
 private static final class FallMitigationState{private final long expiresAt;private FallMitigationState(long expiresAt){this.expiresAt=expiresAt;}}
 static final class LungeChargeState{
  private final int maxCharges;
  private int charges;
  private long lastUseTick=Long.MIN_VALUE;
  private long nextRechargeTick;
  LungeChargeState(){this(LUNGE_MAX_CHARGES);}
  LungeChargeState(int maxCharges){this.maxCharges=Math.max(1,maxCharges);this.charges=this.maxCharges;}
  int charges(){return charges;}
  void grantCharge(long now){if(charges<maxCharges){charges++;if(charges>=maxCharges)nextRechargeTick=0;else if(nextRechargeTick<=0)nextRechargeTick=now+LUNGE_RECHARGE_TICKS;}}
  int maxCharges(){return maxCharges;}
  int refillTicks(long now){return charges>=maxCharges||nextRechargeTick<=0?0:(int)Math.min(Integer.MAX_VALUE,Math.max(0L,nextRechargeTick-now));}
  int cooldownTicks(long now){return lastUseTick==Long.MIN_VALUE?0:(int)Math.min(Integer.MAX_VALUE,Math.max(0L,lastUseTick+LUNGE_USE_DELAY_TICKS-now));}
  boolean canUse(long now){return lastUseTick==Long.MIN_VALUE||now-lastUseTick>=LUNGE_USE_DELAY_TICKS;}
  void consume(long now){
   boolean wasFull=charges==maxCharges;
   charges--;
   lastUseTick=now;
   if(wasFull)nextRechargeTick=now+LUNGE_RECHARGE_TICKS;
  }
  void update(long now){
   while(charges<maxCharges&&nextRechargeTick>0&&now>=nextRechargeTick){
    charges++;
    if(charges<maxCharges)nextRechargeTick+=LUNGE_RECHARGE_TICKS;
    else nextRechargeTick=0;
   }
  }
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
   l.playSound(null,p.blockPosition(),OathstrikeSounds.PARRY,SoundSource.PLAYERS,1.6F,.95F+p.getRandom().nextFloat()*.10F);
   l.playSound(null,p.blockPosition(),SoundEvents.ANVIL_PLACE,SoundSource.PLAYERS,.65F,1.8F);
  }
  p.sendSystemMessage(Component.literal("PARRY!"),true);
  PARRY_STUN_OWNERS.put(a.getUUID(),p.getUUID());
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(p.getUUID());progress.parryCount++;if(OathstrikeEnchantment.getLevel(p.getMainHandItem())>=5)progress.karma=capKarma(progress.karma,SAMSARA_PARRY_KARMA);data.markDirty();
 }
}
