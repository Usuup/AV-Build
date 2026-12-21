package com.usuup.arcanevault;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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
 private static final ResourceKey<net.minecraft.world.damagesource.DamageType> LUNGE_PIERCING_DAMAGE_TYPE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "lunge_piercing"));
 public static final int PARRY_WINDOW_TICKS=40,PARRY_STUN_TICKS=40;
 public static final int PARRY_HEARTBEAT_TIMEOUT_TICKS=12;
 public static final int PARRY_SUCCESS_COOLDOWN_TICKS=4;
 public static final int SAMSARA_MAX_KARMA=100,SAMSARA_PARRY_KARMA=15,SAMSARA_STRIKE_KARMA=10,SAMSARA_WHIRLWIND_KARMA=10,SAMSARA_KILL_KARMA=5,SAMSARA_ORB_XP_PER_KARMA=5,SAMSARA_COOLDOWN_TICKS=6000;
 private static final int SAMSARA_STATUS_SYNC_INTERVAL_TICKS=5,SAMSARA_AURA_INTERVAL_TICKS=4;
 private static final int[] SAMSARA_AURA_COLORS={0xE53935,0x145A32,0x8E44AD};
 private static final Map<UUID,Long> REQUESTS=new HashMap<>(),PARRY_HEARTBEATS=new HashMap<>(),COOLDOWNS=new HashMap<>();
 private static final Map<UUID,LungeChargeState> LUNGE_CHARGES=new HashMap<>();
 private static final Map<UUID,Long> BOSS_LUNGE_NEXT_USE=new HashMap<>();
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
 private static final double LUNGE_DASH_DISTANCE=2.5D,LUNGE_DASH_HIT_RADIUS=0.45D,LUNGE_TARGET_RANGE=7.0D,LUNGE_MIN_TARGET_DISTANCE=3.0D,LUNGE_SAFE_STOP_GAP=3.0D,LUNGE_TARGET_SPEED=1.15D;
 private static final Map<UUID,List<WhirlwindAnimationState>> WHIRLWIND_ANIMATIONS=new HashMap<>();
 private static final Map<UUID,UUID> PARRY_STUN_OWNERS=new HashMap<>(),STRIKE_CRIT_OWNERS=new HashMap<>();
 private static final Map<UUID,Long> PARRY_VULNERABLE_UNTIL=new HashMap<>();
 private static final Map<UUID,Long> ENTITY_PARRY_UNTIL=new HashMap<>(),BOSS_PARRY_COOLDOWNS=new HashMap<>();
 private static final Map<UUID,CounterAttackState> COUNTER_ATTACKS=new HashMap<>();
 private static final Map<UUID,WhirlwindComboState> WHIRLWIND_COMBOS=new HashMap<>();
 private static final Map<UUID,Long> PENDING_LUNGE_WHIRLWIND=new HashMap<>();
 private static final Map<UUID,Long> SAMSARA_ENTITY_COOLDOWNS=new HashMap<>();
 public static final int PARRY_COUNTER_TICKS=30;
 public static final int COUNTER_ATTACK_WINDOW_TICKS=25,BOSS_PARRY_COOLDOWN_TICKS=160;
 public static final float PARRY_MELEE_HEAL=3.0F,PARRY_PROJECTILE_HEAL=2.0F;
 public static final int LUNGE_MIN_RECHARGE_TICKS=4;
 public static final float PARRY_VULNERABILITY_MULTIPLIER=1.5F;
 private static final ThreadLocal<Boolean> WHIRLWIND_DAMAGE=ThreadLocal.withInitial(()->false);
 private static final ThreadLocal<Boolean> LUNGE_DAMAGE=ThreadLocal.withInitial(()->false);
 private OathstrikeService(){}
 public static void register(){ServerLivingEntityEvents.ALLOW_DAMAGE.register(OathstrikeService::allowDamage);ServerTickEvents.END_SERVER_TICK.register(OathstrikeService::tickServer);
  UseItemCallback.EVENT.register((player,world,hand)->{if(world.isClientSide()||!(player instanceof ServerPlayer serverPlayer))return InteractionResult.PASS;return tryCounterAttack(serverPlayer,null)?InteractionResult.SUCCESS:InteractionResult.PASS;});
  ServerLivingEntityEvents.AFTER_DEATH.register(OathstrikeService::onEntityDeath);
  ServerLivingEntityEvents.AFTER_DAMAGE.register((entity,source,baseDamage,damageTaken,blocked)->{
   tryActivateSamsara(entity);
   if(!blocked&&damageTaken>0.0F&&source.getEntity() instanceof LivingEntity attacker
      &&source.getDirectEntity()==attacker&&attacker!=entity&&!(attacker instanceof ServerPlayer)
      &&!WHIRLWIND_DAMAGE.get()&&!LUNGE_DAMAGE.get())recordBasicHit(attacker,entity);
  });}
 public static void requestParry(ServerPlayer p){if(p==null||!p.isAlive()||OathstrikeEnchantment.getLevel(p.getMainHandItem())<=0)return;long now=serverNow(p);UUID id=p.getUUID();if(OathstrikeSavedData.get(p.level().getServer()).get(id).parryCooldownUntil>now)return;REQUESTS.putIfAbsent(id,now);PARRY_HEARTBEATS.put(id,now);}
 public static void releaseParry(ServerPlayer p){if(p!=null){REQUESTS.remove(p.getUUID());PARRY_HEARTBEATS.remove(p.getUUID());}}
 public static boolean activateBossParry(LivingEntity boss,int windowTicks){return activateEntityParry(boss,windowTicks,BOSS_PARRY_COOLDOWN_TICKS);}
 public static boolean activateEntityParry(LivingEntity defender,int windowTicks,int cooldownTicks){
  if(defender==null||!defender.isAlive())return false;
  long now=defender.level().getGameTime();UUID id=defender.getUUID();
  if(BOSS_PARRY_COOLDOWNS.getOrDefault(id,Long.MIN_VALUE)>now)return false;
  BOSS_PARRY_COOLDOWNS.put(id,now+Math.max(1,cooldownTicks));
  ENTITY_PARRY_UNTIL.put(id,now+Math.max(1,windowTicks));return true;
 }
 public static boolean isEntityParryWindowActive(LivingEntity defender){
  if(defender==null)return false;Long until=ENTITY_PARRY_UNTIL.get(defender.getUUID());
  if(until==null)return false;long now=defender.level().getGameTime();
  if(now>=until){ENTITY_PARRY_UNTIL.remove(defender.getUUID());return false;}return true;
 }
 static boolean tryHandleEntityParry(LivingEntity defender,LivingEntity attacker,DamageSource source,float incomingDamage){
  if(defender==null||!isEntityParryWindowActive(defender))return false;
  ENTITY_PARRY_UNTIL.remove(defender.getUUID());
  performParry(defender,attacker,source,incomingDamage,null);
  return true;
 }
 public static boolean isBossParryCooldownReady(long now,long cooldownUntil){return now>=cooldownUntil;}
 public static int getBossParryCooldownTicks(){return BOSS_PARRY_COOLDOWN_TICKS;}
 private static int getLivingOathstrikeLevel(LivingEntity entity){
  return entity==null?0:Math.max(OathstrikeEnchantment.getLevel(entity.getMainHandItem()),OathstrikeEnchantment.getLevel(entity.getOffhandItem()));
 }
 private static ItemStack getWhirlwindWeapon(LivingEntity entity){
  if(entity==null)return ItemStack.EMPTY;
  if(OathstrikeEnchantment.getLevel(entity.getMainHandItem())>=4)return entity.getMainHandItem();
  return OathstrikeEnchantment.getLevel(entity.getOffhandItem())>=4?entity.getOffhandItem():ItemStack.EMPTY;
 }
 public static boolean isParryWindowActive(ServerPlayer p){if(p==null||!p.isAlive())return false;UUID id=p.getUUID();Long start=REQUESTS.get(id);long now=serverNow(p);return start!=null&&isWithinParryWindow(now,start)&&isParryHeartbeatFresh(now,PARRY_HEARTBEATS.getOrDefault(id,Long.MIN_VALUE))&&OathstrikeSavedData.get(p.level().getServer()).get(id).parryCooldownUntil<=now;}
 public static void onDisconnect(ServerPlayer p){if(p!=null){UUID id=p.getUUID();REQUESTS.remove(id);PARRY_HEARTBEATS.remove(id);LUNGE_DASHES.remove(id);FALL_MITIGATIONS.remove(id);LUNGE_HUD_VISIBLE.remove(id);WHIRLWIND_ANIMATIONS.remove(id);SAMSARA_ENTITY_COOLDOWNS.remove(id);ENTITY_PARRY_UNTIL.remove(id);BOSS_PARRY_COOLDOWNS.remove(id);COUNTER_ATTACKS.remove(id);WHIRLWIND_COMBOS.remove(id);PENDING_LUNGE_WHIRLWIND.remove(id);}}
 public static boolean isWithinParryWindow(long now,long start){return now>=start&&now-start<PARRY_WINDOW_TICKS;}
 public static boolean isParryHeartbeatFresh(long now,long lastHeartbeat){return now>=lastHeartbeat&&now-lastHeartbeat<=PARRY_HEARTBEAT_TIMEOUT_TICKS;}
 public static int getParryCooldownTicks(double speed){if(!Double.isFinite(speed)||speed<=0)return 1;return Math.max(1,(int)Math.ceil(10.0D/speed));}
 public static int getParrySuccessCooldownTicks(){return PARRY_SUCCESS_COOLDOWN_TICKS;}
 public static boolean isParryVulnerabilityActive(LivingEntity entity){if(entity==null)return false;Long expiry=PARRY_VULNERABLE_UNTIL.get(entity.getUUID());if(expiry==null)return false;long now=entity.level().getGameTime();if(now>=expiry){PARRY_VULNERABLE_UNTIL.remove(entity.getUUID());return false;}return true;}
 public static float applyParryVulnerability(LivingEntity victim,float damage){return damage>0.0F&&isParryVulnerabilityActive(victim)?damage*PARRY_VULNERABILITY_MULTIPLIER:damage;}
 public static boolean shouldParryDamageSource(boolean bypassInvulnerability,boolean starvation){return shouldParryDamageSource(bypassInvulnerability,starvation,false);}
 public static boolean shouldParryDamageSource(boolean bypassInvulnerability,boolean starvation,boolean thorns){return !thorns&&!bypassInvulnerability&&!starvation;}
 public static boolean isIncomingProjectileTrajectory(Vec3 relativeToTarget,Vec3 velocity,double radius,double horizonTicks){
  if(relativeToTarget==null||velocity==null||!Double.isFinite(radius)||!Double.isFinite(horizonTicks)||radius<0.0D||horizonTicks<0.0D||velocity.lengthSqr()<=1.0E-8D)return false;
  double t=relativeToTarget.dot(velocity)/velocity.lengthSqr();
  if(t<0.0D||t>horizonTicks)return false;
  return relativeToTarget.subtract(velocity.scale(t)).lengthSqr()<=radius*radius;
 }
 public static boolean rollStrikeCritical(float roll){return roll>=0.0F&&roll<0.90F;}
 public static boolean rollBossStrikeCritical(float roll){return roll>=0.0F&&roll<0.65F;}
 public static float getStrikeCriticalBonus(float swordBaseDamage){return Math.max(0.0F,swordBaseDamage)*2.0F;}
 public static float getBossStrikeCriticalBonus(float swordBaseDamage){return getStrikeCriticalBonus(swordBaseDamage)*1.5F;}
 public static float applyStrikeCritical(LivingEntity target,ServerLevel level,DamageSource source,float damage){
  if(source.is(DamageTypes.THORNS))return damage;
  if(source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof ServerPlayer)
   && source.getDirectEntity()==attacker && target!=attacker && damage>0.0F
   && OathstrikeEnchantment.getLevel(attacker.getMainHandItem())>=2
   && shouldApplyStrikeCritical(WHIRLWIND_DAMAGE.get(),LUNGE_DAMAGE.get(),false)
   && rollBossStrikeCritical(attacker.getRandom().nextFloat())){
   ItemStack weapon=attacker.getMainHandItem();float baseDamage=getLungeWeaponBaseDamage(weapon);
   if(baseDamage<=0.0F)return damage;
   applyStrikeCriticalDurability(weapon,attacker);
   level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.HOSTILE,1.45F,0.9F);
   level.sendParticles(ParticleTypes.ENCHANTED_HIT,target.getX(),target.getY()+target.getBbHeight()*.5D,target.getZ(),18,.3D,.3D,.3D,.08D);
   level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,target.getX(),target.getY()+target.getBbHeight()*.5D,target.getZ(),12,.3D,.3D,.3D,.04D);
   return damage+getBossStrikeCriticalBonus(baseDamage);
  }
  if(!(source.getEntity() instanceof ServerPlayer p)||source.getDirectEntity()!=p||target==p||damage<=0.0F
    ||OathstrikeEnchantment.getLevel(p.getMainHandItem())<2)return damage;
  OathstrikeProgressionService.markStrikeProc(p,target);
  if(!shouldApplyStrikeCritical(WHIRLWIND_DAMAGE.get(),LUNGE_DAMAGE.get(),source.is(DamageTypes.THORNS))
      ||!rollStrikeCritical(p.getRandom().nextFloat()))return damage;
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

 private static void applyStrikeCriticalDurability(ItemStack weapon,LivingEntity attacker){
  if(weapon.isEmpty()||!weapon.isDamageableItem())return;
  int next=weapon.getDamageValue()+STRIKE_CRITICAL_EXTRA_DURABILITY;
  if(next>=weapon.getMaxDamage())attacker.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
  else weapon.setDamageValue(next);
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
 public static int getLungeXpCostForBalance(int balance){return Math.max(0,Math.min(LUNGE_XP_COST,balance));}
 public static int getLungeRechargeTicksForXp(int xp){return LUNGE_RECHARGE_TICKS;}
 public static float getLungeBonusDamageForXp(int xp){return 0.0F;}
 public static float getLungeArmorPiercingBonusDamage(int xp){return 0.0F;}
 public static int getLungeBuffDurationTicks(){return 20;}
 private static void applyLungeBuff(ServerPlayer player,int xpSpent){
  if(player==null)return;
  player.addEffect(new MobEffectInstance(MobEffects.SPEED,20,1,false,true,true));
  player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,20,0,false,true,true));
 }
 static void applyLungeBuffForGameTest(ServerPlayer player,int xpSpent){applyLungeBuff(player,xpSpent);}
 public static double getLungeSafeStopGap(){return LUNGE_SAFE_STOP_GAP;}
 public static boolean isLungeTargetWithinRange(double surfaceGap){return Double.isFinite(surfaceGap)&&surfaceGap>LUNGE_SAFE_STOP_GAP&&surfaceGap<=LUNGE_TARGET_RANGE;}
 public static double getLungeTargetRange(){return LUNGE_TARGET_RANGE;}
 public static boolean hasTargetedLungeDash(ServerPlayer player){return player!=null&&LUNGE_DASHES.containsKey(player.getUUID());}
 public static int getLungeFallMitigationTicks(){return 40;}
 public static long getLungeFallMitigationExpiry(long now){return now+getLungeFallMitigationTicks();}
 public static boolean shouldApplyStrikeCritical(boolean whirlwindDamage,boolean lungeDamage){return !lungeDamage;}
 public static boolean shouldApplyStrikeCritical(boolean whirlwindDamage,boolean lungeDamage,boolean thornsDamage){return !lungeDamage&&!thornsDamage;}
 public static int getLungeWhirlwindDelayTicks(){return 2;}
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
 static float getWhirlwindEnchantmentDamageBonus(float baseDamage,float enchantedDamage){return Math.max(0.0F,enchantedDamage-baseDamage)*0.50F;}
 public static int getWhirlwindFireAspectDurationTicks(int level){return Math.max(0,level)*40;}
 public static double getWhirlwindKnockbackStrength(int level){return Math.max(0,level)*0.25D;}
 public static boolean isWhirlwindReady(long now,long ignoredCooldownUntil){return true;}
 public static int getWhirlwindSweepThreshold(){return WHIRLWIND_SWEEP_THRESHOLD;}
 public static int getWhirlwindCooldownTicks(){return 0;}
 static boolean shouldDisableShieldAfterHit(boolean wasBlocking,boolean hit){return wasBlocking&&hit;}
 static boolean isWhirlwindComboReadyForGameTest(LivingEntity attacker){WhirlwindComboState s=attacker==null?null:WHIRLWIND_COMBOS.get(attacker.getUUID());return s!=null&&s.ready();}
 static int getWhirlwindComboBasicHitsForGameTest(LivingEntity attacker){return getWhirlwindSweepCountForGameTest(attacker);}
 static void recordBasicHitForGameTest(LivingEntity attacker,LivingEntity target){recordBasicHit(attacker,target);}
 static void recordBasicHitForGameTest(LivingEntity attacker,LivingEntity target,long tick){recordBasicHit(attacker,target,tick);}
 static void recordTargetedLungeHitForGameTest(LivingEntity attacker,LivingEntity target){recordTargetedLungeHit(attacker,target);}
 static void recordTargetedLungeHitForGameTest(LivingEntity attacker,LivingEntity target,long tick){recordTargetedLungeHit(attacker,target,tick);}
 static boolean activateComboWhirlwindForGameTest(LivingEntity attacker){return tryActivateComboWhirlwind(attacker)>0;}
 static int getCounterAttackWindowTicks(){return COUNTER_ATTACK_WINDOW_TICKS;}
 static int getWhirlwindStackForGameTest(LivingEntity attacker){WhirlwindComboState state=attacker==null?null:WHIRLWIND_COMBOS.get(attacker.getUUID());return state==null?0:state.sweepHits;}
 static int triggerPlayerLungeWhirlwindsForGameTest(ServerPlayer player){return triggerPlayerLungeWhirlwinds(player);}
 static boolean hasCounterAttackForGameTest(LivingEntity defender){return defender!=null&&COUNTER_ATTACKS.containsKey(defender.getUUID());}
 static float applyCounterAttackForGameTest(LivingEntity target,DamageSource source,float damage){return applyParryCounterAttack(target,source,damage);}
 public static int getWhirlwindXpCost(){return 8;}
 static int getWhirlwindSweepCountForGameTest(LivingEntity attacker){WhirlwindComboState s=attacker==null?null:WHIRLWIND_COMBOS.get(attacker.getUUID());return s==null?0:s.sweepHits;}
 static void recordSweepAttackForGameTest(ServerPlayer attacker,LivingEntity target){recordSweepHit(attacker,target);}
 static void recordSweepAttackForGameTest(ServerPlayer attacker,LivingEntity target,long tick){recordSweepHit(attacker,target,tick);}
 static boolean damageTargetedLungeForGameTest(ServerPlayer player,LivingEntity target,int xpSpent){return player!=null&&player.level() instanceof ServerLevel level&&damageTargetedLunge(player,level,target,xpSpent);}
 static int getCounterAttackWindowTicksForGameTest(){return COUNTER_ATTACK_WINDOW_TICKS;}
 static boolean tryCounterAttackForGameTest(ServerPlayer defender,LivingEntity target){return tryCounterAttack(defender,target);}
 static boolean tryCounterAttackForGameTest(ServerPlayer defender){return tryCounterAttack(defender,null);}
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
 static int getLungeChargeCount(ServerPlayer player){if(player==null)return 0;return OathstrikeSavedData.get(player.level().getServer()).get(player.getUUID()).lungeCharges;}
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
 public static float getLungeDashDamage(ItemStack weapon){return 0.0F;}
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
  UUID id=p.getUUID();long now=serverNow(p);
  LungeChargeState charges=loadLungeChargeState(p);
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
  LeylineSavedData leyline=LeylineSavedData.get(p.level().getServer());
  int availableXp=(int)Math.max(0L,leyline.getBalance(id).bank());
  int xpSpent=getLungeXpCostForBalance(availableXp);
  if(xpSpent>0&&!leyline.spend(id,xpSpent))return;
  charges.consume(now,xpSpent);saveLungeChargeState(p,charges);applyLungeBuff(p,xpSpent);
  OathstrikeProgressionService.beginLunge(p,now);
  
  OathstrikeSavedData data=OathstrikeSavedData.get(p.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(id);int streak=getLungeStreak(progress.lungeStreak,true);progress.lungeStreak=streak;progress.bestLungeStreak=Math.max(progress.bestLungeStreak,streak);data.markDirty();
  if(target!=null){
   if(!executeLunge(p,target,(ServerLevel)p.level(),xpSpent))return;
  }else{
   if(p.level() instanceof ServerLevel level)damageEnemiesAlongDash(p,level,look,LUNGE_DASH_DISTANCE,xpSpent);
   p.setDeltaMovement(p.getDeltaMovement().scale(0.15D).add(look.scale(1.25D)));
   beginFallTracking(p,now);
  }
  PENDING_LUNGE_WHIRLWIND.put(id,now+getLungeWhirlwindDelayTicks());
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

 static boolean executeBossLunge(Husk remnant,LivingEntity target,ServerLevel level){
  if(remnant==null||target==null)return false;
  Vec3 direction=target.position().subtract(remnant.position());
  return executeBossLunge(remnant,target,level,direction,false);
 }
 static boolean executeBossLunge(Husk remnant,LivingEntity target,ServerLevel level,Vec3 direction,boolean evasion){
  if(remnant==null||target==null||level==null||direction==null||!remnant.isAlive()||!target.isAlive()||!OathboundRemnantService.isRemnant(remnant)||!OathboundRemnantService.hasOathstrikeIII(remnant.getMainHandItem()))return false;
  long now=level.getGameTime();
  if(BOSS_LUNGE_NEXT_USE.getOrDefault(remnant.getUUID(),Long.MIN_VALUE)>now)return false;
  Vec3 horizontal=new Vec3(direction.x,0.0D,direction.z);if(horizontal.lengthSqr()<=1.0E-8D)return false;horizontal=horizontal.normalize();
  BOSS_LUNGE_NEXT_USE.put(remnant.getUUID(),now+OathboundRemnantService.BOSS_LUNGE_COOLDOWN_TICKS);
  beginFallTracking(remnant,now);BOSS_LUNGE_DASHES.put(remnant.getUUID(),new BossLungeDashState(target.getUUID(),now+(evasion?8L:40L),horizontal,evasion));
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
  if(gap<=2.77D){float damage=getBossLungeDamage(getLungeDashDamage(remnant.getMainHandItem()));if(damage>0.0F){LUNGE_DAMAGE.set(true);try{target.hurtServer(level,remnant.damageSources().mobAttack(remnant),damage);}finally{LUNGE_DAMAGE.set(false);}}level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+target.getBbHeight()*0.55D,target.getZ(),1,0.0D,0.0D,0.0D,0.0D);level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.HOSTILE,0.9F,1.25F);BOSS_LUNGE_DASHES.remove(remnant.getUUID());return;}
  if(gap>14.0D){BOSS_LUNGE_DASHES.remove(remnant.getUUID());return;}
  Vec3 toTarget=new Vec3(target.getX()-remnant.getX(),target.getY()-remnant.getY(),target.getZ()-remnant.getZ());remnant.setDeltaMovement(getLungeDashVelocity(remnant.getDeltaMovement(),toTarget,Math.max(0.0D,gap-2.75D),LUNGE_TARGET_SPEED));
  if((now&1L)==0L)level.sendParticles(ParticleTypes.CRIT,remnant.getX(),remnant.getY()+remnant.getBbHeight()*0.55D,remnant.getZ(),1,0.02D,0.02D,0.02D,0.015D);
 }
 static void clearBossLungeState(Husk husk){if(husk==null)return;BOSS_LUNGE_NEXT_USE.remove(husk.getUUID());BOSS_LUNGE_DASHES.remove(husk.getUUID());FALL_MITIGATIONS.remove(husk.getUUID());}
 public static float getWhirlwindDamage(float baseDamage,int sweepingEdgeLevel){int level=Math.max(0,Math.min(3,sweepingEdgeLevel));return Math.max(0.0F,baseDamage)*0.6F*(1.0F+(level/(float)(level+1)));}
 public static float getWhirlwindDamage(float baseDamage,int sweepingEdgeLevel,float halfEnchantmentBonus){return getWhirlwindDamage(baseDamage,sweepingEdgeLevel)+Math.max(0.0F,halfEnchantmentBonus);}
 public static double getWhirlwindRadius(int sweepingEdgeLevel){return 3.0D+Math.max(0,Math.min(3,sweepingEdgeLevel))*0.5D;}
 public static float getBossWhirlwindDamage(float baseDamage,int sweepingEdgeLevel,float halfEnchantmentBonus){return getWhirlwindDamage(baseDamage,sweepingEdgeLevel,halfEnchantmentBonus);}
 public static double getBossWhirlwindRadius(int sweepingEdgeLevel){return getWhirlwindRadius(sweepingEdgeLevel);}
 static int getWhirlwindAnimationTicks(){return WHIRLWIND_ANIMATION_TICKS;}
 static int getWhirlwindAnimationPoints(){return WHIRLWIND_ANIMATION_POINTS;}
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
 public static void onVanillaSweepAttack(ServerPlayer p,Entity target){if(p!=null&&target instanceof LivingEntity living&&OathstrikeEnchantment.getLevel(p.getMainHandItem())>=4)recordSweepHit(p,living);}
 public static void onVanillaAttackVisual(ServerPlayer player,Entity target,boolean sweepAttack){
  if(player==null||OathstrikeEnchantment.getLevel(player.getMainHandItem())<4||!(target instanceof LivingEntity living))return;
  if(sweepAttack)onVanillaSweepAttack(player,living);else recordBasicHit(player,living);
 }
 private static void recordSweepHit(LivingEntity attacker,LivingEntity target){recordSweepHit(attacker,target,attacker==null?0L:attacker.level().getGameTime());}
 private static void recordSweepHit(LivingEntity attacker,LivingEntity target,long now){
  if(attacker instanceof ServerPlayer||!isWhirlwindComboTarget(attacker,target)||getLivingOathstrikeLevel(attacker)<4)return;
  WhirlwindComboState state=WHIRLWIND_COMBOS.computeIfAbsent(attacker.getUUID(),ignored->new WhirlwindComboState());
  if(state.lastSweepTick==now)return;
  state.sweepHits=Math.min(WHIRLWIND_SWEEP_THRESHOLD,state.sweepHits+1);
  state.lastSweepTick=now;
 }
 private static int triggerPlayerLungeWhirlwinds(ServerPlayer player){
  if(player==null||!player.isAlive()||!(player.level() instanceof ServerLevel level)||getLivingOathstrikeLevel(player)<4)return 0;
  WhirlwindComboState state=WHIRLWIND_COMBOS.computeIfAbsent(player.getUUID(),ignored->new WhirlwindComboState());
  int storedStacks=Math.min(WHIRLWIND_SWEEP_THRESHOLD,state.sweepHits);
  int requestedActivations=storedStacks>=WHIRLWIND_SWEEP_THRESHOLD?2:1;
  LeylineSavedData leyline=LeylineSavedData.get(player.level().getServer());
  long availableBank=leyline.getBalance(player.getUUID()).bank();
  int activations=(int)Math.min(requestedActivations,Math.max(0L,availableBank/getWhirlwindXpCost()));
  if(activations<=0)return 0;
  int totalCost=activations*getWhirlwindXpCost();
  if(!leyline.spend(player.getUUID(),totalCost))return 0;
  OathstrikeSavedData data=OathstrikeSavedData.get(player.level().getServer());
  OathstrikeSavedData.PlayerProgress progress=data.get(player.getUUID());
  boolean masteryChanged=false;
  for(int i=0;i<activations;i++){
   int hits=executeWhirlwindInternal(player,level);
   if(hits>=3){progress.whirlwindMastery++;masteryChanged=true;}
  }
  if(masteryChanged){data.markDirty();if(progress.whirlwindMastery>=100)player.sendSystemMessage(Component.literal("Master of Blades: 100 Whirlwind activations hit 3+ enemies!"),true);}
  // Each produced Whirlwind contributes one stack. At two stacks, Swirl consumes and immediately replenishes both.
  state.sweepHits=Math.min(WHIRLWIND_SWEEP_THRESHOLD,storedStacks+activations);
  state.targetedLungeHit=false;
  state.lastSweepTick=level.getGameTime();
  return activations;
 }
 private static int activateWhirlwindImmediately(LivingEntity attacker){
  if(attacker==null||!attacker.isAlive()||!(attacker.level() instanceof ServerLevel level)||getLivingOathstrikeLevel(attacker)<4)return 0;
  if(attacker instanceof ServerPlayer player){
   LeylineSavedData leyline=LeylineSavedData.get(player.level().getServer());
   if(leyline.getBalance(player.getUUID()).bank()<getWhirlwindXpCost()||!leyline.spend(player.getUUID(),getWhirlwindXpCost()))return 0;
  }
  int hits=executeWhirlwindInternal(attacker,level);
  WhirlwindComboState state=WHIRLWIND_COMBOS.computeIfAbsent(attacker.getUUID(),ignored->new WhirlwindComboState());
  state.reset();
  // The Whirlwind itself contributes one sweep credit toward the next activation.
  state.sweepHits=1;
  state.lastSweepTick=level.getGameTime();
  if(attacker instanceof ServerPlayer player&&hits>=3){
   OathstrikeSavedData data=OathstrikeSavedData.get(player.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(player.getUUID());
   progress.whirlwindMastery++;data.markDirty();
   if(progress.whirlwindMastery>=100)player.sendSystemMessage(Component.literal("Master of Blades: 100 Whirlwind activations hit 3+ enemies!"),true);
  }
  return hits;
 }
 private static boolean isWhirlwindComboTarget(LivingEntity attacker,LivingEntity target){
  return attacker!=null&&target!=null&&target!=attacker&&!attacker.isAlliedTo(target)
    &&(target instanceof Enemy||target instanceof ServerPlayer);
 }
 private static void recordBasicHit(LivingEntity attacker,LivingEntity target){recordBasicHit(attacker,target,attacker==null?0L:attacker.level().getGameTime());}
 private static void recordBasicHit(LivingEntity attacker,LivingEntity target,long now){
  if(attacker instanceof ServerPlayer||!isWhirlwindComboTarget(attacker,target)||getLivingOathstrikeLevel(attacker)<4)return;
  WhirlwindComboState state=WHIRLWIND_COMBOS.computeIfAbsent(attacker.getUUID(),ignored->new WhirlwindComboState());
  if(state.lastSweepTick==now)return;
  state.sweepHits=Math.min(WHIRLWIND_SWEEP_THRESHOLD,state.sweepHits+1);
  state.lastSweepTick=now;
 }
 private static void recordTargetedLungeHit(LivingEntity attacker,LivingEntity target){recordTargetedLungeHit(attacker,target,attacker==null?0L:attacker.level().getGameTime());}
 private static void recordTargetedLungeHit(LivingEntity attacker,LivingEntity target,long now){
  if(attacker instanceof ServerPlayer||!isWhirlwindComboTarget(attacker,target)||getLivingOathstrikeLevel(attacker)<4)return;
  WhirlwindComboState state=WHIRLWIND_COMBOS.computeIfAbsent(attacker.getUUID(),ignored->new WhirlwindComboState());
  // Non-player combatants retain their existing hit-and-Lunge combo.
  if(state.sweepHits<WHIRLWIND_SWEEP_THRESHOLD)return;
  state.targetedLungeHit=true;
  tryActivateComboWhirlwind(attacker);
 }
 private static int tryActivateComboWhirlwind(LivingEntity attacker){
  if(attacker==null||!attacker.isAlive()||!(attacker.level() instanceof ServerLevel)
      ||getLivingOathstrikeLevel(attacker)<4)return 0;
  WhirlwindComboState state=WHIRLWIND_COMBOS.get(attacker.getUUID());
  if(state==null||!state.ready())return 0;
  return activateWhirlwindImmediately(attacker);
 }
 private static int getSweepingEdgeLevel(LivingEntity entity,ServerLevel level){
  Holder<Enchantment> edge=level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SWEEPING_EDGE);
  return getWhirlwindWeapon(entity).getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY).getLevel(edge);
 }
 private static int getSweepingEdgeLevel(ServerPlayer p){return p.level() instanceof ServerLevel level?getSweepingEdgeLevel(p,level):0;}
 private static void performWhirlwind(ServerPlayer p,OathstrikeSavedData.PlayerProgress progress){
  if(!(p.level() instanceof ServerLevel level))return;
  int hitCount=executeWhirlwind(p,level);
  if(hitCount>=3){progress.whirlwindMastery++;OathstrikeSavedData.get(p.level().getServer()).markDirty();if(progress.whirlwindMastery>=100)p.sendSystemMessage(Component.literal("Master of Blades: 100 Whirlwind activations hit 3+ enemies!"),true);}
 }
 public static int executeWhirlwind(LivingEntity attacker,ServerLevel level){
  if(attacker==null||level==null||attacker.level()!=level)return 0;
  return tryActivateComboWhirlwind(attacker);
 }
 private static int executeWhirlwindInternal(LivingEntity attacker,ServerLevel level){
  ItemStack weapon=getWhirlwindWeapon(attacker);
  if(attacker==null||level==null||!attacker.isAlive()||attacker.level()!=level||weapon.isEmpty())return 0;
  int edge=getSweepingEdgeLevel(attacker,level);double radius=getWhirlwindRadius(edge);
  float base=(float)attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
  Holder<Enchantment> fireHolder=level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FIRE_ASPECT);
  Holder<Enchantment> knockHolder=level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK);
  ItemEnchantments ench=weapon.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY);
  int fireLevel=ench.getLevel(fireHolder),knockLevel=ench.getLevel(knockHolder);
  DamageSource attackSource=attacker instanceof ServerPlayer p?p.damageSources().playerAttack(p):attacker.damageSources().mobAttack(attacker);
  Set<UUID> hit=new HashSet<>();int hitCount=0;
  for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,attacker.getBoundingBox().inflate(radius),e->e!=attacker&&e.isAlive()&&!attacker.isAlliedTo(e)&&attacker.distanceToSqr(e)<=radius*radius)){
   if(!hit.add(target.getUUID()))continue;
   float enchantedDamage=EnchantmentHelper.modifyDamage(level,weapon,target,attackSource,base);
   float targetDamage=getWhirlwindDamage(base,edge,getWhirlwindEnchantmentDamageBonus(base,enchantedDamage));
   OathstrikeProgressionService.markWhirlwindHit(attacker,target);
   WHIRLWIND_DAMAGE.set(true);boolean didHit;
   try{didHit=target.hurtServer(level,attackSource,targetDamage);}finally{WHIRLWIND_DAMAGE.set(false);}
   if(didHit){hitCount++;int fireTicks=getWhirlwindFireAspectDurationTicks(fireLevel);if(fireTicks>0)target.igniteForTicks(fireTicks);double knockback=getWhirlwindKnockbackStrength(knockLevel);if(knockback>0)target.knockback(knockback,attacker.getX()-target.getX(),attacker.getZ()-target.getZ(),attackSource,targetDamage);if(attacker instanceof ServerPlayer player&&OathstrikeEnchantment.getLevel(weapon)>=5)addKarma(player,SAMSARA_WHIRLWIND_KARMA);}
  }
  queueWhirlwindAnimation(attacker,radius);SoundSource category=attacker instanceof ServerPlayer?SoundSource.PLAYERS:SoundSource.HOSTILE;
  level.playSound(null,attacker.blockPosition(),SoundEvents.TRIDENT_RIPTIDE_2.value(),category,1.4F,1.15F);
  level.playSound(null,attacker.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,category,1.3F,.75F);return hitCount;
 }
 private static boolean damageTargetedLunge(ServerPlayer player,ServerLevel level,LivingEntity target,int xpSpent){
  float damage=getLungeDashDamage(player.getMainHandItem());if(damage<=0.0F||!target.isAlive())return false;
  boolean didHit=false,bonusHit=false;LUNGE_DAMAGE.set(true);
  try{didHit=target.hurtServer(level,player.damageSources().playerAttack(player),damage);float piercing=getLungeArmorPiercingBonusDamage(xpSpent);if(piercing>0.0F){Holder<net.minecraft.world.damagesource.DamageType> piercingType=level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(LUNGE_PIERCING_DAMAGE_TYPE);bonusHit=target.hurtServer(level,new DamageSource(piercingType,player,player),piercing);}}finally{LUNGE_DAMAGE.set(false);}
  if(didHit){
   level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+target.getBbHeight()*0.55D,target.getZ(),1,0.0D,0.0D,0.0D,0.0D);
   level.sendParticles(ParticleTypes.CRIT,target.getX(),target.getY()+target.getBbHeight()*0.55D,target.getZ(),5,0.18D,0.18D,0.18D,0.02D);
   level.playSound(null,target.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,0.85F,1.25F);
  }
  return didHit||bonusHit;
 }
 private static void damageEnemiesAlongDash(ServerPlayer player,ServerLevel level,Vec3 look,double dashDistance,int xpSpent){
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
   try{target.hurtServer(level,player.damageSources().playerAttack(player),damage);float piercing=getLungeArmorPiercingBonusDamage(xpSpent);if(piercing>0.0F){Holder<net.minecraft.world.damagesource.DamageType> piercingType=level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(LUNGE_PIERCING_DAMAGE_TYPE);target.hurtServer(level,new DamageSource(piercingType,player,player),piercing);}}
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
  LungeDashState dash=LUNGE_DASHES.get(player.getUUID());int xpSpent=dash==null?0:dash.xpSpent;
  boolean hit=attemptHit&&target!=null&&target.isAlive()&&damageTargetedLunge(player,level,target,xpSpent);
  LUNGE_DASHES.remove(player.getUUID());
  player.setDeltaMovement(player.getDeltaMovement().multiply(0.0D,1.0D,0.0D));
  player.connection.send(new ClientboundSetEntityMotionPacket(player));

 }
 private static ItemStack getLungeWeapon(LivingEntity actor){
  if(actor==null)return ItemStack.EMPTY;
  if(OathstrikeEnchantment.getLevel(actor.getMainHandItem())>=3)return actor.getMainHandItem();
  if(actor instanceof net.minecraft.world.entity.monster.skeleton.Skeleton
    && OathstrikeEnchantment.getLevel(actor.getOffhandItem())>=3)return actor.getOffhandItem();
  return ItemStack.EMPTY;
 }
 public static boolean executeLunge(LivingEntity actor,LivingEntity target,ServerLevel level){return executeLunge(actor,target,level,0);}
 public static boolean executeLunge(LivingEntity actor,LivingEntity target,ServerLevel level,int xpSpent){
  if(actor==null||target==null||level==null||!actor.isAlive()||!target.isAlive()||actor==target
    ||actor.level()!=level||target.level()!=level||getLungeWeapon(actor).isEmpty()
    ||actor.isAlliedTo(target)||!actor.hasLineOfSight(target))return false;
  double gap=target.distanceTo(actor)-(target.getBbWidth()+actor.getBbWidth())*.5D;
  if(!isLungeTargetWithinRange(gap))return false;
  Vec3 direction=new Vec3(target.getX()-actor.getX(),0,target.getZ()-actor.getZ());
  if(direction.lengthSqr()<=1.0E-8D)return false;
  direction=direction.normalize();long now=level.getGameTime();
  LUNGE_DASHES.put(actor.getUUID(),new LungeDashState(target.getUUID(),now+40L,direction,actor instanceof ServerPlayer?Math.max(0,Math.min(LUNGE_XP_COST,xpSpent)):0));
  beginFallTracking(actor,now);
  actor.setDeltaMovement(getLungeDashVelocity(actor.getDeltaMovement(),direction,Math.max(0,gap-LUNGE_SAFE_STOP_GAP),LUNGE_TARGET_SPEED));
  if(actor instanceof ServerPlayer player)player.connection.send(new ClientboundSetEntityMotionPacket(player));
  level.sendParticles(ParticleTypes.CRIT,actor.getX(),actor.getY()+actor.getBbHeight()*.55D,actor.getZ(),12,.22D,.22D,.22D,.03D);
  level.sendParticles(ParticleTypes.SWEEP_ATTACK,actor.getX(),actor.getY()+actor.getBbHeight()*.55D,actor.getZ(),1,0,0,0,0);
  level.playSound(null,actor.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,actor instanceof ServerPlayer?SoundSource.PLAYERS:SoundSource.HOSTILE,1.2F,1.2F);
  return true;
 }
 static void tickLungeDash(LivingEntity actor,long now){
  if(actor instanceof ServerPlayer player){tickLungeDash(player,now);return;}
  if(actor==null)return;LungeDashState dash=LUNGE_DASHES.get(actor.getUUID());if(dash==null)return;
  if(!(actor.level() instanceof ServerLevel level)||now>=dash.expiresAt){LUNGE_DASHES.remove(actor.getUUID());return;}
  Entity found=level.getEntity(dash.targetId);
  ItemStack lungeWeapon=getLungeWeapon(actor);
  if(!(found instanceof LivingEntity target)||!target.isAlive()||actor.isAlliedTo(target)||!actor.hasLineOfSight(target)||lungeWeapon.isEmpty()){LUNGE_DASHES.remove(actor.getUUID());return;}
  double gap=target.distanceTo(actor)-(target.getBbWidth()+actor.getBbWidth())*.5D;
  if(gap<=LUNGE_SAFE_STOP_GAP+.02D){
   float damage=getLungeDashDamage(lungeWeapon);boolean hit=false;
   if(damage>0){LUNGE_DAMAGE.set(true);try{hit=target.hurtServer(level,actor.damageSources().mobAttack(actor),damage);}finally{LUNGE_DAMAGE.set(false);}}
   level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+target.getBbHeight()*.55D,target.getZ(),2,0,0,0,0);
    level.sendParticles(ParticleTypes.CRIT,target.getX(),target.getY()+target.getBbHeight()*.55D,target.getZ(),8,.18D,.18D,.18D,.03D);
    recordTargetedLungeHit(actor,target);
   LUNGE_DASHES.remove(actor.getUUID());actor.setDeltaMovement(actor.getDeltaMovement().multiply(0,1,0));return;
  }
  if(gap>LUNGE_TARGET_RANGE){LUNGE_DASHES.remove(actor.getUUID());return;}
  Vec3 toTarget=new Vec3(target.getX()-actor.getX(),0,target.getZ()-actor.getZ());
  actor.setDeltaMovement(getLungeDashVelocity(actor.getDeltaMovement(),toTarget,Math.max(0,gap-LUNGE_SAFE_STOP_GAP),LUNGE_TARGET_SPEED));
  if((now&1L)==0L)level.sendParticles(ParticleTypes.CRIT,actor.getX(),actor.getY()+actor.getBbHeight()*.55D,actor.getZ(),1,.02D,.02D,.02D,.015D);
 }

 private static void queueWhirlwindAnimation(LivingEntity player,double radius){
  List<WhirlwindAnimationState> animations=WHIRLWIND_ANIMATIONS.computeIfAbsent(player.getUUID(),ignored->new ArrayList<>());
  if(animations.size()>=4)animations.remove(0);
  animations.add(new WhirlwindAnimationState(player.getX(),player.getY()+player.getBbHeight()*0.55D,player.getZ(),radius,player.getRandom().nextBoolean(),player.getRandom().nextDouble()*Math.PI*2.0D));
 }
 static void tickWhirlwindAnimations(LivingEntity player){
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
 private static final class LungeDashState{private final UUID targetId;private final long expiresAt;private final Vec3 direction;private final int xpSpent;private LungeDashState(UUID targetId,long expiresAt,Vec3 direction){this(targetId,expiresAt,direction,0);}private LungeDashState(UUID targetId,long expiresAt,Vec3 direction,int xpSpent){this.targetId=targetId;this.expiresAt=expiresAt;this.direction=direction;this.xpSpent=Math.max(0,Math.min(LUNGE_XP_COST,xpSpent));}}
 static void onEntityDeath(LivingEntity entity,DamageSource source){
  clearLivingEntityState(entity);
  if(entity instanceof Husk husk)clearBossLungeState(husk);
  if(entity instanceof ServerPlayer dead){LUNGE_DASHES.remove(dead.getUUID());}
  if(!(source.getEntity() instanceof ServerPlayer killer))return;
  UUID killerId=killer.getUUID();OathstrikeSavedData data=OathstrikeSavedData.get(killer.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(killerId);
  OathstrikeProgressionService.onEntityDeath(killer,entity);
  UUID parryOwner=PARRY_STUN_OWNERS.remove(entity.getUUID());if(killerId.equals(parryOwner)){progress.parryStunKills++;if(progress.parryStunKills>=100)killer.sendSystemMessage(Component.literal("Parry quest: 100 enemies defeated while stunned!"),true);}
  UUID strikeOwner=STRIKE_CRIT_OWNERS.remove(entity.getUUID());if(killerId.equals(strikeOwner)){progress.strikeCritKills++;if(progress.strikeCritKills>=700)killer.sendSystemMessage(Component.literal("Strike quest: 700 Strike Critical final blows!"),true);}
  if(OathstrikeEnchantment.getLevel(killer.getMainHandItem())>=1){LungeChargeState charges=loadLungeChargeState(killer);long now=serverNow(killer);charges.update(now);charges.grantCharge(now);saveLungeChargeState(killer,charges);}
  if(OathstrikeEnchantment.getLevel(killer.getMainHandItem())>=5){
   addKarma(killer,SAMSARA_KILL_KARMA);
   long now=killer.level().getGameTime();
   if(progress.activeCycleDeadline>0&&now<=progress.activeCycleDeadline&&progress.activeCycleKills<10){progress.activeCycleKills++;if(progress.activeCycleKills>=10){progress.samsaraQuestCycles++;progress.activeCycleDeadline=0;progress.activeCycleKills=0;if(progress.samsaraQuestCycles>=5)killer.sendSystemMessage(Component.literal("Cycle of Rebirth: 5 Samsara cycles completed!"),true);}}
  }
  data.markDirty();
 }
 static boolean isSamsaraEnemyTarget(LivingEntity attacker,LivingEntity target){
  return attacker!=null&&target!=null&&target!=attacker&&target.isAlive()&&!attacker.isAlliedTo(target)&&(target instanceof Enemy||target instanceof ServerPlayer);
 }
 static int applySamsaraExplosion(ServerPlayer player,ServerLevel level){return applySamsaraExplosion((LivingEntity)player,level);}
 static int applySamsaraExplosion(LivingEntity attacker,ServerLevel level){
  if(attacker==null||level==null)return 0;
  DamageSource source=attacker instanceof ServerPlayer p?p.damageSources().playerAttack(p):attacker.damageSources().mobAttack(attacker);
  int hitCount=0;
  for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,attacker.getBoundingBox().inflate(SAMSARA_EXPLOSION_RADIUS),entity->isSamsaraEnemyTarget(attacker,entity)&&attacker.distanceToSqr(entity)<=SAMSARA_EXPLOSION_RADIUS*SAMSARA_EXPLOSION_RADIUS)){
   if(target.hurtServer(level,source,SAMSARA_EXPLOSION_DAMAGE))hitCount++;
   target.knockback(1.0D,attacker.getX()-target.getX(),attacker.getZ()-target.getZ(),source,SAMSARA_EXPLOSION_DAMAGE);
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
 public static void tryActivateSamsara(LivingEntity entity){
  if(entity instanceof ServerPlayer player){tryActivateSamsara(player);return;}
  if(entity==null||!entity.isAlive()||entity.isRemoved()||OathstrikeEnchantment.getLevel(entity.getMainHandItem())<5||entity.getHealth()>entity.getMaxHealth()*.20F||!(entity.level() instanceof ServerLevel level))return;
  long now=level.getGameTime();UUID id=entity.getUUID();if(SAMSARA_ENTITY_COOLDOWNS.getOrDefault(id,Long.MIN_VALUE)>now)return;
  SAMSARA_ENTITY_COOLDOWNS.put(id,now+SAMSARA_COOLDOWN_TICKS);entity.heal(entity.getMaxHealth());
  entity.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,getSamsaraInvulnerabilityTicks(),getSamsaraResistanceAmplifier(),true,true,true));
  for(MobEffectInstance effect:List.copyOf(entity.getActiveEffects()))if(!effect.getEffect().value().isBeneficial())entity.removeEffect(effect.getEffect());
  applySamsaraExplosion(entity,level);
  level.playSound(null,entity.blockPosition(),SoundEvents.TOTEM_USE,SoundSource.HOSTILE,1.35F,.85F);
  level.playSound(null,entity.blockPosition(),SoundEvents.BELL_RESONATE,SoundSource.HOSTILE,1.4F,1.25F);
  level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,entity.getX(),entity.getY()+1,entity.getZ(),48,.8D,.9D,.8D,.15D);
  level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,entity.getX(),entity.getY()+1,entity.getZ(),40,.8D,.8D,.8D,.08D);
  level.sendParticles(ParticleTypes.END_ROD,entity.getX(),entity.getY()+1,entity.getZ(),24,.55D,.8D,.55D,.04D);
 }
 static void tickLivingEntity(LivingEntity entity){
  if(entity==null||entity.level().isClientSide()||!entity.isAlive())return;
  PreservationEnchantment.tickEntity(entity);
  if(entity instanceof ServerPlayer)return;
  long now=entity.level().getGameTime();tickLungeDash(entity,now);tickLungeFallTracking(entity,now);tickWhirlwindAnimations(entity);
  OathvolleyService.tickLivingEntity(entity);tryActivateSamsara(entity);
 }
 static void clearLivingEntityState(LivingEntity entity){
  if(entity==null)return;UUID id=entity.getUUID();FALL_MITIGATIONS.remove(id);LUNGE_DASHES.remove(id);
  WHIRLWIND_ANIMATIONS.remove(id);SAMSARA_ENTITY_COOLDOWNS.remove(id);ENTITY_PARRY_UNTIL.remove(id);BOSS_PARRY_COOLDOWNS.remove(id);
  COUNTER_ATTACKS.remove(id);WHIRLWIND_COMBOS.remove(id);OathvolleyService.clearShooter(entity);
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
   level.playSound(null,p.blockPosition(),SoundEvents.TOTEM_USE,SoundSource.PLAYERS,1.25F,1.25F);
   level.playSound(null,p.blockPosition(),SoundEvents.BELL_RESONATE,SoundSource.PLAYERS,1.35F,1.4F);
   level.playSound(null,p.blockPosition(),SoundEvents.GENERIC_EXPLODE.value(),SoundSource.PLAYERS,0.9F,1.1F);
  }
  p.sendSystemMessage(Component.literal("SAMSARA — rebirth activated!"),true);
 }
 static float getBossLungeDamage(float playerDamage){return Math.max(0.0F,playerDamage)*1.5F;}
  static int executeBossWhirlwind(Husk boss,ServerLevel level){return executeWhirlwind(boss,level);}
  private static void tickServer(MinecraftServer server){
  expireRequests(server);
  // Counter windows expire lazily against the defender's own dimension clock.
  for(ServerPlayer p:server.getPlayerList().getPlayers()){
   long now=p.level().getGameTime();long serverTime=server.overworld().getGameTime();UUID id=p.getUUID();
   tickLungeDash(p,now);tickLungeFallTracking(p,now);OathstrikeProgressionService.tickLunge(p,now);
   Long pendingWhirlwindAt=PENDING_LUNGE_WHIRLWIND.get(id);
   if(pendingWhirlwindAt!=null&&serverTime>=pendingWhirlwindAt){PENDING_LUNGE_WHIRLWIND.remove(id);if(OathstrikeEnchantment.getLevel(p.getMainHandItem())>=4)triggerPlayerLungeWhirlwinds(p);}
   tickWhirlwindAnimations(p);
      boolean showLungeHud=OathstrikeEnchantment.getLevel(p.getMainHandItem())>=3;
   boolean wasVisible=LUNGE_HUD_VISIBLE.getOrDefault(id,false);
   if(showLungeHud){
    LungeChargeState lunge=loadLungeChargeState(p);int oldCharges=lunge.charges;long oldRefill=lunge.nextRechargeTick;lunge.update(serverTime);if(oldCharges!=lunge.charges||oldRefill!=lunge.nextRechargeTick)saveLungeChargeState(p,lunge);
    if(!wasVisible||(now&1L)==0L){
     ServerPlayNetworking.send(p,new OathstrikeHudSyncPayload(true,lunge.charges(),lunge.maxCharges(),lunge.refillTicks(serverTime),lunge.cooldownTicks(serverTime)));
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
  private final int maxCharges,useDelayTicks,rechargeTicks;private int charges,currentRechargeTicks;private long lastUseTick=Long.MIN_VALUE,nextRechargeTick;
  LungeChargeState(){this(LUNGE_MAX_CHARGES,LUNGE_USE_DELAY_TICKS,LUNGE_RECHARGE_TICKS);}
  LungeChargeState(int maxCharges,int useDelayTicks,int rechargeTicks,int charges,int currentRechargeTicks,long lastUseTick,long nextRechargeTick){this(maxCharges,useDelayTicks,rechargeTicks);this.charges=Math.max(0,Math.min(this.maxCharges,charges));this.currentRechargeTicks=Math.max(1,currentRechargeTicks);this.lastUseTick=lastUseTick;this.nextRechargeTick=Math.max(0L,nextRechargeTick);}
  LungeChargeState(int maxCharges){this(maxCharges,LUNGE_USE_DELAY_TICKS,LUNGE_RECHARGE_TICKS);}
  LungeChargeState(int maxCharges,int useDelayTicks,int rechargeTicks){this.maxCharges=Math.max(1,maxCharges);this.useDelayTicks=Math.max(1,useDelayTicks);this.rechargeTicks=Math.max(1,rechargeTicks);this.currentRechargeTicks=this.rechargeTicks;this.charges=this.maxCharges;}
  int charges(){return charges;}int maxCharges(){return maxCharges;}int useDelayTicks(){return useDelayTicks;}int rechargeTicks(){return rechargeTicks;}
  void grantCharge(long now){if(charges<maxCharges){charges++;if(charges>=maxCharges)nextRechargeTick=0;else if(nextRechargeTick<=0)nextRechargeTick=now+currentRechargeTicks;}}
  int refillTicks(long now){return charges>=maxCharges||nextRechargeTick<=0?0:(int)Math.min(Integer.MAX_VALUE,Math.max(0L,nextRechargeTick-now));}
  int cooldownTicks(long now){return lastUseTick==Long.MIN_VALUE?0:(int)Math.min(Integer.MAX_VALUE,Math.max(0L,lastUseTick+useDelayTicks-now));}
  boolean canUse(long now){return lastUseTick==Long.MIN_VALUE||now-lastUseTick>=useDelayTicks;}
  void consume(long now){consume(now,0);}
  void consume(long now,int xpSpent){
   boolean wasFull=charges==maxCharges;charges--;lastUseTick=now;
   currentRechargeTicks=getLungeRechargeTicksForXp(xpSpent);
   long refillAt=now+currentRechargeTicks;
   if(wasFull||nextRechargeTick<=0||nextRechargeTick>refillAt)nextRechargeTick=refillAt;
  }
  void update(long now){while(charges<maxCharges&&nextRechargeTick>0&&now>=nextRechargeTick){charges++;if(charges<maxCharges)nextRechargeTick+=currentRechargeTicks;else nextRechargeTick=0;}}
 }
 
 private static long serverNow(ServerPlayer player){return player==null||player.level().getServer()==null?0L:player.level().getServer().overworld().getGameTime();}
 private static LungeChargeState loadLungeChargeState(ServerPlayer player){OathstrikeSavedData.PlayerProgress p=OathstrikeSavedData.get(player.level().getServer()).get(player.getUUID());return new LungeChargeState(LUNGE_MAX_CHARGES,LUNGE_USE_DELAY_TICKS,LUNGE_RECHARGE_TICKS,p.lungeCharges,p.lungeCurrentRechargeTicks,p.lungeLastUseTick,p.lungeNextRechargeTick);}
 private static void saveLungeChargeState(ServerPlayer player,LungeChargeState state){OathstrikeSavedData data=OathstrikeSavedData.get(player.level().getServer());OathstrikeSavedData.PlayerProgress p=data.get(player.getUUID());p.lungeCharges=Math.max(0,Math.min(LUNGE_MAX_CHARGES,state.charges));p.lungeCurrentRechargeTicks=Math.max(1,state.currentRechargeTicks);p.lungeLastUseTick=state.lastUseTick;p.lungeNextRechargeTick=Math.max(0L,state.nextRechargeTick);data.markDirty();}
 private static void expireRequests(MinecraftServer s){Iterator<Map.Entry<UUID,Long>> i=REQUESTS.entrySet().iterator();while(i.hasNext()){Map.Entry<UUID,Long> e=i.next();ServerPlayer p=s.getPlayerList().getPlayer(e.getKey());UUID id=e.getKey();if(p==null){i.remove();PARRY_HEARTBEATS.remove(id);continue;}long now=serverNow(p);long heartbeat=PARRY_HEARTBEATS.getOrDefault(id,Long.MIN_VALUE);if(!isWithinParryWindow(now,e.getValue())||!isParryHeartbeatFresh(now,heartbeat)){OathstrikeSavedData data=OathstrikeSavedData.get(s);data.get(id).parryCooldownUntil=now+getParryCooldownTicks(p.getAttributeValue(Attributes.ATTACK_SPEED));data.markDirty();i.remove();PARRY_HEARTBEATS.remove(id);}}}
 private static boolean allowDamage(LivingEntity victim,DamageSource src,float amount){
  if(amount<=0.0F||!isParryableDamage(src))return true;
  LivingEntity attacker=src.getEntity() instanceof LivingEntity living&&living!=victim&&living.isAlive()?living:null;
  if(victim instanceof Husk remnant&&OathboundRemnantService.isRemnant(remnant)
    &&OathstrikeEnchantment.getLevel(remnant.getMainHandItem())>=1
    &&OathboundRemnantService.isBossParryWindowActive(remnant,remnant.level().getGameTime())){
   performParry(victim,attacker,src,amount,null);return false;
  }
  if(victim instanceof ServerPlayer player){
   if(OathstrikeEnchantment.getLevel(player.getMainHandItem())<=0)return true;
   long now=serverNow(player);Long start=REQUESTS.get(player.getUUID());OathstrikeSavedData saved=OathstrikeSavedData.get(player.level().getServer());OathstrikeSavedData.PlayerProgress progress=saved.get(player.getUUID());
   if(start==null||!isWithinParryWindow(now,start)||!isParryHeartbeatFresh(now,PARRY_HEARTBEATS.getOrDefault(player.getUUID(),Long.MIN_VALUE))||progress.parryCooldownUntil>now)return true;
   REQUESTS.remove(player.getUUID());PARRY_HEARTBEATS.remove(player.getUUID());progress.parryCooldownUntil=now+getParrySuccessCooldownTicks();saved.markDirty();
   performParry(victim,attacker,src,amount,player);return false;
  }
  if(tryHandleEntityParry(victim,attacker,src,amount))return false;
  return true;
 }
 static boolean isParryableDamage(DamageSource source){
  if(source==null)return false;
  return shouldParryDamageSource(source.is(DamageTypeTags.BYPASSES_INVULNERABILITY),
    "starve".equals(source.type().msgId()),source.is(DamageTypes.THORNS));
 }
 public static void playParryImpact(ServerLevel level,LivingEntity defender,LivingEntity attacker,SoundSource category){
  if(level==null||defender==null||defender.level()!=level)return;
  double x=attacker==null?defender.getX():(defender.getX()+attacker.getX())*.5D;
  double defenderY=defender.getY()+defender.getBbHeight()*.55D;
  double attackerY=attacker==null?defenderY:attacker.getY()+attacker.getBbHeight()*.55D;
  double y=(defenderY+attackerY)*.5D;
  double z=attacker==null?defender.getZ():(defender.getZ()+attacker.getZ())*.5D;
  net.minecraft.core.BlockPos impactPos=net.minecraft.core.BlockPos.containing(x,y,z);
  level.playSound(null,impactPos,OathstrikeSounds.PARRY,category,1.8F,.98F);
  level.playSound(null,impactPos,SoundEvents.ANVIL_LAND,category,0.8F,1.55F);
  level.sendParticles(ParticleTypes.END_ROD,x,y,z,1,0.0D,0.0D,0.0D,0.0D);
  for(int i=0;i<10;i++){
   double angle=(Math.PI*2.0D*i)/10.0D;
   double dx=Math.cos(angle)*.32D,dz=Math.sin(angle)*.32D;
   level.sendParticles(ParticleTypes.END_ROD,x+dx,y,z+dz,1,0.0D,0.0D,0.0D,0.0D);
  }
  level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,x,y,z,8,.10D,.12D,.10D,.015D);
  level.sendParticles(ParticleTypes.SWEEP_ATTACK,x,y,z,1,0.0D,0.0D,0.0D,0.0D);
 }
 static void performParry(LivingEntity defender,LivingEntity attacker,DamageSource source,float incomingDamage,ServerPlayer parryingPlayer){
  boolean counterEnabled=defender instanceof ServerPlayer||OathkeeperStage3Service.isOathkeeperBossForVolley(defender);
  if(source.getDirectEntity() instanceof Projectile projectile){
   if(counterEnabled){
    Vec3 velocity=projectile.getDeltaMovement();
    Vec3 direction=attacker==null?velocity.scale(-1.0D).normalize():attacker.getEyePosition().subtract(projectile.position()).normalize();
    if(direction.lengthSqr()<=1.0E-8D)direction=velocity.scale(-1.0D).normalize();
    projectile.setOwner(defender);projectile.setDeltaMovement(direction.scale(Math.max(0.1D,velocity.length())));
    defender.heal(PARRY_PROJECTILE_HEAL);
    if(defender.level() instanceof ServerLevel projectileLevel)playCounterAttackEffects(projectileLevel,defender,attacker);
   }else projectile.discard();
  }else if(attacker!=null&&counterEnabled){COUNTER_ATTACKS.put(defender.getUUID(),new CounterAttackState(attacker.getUUID(),incomingDamage,defender.level().getGameTime()+COUNTER_ATTACK_WINDOW_TICKS));if(defender instanceof ServerPlayer player&&defender.level() instanceof ServerLevel counterLevel)playCounterReadyCue(counterLevel,player);}
  if(attacker!=null){
   if(parryingPlayer!=null){
    attacker.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,PARRY_COUNTER_TICKS,0));
    PARRY_VULNERABLE_UNTIL.put(attacker.getUUID(),attacker.level().getGameTime()+PARRY_COUNTER_TICKS);
   }
   attacker.knockback(0.35D,defender.getX()-attacker.getX(),defender.getZ()-attacker.getZ(),source,incomingDamage);
  }
  if(defender.level() instanceof ServerLevel level){
   SoundSource category=parryingPlayer==null?SoundSource.HOSTILE:SoundSource.PLAYERS;playParryImpact(level,defender,attacker,category);
  }
  if(parryingPlayer!=null){
   parryingPlayer.sendSystemMessage(Component.literal("PARRY!"),true);
   if(attacker!=null)PARRY_STUN_OWNERS.put(attacker.getUUID(),parryingPlayer.getUUID());
   OathstrikeSavedData data=OathstrikeSavedData.get(parryingPlayer.level().getServer());OathstrikeSavedData.PlayerProgress progress=data.get(parryingPlayer.getUUID());progress.parryCount++;
    OathstrikeProgressionService.recordParry(parryingPlayer);
   if(OathstrikeEnchantment.getLevel(parryingPlayer.getMainHandItem())>=5)addKarma(parryingPlayer,SAMSARA_PARRY_KARMA);data.markDirty();
  }
 }
 private static void playCounterReadyCue(ServerLevel level,ServerPlayer player){
  Vec3 look=player.getLookAngle().normalize();double x=player.getX()+look.x*0.45D,y=player.getY()+player.getBbHeight()*0.72D,z=player.getZ()+look.z*0.45D;
  level.playSound(null,player.blockPosition(),SoundEvents.ANVIL_LAND,SoundSource.PLAYERS,0.75F,1.7F);level.sendParticles(ParticleTypes.END_ROD,x,y,z,1,0,0,0,0);level.sendParticles(ParticleTypes.CRIT,x,y,z,8,.10D,.10D,.10D,.04D);level.sendParticles(ParticleTypes.END_ROD,x,y,z,6,.08D,.08D,.08D,.02D);
 }
 public static boolean tryCounterAttack(ServerPlayer defender,Entity requestedTarget){
  if(defender==null||!defender.isAlive()||!(defender.level() instanceof ServerLevel level))return false;CounterAttackState state=COUNTER_ATTACKS.get(defender.getUUID());if(state==null)return false;
  if(level.getGameTime()>=state.expiresAt){COUNTER_ATTACKS.remove(defender.getUUID());return false;}Entity found=requestedTarget==null?level.getEntity(state.targetId):requestedTarget;
  if(!(found instanceof LivingEntity target)||!target.isAlive()||!target.getUUID().equals(state.targetId)||target.level()!=level)return false;
  Vec3 offset=target.position().subtract(defender.position());Vec3 horizontal=new Vec3(offset.x,0,offset.z);if(horizontal.lengthSqr()>1.0E-8D){double step=Math.min(2.5D,Math.max(0.0D,horizontal.length()-1.8D));if(step>0.0D)defender.move(MoverType.SELF,horizontal.normalize().scale(step));}
  if(defender.distanceTo(target)>6.0D)return false;
  defender.connection.send(new ClientboundSetEntityMotionPacket(defender));defender.swing(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
   OathstrikeProgressionService.markCounterAttack(defender,target);
   boolean hit=target.hurtServer(level,defender.damageSources().playerAttack(defender),1.0F);
   if(!target.isDeadOrDying())OathstrikeProgressionService.cancelCounterAttackMark(target);
   if(!hit)COUNTER_ATTACKS.remove(defender.getUUID());return hit;
 }
 private static void playCounterAttackEffects(ServerLevel level,LivingEntity defender,LivingEntity target){
  if(level==null||defender==null)return;
  double x=target==null?defender.getX():(defender.getX()+target.getX())*0.5D;
  double y=target==null?defender.getY()+defender.getBbHeight()*0.55D:(defender.getY()+target.getY())*0.5D+0.7D;
  double z=target==null?defender.getZ():(defender.getZ()+target.getZ())*0.5D;
  SoundSource category=defender instanceof ServerPlayer?SoundSource.PLAYERS:SoundSource.HOSTILE;
  level.playSound(null,defender.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,category,1.4F,1.35F);
  level.playSound(null,defender.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,category,0.9F,1.1F);
  level.sendParticles(ParticleTypes.SWEEP_ATTACK,x,y,z,2,0.12D,0.05D,0.12D,0.0D);
  level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,x,y,z,10,0.22D,0.22D,0.22D,0.025D);
  level.sendParticles(ParticleTypes.CRIT,x,y,z,14,0.28D,0.25D,0.28D,0.12D);
 }
 public static float applyParryCounterAttack(LivingEntity victim,DamageSource source,float damage){
  if(victim==null||source==null||!(source.getEntity() instanceof LivingEntity counterAttacker)||source.getDirectEntity()!=counterAttacker)return damage;
  CounterAttackState state=COUNTER_ATTACKS.get(counterAttacker.getUUID());if(state==null)return damage;
  long now=counterAttacker.level().getGameTime();if(now>=state.expiresAt){COUNTER_ATTACKS.remove(counterAttacker.getUUID());return damage;}
  if(!victim.getUUID().equals(state.targetId))return damage;
  COUNTER_ATTACKS.remove(counterAttacker.getUUID());counterAttacker.heal(PARRY_MELEE_HEAL);
  if(counterAttacker.level() instanceof ServerLevel level)playCounterAttackEffects(level,counterAttacker,victim);
  return state.damage;
 }
 static boolean isCounterAttackWindowActive(LivingEntity defender,long now){
  CounterAttackState state=defender==null?null:COUNTER_ATTACKS.get(defender.getUUID());return state!=null&&now<state.expiresAt;
 }
 static final class CounterAttackState{
  final UUID targetId;final float damage;final long expiresAt;
  CounterAttackState(UUID targetId,float damage,long expiresAt){this.targetId=targetId;this.damage=Math.max(0.0F,damage);this.expiresAt=expiresAt;}
 }
 private static final class WhirlwindComboState{
  int sweepHits;boolean targetedLungeHit;long lastSweepTick=Long.MIN_VALUE;
  boolean ready(){return sweepHits>=WHIRLWIND_SWEEP_THRESHOLD&&targetedLungeHit;}
  void reset(){sweepHits=0;targetedLungeHit=false;lastSweepTick=Long.MIN_VALUE;}
 }
static int advanceTelegraphSchedule(int remaining){return Math.max(0,remaining-1);}
}
