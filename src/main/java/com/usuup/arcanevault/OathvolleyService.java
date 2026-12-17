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
import net.minecraft.world.entity.LivingEntity;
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
public final class OathvolleyService {
 public static final int MAX_CHARGES=500,RAPID_FIRE_TICKS=100,CHARGE_REGEN_TICKS=20,SKYFALL_COOLDOWN_TICKS=400,PINNING_COOLDOWN_TICKS=240;
 private static final Set<UUID> PINNING_PROJECTILES=new HashSet<>();
 private static final Map<UUID,PlayerState> PLAYERS=new HashMap<>();
 private static final Map<UUID,Long> BOSS_SKYFALL=new HashMap<>(),BOSS_PINNING=new HashMap<>();
 private static final Map<UUID,Boolean> HUD_VISIBLE=new HashMap<>();
 private OathvolleyService(){}
 public static void register(){ServerTickEvents.END_SERVER_TICK.register(OathvolleyService::tickServer);ServerLivingEntityEvents.AFTER_DAMAGE.register(OathvolleyService::onArrowDamage);}
 public static void onDisconnect(ServerPlayer p){if(p!=null){UUID id=p.getUUID();PLAYERS.remove(id);HUD_VISIBLE.remove(id);}}
 public static void clearBoss(Husk boss){if(boss!=null){BOSS_SKYFALL.remove(boss.getUUID());BOSS_PINNING.remove(boss.getUUID());}}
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
  Vec3 center=target.getBoundingBox().getCenter();Vec3 lead=target.getDeltaMovement().scale(Math.max(0.0D,flightTicks)*0.22D);
  if(lead.lengthSqr()>2.25D)lead=lead.normalize().scale(1.5D);return center.add(lead);
 }
 public static float getRapidFireVelocity(){return 3.15F;}
 public static float getRapidFireInaccuracy(){return 0.25F;}
 public static int getRapidFireInterval(int quickChargeLevel){return Math.max(2,4-Math.max(0,quickChargeLevel));}
 public static int getRapidFireShotCount(int multishotLevel){return multishotLevel>0?3:1;}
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
 private static void fireRapid(ServerPlayer p,LivingEntity target,ServerLevel level){
  ItemStack bow=p.getMainHandItem();
  Vec3 origin=p.getEyePosition(),aim=predictAim(p,target,getRapidFireVelocity());
  int multishot=enchantmentLevel(bow,level,Enchantments.MULTISHOT);
  int shots=getRapidFireShotCount(multishot);
  for(int i=0;i<shots;i++){
   double spread=shots==1?0.0D:(i-1)*10.0D;
   AbstractArrow arrow=createArrow(p,bow,level);
   arrow.setPos(origin.x,origin.y-0.1D,origin.z);
   arrow.setBaseDamage(2.5D);
   arrow.pickup=AbstractArrow.Pickup.DISALLOWED;
   applyCrossbowEnchantments(arrow,bow,level);
   Vec3 direction=rotateYaw(aim,spread);
   Projectile.spawnProjectileUsingShoot(arrow,level,new ItemStack(Items.ARROW),direction.x,direction.y,direction.z,getRapidFireVelocity(),getRapidFireInaccuracy());
  }
 }
 private static void fireSkyfall(LivingEntity shooter,LivingEntity target,ServerLevel level,float scale){
  ItemStack arrows=new ItemStack(Items.ARROW);
  for(int i=0;i<12;i++){
   double angle=level.getRandom().nextDouble()*Math.PI*2,radius=Math.sqrt(level.getRandom().nextDouble())*10;
   double x=target.getX()+Math.cos(angle)*radius,z=target.getZ()+Math.sin(angle)*radius,y=target.getY()+10+level.getRandom().nextDouble()*2;
   AbstractArrow a=createArrow(shooter,shooter.getMainHandItem(),level);a.setPos(x,y,z);a.setBaseDamage(5.0D*scale);a.pickup=AbstractArrow.Pickup.DISALLOWED;
   Vec3 center=target.getBoundingBox().getCenter();Vec3 aim=center.subtract(x,y,z).normalize();
   Projectile.spawnProjectileUsingShoot(a,level,arrows,aim.x,aim.y,aim.z,3.6F,0.0F);
  }
  level.playSound(null,target.blockPosition(),SoundEvents.CROSSBOW_SHOOT,SoundSource.PLAYERS,1.0F,0.65F);
 }
 private static void firePinning(LivingEntity shooter,LivingEntity target,ServerLevel level,float scale){
  ItemStack arrows=new ItemStack(Items.ARROW);AbstractArrow a=createArrow(shooter,shooter.getMainHandItem(),level);
  Vec3 origin=shooter.getEyePosition();double flight=Math.max(1.0D,shooter.distanceTo(target)/getPrecisionArrowVelocity());
  Vec3 aim=getPredictedTargetPoint(target,flight).subtract(origin).normalize();
  a.setPos(origin.x,origin.y-0.1D,origin.z);a.setBaseDamage(7.0D*scale);a.pickup=AbstractArrow.Pickup.DISALLOWED;PINNING_PROJECTILES.add(a.getUUID());
  applyCrossbowEnchantments(a,shooter.getMainHandItem(),level);
  Projectile.spawnProjectileUsingShoot(a,level,arrows,aim.x,aim.y,aim.z,getPrecisionArrowVelocity(),getPrecisionArrowInaccuracy());
  level.playSound(null,target.blockPosition(),SoundEvents.CROSSBOW_SHOOT,SoundSource.PLAYERS,1.2F,0.8F);
 }
 private static void onArrowDamage(LivingEntity target,DamageSource source,float base,float taken,boolean blocked){
  if(!(source.getDirectEntity() instanceof AbstractArrow arrow)||!PINNING_PROJECTILES.remove(arrow.getUUID())||!(target.level() instanceof ServerLevel level))return;
  target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,40,3,false,true,true));
  target.hurtServer(level,target.damageSources().magic(),4.5F);
 }
 public static void fireBossVolley(Husk boss,ServerPlayer target,ServerLevel level,ItemStack crossbow){
  if(boss==null||target==null||level==null||crossbow==null||crossbow.isEmpty())return;long now=level.getGameTime();UUID id=boss.getUUID();
  if(now>=BOSS_SKYFALL.getOrDefault(id,0L)){BOSS_SKYFALL.put(id,now+SKYFALL_COOLDOWN_TICKS);fireSkyfall(boss,target,level,1.5F);return;}
  if(now>=BOSS_PINNING.getOrDefault(id,0L)){BOSS_PINNING.put(id,now+PINNING_COOLDOWN_TICKS);firePinning(boss,target,level,1.5F);return;}
  ItemStack arrows=new ItemStack(Items.ARROW);double flight=Math.max(1.0D,boss.distanceTo(target)/getPrecisionArrowVelocity());
  Vec3 aim=getPredictedTargetPoint(target,flight).subtract(boss.getEyePosition()).normalize();
  for(int i=-1;i<=1;i++){AbstractArrow a=createArrow(boss,crossbow,level);a.setBaseDamage(4.5D*1.5D);a.pickup=AbstractArrow.Pickup.DISALLOWED;PINNING_PROJECTILES.add(a.getUUID());Vec3 d=new Vec3(aim.x-aim.z*i*0.035D,aim.y,aim.z+aim.x*i*0.035D).normalize();Projectile.spawnProjectileUsingShoot(a,level,arrows,d.x,d.y,d.z,3.2F,0.0F);}
  level.playSound(null,boss.blockPosition(),SoundEvents.CROSSBOW_SHOOT,SoundSource.HOSTILE,1.2F,0.8F);
 }
 private static void tickServer(MinecraftServer server){
  for(ServerPlayer p:server.getPlayerList().getPlayers()){
   UUID id=p.getUUID();long now=p.level().getGameTime();int level=OathvolleyEnchantment.getLevel(p.getMainHandItem());boolean visible=p.isAlive()&&p.getMainHandItem().is(Items.CROSSBOW)&&level>0;
   PlayerState s=PLAYERS.computeIfAbsent(id,ignored->new PlayerState(now));s.regenerate(now);
   if(visible&&s.rapidUntil>now&&now>=s.nextRapid){LivingEntity target=findTarget(p,(ServerLevel)p.level());if(target!=null&&s.charges>0){fireRapid(p,target,(ServerLevel)p.level());s.charges--;s.nextRapid=now+getRapidFireInterval(enchantmentLevel(p.getMainHandItem(),(ServerLevel)p.level(),Enchantments.QUICK_CHARGE));}else s.nextRapid=now+getRapidFireInterval(enchantmentLevel(p.getMainHandItem(),(ServerLevel)p.level(),Enchantments.QUICK_CHARGE));}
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
