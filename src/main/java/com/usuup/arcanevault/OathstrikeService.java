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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.Projectile;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.Locale;
public final class OathstrikeService {
 public static final int PARRY_WINDOW_TICKS=9,PARRY_STUN_TICKS=40;
 public static final int PARRY_SUCCESS_COOLDOWN_TICKS=4;
 public static final int SAMSARA_MAX_KARMA=100,SAMSARA_PARRY_KARMA=15,SAMSARA_STRIKE_KARMA=10,SAMSARA_WHIRLWIND_KARMA=10,SAMSARA_KILL_KARMA=5,SAMSARA_ORB_XP_PER_KARMA=5,SAMSARA_COOLDOWN_TICKS=1800;
 private static final int SAMSARA_STATUS_SYNC_INTERVAL_TICKS=5,SAMSARA_AURA_INTERVAL_TICKS=4;
 private static final int[] SAMSARA_AURA_COLORS={0xE53935,0x145A32,0x8E44AD};
 private static final Map<UUID,Long> REQUESTS=new HashMap<>(),COOLDOWNS=new HashMap<>();
 private static final Map<TelegraphKey,Long> TELEGRAPH_COOLDOWNS=new HashMap<>();
 private static final Map<TelegraphKey,ScheduledTelegraph> TELEGRAPH_QUEUE=new HashMap<>();
 private static final Map<UUID,LungeChargeState> LUNGE_CHARGES=new HashMap<>();
 private static final Map<UUID,LungeChargeState> BOSS_LUNGE_CHARGES=new HashMap<>();
 private static final Map<UUID,BossLungeDashState> BOSS_LUNGE_DASHES=new HashMap<>();
 private static final Map<UUID,FallMitigationState> FALL_MITIGATIONS=new HashMap<>();
 private static final Map<UUID,LungeDashState> LUNGE_DASHES=new HashMap<>();
 private static final Map<UUID,Boolean> LUNGE_HUD_VISIBLE=new HashMap<>();
 public static final int STRIKE_CRITICAL_EXTRA_DURABILITY=5;
 public static final int LUNGE_XP_COST=15;
 private static final int LUNGE_MAX_CHARGES=3,LUNGE_USE_DELAY_TICKS=10,LUNGE_RECHARGE_TICKS=30;
 private static final int WHIRLWIND_SWEEP_THRESHOLD=2,WHIRLWIND_ANIMATION_TICKS=8,WHIRLWIND_ANIMATION_POINTS=24;
 private static final float SAMSARA_EXPLOSION_DAMAGE=15.0F;
 private static final double SAMSARA_EXPLOSION_RADIUS=5.0D;
 private static final double LUNGE_DASH_DISTANCE=2.5D,LUNGE_DASH_HIT_RADIUS=0.45D,LUNGE_TARGET_RANGE=7.0D,LUNGE_MIN_TARGET_DISTANCE=2.75D,LUNGE_SAFE_STOP_GAP=2.75D,LUNGE_TARGET_SPEED=1.15D;
 private static final Map<UUID,List<WhirlwindAnimationState>> WHIRLWIND_ANIMATIONS=new HashMap<>();
 private static final Map<UUID,UUID> PARRY_STUN_OWNERS=new HashMap<>(),STRIKE_CRIT_OWNERS=new HashMap<>();
 private static final ThreadLocal<Boolean> WHIRLWIND_DAMAGE=ThreadLocal.withInitial(()->false);
 private static final ThreadLocal<Boolean> LUNGE_DAMAGE=ThreadLocal.withInitial(()->false);
 private OathstrikeService(){}
 public static void register(){ServerLivingEntityEvents.ALLOW_DAMAGE.register(OathstrikeService::allowDamage);ServerTickEvents.END_SERVER_TICK.register(OathstrikeService::tickServer);
  ServerLivingEntityEvents.AFTER_DEATH.register(OathstrikeService::onEntityDeath);
  ServerLivingEntityEvents.AFTER_DAMAGE.register((entity,source,baseDamage,damageTaken,blocked)->{if(entity instanceof ServerPlayer player)tryActivateSamsara(player);});}
 public static void requestParry(ServerPlayer p){if(p!=null&&p.isAlive()&&OathstrikeEnchantment.getLevel(p.getMainHandItem())>0)REQUESTS.put(p.getUUID(),p.level().getGameTime());}
 public static void onDisconnect(ServerPlayer p){if(p!=null){UUID id=p.getUUID();REQUESTS.remove(id);COOLDOWNS.remove(id);LUNGE_CHARGES.remove(id);LUNGE_DASHES.remove(id);FALL_MITIGATIONS.remove(id);LUNGE_HUD_VISIBLE.remove(id);WHIRLWIND_ANIMATIONS.remove(id);}}
 public static boolean isWithinParryWindow(long now,long start){return now>=start&&now-start<=PARRY_WINDOW_TICKS;}
 public static int getParryCooldownTicks(double speed){if(!Double.isFinite(speed)||speed<=0)return 1;return Math.max(1,(int)Math.ceil(10.0D/speed));}
 public static int getParrySuccessCooldownTicks(){return PARRY_SUCCESS_COOLDOWN_TICKS;}
 public static boolean shouldParryDamageSource(boolean bypassInvulnerability,boolean starvation){return !bypassInvulnerability&&!starvation;}
 public static boolean isIncomingProjectileTrajectory(Vec3 relativeToTarget,Vec3 velocity,double radius,double horizonTicks){
  if(relativeToTarget==null||velocity==null||!Double.isFinite(radius)||!Double.isFinite(horizonTicks)||radius<0.0D||horizonTicks<0.0D||velocity.lengthSqr()<=1.0E-8D)return false;
  double t=relativeToTarget.dot(velocity)/velocity.lengthSqr();
  if(t<0.0D||t>horizonTicks)return false;
  return relativeToTarget.subtract(velocity.scale(t)).lengthSqr()<=radius*radius;
 }
 public static boolean rollStrikeCritical(float roll){return roll>=0.0F&&roll<0.75F;}
 public static boolean rollBossStrikeCritical(float roll){return roll>=0.0F&&roll<0.65F;}
 public static float getStrikeCriticalBonus(float swordBaseDamage){return Math.max(0.0F,swordBaseDamage)*2.0F;}
 public static float getBossStrikeCriticalBonus(float swordBaseDamage){return getStrikeCriticalBonus(swordBaseDamage)*1.5F;}
 public static float applyStrikeCritical(LivingEntity target,ServerLevel level,DamageSource source,float damage){
  if(source.getEntity() instanceof Husk remnant
   && OathboundRemnantService.isRemnant(remnant)
   && source.getDirectEntity()==remnant && target!=remnant && damage>0.0F
   && OathstrikeEnchantment.getLevel(remnant.getMainHandItem())>=5
   && rollBossStrikeCritical(remnant.getRandom().nextFloat())){
   float baseDamage=getLungeWeaponBaseDamage(remnant.getMainHandItem());
   level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.HOSTILE,1.5F,0.9F);
   level.sendParticles(ParticleTypes.ENCHANTED_HIT,target.getX(),target.getY()+target.getBbHeight()*0.5D,target.getZ(),15,0.3D,0.3D,0.3D,0.08D);
   level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,target.getX(),target.getY()+target.getBbHeight()*0.5D,target.getZ(),8,0.3D,0.3D,0.3D,0.03D);
   return damage+getBossStrikeCriticalBonus(baseDamage);
  }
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
 public static boolean isLungeTargetWithinRange(double surfaceGap){return Double.isFinite(surfaceGap)&&surfaceGap>LUNGE_SAFE_STOP_GAP&&surfaceGap<=LUNGE_TARGET_RANGE;}
 public static double getLungeTargetRange(){return LUNGE_TARGET_RANGE;}
 public static boolean hasTargetedLungeDash(ServerPlayer player){return player!=null&&LUNGE_DASHES.containsKey(player.getUUID());}
 public static int getLungeFallMitigationTicks(){return 40;}
 public static long getLungeFallMitigationExpiry(long now){return now+getLungeFallMitigationTicks();}
 public static boolean shouldApplyStrikeCritical(boolean whirlwindDamage,boolean lungeDamage){return !whirlwindDamage&&!lungeDamage;}
 public static float getLungeFallDamageMultiplier(){return 0.30F;}
 public static boolean isFallMitigationActive(long now,long expiresAt){return now<expiresAt;}
 public static double getLungeSafeFallDistance(){return 3.5D;}
 public static double getApexFallDistance(double apexY,double currentY){if(!Double.isFinite(apexY)||!Double.isFinite(currentY))return 0.0D;return Math.max(0.0D,apexY-currentY);}
 public static boolean isWithinLungeSafeFallDistance(double distance){return Double.isFinite(distance)&&distance<=getLungeSafeFallDistance();}
 static FallMitigationState createFallMitigationState(long expiresAt,double originY,double startVelocityY){return new FallMitigationState(expiresAt,originY,startVelocityY<=0.0D);}
 static void updateFallApexState(FallMitigationState state,double currentY,double velocityY){if(state==null||state.apexReached)return;if(Double.isFinite(currentY))state.apexY=Math.max(state.apexY,currentY);if(velocityY<=0.0D){state.apexY=Math.max(state.apexY,currentY);state.apexReached=true;}}
 private static void beginFallTracking(LivingEntity entity,long now){FALL_MITIGATIONS.put(entity.getUUID(),createFallMitigationState(getLungeFallMitigationExpiry(now),entity.getY(),entity.getDeltaMovement().y));}
 public static void tickLungeFallTracking(LivingEntity entity,long now){if(entity==null)return;FallMitigationState state=FALL_MITIGATIONS.get(entity.getUUID());if(state==null)return;if(!isFallMitigationActive(now,state.expiresAt)){FALL_MITIGATIONS.remove(entity.getUUID());return;}updateFallApexState(state,entity.getY(),entity.getDeltaMovement().y);}
 public static boolean isSafeOriginLanding(double originY,double landingY){return Double.isFinite(originY)&&Double.isFinite(landingY)&&landingY>=originY-getLungeSafeFallDistance();}
 public static double getOriginBasedLungeFallDistance(double originY,double landingY){if(!Double.isFinite(originY)||!Double.isFinite(landingY))return 0.0D;return Math.max(0.0D,originY-landingY);}
 public static double getEffectiveLungeFallDistance(LivingEntity victim,double vanillaFallDistance){if(victim==null)return vanillaFallDistance;FallMitigationState state=FALL_MITIGATIONS.get(victim.getUUID());if(state==null||!isFallMitigationActive(victim.level().getGameTime(),state.expiresAt)||!state.apexReached)return vanillaFallDistance;return getOriginBasedLungeFallDistance(state.originY,victim.getY());}
 public static boolean shouldSuppressLungeFallDamage(LivingEntity victim,DamageSource source,double ignoredFallDistance){if(victim==null||!source.is(DamageTypeTags.IS_FALL))return false;FallMitigationState state=FALL_MITIGATIONS.get(victim.getUUID());if(state==null)return false;if(!isFallMitigationActive(victim.level().getGameTime(),state.expiresAt)){FALL_MITIGATIONS.remove(victim.getUUID());return false;}return !state.apexReached||isSafeOriginLanding(state.originY,victim.getY());}
 public static float applyFallDamageMitigation(LivingEntity victim,DamageSource source,float damage){if(victim==null||!source.is(DamageTypeTags.IS_FALL))return damage;FallMitigationState state=FALL_MITIGATIONS.get(victim.getUUID());if(state==null)return damage;if(!isFallMitigationActive(victim.level().getGameTime(),state.expiresAt)){FALL_MITIGATIONS.remove(victim.getUUID());return damage;}if(!state.apexReached||isSafeOriginLanding(state.originY,victim.getY()))return damage;FALL_MITIGATIONS.remove(victim.getUUID());return Math.max(0.0F,damage*getLungeFallDamageMultiplier());}
 static float getWhirlwindEnchantmentDamageBonus(float baseDamage,float enchantedDamage){return Math.max(0.0F,enchantedDamage-baseDamage)*0.5F;}
 public static int getWhirlwindFireAspectDurationTicks(int level){return Math.max(0,level)*40;}
 public static double getWhirlwindKnockbackStrength(int level){return Math.max(0,level)*0.25D;}
 public static boolean isWhirlwindReady(long now,long ignoredCooldownUntil){return true;}
 public static int getWhirlwindSweepThreshold(){return WHIRLWIND_SWEEP_THRESHOLD;}
 public static int getWhirlwindXpCost(){return 8;}
 public static double getWhirlwindAnimationAngle(int point,boolean clockwise,double startAngle){
  int normalizedPoint=Math.floorMod(point,WHIRLWIND_ANIMATION_POINTS);
  return startAngle+(clockwise?1.0D:-1.0D)*(Math.PI*2.0D*normalizedPoint/WHIRLWIND_ANIMATION_POINTS);
 }
 public static int getLungeWhirlwindActivationCount(boolean hit){return hit?2:1;}
 public static int getLungeWhirlwindSweepCredits(boolean hit){return getLungeWhirlwindActivationCount(hit);}
 public static Vec3 getLungeDashVelocity(Vec3 currentVelocity,Vec3 direction,double remaining,double maxSpeed){
  Vec3 current=currentVelocity==null?Vec3.ZERO:currentVelocity;
  if(direction==null||!Double.isFinite(remaining)||!Double.isFinite(maxSpeed)||remaining<=0.0D||maxSpeed<=0.0D)return new Vec3(0.0D,current.y,0.0D);
  Vec3 horizontal=new Vec3(direction.x,0.0D,direction.z);
  if(horizontal.lengthSqr()<=1.0E-8D)return new Vec3(0.0D,current.y,0.0D);
  horizontal=horizontal.normalize().scale(Math.min(remaining,maxSpeed));
  return new Vec3(horizontal.x,current.y,horizontal.z);
 }
 public static Vec3 getLungeDashParticlePosition(Vec3 origin,Vec3 direction,double forwardOffset){
  if(origin==null)return Vec3.ZERO;
  if(direction==null||direction.lengthSqr()<=1.0E-8D||!Double.isFinite(forwardOffset))return origin;
  return origin.add(direction.normalize().scale(Math.max(0.0D,forwardOffset)));
 }
 static int getLungeChargeCount(ServerPlayer player){if(player==null)return 0;LungeChargeState state=LUNGE_CHARGES.get(player.getUUID());return state==null?LUNGE_MAX_CHARGES:state.charges();}
 public static boolean isLungeTargetTooClose(double surfaceDistance){return !Double.isFinite(surfaceDistance)||surfaceDistance<=LUNGE_MIN_TARGET_DISTANCE;}
 public static int getSamsaraOrbKarma(int accumulatedXp){return Math.max(0,accumulatedXp)/SAMSARA_ORB_XP_PER_KARMA;}
 public static int getSamsaraOrbRemainder(int accumulatedXp){return Math.max(0,accumulatedXp)%SAMSARA_ORB_XP_PER_KARMA;}
 public static long reduceSamsaraCooldownForOverflow(long now,long cooldownUntil,int overflowPoints){
  if(overflowPoints<=0||cooldownUntil<=now)return Math.max(now,cooldownUntil);
  return Math.max(now,cooldownUntil-(long)overflowPoints*2L);
 }
 static int applyKarmaGain(OathstrikeSavedData.PlayerProgress progress,int amount,long now){
  if(progress==null||amount<=0)return 0;
  long total=(long)Math.max(0,Math.min(SAMSARA_MAX_KARMA,progress.karma))+amount;
  int overflow=(int)Math.max(0L,total-SAMSARA_MAX_KARMA);
  progress.karma=(int)Math.min(SAMSARA_MAX_KARMA,total);
  if(overflow>0&&progress.samsaraCooldownUntil>now){
   progress.samsaraCooldownUntil=reduceSamsaraCooldownForOverflow(now,progress.samsaraCooldownUntil,overflow);
  }
  return overflow;
 }
 private static void addKarma(ServerPlayer player,int amount){
  if(player==null||amount<=0||OathstrikeEnchantment.getLevel(player.getMainHandItem())<5)return;
  OathstrikeSavedData data=OathstrikeSavedData.get(player.level().getServer());
  OathstrikeSavedData.PlayerProgress progress=data.get(player.getUUID());
  int beforeKarma=progress.karma;long beforeCooldown=progress.samsaraCooldownUntil;
  applyKarmaGain(progress,amount,player.level().getGameTime());
  if(progress.karma!=beforeKarma||progress.samsaraCooldownUntil!=beforeCooldown)data.markDirty();
 }
 public static void onSamsaraOrbAbsorbed(ServerPlayer player,int baseOrbXp){
  if(player==null||baseOrbXp<=0||OathstrikeEnchantment.getLevel(player.getMainHandItem())<5)return;
  OathstrikeSavedData data=OathstrikeSavedData.get(player.level().getServer());
  OathstrikeSavedData.PlayerProgress progress=data.get(player.getUUID());
  int total=progress.samsaraOrbXpRemainder+baseOrbXp;
  int gained=getSamsaraOrbKarma(total);
  progress.samsaraOrbXpRemainder=getSamsaraOrbRemainder(total);
  if(gained>0)applyKarmaGain(progress,gained,player.level().getGameTime());
  data.markDirty();}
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
  Vec3 targetDashDirection=Vec3.ZERO;
  if(target!=null){
   double surfaceGap=target.distanceTo(p)-(target.getBbWidth()+p.getBbWidth())*0.5D;
   if(isLungeTargetTooClose(surfaceGap))return;
   if(surfaceGap>LUNGE_TARGET_RANGE||!p.hasLineOfSight(target)){
    target=null;
   }else{
    targetDashDirection=new Vec3(target.getX()-p.getX(),0.0D,target.getZ()-p.getZ());
    if(targetDashDirection.lengthSqr()<=1.0E-8D)target=null;
    else targetDashDirection=targetDashDirection.normalize();
   }
  }
  if(!LeylineSavedData.get(p.level().getServer()).spend(id,LUNGE_XP_COST))return;
  charges.consume(now);
  
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(id);int streak=getLungeStreak(progress.lungeStreak,true);progress.lungeStreak=streak;progress.bestLungeStreak=Math.max(progress.bestLungeStreak,streak);data.markDirty();
  if(target!=null){
   double surfaceGap=target.distanceTo(p)-(target.getBbWidth()+p.getBbWidth())*0.5D;
   LUNGE_DASHES.put(id,new LungeDashState(target.getUUID(),now+40,targetDashDirection));
   double remaining=Math.max(0.0D,surfaceGap-LUNGE_SAFE_STOP_GAP);
   p.setDeltaMovement(getLungeDashVelocity(p.getDeltaMovement(),targetDashDirection,remaining,LUNGE_TARGET_SPEED));
  }else{
   if(p.level() instanceof ServerLevel level)damageEnemiesAlongDash(p,level,look,LUNGE_DASH_DISTANCE);
   p.setDeltaMovement(p.getDeltaMovement().scale(0.15D).add(look.scale(1.25D)));
  }
  beginFallTracking(p,now);
  p.connection.send(new ClientboundSetEntityMotionPacket(p));
  if(p.level() instanceof ServerLevel l){
   Vec3 particleOrigin=p.position().add(0.0D,p.getBbHeight()*0.55D,0.0D);
   for(int i=0;i<7;i++){
    Vec3 particlePos=getLungeDashParticlePosition(particleOrigin,look,0.55D+i*0.20D);
    l.sendParticles(ParticleTypes.CRIT,particlePos.x,particlePos.y,particlePos.z,1,0.025D,0.025D,0.025D,0.015D);
   }
   Vec3 slashPos=getLungeDashParticlePosition(particleOrigin,look,0.9D);
   l.sendParticles(ParticleTypes.SWEEP_ATTACK,slashPos.x,slashPos.y,slashPos.z,1,0.0D,0.0D,0.0D,0.0D);
   l.playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1.2F,1.5F);
   l.playSound(null,p.blockPosition(),SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,0.75F,getLungeSuccessPitch(streak));
  }

 }

 static LungeChargeState createBossLungeChargeState(){return new LungeChargeState(3,20,60);}
 static record BossLungeChargeSnapshot(int charges,long lastUseTick,long nextRechargeTick){}
 static BossLungeChargeSnapshot snapshotBossLungeCharges(Husk husk,long now){
  if(husk==null)return new BossLungeChargeSnapshot(0,Long.MIN_VALUE,0L);
  LungeChargeState state=BOSS_LUNGE_CHARGES.computeIfAbsent(husk.getUUID(),ignored->createBossLungeChargeState());
  state.update(now);
  return new BossLungeChargeSnapshot(state.charges,state.lastUseTick,state.nextRechargeTick);
 }
 static void restoreBossLungeCharges(Husk husk,BossLungeChargeSnapshot snapshot){
  if(husk==null||snapshot==null)return;
  LungeChargeState state=createBossLungeChargeState();
  state.charges=Math.max(0,Math.min(state.maxCharges,snapshot.charges()));
  state.lastUseTick=snapshot.lastUseTick();
  state.nextRechargeTick=snapshot.nextRechargeTick();
  BOSS_LUNGE_CHARGES.put(husk.getUUID(),state);
 }
 static int getBossLungeChargeCount(Husk husk,long now){if(husk==null)return 0;LungeChargeState state=BOSS_LUNGE_CHARGES.computeIfAbsent(husk.getUUID(),ignored->createBossLungeChargeState());state.update(now);return state.charges();}
 static int getBossLungeRefillTicks(Husk husk,long now){if(husk==null)return 0;LungeChargeState state=BOSS_LUNGE_CHARGES.computeIfAbsent(husk.getUUID(),ignored->createBossLungeChargeState());state.update(now);return state.refillTicks(now);}
 static boolean executeBossLunge(Husk remnant,LivingEntity target,ServerLevel level){
  if(remnant==null||target==null)return false;
  Vec3 direction=target.position().subtract(remnant.position());
  return executeBossLunge(remnant,target,level,direction,false);
 }
 static boolean executeBossLunge(Husk remnant,LivingEntity target,ServerLevel level,Vec3 direction,boolean evasion){
  if(remnant==null||target==null||level==null||direction==null||!remnant.isAlive()||!target.isAlive()||!OathboundRemnantService.isRemnant(remnant)||!OathboundRemnantService.hasOathstrikeIII(remnant.getMainHandItem()))return false;
  long now=level.getGameTime();LungeChargeState charges=BOSS_LUNGE_CHARGES.computeIfAbsent(remnant.getUUID(),ignored->createBossLungeChargeState());charges.update(now);
  if(!charges.canUse(now)||charges.charges()<=0)return false;
  Vec3 horizontal=new Vec3(direction.x,0.0D,direction.z);if(horizontal.lengthSqr()<=1.0E-8D)return false;horizontal=horizontal.normalize();
  charges.consume(now);beginFallTracking(remnant,now);BOSS_LUNGE_DASHES.put(remnant.getUUID(),new BossLungeDashState(target.getUUID(),now+(evasion?8L:40L),horizontal,evasion));
  remnant.setDeltaMovement(remnant.getDeltaMovement().scale(0.15D).add(horizontal.scale(evasion?1.35D:1.25D)));
  level.sendParticles(ParticleTypes.CRIT,remnant.getX(),remnant.getY()+remnant.getBbHeight()*0.55D,remnant.getZ(),10,0.25D,0.25D,0.25D,0.03D);
  level.sendParticles(ParticleTypes.SWEEP_ATTACK,remnant.getX(),remnant.getY()+remnant.getBbHeight()*0.55D,remnant.getZ(),1,0.0D,0.0D,0.0D,0.0D);
  level.playSound(null,remnant.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.HOSTILE,1.2F,evasion?1.45F:1.1F);return true;
 }
 static boolean hasBossLungeDash(Husk remnant){return remnant!=null&&BOSS_LUNGE_DASHES.containsKey(remnant.getUUID());}
 static void tickBossLunge(Husk remnant,ServerLevel level,long now){
  BossLungeDashState dash=BOSS_LUNGE_DASHES.get(remnant.getUUID());if(dash==null)return;
  if(now>=dash.expiresAt){BOSS_LUNGE_DASHES.remove(remnant.getUUID());return;}
  if(dash.evasion){
   if((now&1L)==0L)level.sendParticles(ParticleTypes.CRIT,remnant.getX(),remnant.getY()+remnant.getBbHeight()*0.55D,remnant.getZ(),1,0.02D,0.02D,0.02D,0.015D);
   return;
  }
  Entity found=level.getEntity(dash.targetId);if(!(found instanceof LivingEntity target)||!target.isAlive()||!remnant.hasLineOfSight(target)){BOSS_LUNGE_DASHES.remove(remnant.getUUID());return;}
  double gap=target.distanceTo(remnant)-(target.getBbWidth()+remnant.getBbWidth())*0.5D;
  if(gap<=2.77D){float damage=getBossLungeDamage(getLungeDashDamage(remnant.getMainHandItem()));if(damage>0.0F){LUNGE_DAMAGE.set(true);try{target.hurtServer(level,remnant.damageSources().mobAttack(remnant),damage*OathboundRemnantService.getHurtByDamageMultiplier(remnant,target));}finally{LUNGE_DAMAGE.set(false);}}level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+target.getBbHeight()*0.55D,target.getZ(),1,0.0D,0.0D,0.0D,0.0D);level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.HOSTILE,0.9F,1.25F);BOSS_LUNGE_DASHES.remove(remnant.getUUID());return;}
  if(gap>14.0D){BOSS_LUNGE_DASHES.remove(remnant.getUUID());return;}
  Vec3 toTarget=new Vec3(target.getX()-remnant.getX(),target.getY()-remnant.getY(),target.getZ()-remnant.getZ());remnant.setDeltaMovement(getLungeDashVelocity(remnant.getDeltaMovement(),toTarget,Math.max(0.0D,gap-2.75D),LUNGE_TARGET_SPEED));
  if((now&1L)==0L)level.sendParticles(ParticleTypes.CRIT,remnant.getX(),remnant.getY()+remnant.getBbHeight()*0.55D,remnant.getZ(),1,0.02D,0.02D,0.02D,0.015D);
 }
 static void clearBossLungeState(Husk husk){if(husk==null)return;BOSS_LUNGE_CHARGES.remove(husk.getUUID());BOSS_LUNGE_DASHES.remove(husk.getUUID());FALL_MITIGATIONS.remove(husk.getUUID());}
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
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());
  OathstrikeSavedData.PlayerProgress progress=data.get(p.getUUID());
  progress.sweepAttackCount=Math.min(WHIRLWIND_SWEEP_THRESHOLD,progress.sweepAttackCount+1);
  data.markDirty();
  if(progress.sweepAttackCount>=WHIRLWIND_SWEEP_THRESHOLD){
   if(!LeylineSavedData.get(p.level().getServer()).spend(p.getUUID(),getWhirlwindXpCost())){
    p.sendSystemMessage(Component.literal("Whirlwind requires 8 Leyline XP."),true);
    return;
   }
   progress.sweepAttackCount=0;
   data.markDirty();
   performWhirlwind(p,progress);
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
  queueWhirlwindAnimation(p,radius);
  level.playSound(null,p.blockPosition(),SoundEvents.TRIDENT_RIPTIDE_2.value(),SoundSource.PLAYERS,1.4F,1.15F);
  level.playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1.3F,0.75F);
  if(hitCount>=3){progress.whirlwindMastery++;OathstrikeSavedData.get(p.level().getServer()).markDirty();if(progress.whirlwindMastery>=100)p.sendSystemMessage(Component.literal("Master of Blades: 100 Whirlwind activations hit 3+ enemies!"),true);}
 }
 private static boolean damageTargetedLunge(ServerPlayer player,ServerLevel level,LivingEntity target){
  float damage=getLungeDashDamage(player.getMainHandItem());if(damage<=0.0F||!target.isAlive())return false;
  boolean didHit;LUNGE_DAMAGE.set(true);
  try{didHit=target.hurtServer(level,player.damageSources().playerAttack(player),damage);}finally{LUNGE_DAMAGE.set(false);}
  if(didHit){
   level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+target.getBbHeight()*0.55D,target.getZ(),1,0.0D,0.0D,0.0D,0.0D);
   level.sendParticles(ParticleTypes.CRIT,target.getX(),target.getY()+target.getBbHeight()*0.55D,target.getZ(),5,0.18D,0.18D,0.18D,0.02D);
   level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,0.85F,1.25F);
  }
  return didHit;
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
 static LivingEntity findLungeTarget(ServerPlayer player,Vec3 look){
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
  if(!(player.level() instanceof ServerLevel level)){
   LUNGE_DASHES.remove(player.getUUID());
   player.setDeltaMovement(player.getDeltaMovement().multiply(0.0D,1.0D,0.0D));
   return;
  }
  if(now>=dash.expiresAt){finishTargetedLunge(player,level,null,false);return;}
  net.minecraft.world.entity.Entity found=level.getEntity(dash.targetId);
  if(!(found instanceof LivingEntity target)||!target.isAlive()||player.isAlliedTo(target)||player.isFallFlying()||OathstrikeEnchantment.getLevel(player.getMainHandItem())<3){
   finishTargetedLunge(player,level,null,false);return;
  }
  double surfaceGap=target.distanceTo(player)-(target.getBbWidth()+player.getBbWidth())*0.5D;
  Vec3 toTarget=new Vec3(target.getX()-player.getX(),0.0D,target.getZ()-player.getZ());
  double forward=toTarget.dot(dash.direction);
  if(surfaceGap>LUNGE_TARGET_RANGE||!player.hasLineOfSight(target)||forward<=0.05D||toTarget.lengthSqr()<=1.0E-8D){
   finishTargetedLunge(player,level,null,false);return;
  }
  if(surfaceGap<=LUNGE_SAFE_STOP_GAP+0.02D){finishTargetedLunge(player,level,target,true);return;}
  double remaining=Math.max(0.0D,surfaceGap-LUNGE_SAFE_STOP_GAP);
  player.setDeltaMovement(getLungeDashVelocity(player.getDeltaMovement(),toTarget,remaining,LUNGE_TARGET_SPEED));
  if((now&1L)==0L){
   Vec3 particleOrigin=player.position().add(0.0D,player.getBbHeight()*0.55D,0.0D);
   Vec3 particlePos=getLungeDashParticlePosition(particleOrigin,dash.direction,0.65D);
   level.sendParticles(ParticleTypes.CRIT,particlePos.x,particlePos.y,particlePos.z,1,0.02D,0.02D,0.02D,0.015D);
  }
  player.connection.send(new ClientboundSetEntityMotionPacket(player));
 }
 private static void finishTargetedLunge(ServerPlayer player,ServerLevel level,LivingEntity target,boolean attemptHit){
  boolean hit=attemptHit&&target!=null&&target.isAlive()&&damageTargetedLunge(player,level,target);
  LUNGE_DASHES.remove(player.getUUID());
  player.setDeltaMovement(player.getDeltaMovement().multiply(0.0D,1.0D,0.0D));
  player.connection.send(new ClientboundSetEntityMotionPacket(player));
  if(player.isAlive())triggerLungeWhirlwinds(player,hit);
 }
 static void triggerLungeWhirlwinds(ServerPlayer player,boolean hit){
  int activations=getLungeWhirlwindActivationCount(hit);
  UUID id=player.getUUID();
  LeylineSavedData leyline=LeylineSavedData.get(player.level().getServer());
  int requiredXp=activations*getWhirlwindXpCost();
  if(leyline.getBalance(id).bank()<requiredXp){
   player.sendSystemMessage(Component.literal("Targeted Lunge Whirlwind requires "+requiredXp+" Leyline XP."),true);
   return;
  }
  OathstrikeSavedData data=OathstrikeSavedData.get(player.level().getServer());
  OathstrikeSavedData.PlayerProgress progress=data.get(id);
  for(int i=0;i<activations;i++){
   if(!leyline.spend(id,getWhirlwindXpCost()))return;
   progress.sweepAttackCount=Math.min(WHIRLWIND_SWEEP_THRESHOLD,progress.sweepAttackCount+1);
   data.markDirty();
   performWhirlwind(player,progress);
  }
 }
 private static void queueWhirlwindAnimation(ServerPlayer player,double radius){
  List<WhirlwindAnimationState> animations=WHIRLWIND_ANIMATIONS.computeIfAbsent(player.getUUID(),ignored->new ArrayList<>());
  if(animations.size()>=4)animations.remove(0);
  animations.add(new WhirlwindAnimationState(player.getX(),player.getY()+player.getBbHeight()*0.55D,player.getZ(),radius,player.getRandom().nextBoolean(),player.getRandom().nextDouble()*Math.PI*2.0D));
 }
 private static void tickWhirlwindAnimations(ServerPlayer player){
  List<WhirlwindAnimationState> animations=WHIRLWIND_ANIMATIONS.get(player.getUUID());
  if(animations==null||animations.isEmpty()||!(player.level() instanceof ServerLevel level))return;
  Iterator<WhirlwindAnimationState> iterator=animations.iterator();
  while(iterator.hasNext()){
   WhirlwindAnimationState animation=iterator.next();
   int firstPoint=animation.age*3;
   for(int i=0;i<3;i++){
    int point=firstPoint+i;if(point>=WHIRLWIND_ANIMATION_POINTS)break;
    double angle=getWhirlwindAnimationAngle(point,animation.clockwise,animation.startAngle);
    double x=animation.centerX+Math.cos(angle)*animation.radius;
    double z=animation.centerZ+Math.sin(angle)*animation.radius;
    level.sendParticles(ParticleTypes.SWEEP_ATTACK,x,animation.centerY,z,2,0.025D,0.035D,0.025D,0.0D);
    level.sendParticles(ParticleTypes.CLOUD,x,animation.centerY,z,2,0.07D,0.06D,0.07D,0.015D);
   }
   animation.age++;
   if(animation.age>=WHIRLWIND_ANIMATION_TICKS)iterator.remove();
  }
  if(animations.isEmpty())WHIRLWIND_ANIMATIONS.remove(player.getUUID());
 }
 private static final class WhirlwindAnimationState{
  private final double centerX,centerY,centerZ,radius,startAngle;
  private final boolean clockwise;
  private int age;
  private WhirlwindAnimationState(double centerX,double centerY,double centerZ,double radius,boolean clockwise,double startAngle){
   this.centerX=centerX;this.centerY=centerY;this.centerZ=centerZ;this.radius=radius;this.clockwise=clockwise;this.startAngle=startAngle;
  }
 }
 private static final class LungeDashState{private final UUID targetId;private final long expiresAt;private final Vec3 direction;private LungeDashState(UUID targetId,long expiresAt,Vec3 direction){this.targetId=targetId;this.expiresAt=expiresAt;this.direction=direction;}}
 static void onEntityDeath(LivingEntity entity,DamageSource source){
  FALL_MITIGATIONS.remove(entity.getUUID());
  if(entity instanceof Husk husk)clearBossLungeState(husk);
  if(entity instanceof ServerPlayer dead){LUNGE_DASHES.remove(dead.getUUID());}
  if(!(source.getEntity() instanceof ServerPlayer killer))return;
  UUID killerId=killer.getUUID();OathstrikeSavedData data=OathstrikeSavedData.get(killer.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(killerId);
  UUID parryOwner=PARRY_STUN_OWNERS.remove(entity.getUUID());if(killerId.equals(parryOwner)){progress.parryStunKills++;if(progress.parryStunKills>=100)killer.sendSystemMessage(Component.literal("Parry quest: 100 enemies defeated while stunned!"),true);}
  UUID strikeOwner=STRIKE_CRIT_OWNERS.remove(entity.getUUID());if(killerId.equals(strikeOwner)){progress.strikeCritKills++;if(progress.strikeCritKills>=700)killer.sendSystemMessage(Component.literal("Strike quest: 700 Strike Critical final blows!"),true);}
  if(OathstrikeEnchantment.getLevel(killer.getMainHandItem())>=1){LungeChargeState charges=LUNGE_CHARGES.computeIfAbsent(killerId,ignored->new LungeChargeState());charges.update(killer.level().getGameTime());charges.grantCharge(killer.level().getGameTime());}
  if(OathstrikeEnchantment.getLevel(killer.getMainHandItem())>=5){
   addKarma(killer,SAMSARA_KILL_KARMA);
   long now=killer.level().getGameTime();
   if(progress.activeCycleDeadline>0&&now<=progress.activeCycleDeadline&&progress.activeCycleKills<10){progress.activeCycleKills++;if(progress.activeCycleKills>=10){progress.samsaraQuestCycles++;progress.activeCycleDeadline=0;progress.activeCycleKills=0;if(progress.samsaraQuestCycles>=5)killer.sendSystemMessage(Component.literal("Cycle of Rebirth: 5 Samsara cycles completed!"),true);}}
  }
  data.markDirty();
 }
 static boolean isSamsaraEnemyTarget(ServerPlayer player,LivingEntity target){
  return player!=null&&target!=null&&target!=player&&target.isAlive()&&!player.isAlliedTo(target)
    &&(target instanceof Enemy||target instanceof ServerPlayer);
 }
 static int applySamsaraExplosion(ServerPlayer player,ServerLevel level){
  if(player==null||level==null)return 0;
  DamageSource source=player.damageSources().playerAttack(player);
  int hitCount=0;
  for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(SAMSARA_EXPLOSION_RADIUS),
    entity->isSamsaraEnemyTarget(player,entity)&&player.distanceToSqr(entity)<=SAMSARA_EXPLOSION_RADIUS*SAMSARA_EXPLOSION_RADIUS)){
   if(target.hurtServer(level,source,SAMSARA_EXPLOSION_DAMAGE))hitCount++;
   target.knockback(1.0D,player.getX()-target.getX(),player.getZ()-target.getZ(),source,SAMSARA_EXPLOSION_DAMAGE);
  }
  return hitCount;
 }
 public static float getSamsaraExplosionDamage(){return SAMSARA_EXPLOSION_DAMAGE;}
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
   applySamsaraExplosion(p,level);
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
 static float getBossLungeDamage(float playerDamage){return Math.max(0.0F,playerDamage)*1.5F;}
  static void executeBossWhirlwind(Husk boss,ServerLevel level){
   if(boss==null||level==null||!OathboundRemnantService.isRemnant(boss)||OathstrikeEnchantment.getLevel(boss.getMainHandItem())<5)return;
   float damage=getBossLungeDamage(getLungeWeaponBaseDamage(boss.getMainHandItem())*0.6F);
   for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,boss.getBoundingBox().inflate(3.4D),e->e!=boss&&e.isAlive()&&!boss.isAlliedTo(e))){WHIRLWIND_DAMAGE.set(true);try{target.hurtServer(level,boss.damageSources().mobAttack(boss),damage*OathboundRemnantService.getHurtByDamageMultiplier(boss,target));}finally{WHIRLWIND_DAMAGE.set(false);}}
   level.sendParticles(ParticleTypes.SWEEP_ATTACK,boss.getX(),boss.getY()+boss.getBbHeight()*0.55D,boss.getZ(),12,2.5D,0.15D,2.5D,0.0D);
   level.playSound(null,boss.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.HOSTILE,1.5F,0.65F);
  }
  private static void tickServer(MinecraftServer server){
  expireRequests(server);
  tickAttackTelegraphs(server);
  for(ServerPlayer p:server.getPlayerList().getPlayers()){
   long now=p.level().getGameTime();UUID id=p.getUUID();
   tickLungeDash(p,now);tickLungeFallTracking(p,now);
   tickWhirlwindAnimations(p);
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
 static final class FallMitigationState{private final long expiresAt;private final double originY;private double apexY;private boolean apexReached;FallMitigationState(long expiresAt,double originY,boolean reached){this.expiresAt=expiresAt;this.originY=originY;this.apexY=originY;this.apexReached=reached;}double originY(){return originY;}double apexY(){return apexY;}boolean apexReached(){return apexReached;}}
 private static final class BossLungeDashState{private final UUID targetId;private final long expiresAt;private final Vec3 direction;private final boolean evasion;private BossLungeDashState(UUID targetId,long expiresAt,Vec3 direction,boolean evasion){this.targetId=targetId;this.expiresAt=expiresAt;this.direction=direction;this.evasion=evasion;}}
 static final class LungeChargeState{
  private final int maxCharges,useDelayTicks,rechargeTicks;private int charges;private long lastUseTick=Long.MIN_VALUE,nextRechargeTick;
  LungeChargeState(){this(LUNGE_MAX_CHARGES,LUNGE_USE_DELAY_TICKS,LUNGE_RECHARGE_TICKS);}
  LungeChargeState(int maxCharges){this(maxCharges,LUNGE_USE_DELAY_TICKS,LUNGE_RECHARGE_TICKS);}
  LungeChargeState(int maxCharges,int useDelayTicks,int rechargeTicks){this.maxCharges=Math.max(1,maxCharges);this.useDelayTicks=Math.max(1,useDelayTicks);this.rechargeTicks=Math.max(1,rechargeTicks);this.charges=this.maxCharges;}
  int charges(){return charges;}int maxCharges(){return maxCharges;}int useDelayTicks(){return useDelayTicks;}int rechargeTicks(){return rechargeTicks;}
  void grantCharge(long now){if(charges<maxCharges){charges++;if(charges>=maxCharges)nextRechargeTick=0;else if(nextRechargeTick<=0)nextRechargeTick=now+rechargeTicks;}}
  int refillTicks(long now){return charges>=maxCharges||nextRechargeTick<=0?0:(int)Math.min(Integer.MAX_VALUE,Math.max(0L,nextRechargeTick-now));}
  int cooldownTicks(long now){return lastUseTick==Long.MIN_VALUE?0:(int)Math.min(Integer.MAX_VALUE,Math.max(0L,lastUseTick+useDelayTicks-now));}
  boolean canUse(long now){return lastUseTick==Long.MIN_VALUE||now-lastUseTick>=useDelayTicks;}
  void consume(long now){boolean wasFull=charges==maxCharges;charges--;lastUseTick=now;if(wasFull)nextRechargeTick=now+rechargeTicks;}
  void update(long now){while(charges<maxCharges&&nextRechargeTick>0&&now>=nextRechargeTick){charges++;if(charges<maxCharges)nextRechargeTick+=rechargeTicks;else nextRechargeTick=0;}}
 }
 
 private static void expireRequests(MinecraftServer s){Iterator<Map.Entry<UUID,Long>> i=REQUESTS.entrySet().iterator();while(i.hasNext()){Map.Entry<UUID,Long> e=i.next();ServerPlayer p=s.getPlayerList().getPlayer(e.getKey());if(p==null){i.remove();continue;}long now=p.level().getGameTime();if(now-e.getValue()>PARRY_WINDOW_TICKS){COOLDOWNS.put(e.getKey(),now+getParryCooldownTicks(p.getAttributeValue(Attributes.ATTACK_SPEED)));i.remove();}}}
 private static boolean allowDamage(LivingEntity victim,DamageSource src,float amount){
  if(amount<=0.0F||!isParryableDamage(src))return true;
  LivingEntity attacker=src.getEntity() instanceof LivingEntity living&&living!=victim&&living.isAlive()?living:null;
  if(victim instanceof Husk remnant&&OathboundRemnantService.isRemnant(remnant)
    &&OathstrikeEnchantment.getLevel(remnant.getMainHandItem())>=1
    &&OathboundRemnantService.isBossParryWindowActive(remnant,remnant.level().getGameTime())){
   performParry(victim,attacker,src,amount,null);return false;
  }
  if(!(victim instanceof ServerPlayer player)||OathstrikeEnchantment.getLevel(player.getMainHandItem())<=0)return true;
  long now=player.level().getGameTime();Long start=REQUESTS.get(player.getUUID());
  if(start==null||!isWithinParryWindow(now,start)||COOLDOWNS.getOrDefault(player.getUUID(),Long.MIN_VALUE)>now)return true;
  REQUESTS.remove(player.getUUID());COOLDOWNS.put(player.getUUID(),now+getParrySuccessCooldownTicks());
  performParry(victim,attacker,src,amount,player);return false;
 }
 private static boolean isParryableDamage(DamageSource source){
  if(source==null||source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))return false;
  return !"starve".equals(source.type().msgId());
 }
 private static void performParry(LivingEntity defender,LivingEntity attacker,DamageSource source,float incomingDamage,ServerPlayer parryingPlayer){
  if(source.getDirectEntity() instanceof Projectile projectile)projectile.discard();
  if(attacker!=null){
   attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,PARRY_STUN_TICKS,255,false,true,true));
   attacker.knockback(1.0D,defender.getX()-attacker.getX(),defender.getZ()-attacker.getZ(),source,incomingDamage);
  }
  if(defender.level() instanceof ServerLevel level){
   double x=attacker==null?defender.getX():(defender.getX()+attacker.getX())*.5D;
   double y=attacker==null?defender.getY()+defender.getBbHeight()*.5D:(defender.getY()+attacker.getY()+attacker.getBbHeight()*.5D)*.5D;
   double z=attacker==null?defender.getZ():(defender.getZ()+attacker.getZ())*.5D;
   level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH,0xFFFFFFFF),x,y,z,1,0.0D,0.0D,0.0D,0.0D);
   level.sendParticles(ParticleTypes.CRIT,x,y,z,15,.35D,.35D,.35D,.12D);
   if(attacker!=null)level.sendParticles(ParticleTypes.WAX_OFF,attacker.getX(),attacker.getY()+attacker.getBbHeight()+.25D,attacker.getZ(),1,0.0D,0.0D,0.0D,0.0D);
   SoundSource category=parryingPlayer==null?SoundSource.HOSTILE:SoundSource.PLAYERS;
   level.playSound(null,defender.blockPosition(),OathstrikeSounds.PARRY,category,1.45F,.95F+defender.getRandom().nextFloat()*.10F);
   level.playSound(null,defender.blockPosition(),SoundEvents.ANVIL_PLACE,category,.65F,1.8F);
  }
  if(parryingPlayer!=null){
   parryingPlayer.sendSystemMessage(Component.literal("PARRY!"),true);
   if(attacker!=null)PARRY_STUN_OWNERS.put(attacker.getUUID(),parryingPlayer.getUUID());
   OathstrikeSavedData data=OathstrikeSavedData.get(parryingPlayer.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(parryingPlayer.getUUID());progress.parryCount++;
   if(OathstrikeEnchantment.getLevel(parryingPlayer.getMainHandItem())>=5)addKarma(parryingPlayer,SAMSARA_PARRY_KARMA);data.markDirty();
  }
 }
 private record TelegraphKey(UUID playerId,UUID threatId){}
 private record ScheduledTelegraph(Entity threat,Vec3 fallbackPosition,int ticksRemaining){}
 private static void tickAttackTelegraphs(MinecraftServer server){
  for(ServerPlayer player:server.getPlayerList().getPlayers()){
   if(!player.isAlive()||OathstrikeEnchantment.getLevel(player.getMainHandItem())<=0||!(player.level() instanceof ServerLevel level))continue;
   long now=level.getGameTime();
   for(LivingEntity mob:level.getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(3.8D),
     entity->entity instanceof Mob candidate&&candidate instanceof Enemy&&entity.isAlive()&&candidate.getTarget()==player)){
    TelegraphKey key=new TelegraphKey(player.getUUID(),mob.getUUID());
    if(!TELEGRAPH_QUEUE.containsKey(key)&&now-TELEGRAPH_COOLDOWNS.getOrDefault(key,Long.MIN_VALUE/2)>=8L){
     TELEGRAPH_COOLDOWNS.put(key,now);
     mob.addEffect(new MobEffectInstance(MobEffects.GLOWING,8,0,false,false,false));
     Vec3 towardTarget=player.position().add(0.0D,player.getBbHeight()*0.5D,0.0D).subtract(mob.getEyePosition()).normalize();
     scheduleAttackTelegraph(player,level,key,mob,mob.getEyePosition().add(towardTarget.scale(0.8D)));
    }
   }
   for(Projectile projectile:level.getEntitiesOfClass(Projectile.class,player.getBoundingBox().inflate(6.5D))){
    if(projectile.getOwner()==player)continue;
    Vec3 target=player.position().add(0.0D,player.getBbHeight()*0.5D,0.0D);
    Vec3 relative=target.subtract(projectile.position());
    if(!isIncomingProjectileTrajectory(relative,projectile.getDeltaMovement(),1.25D,7.0D))continue;
    TelegraphKey key=new TelegraphKey(player.getUUID(),projectile.getUUID());
    if(!TELEGRAPH_QUEUE.containsKey(key)&&now-TELEGRAPH_COOLDOWNS.getOrDefault(key,Long.MIN_VALUE/2)>=8L){
     TELEGRAPH_COOLDOWNS.put(key,now);
     scheduleAttackTelegraph(player,level,key,projectile,projectile.position());
    }
   }
  }
  Iterator<Map.Entry<TelegraphKey,ScheduledTelegraph>> queue=TELEGRAPH_QUEUE.entrySet().iterator();
  while(queue.hasNext()){
   Map.Entry<TelegraphKey,ScheduledTelegraph> entry=queue.next();
   ServerPlayer player=server.getPlayerList().getPlayer(entry.getKey().playerId());
   ScheduledTelegraph scheduled=entry.getValue();
   if(player==null||!player.isAlive()||!(player.level() instanceof ServerLevel level)){queue.remove();continue;}
   Entity threat=scheduled.threat();
   Vec3 position=scheduled.fallbackPosition();
   if(threat!=null&&threat.isAlive()){
    if(threat instanceof LivingEntity living){
     Vec3 toward=player.position().add(0.0D,player.getBbHeight()*0.5D,0.0D).subtract(living.getEyePosition()).normalize();
     position=living.getEyePosition().add(toward.scale(0.8D));
    }else position=threat.position();
   }
   emitAttackTelegraphTick(player,level,position);
   int remaining=advanceTelegraphSchedule(scheduled.ticksRemaining());
   if(remaining<=0)queue.remove();else entry.setValue(new ScheduledTelegraph(threat,position,remaining));
  }
  TELEGRAPH_COOLDOWNS.entrySet().removeIf(entry->{ServerPlayer owner=server.getPlayerList().getPlayer(entry.getKey().playerId());return owner==null||owner.level().getGameTime()-entry.getValue()>40L;});
 }
 static int getAttackTelegraphDurationTicks(){return 3;}
 static int advanceTelegraphSchedule(int remaining){return Math.max(0,remaining-1);}
 private static void scheduleAttackTelegraph(ServerPlayer player,ServerLevel level,TelegraphKey key,Entity threat,Vec3 position){
  TELEGRAPH_QUEUE.put(key,new ScheduledTelegraph(threat,position,getAttackTelegraphDurationTicks()));
  player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(Holder.direct(SoundEvents.ANVIL_PLACE),SoundSource.HOSTILE,position.x,position.y,position.z,1.4F,2.0F,level.getRandom().nextLong()));
 }
 private static void emitAttackTelegraphTick(ServerPlayer player,ServerLevel level,Vec3 position){
  level.sendParticles(player,ParticleTypes.END_ROD,true,true,position.x,position.y,position.z,16,0.035D,0.035D,0.035D,0.001D);
  level.sendParticles(player,ParticleTypes.SOUL_FIRE_FLAME,true,true,position.x,position.y,position.z,16,0.045D,0.045D,0.045D,0.002D);
  level.sendParticles(player,ColorParticleOption.create(ParticleTypes.FLASH,0xFFFFFFFF),true,true,position.x,position.y,position.z,1,0.0D,0.0D,0.0D,0.0D);
 }
}
