package com.usuup.arcanevault;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.Iterator;
import com.usuup.arcanevault.mixin.AbstractArrowAccessor;
public final class OathvolleyService {
 public static final int MAX_CHARGES=500,RAPID_FIRE_TICKS=100,CHARGE_REGEN_TICKS=20,SKYFALL_COOLDOWN_TICKS=400,PINNING_COOLDOWN_TICKS=240;
 private static final Set<UUID> PINNING_PROJECTILES=new HashSet<>(),BOSS_PINNING_PROJECTILES=new HashSet<>();
 private static final Map<UUID,BossRapidFireState> BOSS_RAPID_FIRE=new HashMap<>();
 private static final Map<UUID,Long> REMNANT_RAPID_FIRE_COOLDOWN_UNTIL=new HashMap<>();
 private static final Map<UUID,PlayerState> PLAYERS=new HashMap<>();
 private static final Map<UUID,Long> BOSS_SKYFALL=new HashMap<>(),BOSS_PINNING=new HashMap<>();
 private static final Map<UUID,Boolean> HUD_VISIBLE=new HashMap<>();
 private static final Map<UUID,AbstractArrow> TRACKED_SKILL_ARROWS=new HashMap<>();
 private static final Map<UUID,Integer> ARROW_GROUND_TICKS=new HashMap<>();
 private OathvolleyService(){}
 public static void register(){ServerTickEvents.END_SERVER_TICK.register(OathvolleyService::tickServer);ServerLivingEntityEvents.AFTER_DAMAGE.register(OathvolleyService::onArrowDamage);}
 public static void onDisconnect(ServerPlayer p){if(p!=null){UUID id=p.getUUID();PLAYERS.remove(id);HUD_VISIBLE.remove(id);}}
 public static void clearBoss(Husk boss){clearShooter(boss);}
 public static void trackSkillArrow(AbstractArrow arrow){if(arrow!=null)TRACKED_SKILL_ARROWS.put(arrow.getUUID(),arrow);}
 static void tickTrackedArrowsForGameTest(){tickTrackedArrows();}
 static void setArrowInGroundForGameTest(AbstractArrow arrow,boolean inGround){if(arrow!=null)((AbstractArrowAccessor)arrow).arcanevault$setInGround(inGround);}
 private static void tickTrackedArrows(){
  Iterator<Map.Entry<UUID,AbstractArrow>> iterator=TRACKED_SKILL_ARROWS.entrySet().iterator();
  while(iterator.hasNext()){
   Map.Entry<UUID,AbstractArrow> entry=iterator.next();AbstractArrow arrow=entry.getValue();
   if(arrow==null||!arrow.isAlive()){ARROW_GROUND_TICKS.remove(entry.getKey());iterator.remove();continue;}
   if(((AbstractArrowAccessor)arrow).arcanevault$isInGround()){
    int ticks=ARROW_GROUND_TICKS.merge(entry.getKey(),1,Integer::sum);
    if(ticks>=40){arrow.discard();ARROW_GROUND_TICKS.remove(entry.getKey());iterator.remove();}
   }else ARROW_GROUND_TICKS.remove(entry.getKey());
  }
 }
 static int trackedArrowCountForGameTest(){return TRACKED_SKILL_ARROWS.size();}
 static void applyCrossbowEnchantmentsForGameTest(AbstractArrow arrow,ItemStack crossbow,ServerLevel level){applyCrossbowEnchantments(arrow,crossbow,level);}
 static int arrowPierceLevelForGameTest(AbstractArrow arrow){return arrow==null?0:((AbstractArrowAccessor)arrow).arcanevault$getPierceLevel();}
 public static void clearShooter(LivingEntity shooter){if(shooter!=null){UUID id=shooter.getUUID();BOSS_SKYFALL.remove(id);BOSS_PINNING.remove(id);BOSS_RAPID_FIRE.remove(id);REMNANT_RAPID_FIRE_COOLDOWN_UNTIL.remove(id);}}
 public static void tickLivingEntity(LivingEntity shooter){if(shooter!=null&&shooter.level() instanceof ServerLevel level)tickBossRapidFire(shooter,level,level.getGameTime());}
 public static int getMaxCharges(){return MAX_CHARGES;} public static int getRapidFireDurationTicks(){return RAPID_FIRE_TICKS;} public static int getSkyfallCooldownTicks(){return SKYFALL_COOLDOWN_TICKS;} public static int getPinningCooldownTicks(){return PINNING_COOLDOWN_TICKS;}
 public static boolean isCooldownReady(long now,long until){return now>=until;}
 public static void activate(ServerPlayer p,int ability){
  if(p==null||!p.isAlive()||ability<0||ability>2||!(p.getMainHandItem().getItem() instanceof CrossbowItem))return;
  ChargedProjectiles charged=p.getMainHandItem().get(DataComponents.CHARGED_PROJECTILES);
  boolean isCharged=charged!=null&&!charged.isEmpty();
  if(!isCharged)return;
  int level=OathvolleyEnchantment.getLevel(p.getMainHandItem());if(level<1||(ability==1&&level<2)||(ability==2&&level<3))return;
  long now=p.level().getGameTime();PlayerState s=PLAYERS.computeIfAbsent(p.getUUID(),id->new PlayerState(now));s.regenerate(now);
  ServerLevel levelServer=(ServerLevel)p.level();
  if(ability==0){if(s.charges<=0||now<s.rapidUntil)return;s.rapidUntil=now+RAPID_FIRE_TICKS;s.nextRapid=now;return;}
  LivingEntity target=findTarget(p,levelServer);if(target==null)return;
  if(ability==1){if(now<s.skyfallUntil)return;s.skyfallUntil=now+SKYFALL_COOLDOWN_TICKS;fireSkyfall(p,target,levelServer,1.0F);return;}
  if(now<s.pinningUntil)return;s.pinningUntil=now+PINNING_COOLDOWN_TICKS;firePinning(p,target,levelServer,1.0F);
 }
 private static LivingEntity findTarget(ServerPlayer p,ServerLevel level){
  Vec3 look=p.getLookAngle().normalize();
  return level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(32.0D),e->e!=p&&e.isAlive()&&!p.isAlliedTo(e)&&e.distanceTo(p)<=32.0D&&e.position().subtract(p.getEyePosition()).normalize().dot(look)>=0.72D&&(e instanceof Enemy||e instanceof ServerPlayer))
   .stream().min(java.util.Comparator.comparingDouble(p::distanceTo)).orElse(null);
 }
 private static AbstractArrow createArrow(LivingEntity shooter,ItemStack crossbow,ServerLevel level){
  return ProjectileUtil.getMobArrow(shooter,new ItemStack(Items.ARROW),1.0F,crossbow);
 }
 private static int enchantmentLevel(ItemStack stack, ServerLevel level, net.minecraft.resources.ResourceKey<Enchantment> key){
  Holder<Enchantment> holder=level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key).orElse(null);
  return holder==null?0:EnchantmentHelper.getItemEnchantmentLevel(holder,stack);
 }
 public static float getPrecisionArrowVelocity(){return 3.2F;}
 public static float getPrecisionArrowInaccuracy(){return 0.0F;}
 static Vec3 getPredictedTargetPoint(LivingEntity target,double flightTicks){
  Vec3 center=target.getBoundingBox().getCenter();double flight=Math.max(0.0D,flightTicks);Vec3 lead=target.getDeltaMovement().scale(flight);
  double gravityCompensation=0.5D*0.05D*flight*flight;return center.add(lead).add(0.0D,gravityCompensation,0.0D);
 }
 public static float getRapidFireVelocity(){return 3.15F;}
 public static int getBossSkyfallArrowCount(){return 24;}
 public static double getSkyfallScatterRadius(){return 10.0D;}
 public static double getBossSkyfallHeight(){return 22.0D;}
 public static double getBossRainArrowRadius(){return 5.0D;}
 public static double getBossRainArrowSpacing(){return 0.5D;}
 public static int getBossRainArrowCount(){int count=0;for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++)if(x*x+z*z<=100)count++;return count;}
 public static double getSkyfallMinimumArrowSpacing(){return 0.5D;}
 public static float getBossSkyfallDamageMultiplier(){return 1.6F;}
 public static int getBossRapidFireShotCount(){return 3;}
 public static int getBossRapidFireIntervalTicks(){return 5;}
 public static int getFallenOathkeeperRapidFireIntervalTicks(){return 3;}
 public static int getFallenOathkeeperRapidFireShotCount(){return (RAPID_FIRE_TICKS+2)/3;}
 public static int getRemnantRapidFireIntervalTicks(){return 4;}
 static int getRemnantRapidFireCooldownTicks(){return 400;}
 static boolean isRemnantRapidFireReady(long now,long cooldownUntil){return now>=cooldownUntil;}
 static long getRemnantRapidFireCooldownUntilForGameTest(UUID id){return REMNANT_RAPID_FIRE_COOLDOWN_UNTIL.getOrDefault(id,0L);}
 public static float getRemnantSkyfallDamageMultiplier(){return 1.25F;}
 public static int getBossSkyfallTelegraphTicks(){return 30;}
 public static float getRapidFireInaccuracy(){return 0.25F;}
 public static int getRapidFireInterval(int quickChargeLevel){return 2;}
 public static int getRapidFireShotCount(int multishotLevel){return 1+2*Math.max(0,multishotLevel);}
 public static double getMultishotFanYawOffset(int shotIndex,int shotCount){if(shotCount<=1)return 0.0D;double step=Math.min(10.0D,60.0D/(shotCount-1));return (shotIndex-(shotCount-1)/2.0D)*step;}
 private static boolean hasBossLineOfSight(LivingEntity shooter,LivingEntity target){
  return !OathkeeperStage3Service.isOathkeeperBossForVolley(shooter)
       || !(shooter instanceof Mob mob) || mob.getSensing().hasLineOfSight(target);
 }
 private static Vec3 predictAim(LivingEntity shooter,LivingEntity target,double speed){
  Vec3 origin=shooter.getEyePosition();
  double flight=Math.max(1.0D,shooter.distanceTo(target)/Math.max(0.1D,speed));
  return getPredictedTargetPoint(target,flight).subtract(origin).normalize();
 }
 private static Vec3 rotateYaw(Vec3 direction,double degrees){
  double radians=Math.toRadians(degrees),cos=Math.cos(radians),sin=Math.sin(radians);
  return new Vec3(direction.x*cos-direction.z*sin,direction.y,direction.x*sin+direction.z*cos).normalize();
 }
 private static void applyCrossbowEnchantments(AbstractArrow arrow,ItemStack crossbow,ServerLevel level){
  int piercing=enchantmentLevel(crossbow,level,Enchantments.PIERCING);
  if(piercing>0)((com.usuup.arcanevault.mixin.AbstractArrowAccessor)arrow).arcanevault$setPierceLevel((byte)Math.min(127,piercing));
  if(enchantmentLevel(crossbow,level,Enchantments.FLAME)>0)arrow.igniteForSeconds(100);
 }
 private static void fireRapid(ServerPlayer p,LivingEntity target,ServerLevel level){fireRapid(p,target,level,p.getMainHandItem());}
 private static void fireRapid(LivingEntity shooter,LivingEntity target,ServerLevel level,ItemStack bow){
  if(OathkeeperStage3Service.isOathkeeperBossForVolley(shooter)&&shooter instanceof Mob mob&&!mob.getSensing().hasLineOfSight(target))return;
  Vec3 origin=shooter.getEyePosition(),aim=predictAim(shooter,target,getRapidFireVelocity());
  int multishot=enchantmentLevel(bow,level,Enchantments.MULTISHOT);
  int shots=(shooter instanceof Husk remnant&&OathboundRemnantService.isRemnant(remnant))||OathkeeperStage3Service.isOathkeeperBossForVolley(shooter)?3:getRapidFireShotCount(multishot);
  for(int i=0;i<shots;i++){
   double spread=getMultishotFanYawOffset(i,shots);
   AbstractArrow arrow=createArrow(shooter,bow,level);
   arrow.setPos(origin.x,origin.y-0.1D,origin.z);
   arrow.setBaseDamage(2.5D);
   arrow.pickup=AbstractArrow.Pickup.CREATIVE_ONLY;
   applyCrossbowEnchantments(arrow,bow,level);
   Vec3 direction=rotateYaw(aim,spread);
   Projectile.spawnProjectileUsingShoot(arrow,level,new ItemStack(Items.ARROW),direction.x,direction.y,direction.z,getRapidFireVelocity(),getRapidFireInaccuracy());
   trackSkillArrow(arrow);
  }
 }
 private static void fireSkyfall(LivingEntity shooter,LivingEntity target,ServerLevel level,float scale){
  fireSkyfall(shooter,target,level,scale,null,false);
 }
 private static void fireSkyfall(LivingEntity shooter,LivingEntity target,ServerLevel level,float scale,Vec3 lockedTargetPos,boolean bossScatter){
  ItemStack arrows=new ItemStack(Items.ARROW);
  Vec3 center=lockedTargetPos==null?target.position():lockedTargetPos;
  int arrowCount=bossScatter?getBossSkyfallArrowCount():24;
  double scatterRadius=bossScatter?getSkyfallScatterRadius():10.0D;
  java.util.List<Vec3> landingPoints=new java.util.ArrayList<>();
  for(int i=0;i<arrowCount;i++){
   double x=center.x,z=center.z;
   if(bossScatter){
    double angle=Math.PI*2.0D*i/arrowCount;
    x=center.x+Math.cos(angle)*scatterRadius;
    z=center.z+Math.sin(angle)*scatterRadius;
   }else{
    for(int attempt=0;attempt<64;attempt++){
     double angle=level.getRandom().nextDouble()*Math.PI*2,radius=Math.sqrt(level.getRandom().nextDouble())*scatterRadius;
     double candidateX=center.x+Math.cos(angle)*radius,candidateZ=center.z+Math.sin(angle)*radius;
     boolean spaced=true;
     for(Vec3 previous:landingPoints){double dx=candidateX-previous.x,dz=candidateZ-previous.z;if(dx*dx+dz*dz<getSkyfallMinimumArrowSpacing()*getSkyfallMinimumArrowSpacing()){spaced=false;break;}}
     if(spaced){x=candidateX;z=candidateZ;break;}
    }
   }
   landingPoints.add(new Vec3(x,center.y,z));
   double y=center.y+(bossScatter?getBossSkyfallHeight():10.0D)+(bossScatter?0.0D:level.getRandom().nextDouble()*2.0D);
   AbstractArrow arrow=createArrow(shooter,shooter.getMainHandItem(),level);
   arrow.setPos(x,y,z);arrow.setBaseDamage(5.0D*scale);arrow.pickup=AbstractArrow.Pickup.CREATIVE_ONLY;
   applyCrossbowEnchantments(arrow,shooter.getMainHandItem(),level);
   Projectile.spawnProjectileUsingShoot(arrow,level,arrows,0.0D,-1.0D,0.0D,3.6F,0.0F);
   trackSkillArrow(arrow);
  }
  level.playSound(null,target.blockPosition(),SoundEvents.CROSSBOW_SHOOT,SoundSource.HOSTILE,1.0F,0.65F);
 }
 public static void renderBossSkyfallTelegraph(ServerLevel level,Vec3 center){
  renderBossSkyfallTelegraph(level,center,getSkyfallScatterRadius());
 }
 public static void renderBossRainArrowTelegraph(ServerLevel level,Vec3 center){
  renderBossSkyfallTelegraph(level,center,getBossRainArrowRadius());
 }
 private static void renderBossSkyfallTelegraph(ServerLevel level,Vec3 center,double radius){
  if(level==null||center==null)return;
  double y=center.y+0.08D;
  for(int i=0;i<32;i++){
   double angle=Math.PI*2.0D*i/32.0D,x=center.x+Math.cos(angle)*radius,z=center.z+Math.sin(angle)*radius;
   var particle=i%3==0?ParticleTypes.FLAME:i%3==1?ParticleTypes.SOUL_FIRE_FLAME:ParticleTypes.END_ROD;
   level.sendParticles(particle,x,y,z,1,0.0D,0.0D,0.0D,0.0D);
  }
 }
 private static void firePinning(LivingEntity shooter,LivingEntity target,ServerLevel level,float scale){
  ItemStack arrows=new ItemStack(Items.ARROW);AbstractArrow a=createArrow(shooter,shooter.getMainHandItem(),level);
  Vec3 origin=shooter.getEyePosition();double flight=Math.max(1.0D,shooter.distanceTo(target)/getPrecisionArrowVelocity());
  Vec3 aim=getPredictedTargetPoint(target,flight).subtract(origin).normalize();
  a.setPos(origin.x,origin.y-0.1D,origin.z);a.setBaseDamage(7.0D*scale);a.pickup=AbstractArrow.Pickup.CREATIVE_ONLY;
  if(shooter instanceof Husk boss&&OathboundRemnantService.isRemnant(boss))BOSS_PINNING_PROJECTILES.add(a.getUUID());else PINNING_PROJECTILES.add(a.getUUID());
  applyCrossbowEnchantments(a,shooter.getMainHandItem(),level);
  Projectile.spawnProjectileUsingShoot(a,level,arrows,aim.x,aim.y,aim.z,getPrecisionArrowVelocity(),getPrecisionArrowInaccuracy());
  trackSkillArrow(a);
  level.playSound(null,target.blockPosition(),SoundEvents.CROSSBOW_SHOOT,SoundSource.PLAYERS,1.2F,0.8F);
 }
 private static void onArrowDamage(LivingEntity target,DamageSource source,float base,float taken,boolean blocked){
  if(!(source.getDirectEntity() instanceof AbstractArrow arrow)||!(target.level() instanceof ServerLevel level))return;
  UUID arrowId=arrow.getUUID();boolean bossPinning=BOSS_PINNING_PROJECTILES.remove(arrowId);
  if(!bossPinning&&!PINNING_PROJECTILES.remove(arrowId))return;
  target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,40,3,false,true,true));
  target.hurtServer(level,target.damageSources().magic(),bossPinning?2.0F:4.5F);
 }
 public static void fireBossBasicRangedAttack(LivingEntity shooter,LivingEntity target,ServerLevel level,ItemStack crossbow){
  if(shooter==null||target==null||level==null||crossbow==null||crossbow.isEmpty()||target==shooter||!target.isAlive()||!hasBossLineOfSight(shooter,target))return;
  Vec3 origin=shooter.getEyePosition(),aim=predictAim(shooter,target,getPrecisionArrowVelocity());
  int shots=(shooter instanceof Husk remnant&&OathboundRemnantService.isRemnant(remnant))?3:getRapidFireShotCount(enchantmentLevel(crossbow,level,Enchantments.MULTISHOT));
  for(int i=0;i<shots;i++){
   double spread=getMultishotFanYawOffset(i,shots);
   AbstractArrow arrow=createArrow(shooter,crossbow,level);arrow.setPos(origin.x,origin.y-0.1D,origin.z);
   arrow.setBaseDamage(4.0D);arrow.pickup=AbstractArrow.Pickup.CREATIVE_ONLY;
   applyCrossbowEnchantments(arrow,crossbow,level);
   Vec3 direction=rotateYaw(aim,spread);
   Projectile.spawnProjectileUsingShoot(arrow,level,new ItemStack(Items.ARROW),direction.x,direction.y,direction.z,getPrecisionArrowVelocity(),0.0F);
   trackSkillArrow(arrow);
  }
  level.playSound(null,shooter.blockPosition(),SoundEvents.CROSSBOW_SHOOT,SoundSource.HOSTILE,0.9F,1.0F);
 }
 public static void fireBossSingleShot(Husk boss,LivingEntity target,ServerLevel level,ItemStack crossbow){
  fireBossBasicRangedAttack((LivingEntity)boss,target,level,crossbow);
 }
 public static void fireBossSingleShot(LivingEntity shooter,LivingEntity target,ServerLevel level,ItemStack crossbow){
  fireBossBasicRangedAttack(shooter,target,level,crossbow);
 }
 public static boolean startBossLightRapidFire(LivingEntity boss,LivingEntity target,ServerLevel level,ItemStack crossbow){
  if(boss==null||target==null||level==null||crossbow==null||crossbow.isEmpty()||target==boss||!target.isAlive())return false;
  if(OathkeeperStage3Service.isOathkeeperBossForVolley(boss)&&boss instanceof Mob mob&&!mob.getSensing().hasLineOfSight(target))return false;
  if(OathkeeperStage3Service.isOathkeeperBossForVolley(boss)&&(boss.distanceTo(target)<8.0D||boss.distanceTo(target)>32.0D))return false;
  if(OathvolleyEnchantment.getLevel(crossbow)<1)return false;
  long now=level.getGameTime();UUID id=boss.getUUID();
  boolean remnant=boss instanceof Husk husk&&OathboundRemnantService.isRemnant(husk);
  if(remnant&&(BOSS_RAPID_FIRE.containsKey(id)||!isRemnantRapidFireReady(now,REMNANT_RAPID_FIRE_COOLDOWN_UNTIL.getOrDefault(id,0L))))return false;
  BOSS_RAPID_FIRE.put(id,new BossRapidFireState(target.getUUID(),crossbow.copy(),Integer.MAX_VALUE,now+RAPID_FIRE_TICKS,now,true));
  return true;
 }
 public static boolean isBossRapidFireActive(LivingEntity boss){
  if(boss==null)return false;BossRapidFireState state=BOSS_RAPID_FIRE.get(boss.getUUID());return state!=null&&state.durationBased;
 }
 public static void fireBossVolley(Husk boss,ServerPlayer target,ServerLevel level,ItemStack crossbow){
  if(boss==null||target==null||level==null||crossbow==null||crossbow.isEmpty())return;long now=level.getGameTime();UUID id=boss.getUUID();
  if(now>=BOSS_SKYFALL.getOrDefault(id,0L)){BOSS_SKYFALL.put(id,now+SKYFALL_COOLDOWN_TICKS);fireSkyfall(boss,target,level,getRemnantSkyfallDamageMultiplier());return;}
  if(now>=BOSS_PINNING.getOrDefault(id,0L)){BOSS_PINNING.put(id,now+PINNING_COOLDOWN_TICKS);firePinning(boss,target,level,1.0F);return;}
  if(!BOSS_RAPID_FIRE.containsKey(id))BOSS_RAPID_FIRE.put(id,new BossRapidFireState(target.getUUID(),crossbow.copy(),getBossRapidFireShotCount(),Long.MAX_VALUE,now,false));
  tickBossRapidFire(boss,level,now);
 }
 public static void tickBossRapidFire(Husk boss,ServerLevel level,long now){tickBossRapidFire((LivingEntity)boss,level,now);}
 public static void tickBossRapidFire(LivingEntity boss,ServerLevel level,long now){
  if(boss==null||level==null)return;
  BossRapidFireState state=BOSS_RAPID_FIRE.get(boss.getUUID());
  if(state==null||now<state.nextShotTick)return;
  if(state.durationBased&&now>=state.endsAt){
   if(boss instanceof Husk remnant&&OathboundRemnantService.isRemnant(remnant))
    REMNANT_RAPID_FIRE_COOLDOWN_UNTIL.put(boss.getUUID(),now+getRemnantRapidFireCooldownTicks());
   BOSS_RAPID_FIRE.remove(boss.getUUID());return;
  }
  Entity entity=level.getEntity(state.targetId);
  if(!(entity instanceof LivingEntity target)||target==boss||!target.isAlive()){BOSS_RAPID_FIRE.remove(boss.getUUID());return;}
  if(state.durationBased&&OathkeeperStage3Service.isOathkeeperBossForVolley(boss)
      &&((boss instanceof Mob mob&&!mob.getSensing().hasLineOfSight(target))
      ||boss.distanceTo(target)<8.0D||boss.distanceTo(target)>32.0D)){BOSS_RAPID_FIRE.remove(boss.getUUID());return;}
  fireRapid(boss,target,level,state.crossbow);
  long interval=state.durationBased
      ?(OathkeeperStage3Service.isOathkeeperBossForVolley(boss)?getFallenOathkeeperRapidFireIntervalTicks():getRemnantRapidFireIntervalTicks())
      :getBossRapidFireIntervalTicks();
  state.nextShotTick=now+interval;
  level.playSound(null,boss.blockPosition(),SoundEvents.CROSSBOW_SHOOT,SoundSource.HOSTILE,0.8F,1.15F);
  if(!state.durationBased&&--state.remainingShots<=0)BOSS_RAPID_FIRE.remove(boss.getUUID());
 }
 public static void fireBossSkyfall(LivingEntity shooter,LivingEntity target,ServerLevel level){
  fireBossSkyfall(shooter,target,level,target==null?null:target.position());
 }
 public static void fireBossSkyfall(LivingEntity shooter,LivingEntity target,ServerLevel level,Vec3 lockedTargetPos){
  if(shooter==null||target==null||level==null||!target.isAlive()||!hasBossLineOfSight(shooter,target))return;
  fireSkyfall(shooter,target,level,getBossSkyfallDamageMultiplier(),lockedTargetPos,true);
 }
 public static void fireBossRainArrow(LivingEntity shooter,LivingEntity target,ServerLevel level,Vec3 lockedTargetPos){
  if(shooter==null||target==null||level==null||!target.isAlive()||!hasBossLineOfSight(shooter,target)||lockedTargetPos==null)return;
  Vec3 center=lockedTargetPos;ItemStack arrows=new ItemStack(Items.ARROW);
  for(int gx=-10;gx<=10;gx++)for(int gz=-10;gz<=10;gz++){
   double dx=gx*getBossRainArrowSpacing(),dz=gz*getBossRainArrowSpacing();
   if(dx*dx+dz*dz>getBossRainArrowRadius()*getBossRainArrowRadius()+1.0E-6D)continue;
   AbstractArrow arrow=createArrow(shooter,shooter.getMainHandItem(),level);
   arrow.setPos(center.x+dx,center.y+getBossSkyfallHeight(),center.z+dz);
   arrow.setBaseDamage(5.0D*getBossSkyfallDamageMultiplier());arrow.pickup=AbstractArrow.Pickup.CREATIVE_ONLY;
   applyCrossbowEnchantments(arrow,shooter.getMainHandItem(),level);
   Projectile.spawnProjectileUsingShoot(arrow,level,arrows,0.0D,-1.0D,0.0D,3.6F,0.0F);
   trackSkillArrow(arrow);
  }
  level.playSound(null,target.blockPosition(),SoundEvents.CROSSBOW_SHOOT,SoundSource.HOSTILE,1.0F,0.55F);
 }
 public static void fireBossPinningBolt(LivingEntity shooter,LivingEntity target,ServerLevel level){
  if(shooter==null||target==null||level==null||!target.isAlive()||!hasBossLineOfSight(shooter,target))return;
  firePinning(shooter,target,level,1.0F);
 }
 private static final class BossRapidFireState{private final UUID targetId;private final ItemStack crossbow;private int remainingShots;private final long endsAt;private long nextShotTick;private final boolean durationBased;private BossRapidFireState(UUID targetId,ItemStack crossbow,int remainingShots,long endsAt,long now,boolean durationBased){this.targetId=targetId;this.crossbow=crossbow;this.remainingShots=remainingShots;this.endsAt=endsAt;this.nextShotTick=now;this.durationBased=durationBased;}}
 private static void tickServer(MinecraftServer server){
  tickTrackedArrows();
  for(ServerPlayer p:server.getPlayerList().getPlayers()){
   UUID id=p.getUUID();long now=p.level().getGameTime();int level=OathvolleyEnchantment.getLevel(p.getMainHandItem());boolean visible=p.isAlive()&&p.getMainHandItem().is(Items.CROSSBOW)&&level>0;
   PlayerState s=PLAYERS.computeIfAbsent(id,ignored->new PlayerState(now));s.regenerate(now);
   if(visible&&s.rapidUntil>now&&now>=s.nextRapid){LivingEntity target=findTarget(p,(ServerLevel)p.level());if(target!=null&&s.charges>0){fireRapid(p,target,(ServerLevel)p.level());s.charges--;s.nextRapid=now+2L;}else s.nextRapid=now+2L;}
   if(visible){ServerPlayNetworking.send(p,new OathvolleyHudSyncPayload(true,level,s.charges,cooldown(s.skyfallUntil,now),cooldown(s.pinningUntil,now)));HUD_VISIBLE.put(id,true);}
   else if(HUD_VISIBLE.getOrDefault(id,false)){ServerPlayNetworking.send(p,new OathvolleyHudSyncPayload(false,0,0,0,0));HUD_VISIBLE.put(id,false);}
   if(!p.isAlive())PLAYERS.remove(id);
  }
 }
 private static int cooldown(long until,long now){return (int)Math.min(Integer.MAX_VALUE,Math.max(0L,until-now));}
 private static final class PlayerState{
  private int charges=MAX_CHARGES;private long nextRecharge,rapidUntil,nextRapid,skyfallUntil,pinningUntil;
  private PlayerState(long now){nextRecharge=now+CHARGE_REGEN_TICKS;}
  private void regenerate(long now){while(charges<MAX_CHARGES&&now>=nextRecharge){charges++;nextRecharge+=CHARGE_REGEN_TICKS;}if(charges>=MAX_CHARGES)nextRecharge=now+CHARGE_REGEN_TICKS;}
 }
}
