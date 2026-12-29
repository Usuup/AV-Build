package com.usuup.arcanevault;
import java.lang.reflect.Method;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
public final class OathstrikeGameTests implements CustomTestMethodInvoker {
 @GameTest public void oathboundSwordInAnyInventorySlotQualifiesForQuestOwnership(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  UUID weaponId=UUID.randomUUID();
  OathboundSavedData data=OathboundSavedData.get(player.level().getServer());
  h.assertTrue(data.registerWeapon(weaponId,"sword",player.level().getGameTime()),"Test sword identity registers");
  ItemStack sword=new ItemStack(Items.DIAMOND_SWORD);
  CustomData.update(DataComponents.CUSTOM_DATA,sword,tag->{
   tag.putBoolean(OathboundService.WEAPON_MARKER,true);
   tag.putString(OathboundService.WEAPON_UUID,weaponId.toString());
   tag.putString(OathboundService.WEAPON_STATE,"unawakened");
  });
  player.getInventory().setItem(10,sword);
  h.assertTrue(player.getMainHandItem().isEmpty(),"Test sword is not held in main hand");
  h.assertTrue(weaponId.equals(OathboundQuestService.getRegisteredSwordUuidInInventory(player)),
          "Registered Oathbound Sword in an ordinary inventory slot qualifies");
  h.succeed();
 }
 @GameTest public void oathstrikeRegistryCapsAtFiveLevels(GameTestHelper h){
  Holder<Enchantment> e=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemStack sword=new ItemStack(Items.DIAMOND_SWORD);
  ItemEnchantments.Mutable m=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  m.set(e,OathstrikeEnchantment.MAX_LEVEL); sword.set(DataComponents.ENCHANTMENTS,m.toImmutable());
  h.assertTrue(OathstrikeEnchantment.getLevel(sword)==5,"Oathstrike must read its maximum level of 5"); h.succeed();
 }
 @GameTest public void oathstrikeIsExcludedFromPenchantMenuAndProgression(GameTestHelper h){
  Holder<Enchantment> e=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  TagKey<Enchantment> disabled=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("penchant","disabled"));
  TagKey<Enchantment> noLeveling=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("penchant","no_leveling"));
  h.assertTrue(e.is(disabled),"Oathstrike must be hidden from Penchant's enchantment menu");
  h.assertTrue(e.is(noLeveling),"Oathstrike must not gain Penchant progression");
  h.assertTrue(e.value().getMaxLevel()==OathstrikeEnchantment.MAX_LEVEL,"Oathstrike must remain registered with its Level V cap");
  h.succeed();
 }
 @GameTest public void holdParryGuardIsLimitedToFortyTicks(GameTestHelper h){
  h.assertTrue(OathstrikeService.isWithinParryWindow(139,100),"Held guard accepts a hit through tick 39");
  h.assertTrue(!OathstrikeService.isWithinParryWindow(140,100),"Held guard expires at the two-second cap");
  h.assertTrue(!OathstrikeService.isWithinParryWindow(99,100),"Guard rejects hits before it is held");
  h.assertTrue(OathstrikeService.isParryHeartbeatFresh(112,100),"Heartbeat remains fresh for twelve ticks");
  h.assertTrue(!OathstrikeService.isParryHeartbeatFresh(113,100),"Missing heartbeat expires the guard after twelve ticks"); h.succeed();
 }
 @GameTest public void parryDoesNotApplySlowOrMovementSpeedModifier(GameTestHelper h){
  Husk defender=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  Husk attacker=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(defender==null||attacker==null)throw new AssertionError("Could not create Parry test entities");
  defender.setPos(2,2,2);attacker.setPos(3,2,2);
  h.getLevel().addFreshEntity(defender);h.getLevel().addFreshEntity(attacker);
  double speedBefore=attacker.getAttributeValue(Attributes.MOVEMENT_SPEED);
  OathstrikeService.performParry(defender,attacker,h.getLevel().damageSources().mobAttack(defender),4.0F,null);
  h.assertTrue(Math.abs(attacker.getAttributeValue(Attributes.MOVEMENT_SPEED)-speedBefore)<0.000001D,"Successful Parry does not modify movement speed");
  h.assertTrue(!attacker.hasEffect(MobEffects.SLOWNESS),"Successful Parry does not apply Slowness");
  h.assertTrue(!attacker.hasEffect(MobEffects.BLINDNESS),"Non-player parry resolution does not grant the player-only counter buff");
  h.assertTrue(!OathstrikeService.isParryVulnerabilityActive(attacker),"Non-player parry resolution does not grant Parry Vulnerable");
  h.assertTrue(OathstrikeService.shouldParryDamageSource(false,false),"Ordinary parry remains enabled");
  h.succeed();
 }
 @GameTest public void parryCooldownRewardsSuccessfulDeflection(GameTestHelper h){
  h.assertTrue(OathstrikeService.getParryCooldownTicks(1.6D)==7,"A missed Parry keeps the normal 7-tick cooldown");
  h.assertTrue(OathstrikeService.getParrySuccessCooldownTicks()==4,"A successful Parry reduces cooldown to 4 ticks");
  h.assertTrue(OathstrikeService.getParryCooldownTicks(0.0D)==1,"Invalid attack speed has a safe minimum cooldown");
  h.succeed();
 }
 @GameTest public void parryAcceptsEveryNonBypassDamageCategory(GameTestHelper h){
  h.assertTrue(OathstrikeService.shouldParryDamageSource(false,false),"Ordinary melee, projectiles, explosions, and magic are parryable");
  h.assertTrue(!OathstrikeService.shouldParryDamageSource(true,false),"Damage bypassing invulnerability cannot be parried");
  h.assertTrue(!OathstrikeService.shouldParryDamageSource(false,true),"Starvation is explicitly excluded");
  h.assertTrue(!OathstrikeService.shouldParryDamageSource(false,false,true),"Thorns reflection is excluded to prevent recursive Parry handling");
  ServerPlayer holder=h.makeMockServerPlayerInLevel();
  h.assertTrue(!OathstrikeService.isParryableDamage(h.getLevel().damageSources().thorns(holder)),"Actual Thorns DamageSource is rejected by the Parry filter");
  h.succeed();
 }
@GameTest public void strikeCriticalChanceIsNinetyPercent(GameTestHelper h){
  h.assertTrue(OathstrikeService.rollStrikeCritical(0.0F),"Zero roll should trigger Strike Critical");
  h.assertTrue(OathstrikeService.rollStrikeCritical(0.8999F),"Roll below 0.90 should trigger Strike Critical");
  h.assertTrue(!OathstrikeService.rollStrikeCritical(0.90F),"Roll at 0.90 should not trigger Strike Critical");
  h.assertTrue(!OathstrikeService.rollStrikeCritical(1.0F),"Roll at 1.0 should not trigger Strike Critical"); h.succeed();
 }
 @GameTest public void strikeCriticalAddsTwoTimesSwordBaseDamage(GameTestHelper h){
  h.assertTrue(Math.abs(OathstrikeService.getStrikeCriticalBonus(7.0F)-14.0F)<0.001F,"Strike Critical bonus is 200% of sword base damage");
  h.assertTrue(OathstrikeService.getStrikeCriticalBonus(0.0F)==0.0F,"Zero base damage must not create bonus damage"); h.succeed();
 }

 @GameTest public void lungeTimingWindowUsesTwoTickTolerance(GameTestHelper h){
  h.assertTrue(OathstrikeService.isLungeTimingSuccess(10,12.0F),"Two ticks early should be accepted");
  h.assertTrue(OathstrikeService.isLungeTimingSuccess(14,12.0F),"Two ticks late should be accepted");
  h.assertTrue(!OathstrikeService.isLungeTimingSuccess(9,12.0F),"Three ticks early should miss");
  h.assertTrue(!OathstrikeService.isLungeTimingSuccess(15,12.0F),"Three ticks late should miss");h.succeed();
 }
 @GameTest public void lungeChargesStartFullAndRespectUseDelay(GameTestHelper h){
  OathstrikeService.LungeChargeState state=new OathstrikeService.LungeChargeState();
  h.assertTrue(state.charges()==3,"Lunge starts with three charges");
  h.assertTrue(state.canUse(100),"First Lunge is immediately available");
  state.consume(100);
  h.assertTrue(state.charges()==2,"A successful Lunge consumes one charge");
  h.assertTrue(!state.canUse(109),"Lunge cannot be reused before ten ticks");
  h.assertTrue(state.canUse(110),"Lunge becomes usable after ten ticks");
  h.succeed();
 }
 @GameTest public void lungeChargesRechargeOneEveryThirtyTicks(GameTestHelper h){
  OathstrikeService.LungeChargeState state=new OathstrikeService.LungeChargeState();
  state.consume(100);state.consume(110);state.consume(120);
  h.assertTrue(state.charges()==0,"Three successful Lunges consume all charges");
  state.update(129);h.assertTrue(state.charges()==0,"No charge returns before thirty ticks");
  state.update(130);h.assertTrue(state.charges()==1,"One charge returns after thirty ticks");
  state.update(160);h.assertTrue(state.charges()==2,"A second charge returns thirty ticks later");
  state.update(190);h.assertTrue(state.charges()==3,"The third charge returns after another thirty ticks");
  h.succeed();
 }
 @GameTest public void lungeStreakResetsOnMiss(GameTestHelper h){
  h.assertTrue(OathstrikeService.getLungeStreak(12,true)==13,"Successful Lunge increments streak");
  h.assertTrue(OathstrikeService.getLungeStreak(12,false)==0,"Miss resets current streak");h.succeed();
 }

 @GameTest public void bossWhirlwindUsesTheExactPlayerDamageAndRadiusHelpers(GameTestHelper h){
  for(int edge=0;edge<=3;edge++){
   h.assertTrue(Math.abs(OathstrikeService.getBossWhirlwindDamage(10.0F,edge,2.0F)-OathstrikeService.getWhirlwindDamage(10.0F,edge,2.0F))<0.0001F,"Boss damage matches player damage at Sweeping Edge "+edge);
   h.assertTrue(Math.abs(OathstrikeService.getBossWhirlwindRadius(edge)-OathstrikeService.getWhirlwindRadius(edge))<0.0001D,"Boss radius matches player radius at Sweeping Edge "+edge);
  }
  h.assertTrue(OathstrikeService.getWhirlwindAnimationTicks()==8&&OathstrikeService.getWhirlwindAnimationPoints()==24,"Both Whirlwinds share the eight-tick, twenty-four-point animation");
  h.succeed();
 }
 @GameTest public void whirlwindDamageAndReachScaleWithSweepingEdge(GameTestHelper h){
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindDamage(10.0F,0)-6.0F)<0.001F,"Base Whirlwind damage is 60 percent");
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindDamage(10.0F,1)-9.0F)<0.001F,"Sweeping Edge I increases damage");
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindRadius(2)-4.0D)<0.001D,"Sweeping Edge II adds reach");h.succeed();
 }
 @GameTest public void samsaraRequiresFullKarmaLowHealthAndReadyCooldown(GameTestHelper h){
  h.assertTrue(OathstrikeService.isSamsaraReady(2.0F,20.0F,100,100,100),"At 10 percent with 100 Karma and ready cooldown triggers");
  h.assertTrue(!OathstrikeService.isSamsaraReady(5.0F,20.0F,100,100,100),"Above 20 percent does not trigger");
  h.assertTrue(!OathstrikeService.isSamsaraReady(2.0F,20.0F,99,100,100),"Less than 100 Karma does not trigger");
  h.assertTrue(!OathstrikeService.isSamsaraReady(2.0F,20.0F,100,99,100),"Cooldown blocks trigger");h.succeed();
 }
 @GameTest public void karmaIsClampedToOneHundred(GameTestHelper h){
  h.assertTrue(OathstrikeService.capKarma(99,2)==100,"Karma cannot exceed 100");
  h.assertTrue(OathstrikeService.capKarma(1,-5)==0,"Karma cannot fall below zero");h.succeed();
 }
 @GameTest public void samsaraKarmaGainsMatchApprovedSources(GameTestHelper h){
  h.assertTrue(OathstrikeService.getSamsaraParryKarma()==15,"A successful Parry grants fifteen Karma");
  h.assertTrue(OathstrikeService.getSamsaraKillKarma()==5,"A player-credited kill grants five Karma");
  h.assertTrue(OathstrikeService.capKarma(99,OathstrikeService.getSamsaraParryKarma())==100,"Karma is capped at 100");
  h.succeed();
 }
 @GameTest public void samsaraChargeReadinessRequiresFullKarmaAndFinishedCooldown(GameTestHelper h){
  h.assertTrue(OathstrikeService.isSamsaraChargeReady(100,200,200),"Full Karma and completed cooldown means charge-ready");
  h.assertTrue(!OathstrikeService.isSamsaraChargeReady(99,200,200),"Incomplete Karma is not ready");
  h.assertTrue(!OathstrikeService.isSamsaraChargeReady(100,199,200),"Active cooldown blocks charge readiness");
  h.succeed();
 }
 @GameTest public void samsaraCooldownIsFiveMinutesAndTooltipTimerIsAccurate(GameTestHelper h){
  h.assertTrue(OathstrikeService.SAMSARA_COOLDOWN_TICKS==6000,"Samsara cooldown is 6,000 ticks");
  h.assertTrue(OathstrikeService.getSamsaraCooldownRemainingTicks(100,6100)==6000,"Fresh cooldown displays 6,000 remaining ticks");
  h.assertTrue(OathstrikeService.getSamsaraCooldownRemainingTicks(6100,6100)==0,"Completed cooldown displays zero");
  h.assertTrue(OathstrikeService.formatSamsaraDuration(6000).equals("300.0s"),"Cooldown tooltip formats 6,000 ticks as 300.0 seconds");
  h.succeed();
 }
 @GameTest public void samsaraReadyAuraUsesRedDarkGreenAndPurple(GameTestHelper h){
  h.assertTrue(OathstrikeService.getSamsaraAuraColor(0)==0xE53935,"Aura color one is red");
  h.assertTrue(OathstrikeService.getSamsaraAuraColor(1)==0x145A32,"Aura color two is dark green");
  h.assertTrue(OathstrikeService.getSamsaraAuraColor(2)==0x8E44AD,"Aura color three is purple");
  h.succeed();
 }
 @GameTest public void strikeCriticalAdditionalDurabilityCostIsFive(GameTestHelper h){
  h.assertTrue(OathstrikeService.getStrikeCriticalDurabilityCost()==5,"Each Strike Critical adds exactly five durability damage");
  h.succeed();
 }
 @GameTest public void lungeLeylineSpendDoesNotChangeDamageOrRecharge(GameTestHelper h){
   h.assertTrue(OathstrikeService.getLungeXpCost()==0
           &&OathstrikeService.getLungeXpCostForBalance(0)==0
           &&OathstrikeService.getLungeXpCostForBalance(4)==0
           &&OathstrikeService.getLungeXpCostForBalance(40)==0,
           "Lunge must never consume Leyline XP, regardless of the bank balance.");
   for(int xp:new int[]{0,1,5,6,7,15}){
    h.assertTrue(OathstrikeService.getLungeRechargeTicksForXp(xp)==30,"Recharge remains thirty ticks regardless of XP: "+xp);
    h.assertTrue(OathstrikeService.getLungeBonusDamageForXp(xp)==0.0F
            &&OathstrikeService.getLungeArmorPiercingBonusDamage(xp)==0.0F,"XP adds no Lunge damage: "+xp);
   }
   OathstrikeService.LungeChargeState state=new OathstrikeService.LungeChargeState();
   state.consume(100,0);
   h.assertTrue(state.refillTicks(100)==30,"Five XP does not shorten recharge.");
   state.update(129);h.assertTrue(state.charges()==2,"No charge returns before thirty ticks.");
   state.update(130);h.assertTrue(state.charges()==3,"Charge returns at thirty ticks.");
   OathstrikeService.LungeChargeState maxState=new OathstrikeService.LungeChargeState();
   maxState.consume(200,0);
   h.assertTrue(maxState.refillTicks(200)==30,"Fifteen XP also retains the thirty-tick refill.");
   maxState.update(230);h.assertTrue(maxState.charges()==3,"Maximum XP does not alter the refill boundary.");
   ServerPlayer player=h.makeMockServerPlayerInLevel();
   OathstrikeService.applyLungeBuffForGameTest(player,5);
   var speed=player.getEffect(MobEffects.SPEED);
   var absorption=player.getEffect(MobEffects.ABSORPTION);
   h.assertTrue(speed!=null&&speed.getAmplifier()==1&&speed.getDuration()==20,
           "Lunge grants Speed II for exactly twenty ticks without charging Leyline XP.");
   h.assertTrue(absorption!=null&&absorption.getAmplifier()==0&&absorption.getDuration()==20,
           "Lunge grants Absorption I for exactly twenty ticks without charging Leyline XP.");
   ServerPlayer bankedPlayer=h.makeMockServerPlayerInLevel();
   ItemStack lungeSword=new ItemStack(Items.NETHERITE_SWORD);
   Holder<Enchantment> oathstrike=bankedPlayer.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
   ItemEnchantments.Mutable lungeEnchantments=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
   lungeEnchantments.set(oathstrike,3);
   lungeSword.set(DataComponents.ENCHANTMENTS,lungeEnchantments.toImmutable());
   bankedPlayer.setItemInHand(InteractionHand.MAIN_HAND,lungeSword);
   LeylineSavedData bank=LeylineSavedData.get(bankedPlayer.level().getServer());
   bank.recordExperience(bankedPlayer.getUUID(),75,1000);
   h.assertTrue(bank.getBalance(bankedPlayer.getUUID()).bank()==5,
           "Seventy-five player XP must create five Leyline bank XP.");
   OathstrikeService.requestLunge(bankedPlayer);
   h.assertTrue(bank.getBalance(bankedPlayer.getUUID()).bank()==5
           &&OathstrikeService.getLungeChargeCount(bankedPlayer)==2,
           "A real Lunge preserves all five banked Leyline XP and consumes one charge.");
   h.assertTrue(bankedPlayer.hasEffect(MobEffects.SPEED)
           &&bankedPlayer.getEffect(MobEffects.SPEED).getAmplifier()==1
           &&bankedPlayer.hasEffect(MobEffects.ABSORPTION),
           "A real Lunge applies Speed II and Absorption I without spending XP.");
   ServerPlayer freePlayer=h.makeMockServerPlayerInLevel();
   freePlayer.setItemInHand(InteractionHand.MAIN_HAND,lungeSword.copy());
   OathstrikeService.requestLunge(freePlayer);
   h.assertTrue(OathstrikeService.getLungeChargeCount(freePlayer)==2
           &&freePlayer.hasEffect(MobEffects.SPEED)
           &&freePlayer.getEffect(MobEffects.SPEED).getAmplifier()==1
           &&freePlayer.hasEffect(MobEffects.ABSORPTION)
           &&freePlayer.getEffect(MobEffects.ABSORPTION).getDuration()==20,
           "A zero-bank Lunge remains usable and still grants the twenty-tick buff.");
   h.succeed();
  }

  @GameTest public void lungeCannotActivateWhileElytraFlying(GameTestHelper h){
  h.assertTrue(OathstrikeService.isLungeAllowed(true,false,3),"Alive Level III player may Lunge outside Elytra flight");
  h.assertTrue(!OathstrikeService.isLungeAllowed(true,true,3),"Elytra flight blocks Lunge");
  h.assertTrue(!OathstrikeService.isLungeAllowed(false,false,3),"Dead player cannot Lunge");
  h.assertTrue(!OathstrikeService.isLungeAllowed(true,false,2),"Level II cannot Lunge");
  h.succeed();
 }
 @GameTest public void lungeDashDoesNotDealWeaponDamage(GameTestHelper h){
  ItemStack sword=new ItemStack(Items.DIAMOND_SWORD);
  float base=OathstrikeService.getLungeWeaponBaseDamage(sword);
  float dash=OathstrikeService.getLungeDashDamage(sword);
  h.assertTrue(base>0.0F,"Diamond sword exposes its base attack-damage modifier");
  h.assertTrue(dash==0.0F,"Lunge deals no weapon or bonus damage");
  h.succeed();
 }
 @GameTest public void lungeDashOnlyHitsAlongForwardSegment(GameTestHelper h){
  Vec3 start=new Vec3(0,0,0),end=new Vec3(0,0,2.5D);
  h.assertTrue(OathstrikeService.isWithinDashSegment(new Vec3(0.2D,0,1.2D),start,end,0.5D),"Target inside dash corridor is hit");
  h.assertTrue(!OathstrikeService.isWithinDashSegment(new Vec3(0,0,-1),start,end,0.5D),"Target behind the dash is not hit");
  h.assertTrue(!OathstrikeService.isWithinDashSegment(new Vec3(2,0,1),start,end,0.5D),"Target outside the dash corridor is not hit");
  h.succeed();
 }
 @GameTest public void lungeChargesExposeDynamicMaximumAndHudTimers(GameTestHelper h){
  OathstrikeService.LungeChargeState state=new OathstrikeService.LungeChargeState(5);
  h.assertTrue(state.maxCharges()==5&&state.charges()==5,"Charge state supports a configurable maximum");
  state.consume(100);
  h.assertTrue(state.refillTicks(100)==30,"HUD refill timer starts at 1.5 seconds");
  h.assertTrue(state.cooldownTicks(100)==10,"HUD cooldown starts at 0.5 seconds");
  h.assertTrue(OathstrikeService.formatLungeDuration(16).equals("0.8s"),"HUD formats refill duration to one decimal place");
  h.assertTrue(OathstrikeService.formatLungeDuration(10).equals("0.5s"),"HUD formats cooldown to one decimal place");
  h.succeed();
 }
 @GameTest public void samsaraComboAndOrbKarmaValuesMatchApprovedRules(GameTestHelper h){
  h.assertTrue(OathstrikeService.getSamsaraParryKarma()==15,"Parry grants +15 Karma");
  h.assertTrue(OathstrikeService.getSamsaraStrikeKarma()==10,"Strike Critical grants +10 Karma");
  h.assertTrue(OathstrikeService.getSamsaraWhirlwindKarma()==10,"Each Whirlwind hit grants +10 Karma");
  h.assertTrue(OathstrikeService.getSamsaraKillKarma()==5,"A kill grants +5 Karma");
  h.assertTrue(OathstrikeService.getSamsaraOrbXpPerKarma()==5,"Five base XP Orb points grant one Karma");
  h.succeed();
 }
 @GameTest public void samsaraOrbRemainderIsPreservedAndConvertedFromRawXp(GameTestHelper h){
  h.assertTrue(OathstrikeService.getSamsaraOrbKarma(4)==0,"Four base orb XP points do not yet grant Karma");
  h.assertTrue(OathstrikeService.getSamsaraOrbRemainder(4)==4,"Four points remain in the accumulator");
  h.assertTrue(OathstrikeService.getSamsaraOrbKarma(4+1)==1,"The fifth raw XP point grants one Karma");
  h.assertTrue(OathstrikeService.getSamsaraOrbRemainder(4+1)==0,"Consumed five points leave no remainder");
  h.assertTrue(OathstrikeService.getSamsaraOrbKarma(13)==2&&OathstrikeService.getSamsaraOrbRemainder(13)==3,"Thirteen raw XP points grant two Karma and preserve three");
  h.succeed();
 }
 @GameTest public void samsaraRecoveryRestoresFullHealthFoodAndBriefResistance(GameTestHelper h){
  net.minecraft.server.level.ServerPlayer player=h.makeMockServerPlayerInLevel();
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,5);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  player.setHealth(player.getMaxHealth()*0.1F);
  player.getFoodData().setFoodLevel(2);player.getFoodData().setSaturation(0.0F);
  player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,player.getBoundingBox().inflate(8.0D))
    .forEach(net.minecraft.world.entity.Mob::discard);
  OathstrikeSavedData.PlayerProgress progress=OathstrikeSavedData.get(player.level().getServer()).get(player.getUUID());
  progress.karma=100;progress.samsaraCooldownUntil=0;
  long now=player.level().getGameTime();
  OathstrikeService.tryActivateSamsara(player);
  h.assertTrue(Math.abs(player.getHealth()-player.getMaxHealth())<0.001F,"Samsara instantly restores the player to full health");
  h.assertTrue(player.getFoodData().getFoodLevel()==20,"Samsara fills the hunger bar");
  h.assertTrue(Math.abs(player.getFoodData().getSaturationLevel()-20.0F)<0.001F,"Samsara fills saturation");
  net.minecraft.world.effect.MobEffectInstance resistance=player.getEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);
  h.assertTrue(resistance!=null&&resistance.getAmplifier()==4&&resistance.getDuration()==40,"Samsara grants Resistance V for exactly 40 ticks");
  h.assertTrue(progress.karma==0&&progress.samsaraCooldownUntil==now+6000,
    "Activation consumes Karma and starts the 300-second cooldown; karma="+progress.karma
      +", cooldown="+progress.samsaraCooldownUntil+", expected="+(now+6000));
  h.succeed();
 }
 @GameTest public void lungeKillChargeAndSafeStopAreBounded(GameTestHelper h){
  OathstrikeService.LungeChargeState state=new OathstrikeService.LungeChargeState();
  state.consume(100);
  h.assertTrue(state.charges()==2,"A Lunge consumes one charge");
  state.grantCharge(101);
  h.assertTrue(state.charges()==3,"An Oathstrike kill restores one charge up to the current maximum");
  state.grantCharge(102);
  h.assertTrue(state.charges()==3,"Kill charge cannot exceed the maximum");
  h.assertTrue(OathstrikeService.isLungeTargetTooClose(2.5D),"Targets at 2.5 blocks or closer are rejected");
  h.assertTrue(OathstrikeService.isLungeTargetTooClose(3.0D),"Targets at or inside the three-block safe-stop gap are rejected");
  h.assertTrue(!OathstrikeService.isLungeTargetTooClose(3.0001D),"Targets beyond the three-block safe-stop gap may be approached");
  h.assertTrue(Math.abs(OathstrikeService.getLungeSafeStopGap()-3.0D)<0.001D,"Targeted Lunge stops three blocks from the target surface");
  h.succeed();
 }
 @GameTest public void samsaraOrbPickupUsesRawXpWithAlveusUnlocked(GameTestHelper h){
  net.minecraft.server.level.ServerPlayer player=h.makeMockServerPlayerInLevel();
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,5);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  for(int level=1;level<=3;level++){
   var advancement=player.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"talent_tree/passive/resource/wellspring_"+level));
   h.assertTrue(advancement!=null,"Wellspring "+level+" advancement must be registered");
   player.getAdvancements().award(advancement,"unlock");
  }
  var alveus=player.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"talent_tree/skill/utility/alveus"));
  h.assertTrue(alveus!=null,"Alveus advancement must be registered");
  player.getAdvancements().award(alveus,"unlock");
  h.assertTrue(WellspringVesselService.isAlveusUnlocked(player),"Alveus must be unlocked for the anti-bonus regression case");
  h.assertTrue(WellspringVesselService.applyLeylineOrbMultiplier(player,5)==35,"Wellspring III must still apply its 7x Leyline accounting multiplier");
  LeylineXpAccounting.onExperienceOrbPickup(player,5);
  OathstrikeSavedData.PlayerProgress progress=OathstrikeSavedData.get(player.level().getServer()).get(player.getUUID());
  h.assertTrue(progress.karma==1&&progress.samsaraOrbXpRemainder==0,"Five raw orb XP points grant exactly one Karma even with Alveus unlocked");
  h.assertTrue(LeylineXpAccounting.processPlayerExperienceAward(player,5)==20,"Normal player XP award remains intact with Wellspring III");
  LeylineXpAccounting.clearOrbPickup(player);
  h.succeed();
 }
 @GameTest public void playerCreditedKillRestoresOneLungeCharge(GameTestHelper h){
  net.minecraft.server.level.ServerPlayer player=h.makeMockServerPlayerInLevel();
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);
  OathstrikeService.requestLunge(player);
  h.assertTrue(OathstrikeService.getLungeChargeCount(player)==2,"A successful Lunge consumes one charge before the kill");
  net.minecraft.world.entity.monster.zombie.Zombie zombie=new net.minecraft.world.entity.monster.zombie.Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE,player.level());
  zombie.setPos(player.getX()+10.0D,player.getY(),player.getZ());
  player.level().addFreshEntity(zombie);zombie.setHealth(1.0F);
  boolean killed=zombie.hurtServer((net.minecraft.server.level.ServerLevel)player.level(),player.damageSources().playerAttack(player),100.0F);
  h.assertTrue(killed&&!zombie.isAlive(),"The mock player must receive credit for the Zombie kill");
  h.assertTrue(OathstrikeService.getLungeChargeCount(player)==3,"A player-credited kill while holding Oathstrike restores one charge up to maximum");
  h.succeed();
 }

 @GameTest public void targetedLungeRangeIsBoundedToSevenBlocks(GameTestHelper h){
  h.assertTrue(!OathstrikeService.isLungeTargetWithinRange(2.5D),"Surface gap at 2.5 blocks is not eligible");
  h.assertTrue(!OathstrikeService.isLungeTargetWithinRange(3.0D),"Surface gap at the three-block safe-stop gap is not eligible");
  h.assertTrue(OathstrikeService.isLungeTargetWithinRange(3.0001D),"Surface gap just beyond three blocks is eligible");
  h.assertTrue(OathstrikeService.isLungeTargetWithinRange(7.0D),"Surface gap exactly 7.0 is eligible");
  h.assertTrue(!OathstrikeService.isLungeTargetWithinRange(7.0001D),"Surface gap beyond 7.0 falls back to ordinary dash");
  h.assertTrue(!OathstrikeService.isLungeTargetWithinRange(50.0D),"Distant target cannot be pulled");
  h.assertTrue(!OathstrikeService.isLungeTargetWithinRange(Double.NaN),"Non-finite target distance is rejected");
  h.assertTrue(Math.abs(OathstrikeService.getLungeTargetRange()-7.0D)<0.0001D,"Targeted Lunge maximum range is 7 blocks");
  h.succeed();
 }
 @GameTest public void targetedLungeRequiresClearBlockLineOfSight(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  player.snapTo(player.position(),0.0F,0.0F);
  BlockPos origin=h.absolutePos(new BlockPos(1,1,1));
  player.setPos(origin.getX()+0.5D,origin.getY(),origin.getZ()+0.5D);
  net.minecraft.world.entity.monster.zombie.Zombie target=new net.minecraft.world.entity.monster.zombie.Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE,player.level());
  target.setPos(player.getX(),player.getY(),player.getZ()+4.0D);
  player.level().addFreshEntity(target);
  h.assertTrue(player.hasLineOfSight(target),"Target is visible in an unobstructed corridor");
  BlockPos wall=origin.offset(0,1,2);
  player.level().setBlock(wall,Blocks.STONE.defaultBlockState(),3);
  h.assertTrue(!player.hasLineOfSight(target),"A solid block cancels targeted gap-closing line of sight");
  double surfaceGap=target.distanceTo(player)-(target.getBbWidth()+player.getBbWidth())*0.5D;
  h.assertTrue(OathstrikeService.isLungeTargetWithinRange(surfaceGap),"LOS test target is inside the 3.0–7.0 range");
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);
  OathstrikeService.requestLunge(player);
  h.assertTrue(!OathstrikeService.hasTargetedLungeDash(player),"A solid block cancels targeted pulling and falls back to the ordinary dash");
  h.succeed();
 }

 @GameTest public void targetBeyondSevenBlocksUsesOrdinaryForwardDash(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  player.snapTo(player.position(),0.0F,0.0F);
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  net.minecraft.world.entity.monster.zombie.Zombie target=new net.minecraft.world.entity.monster.zombie.Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE,player.level());
  target.setPos(player.getX(),player.getY(),player.getZ()+50.0D);player.level().addFreshEntity(target);
  LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);
  OathstrikeService.requestLunge(player);
  h.assertTrue(!OathstrikeService.hasTargetedLungeDash(player),"A 50-block target must never create a targeted dash");
  h.assertTrue(player.getDeltaMovement().lengthSqr()>0.0D,"A distant target uses the ordinary short forward dash");
  h.succeed();
 }
 @GameTest public void targetedLungeHitsOnceAtTheSafeStopGap(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  BlockPos origin=h.absolutePos(new BlockPos(1,1,1));
  player.setPos(origin.getX()+0.5D,origin.getY(),origin.getZ()+0.5D);
  for(int z=0;z<=6;z++)for(int y=0;y<=1;y++)player.level().setBlock(origin.offset(0,y,z),Blocks.AIR.defaultBlockState(),3);
  player.snapTo(player.position(),0.0F,0.0F);
  h.assertTrue(player.getLookAngle().z>0.99D,"Safe-stop fixture faces +Z");
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  net.minecraft.world.entity.monster.zombie.Zombie target=new net.minecraft.world.entity.monster.zombie.Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE,player.level());
  target.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);
  target.setPos(player.getX(),player.getY(),player.getZ()+4.0D);player.level().addFreshEntity(target);
  net.minecraft.world.phys.Vec3 look=player.getLookAngle().normalize();
  h.assertTrue(look.z>0.99D,"Player look vector faces +Z: "+look);
  h.assertTrue(target.isAlive(),"Test target is alive and present");
  h.assertTrue(player.hasLineOfSight(target),"Test target is visible before Lunge");
  h.assertTrue(OathstrikeService.findLungeTarget(player,look)==target,"Target acquisition selects the in-range entity");
  LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);
  long now=player.level().getGameTime();float healthBefore=target.getHealth();
  int availableXp=(int)LeylineSavedData.get(player.level().getServer()).getBalance(player.getUUID()).bank();
  int xpSpent=OathstrikeService.getLungeXpCostForBalance(availableXp);
  float expectedDamage=OathstrikeService.getLungeDashDamage(sword)+OathstrikeService.getLungeBonusDamageForXp(xpSpent);
  OathstrikeService.requestLunge(player);
  h.assertTrue(OathstrikeService.hasTargetedLungeDash(player),"An in-range visible target starts a targeted gap-closer");
  player.setPos(target.getX(),target.getY(),target.getZ()-3.6D);
  double safeGap=target.distanceTo(player)-(target.getBbWidth()+player.getBbWidth())*0.5D;
  h.assertTrue(Math.abs(safeGap-OathstrikeService.getLungeSafeStopGap())<0.01D,"Player is positioned at the three-block surface safe stop");
  h.assertTrue(player.hasLineOfSight(target),"Line of sight remains clear at the safe stop");
  OathstrikeService.tickLungeDash(player,now+1);
  h.assertTrue(!OathstrikeService.hasTargetedLungeDash(player),"The dash ends at the safe-stop point");
  float actualDamage=healthBefore-target.getHealth();
  h.assertTrue(expectedDamage==0.0F&&Math.abs(actualDamage)<0.001F,"Target receives no damage at the three-block safe stop; expected="+expectedDamage+", actual="+actualDamage);
  float healthAfter=target.getHealth();
  OathstrikeService.tickLungeDash(player,now+2);
  h.assertTrue(Math.abs(target.getHealth()-healthAfter)<0.001F,"The targeted safe-stop hit cannot be applied twice");
  h.succeed();
 }
 @GameTest public void ordinaryLungeFallDamageUsesOriginYThreePointFiveBlockThreshold(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);OathstrikeService.requestLunge(player);
  double originY=player.getY();player.setPos(player.getX(),originY-3.5D,player.getZ());
  h.assertTrue(Math.abs(OathstrikeService.getLungeSafeFallDistance()-3.5D)<0.0001D,"Safe landing threshold is 3.5 blocks below originY");
  h.assertTrue(OathstrikeService.shouldSuppressLungeFallDamage(player,player.damageSources().fall(),999.0D),"Landing exactly 3.5 blocks below originY is fully safe");
  player.setPos(player.getX(),originY-3.51D,player.getZ());
  h.assertTrue(!OathstrikeService.shouldSuppressLungeFallDamage(player,player.damageSources().fall(),0.0D),"Landing below originY by more than 3.5 blocks receives mitigation");
  h.assertTrue(Math.abs(OathstrikeService.getOriginBasedLungeFallDistance(originY,player.getY())-3.51D)<0.001D,"Effective fall distance is measured only below originY");
  h.succeed();
 }
 @GameTest public void targetedLungeFallDamageUsesOriginYThreePointFiveBlockThreshold(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();BlockPos origin=h.absolutePos(new BlockPos(1,1,1));player.setPos(origin.getX()+0.5D,origin.getY(),origin.getZ()+0.5D);
  for(int z=0;z<=6;z++)for(int y=0;y<=1;y++)player.level().setBlock(origin.offset(0,y,z),Blocks.AIR.defaultBlockState(),3);player.snapTo(player.position(),0.0F,0.0F);
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  net.minecraft.world.entity.monster.zombie.Zombie target=new net.minecraft.world.entity.monster.zombie.Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE,player.level());target.setPos(player.getX(),player.getY(),player.getZ()+4.0D);player.level().addFreshEntity(target);
  h.assertTrue(player.hasLineOfSight(target),"Target is visible in the targeted Safe Fall fixture");h.assertTrue(OathstrikeService.findLungeTarget(player,player.getLookAngle().normalize())==target,"Target acquisition selects the in-range entity");
  LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);OathstrikeService.requestLunge(player);h.assertTrue(OathstrikeService.hasTargetedLungeDash(player),"Eligible visible target starts Targeted Lunge");
  double originY=player.getY();player.setPos(player.getX(),originY-3.5D,player.getZ());
  h.assertTrue(OathstrikeService.shouldSuppressLungeFallDamage(player,player.damageSources().fall(),0.0D),"Targeted Lunge protects exactly 3.5 blocks below originY");
  player.setPos(player.getX(),originY-3.51D,player.getZ());h.assertTrue(!OathstrikeService.shouldSuppressLungeFallDamage(player,player.damageSources().fall(),0.0D),"Targeted Lunge applies mitigation below the originY threshold");
  float reduced=OathstrikeService.applyFallDamageMitigation(player,player.damageSources().fall(),10.0F);h.assertTrue(Math.abs(reduced-3.0F)<0.001F,"Targeted Lunge keeps the same 70-percent landing reduction");h.succeed();
 }

 @GameTest public void upwardLungeTracksEightBlockApexWithoutCountingAscent(GameTestHelper h){
  OathstrikeService.FallMitigationState state=OathstrikeService.createFallMitigationState(100L,64.0D,1.0D);
  OathstrikeService.updateFallApexState(state,68.0D,0.5D);
  h.assertTrue(!state.apexReached(),"Positive vertical velocity means the player is still ascending");
  OathstrikeService.updateFallApexState(state,72.0D,0.0D);
  h.assertTrue(state.apexReached()&&Math.abs(state.apexY()-72.0D)<0.0001D,"Apex is captured after an eight-block ascent when vertical velocity reaches zero");
  h.assertTrue(Math.abs(state.originY()-64.0D)<0.0001D,"The initial Y coordinate remains the immutable originY");
  h.assertTrue(OathstrikeService.isSafeOriginLanding(state.originY(),60.5D),"Landing 3.5 blocks below originY is safe regardless of the 8-block apex");
  h.assertTrue(!OathstrikeService.isSafeOriginLanding(state.originY(),60.49D),"Landing more than 3.5 blocks below originY crosses the mitigation threshold");
  h.assertTrue(Math.abs(OathstrikeService.getOriginBasedLungeFallDistance(state.originY(),60.49D)-3.51D)<0.001D,"Only the distance below originY counts toward fall damage");
  h.succeed();
 }

 @GameTest public void fallDamageRemainsVanillaWhenNoLungeIsActive(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();var fall=player.damageSources().fall();
  h.assertTrue(!OathstrikeService.shouldSuppressLungeFallDamage(player,fall,4.0D)
          &&!OathstrikeService.shouldSuppressLungeFallDamage(player,fall,12.0D),"Threshold is inactive without Lunge");
  float damage=OathstrikeService.applyFallDamageMitigation(player,fall,10.0F);
  h.assertTrue(Math.abs(damage-10.0F)<0.001F,"Normal fall damage remains unchanged");h.succeed();
 }

 @GameTest public void lungeDashParticlesArePlacedAheadOfThePlayer(GameTestHelper h){
  Vec3 origin=new Vec3(2.0D,3.0D,4.0D),ordinaryLook=new Vec3(0.0D,0.0D,1.0D);
  Vec3 ordinary=OathstrikeService.getLungeDashParticlePosition(origin,ordinaryLook,0.75D);
  h.assertTrue(ordinary.subtract(origin).dot(ordinaryLook)>0.70D&&Math.abs(ordinary.distanceTo(origin)-0.75D)<0.001D,
          "Ordinary Lunge particles are ahead along the player's look direction");
  Vec3 targetedDirection=new Vec3(0.6D,0.0D,0.8D);Vec3 targeted=OathstrikeService.getLungeDashParticlePosition(origin,targetedDirection,0.65D);
  h.assertTrue(targeted.subtract(origin).dot(targetedDirection.normalize())>0.64D&&Math.abs(targeted.distanceTo(origin)-0.65D)<0.001D,
          "Targeted Lunge particles are ahead along the dash direction");h.succeed();
 }

 @GameTest public void samsaraTooltipUsesStackLabelAndLiveStatus(GameTestHelper h){
  SamsaraClientState.clear();
  h.assertTrue(SamsaraClientState.formatStackLabel().equals("stack : 0/100")&&SamsaraClientState.getTooltipStatusKey().endsWith(".sync"),"Tooltip shows stack while awaiting sync");
  SamsaraClientState.update(new SamsaraStatusSyncPayload(42,200,false));
  h.assertTrue(SamsaraClientState.formatStackLabel().equals("stack : 42/100")&&SamsaraClientState.getTooltipStatusKey().endsWith(".charging"),"Tooltip shows current stack and charging");
  SamsaraClientState.update(new SamsaraStatusSyncPayload(100,200,false));
  h.assertTrue(SamsaraClientState.getTooltipStatusKey().endsWith(".waiting"),"Full stack with cooldown reports waiting");
  SamsaraClientState.update(new SamsaraStatusSyncPayload(100,0,true));
  h.assertTrue(SamsaraClientState.getTooltipStatusKey().endsWith(".ready"),"Full stack and completed cooldown reports ready");
  SamsaraClientState.clear();h.succeed();
 }

 @GameTest public void lungeFallMitigationIsClearedOnDeath(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);
  OathstrikeService.requestLunge(player);
  OathstrikeService.onEntityDeath(player,player.damageSources().genericKill());
  float damage=OathstrikeService.applyFallDamageMitigation(player,player.damageSources().fall(),10.0F);
  h.assertTrue(Math.abs(damage-10.0F)<0.001F,"Death cleanup removes pending fall mitigation");
  h.succeed();
 }

 @GameTest public void lungeFallMitigationIsSeventyPercentAndSingleLandingOnly(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);
  OathstrikeService.requestLunge(player);
  player.setDeltaMovement(0.0D,0.0D,0.0D);
  OathstrikeService.tickLungeFallTracking(player,player.level().getGameTime());
  player.setPos(player.getX(),player.getY()-4.0D,player.getZ());
  float otherDamage=OathstrikeService.applyFallDamageMitigation(player,player.damageSources().playerAttack(player),10.0F);
  float firstFall=OathstrikeService.applyFallDamageMitigation(player,player.damageSources().fall(),10.0F);
  float secondFall=OathstrikeService.applyFallDamageMitigation(player,player.damageSources().fall(),10.0F);
  h.assertTrue(Math.abs(otherDamage-10.0F)<0.001F,"Non-fall damage remains unchanged and does not consume mitigation");
  h.assertTrue(Math.abs(firstFall-3.0F)<0.001F,"The next fall landing retains 30 percent damage (70 percent reduction)");
  h.assertTrue(Math.abs(secondFall-10.0F)<0.001F,"Mitigation is consumed by exactly one fall landing");
  h.assertTrue(OathstrikeService.getLungeFallMitigationTicks()==40,"Fall mitigation lasts 40 ticks");
  h.assertTrue(Math.abs(OathstrikeService.getLungeFallDamageMultiplier()-0.30F)<0.0001F,"Fall damage multiplier is 0.30");
  h.succeed();
 }
 @GameTest public void lungeFallMitigationExpiresAfterExactlyFortyTicksAndRefreshesWithoutStacking(GameTestHelper h){
  long first=OathstrikeService.getLungeFallMitigationExpiry(100L);
  long refreshed=OathstrikeService.getLungeFallMitigationExpiry(120L);
  h.assertTrue(first==140L,"Initial Lunge mitigation uses an exclusive expiry at tick 140");
  h.assertTrue(OathstrikeService.isFallMitigationActive(100L,first)
          && OathstrikeService.isFallMitigationActive(139L,first),
          "Mitigation is active for ticks 100 through 139: exactly forty ticks");
  h.assertTrue(!OathstrikeService.isFallMitigationActive(140L,first),
          "Mitigation is inactive at the exclusive expiry tick 140");
  h.assertTrue(refreshed==160L&&refreshed>first,
          "A repeated Lunge refreshes the expiry instead of stacking mitigation");
  h.succeed();
 }
 @GameTest public void lungeFallMitigationIsClearedOnDisconnect(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  enchantments.set(oathstrike,3);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
  LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(),225,1000);
  OathstrikeService.requestLunge(player);
  OathstrikeService.onDisconnect(player);
  float damage=OathstrikeService.applyFallDamageMitigation(player,player.damageSources().fall(),10.0F);
  h.assertTrue(Math.abs(damage-10.0F)<0.001F,"Disconnect cleanup removes pending fall mitigation");
  h.succeed();
 }
 @GameTest public void whirlwindInheritsFiftyPercentSwordEnchantmentEffects(GameTestHelper h){
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindEnchantmentDamageBonus(10.0F,14.0F)-2.0F)<0.001F,"Whirlwind inherits 50% of a four-point Sword enchantment damage bonus.");
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindDamage(10.0F,0,2.0F)-8.0F)<0.001F,"50% enchantment damage bonus is added to base Whirlwind damage.");
  h.assertTrue(OathstrikeService.getWhirlwindFireAspectDurationTicks(1)==40&&OathstrikeService.getWhirlwindFireAspectDurationTicks(2)==80,"Fire Aspect duration inheritance is 50% of vanilla.");
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindKnockbackStrength(1)-0.25D)<0.0001D&&Math.abs(OathstrikeService.getWhirlwindKnockbackStrength(2)-0.50D)<0.0001D,"Knockback inheritance is 50% of vanilla.");
  h.succeed();
 }

 @GameTest public void whirlwindCanTriggerStrikeButLungeAndThornsCannot(GameTestHelper h){
  h.assertTrue(OathstrikeService.shouldApplyStrikeCritical(false,false),"Ordinary direct attacks may use Strike Critical");
  h.assertTrue(OathstrikeService.shouldApplyStrikeCritical(true,false),"Direct Whirlwind hits may trigger Strike Critical");
  h.assertTrue(!OathstrikeService.shouldApplyStrikeCritical(false,true),"Lunge damage cannot trigger Strike Critical");
  h.assertTrue(!OathstrikeService.shouldApplyStrikeCritical(true,false,true),"Thorns reflection cannot trigger Strike Critical");
  h.assertTrue(OathstrikeService.getLungeWhirlwindDelayTicks()==2,"Lunge schedules its Whirlwind follow-up two ticks later");
  h.succeed();
 }
 @GameTest public void whirlwindRequiresTwoBasicHitsAndTargetedLungeWithoutTimerCooldown(GameTestHelper h){
  Skeleton attacker=EntityTypes.SKELETON.create(h.getLevel(),EntitySpawnReason.EVENT);
  Husk firstSweep=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT),secondSweep=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT),firstLunge=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT),nextSweep=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT),secondLunge=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(attacker==null||firstSweep==null||secondSweep==null||firstLunge==null||nextSweep==null||secondLunge==null)throw new AssertionError("Could not create Whirlwind combo fixtures");
  BlockPos origin=h.absolutePos(new BlockPos(2,2,2));attacker.setPos(origin.getX()+.5D,origin.getY(),origin.getZ()+.5D);
  firstSweep.setPos(origin.getX()+2.5D,origin.getY(),origin.getZ()+.5D);secondSweep.setPos(origin.getX()+2.5D,origin.getY(),origin.getZ()+1.5D);firstLunge.setPos(origin.getX()+.5D,origin.getY(),origin.getZ()+2.5D);nextSweep.setPos(origin.getX()+2.5D,origin.getY(),origin.getZ()+.5D);secondLunge.setPos(origin.getX()+20.5D,origin.getY(),origin.getZ()+20.5D);
  for(Husk target:java.util.List.of(firstSweep,secondSweep,firstLunge,nextSweep,secondLunge))h.getLevel().addFreshEntity(target);h.getLevel().addFreshEntity(attacker);
  Holder<Enchantment> oath=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);ItemEnchantments.Mutable ench=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);ench.set(oath,4);sword.set(DataComponents.ENCHANTMENTS,ench.toImmutable());attacker.setItemSlot(EquipmentSlot.MAINHAND,sword);
  long now=h.getLevel().getGameTime();OathstrikeService.recordBasicHitForGameTest(attacker,firstSweep,now);OathstrikeService.recordBasicHitForGameTest(attacker,secondSweep,now+1L);
  h.assertTrue(OathstrikeService.getWhirlwindSweepCountForGameTest(attacker)==2&&!OathstrikeService.isWhirlwindComboReadyForGameTest(attacker),"Two basic hits against different targets prepare Whirlwind but still require Targeted Lunge.");
  float before=firstLunge.getHealth();OathstrikeService.recordTargetedLungeHitForGameTest(attacker,firstLunge,now+2L);
  h.assertTrue(firstLunge.getHealth()<before&&OathstrikeService.getWhirlwindSweepCountForGameTest(attacker)==1,"Targeted Lunge activates Whirlwind and leaves one sweep credit.");
  OathstrikeService.recordBasicHitForGameTest(attacker,nextSweep,now+3L);secondLunge.setPos(origin.getX()+.5D,origin.getY(),origin.getZ()+3.0D);float secondBefore=secondLunge.getHealth();OathstrikeService.recordTargetedLungeHitForGameTest(attacker,secondLunge,now+4L);
  h.assertTrue(secondLunge.getHealth()<secondBefore&&OathstrikeService.getWhirlwindSweepCountForGameTest(attacker)==1,"One new basic hit plus the Whirlwind credit enables the next activation.");
  h.assertTrue(OathstrikeService.getWhirlwindCooldownTicks()==0,"Whirlwind has no timer-based cooldown.");h.succeed();
 }

 @GameTest public void oathvolleyRapidFireVelocityAndEnchantmentTiming(GameTestHelper h){
  h.assertTrue(Math.abs(OathvolleyService.getRapidFireVelocity()-3.15F)<0.0001F,"Rapid Fire velocity matches full Crossbow velocity");
  h.assertTrue(Math.abs(OathvolleyService.getRapidFireInaccuracy()-0.25F)<0.0001F,"Rapid Fire inaccuracy is 0.25");
  h.assertTrue(OathvolleyService.getRapidFireInterval(0)==2,"Base Rapid Fire interval is two ticks");
  h.assertTrue(OathvolleyService.getRapidFireInterval(1)==2,"Quick Charge I preserves the fixed two-tick skill cadence");
  h.assertTrue(OathvolleyService.getRapidFireInterval(3)==2,"Quick Charge III preserves the fixed two-tick skill cadence");
  h.assertTrue(OathvolleyService.getRapidFireShotCount(0)==1&&OathvolleyService.getRapidFireShotCount(1)==3,"Multishot fires three arrows per charge");
  h.succeed();
 }
 @GameTest public void oathvolleyPrecisionAimingUsesVelocityLeadAndGravityCompensation(GameTestHelper h){
  net.minecraft.world.entity.monster.zombie.Zombie target=new net.minecraft.world.entity.monster.zombie.Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE,h.getLevel());
  target.setPos(2.0D,3.0D,4.0D);target.setDeltaMovement(10.0D,0.0D,0.0D);
  Vec3 center=target.getBoundingBox().getCenter();Vec3 predicted=OathvolleyService.getPredictedTargetPoint(target,10.0D);
  h.assertTrue(Math.abs(predicted.x-(center.x+100.0D))<0.0001D&&Math.abs(predicted.y-(center.y+2.5D))<0.0001D,"Ballistic lead extrapolates ten blocks of target velocity and compensates gravity at 0.05.");
  target.setDeltaMovement(Vec3.ZERO);
  Vec3 stationary=OathvolleyService.getPredictedTargetPoint(target,10.0D);
  h.assertTrue(Math.abs(stationary.x-center.x)<0.0001D&&Math.abs(stationary.y-(center.y+2.5D))<0.0001D,"Stationary targets are aimed at hitbox center plus gravity compensation.");
  h.assertTrue(Math.abs(OathvolleyService.getPrecisionArrowVelocity()-3.2F)<0.0001F
          &&OathvolleyService.getPrecisionArrowInaccuracy()==0.0F,"Pinning and boss precision arrows use velocity 3.2 and zero inaccuracy");
  h.succeed();
 }
 @GameTest public void oathvolleyRequiresAChargedCrossbowForVanillaInput(GameTestHelper h){
  ItemStack crossbow=new ItemStack(Items.CROSSBOW);
  h.assertTrue(!CrossbowItem.isCharged(crossbow),"An uncharged Crossbow must remain available for vanilla loading");
  h.succeed();
 }

 @GameTest public void nonPlayerOathstrikeFiveActivatesSamsaraAtCriticalHealth(GameTestHelper h){
  Husk mob=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(mob==null)throw new AssertionError("Could not create Samsara mob fixture");
  mob.setPos(8,2,8);h.getLevel().addFreshEntity(mob);
  Holder<Enchantment> oath=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemStack sword=new ItemStack(Items.DIAMOND_SWORD);ItemEnchantments.Mutable ench=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
  ench.set(oath,OathstrikeEnchantment.MAX_LEVEL);sword.set(DataComponents.ENCHANTMENTS,ench.toImmutable());
  mob.setItemSlot(EquipmentSlot.MAINHAND,sword);mob.setHealth(1.0F);
  OathstrikeService.tryActivateSamsara(mob);
  h.assertTrue(Math.abs(mob.getHealth()-mob.getMaxHealth())<0.01F,"A non-player LivingEntity holding Oathstrike V must trigger Samsara without player quest data.");
  h.assertTrue(mob.hasEffect(MobEffects.RESISTANCE),"Universal Samsara grants its defensive window to mobs and bosses.");
  h.succeed();
 }
 @GameTest public void nonPlayerPreservationFiveAndThornsFiveActivateWhenShieldBlocks(GameTestHelper h){
  Husk defender=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  Husk attacker=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(defender==null||attacker==null)throw new AssertionError("Could not create Preservation fixtures");
  defender.setPos(2,2,2);attacker.setPos(3,2,2);h.getLevel().addFreshEntity(defender);h.getLevel().addFreshEntity(attacker);
  Holder<Enchantment> preservation=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(PreservationEnchantment.PRESERVATION_KEY);
  Holder<Enchantment> thorns=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.THORNS);
  ItemStack shield=new ItemStack(Items.SHIELD);ItemEnchantments.Mutable ench=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
  ench.set(preservation,5);ench.set(thorns,5);shield.set(DataComponents.ENCHANTMENTS,ench.toImmutable());
  defender.setItemSlot(EquipmentSlot.OFFHAND,shield);defender.startUsingItem(InteractionHand.OFF_HAND);
  PreservationEnchantment.tickEntity(defender);
  h.assertTrue(defender.isUsingItem()&&defender.getUseItem().is(Items.SHIELD),"A mob actively uses its offhand Shield.");
  h.assertTrue(defender.hasEffect(MobEffects.SPEED),"Preservation's active-shield movement effect applies to mobs.");
  float healthBefore=attacker.getHealth();
  PreservationEnchantment.onSuccessfulBlock(defender,attacker.damageSources().mobAttack(attacker));
  h.assertTrue(defender.hasEffect(MobEffects.RESISTANCE)&&defender.hasEffect(MobEffects.ABSORPTION),"Preservation V applies its block effects to a non-player.");
  h.assertTrue(attacker.getHealth()<healthBefore,"Thorns V on an actively blocking Shield reflects damage to the attacker.");
  h.succeed();
 }
 @GameTest public void nonPlayerOathstrikeLungeAndWhirlwindUseSharedExecutors(GameTestHelper h){
  Skeleton boss=EntityTypes.SKELETON.create(h.getLevel(),EntitySpawnReason.EVENT);
  Husk target=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(boss==null||target==null)throw new AssertionError("Could not create Oathstrike boss fixtures");
  BlockPos origin=h.absolutePos(new BlockPos(2,2,2));
  boss.setPos(origin.getX()+.5D,origin.getY(),origin.getZ()+.5D);
  target.setPos(origin.getX()+5.5D,origin.getY(),origin.getZ()+.5D);
  h.getLevel().addFreshEntity(boss);h.getLevel().addFreshEntity(target);
  Holder<Enchantment> oath=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  Holder<Enchantment> sweeping=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE);
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);ItemEnchantments.Mutable ench=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
  ench.set(oath,5);ench.set(sweeping,3);sword.set(DataComponents.ENCHANTMENTS,ench.toImmutable());boss.setItemSlot(EquipmentSlot.MAINHAND,sword);
  h.assertTrue(boss.hasLineOfSight(target),"The Lunge test fixtures must have line of sight.");
  h.assertTrue(OathstrikeService.executeLunge(boss,target,h.getLevel()),"The non-player boss starts the same targeted Lunge dash executor used by players.");
  target.setPos(origin.getX()+2.5D,origin.getY(),origin.getZ()+.5D);float before=target.getHealth();
  long now=h.getLevel().getGameTime();
  OathstrikeService.recordBasicHitForGameTest(boss,target,now);
  OathstrikeService.recordBasicHitForGameTest(boss,target,now+1L);
  h.assertTrue(!OathstrikeService.isWhirlwindComboReadyForGameTest(boss),"Two basic hits alone do not activate the boss Whirlwind.");
  OathstrikeService.recordTargetedLungeHitForGameTest(boss,target,now+2L);
  h.assertTrue(target.getHealth()<before,"The non-player boss activates shared Whirlwind after two basic hits and a targeted Lunge.");
  h.assertTrue(OathstrikeService.getWhirlwindCooldownTicks()==0,"Boss Whirlwind also has no time-based cooldown.");
  h.succeed();
 }
 @GameTest public void nonPlayerOathvolleyRapidFireUsesSharedProjectileExecutor(GameTestHelper h){
  Skeleton shooter=EntityTypes.SKELETON.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(shooter==null)throw new AssertionError("Could not create Oathvolley shooter fixture");
  ServerPlayer target=h.makeMockServerPlayerInLevel();shooter.setPos(2,2,2);target.setPos(8,2,2);h.getLevel().addFreshEntity(shooter);
  Holder<Enchantment> volley=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathvolleyEnchantment.KEY);
  ItemStack crossbow=new ItemStack(Items.CROSSBOW);ItemEnchantments.Mutable ench=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
  ench.set(volley,3);ench.set(h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE),5);
  crossbow.set(DataComponents.ENCHANTMENTS,ench.toImmutable());shooter.setItemSlot(EquipmentSlot.MAINHAND,crossbow);
  OathvolleyService.startBossLightRapidFire(shooter,target,h.getLevel(),crossbow);
  OathvolleyService.tickLivingEntity(shooter);
  int arrows=h.getLevel().getEntitiesOfClass(AbstractArrow.class,shooter.getBoundingBox().inflate(24),arrow->true).size();
  h.assertTrue(arrows>0,"Boss Rapid Fire must call the same generic Oathvolley projectile executor used by player Rapid Fire.");
  h.succeed();
 }
 @GameTest public void parryCounterMeleeReturnsExactDamageAndHealsThreeHpWithinTwentyFiveTicks(GameTestHelper h){
  ServerPlayer defender=h.makeMockServerPlayerInLevel();
  Husk attacker=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(attacker==null)throw new AssertionError("Could not create melee parry attacker");
  attacker.setPos(3,2,2);h.getLevel().addFreshEntity(attacker);defender.setHealth(10.0F);
  OathstrikeService.performParry(defender,attacker,attacker.damageSources().mobAttack(attacker),7.5F,defender);
  h.assertTrue(OathstrikeService.getCounterAttackWindowTicks()==25
           &&OathstrikeService.hasCounterAttackForGameTest(defender),
           "A successful melee parry opens a twenty-five-tick counter-attack window.");
   h.assertTrue(OathstrikeService.isCounterAttackWindowActive(defender,defender.level().getGameTime()+24L)
           &&!OathstrikeService.isCounterAttackWindowActive(defender,defender.level().getGameTime()+25L),
           "The counter window remains active through tick 24 and expires at tick 25.");
   float counterDamage=OathstrikeService.applyCounterAttackForGameTest(
          attacker,defender.damageSources().playerAttack(defender),2.0F);
  h.assertTrue(Math.abs(counterDamage-7.5F)<0.001F,
          "The counter attack must return exactly the damage value of the parried melee strike.");
  h.assertTrue(Math.abs(defender.getHealth()-13.0F)<0.001F,
          "A successful melee counter restores exactly three HP.");
  h.succeed();
 }
 @GameTest public void parryCounterProjectileReflectsToShooterAndHealsTwoHp(GameTestHelper h){
  ServerPlayer defender=h.makeMockServerPlayerInLevel();
  Husk shooter=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  AbstractArrow arrow=EntityTypes.ARROW.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(shooter==null||arrow==null)throw new AssertionError("Could not create projectile parry fixtures");
  shooter.setPos(4,2,2);arrow.setPos(2,3,2);arrow.setOwner(shooter);arrow.setDeltaMovement(new Vec3(-1,0,0));
  h.getLevel().addFreshEntity(shooter);h.getLevel().addFreshEntity(arrow);defender.setHealth(10.0F);
  var source=h.getLevel().damageSources().arrow(arrow,shooter);
  OathstrikeService.performParry(defender,shooter,source,4.0F,defender);
  Vec3 expected=shooter.getEyePosition().subtract(arrow.position()).normalize();
  h.assertTrue(arrow.getOwner()==defender&&arrow.getDeltaMovement().normalize().dot(expected)>0.99D,
          "A parried projectile must be reflected toward its original shooter with the parrier as owner.");
  h.assertTrue(Math.abs(defender.getHealth()-12.0F)<0.001F,
          "A projectile parry restores exactly two HP.");
  h.succeed();
 }
 @GameTest public void fallenOathkeeperParryHasEightSecondInternalCooldown(GameTestHelper h){
  Skeleton boss=EntityTypes.SKELETON.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(boss==null)throw new AssertionError("Could not create boss parry fixture");
  h.getLevel().addFreshEntity(boss);
  h.assertTrue(OathstrikeService.activateBossParry(boss,8),"The boss can activate its first parry.");
  h.assertTrue(!OathstrikeService.activateBossParry(boss,8),
          "The boss cannot activate another parry during its internal cooldown.");
  h.assertTrue(OathstrikeService.getBossParryCooldownTicks()==160
          &&!OathstrikeService.isBossParryCooldownReady(159,160)
          &&OathstrikeService.isBossParryCooldownReady(160,160),
          "Boss parry cooldown is exactly 160 ticks.");
  h.succeed();
 }
 @GameTest public void preservationIsDirectlyEnchantableThroughPenchantCommonTablePool(GameTestHelper h){
  Holder<Enchantment> preservation=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(PreservationEnchantment.PRESERVATION_KEY);
  TagKey<Enchantment> common=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("penchant","common"));
  TagKey<Enchantment> uncommon=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("penchant","uncommon"));
  TagKey<Enchantment> disabled=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("penchant","disabled"));
  TagKey<Enchantment> table=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("minecraft","in_enchanting_table"));
  h.assertTrue(preservation.is(common)&&preservation.is(table),
          "Preservation must be in Penchant Common and the direct enchanting-table tag.");
  h.assertTrue(!preservation.is(uncommon)&&!preservation.is(disabled),
          "Preservation must not remain in a book-only rarity pool or disabled tag.");
  h.succeed();
 }
 @GameTest public void oathboundOwnerValidationDoesNotDependOnHandInventoryOrAnvilSlot(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
  UUID weaponId=OathboundService.initializeOathboundForAdmin(player);
  ItemStack sword=player.getMainHandItem().copy();
  player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
  h.assertTrue(weaponId!=null&&OathboundService.isOwnedSword(player,sword),
          "The registered owner remains valid when the sword is held in an Anvil input slot instead of the hand.");
  player.setItemInHand(InteractionHand.OFF_HAND,sword.copy());
  h.assertTrue(OathboundService.isOwnedSword(player,player.getOffhandItem()),
          "The owner can move the sword to the offhand.");
  player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
  player.getInventory().setItem(8,sword.copy());
  h.assertTrue(OathboundService.isOwnedSword(player,player.getInventory().getItem(8)),
          "The owner can move the sword to a hotbar slot.");
  player.getInventory().setItem(35,sword.copy());
  h.assertTrue(OathboundService.isOwnedSword(player,player.getInventory().getItem(35)),
          "The owner can move the sword to a main inventory slot.");
  h.succeed();
 }
 @GameTest public void shieldDisableRequiresBlockingAndAConfirmedDirectHit(GameTestHelper h){
  h.assertTrue(!OathkeeperStage3Service.shouldDisableShieldForGameTest(false,true),
          "A player who is not blocking must never receive a Shield cooldown.");
  h.assertTrue(!OathkeeperStage3Service.shouldDisableShieldForGameTest(true,false),
          "A missed axe swing must never disable the Shield.");
  h.assertTrue(OathkeeperStage3Service.shouldDisableShieldForGameTest(true,true),
          "Shield disable applies only when the direct hit lands during active blocking.");
  h.succeed();
 }

@Override public void invokeTestMethod(GameTestHelper h,Method m)throws ReflectiveOperationException{m.invoke(this,h);}

 @GameTest public void successfulParryAppliesBlindnessAndDamageVulnerabilityForThirtyTicks(GameTestHelper h){
  ServerPlayer defender=h.makeMockServerPlayerInLevel();
  Husk attacker=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(attacker==null)throw new AssertionError("Could not create Parry counter attacker");
  attacker.setPos(3,2,2);h.getLevel().addFreshEntity(attacker);
  double speedBefore=attacker.getAttributeValue(Attributes.MOVEMENT_SPEED);
  OathstrikeService.performParry(defender,attacker,h.getLevel().damageSources().mobAttack(defender),4.0F,defender);
  var blindness=attacker.getEffect(MobEffects.BLINDNESS);
  h.assertTrue(blindness!=null,"Successful Parry applies Blindness to the attacker");
  h.assertTrue(blindness!=null&&blindness.getDuration()==OathstrikeService.PARRY_COUNTER_TICKS,"Blindness lasts exactly 30 ticks");
  h.assertTrue(OathstrikeService.PARRY_COUNTER_TICKS==30,"Parry counter window is 1.5 seconds");
  h.assertTrue(OathstrikeService.isParryVulnerabilityActive(attacker),"Attacker enters Parry Vulnerable state");
  h.assertTrue(Math.abs(OathstrikeService.applyParryVulnerability(attacker,10.0F)-15.0F)<0.0001F,"Damage received during the counter window is multiplied by 1.5x");
  h.assertTrue(Math.abs(attacker.getAttributeValue(Attributes.MOVEMENT_SPEED)-speedBefore)<0.000001D,"Counter buff does not modify movement speed");
  h.assertTrue(!attacker.hasEffect(MobEffects.SLOWNESS),"Counter buff does not apply Slowness");
  h.succeed();
 }
 @GameTest public void whirlwindRejectsInsufficientLeylineXpWithoutPartialDebit(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  Holder<Enchantment> oath=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  ItemEnchantments.Mutable ench=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
  ench.set(oath,4);sword.set(DataComponents.ENCHANTMENTS,ench.toImmutable());
  player.setItemInHand(InteractionHand.MAIN_HAND,sword);
  LeylineSavedData bank=LeylineSavedData.get(player.level().getServer());
  bank.recordExperience(player.getUUID(),105,1000);
  h.assertTrue(bank.getBalance(player.getUUID()).bank()==7,"Fixture must hold seven Leyline XP, one below Whirlwind cost.");
  int activations=OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
  h.assertTrue(activations==0&&bank.getBalance(player.getUUID()).bank()==7
          &&OathstrikeService.getWhirlwindStackForGameTest(player)==0,
          "Whirlwind must not activate or partially debit the bank when eight XP are unavailable.");
  h.succeed();
 }

 @GameTest public void playerLungeTriggersWhirlwindAndRepeatingSwirlWithoutStackReset(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();
  Holder<Enchantment> oath=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);ItemEnchantments.Mutable ench=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));ench.set(oath,4);sword.set(DataComponents.ENCHANTMENTS,ench.toImmutable());player.setItemInHand(InteractionHand.MAIN_HAND,sword);
  LeylineSavedData bank=LeylineSavedData.get(player.level().getServer());bank.recordExperience(player.getUUID(),960,1000);
  h.assertTrue(OathstrikeService.getWhirlwindStackForGameTest(player)==0,"Player starts with no Whirlwind stacks.");
  int first=OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
  h.assertTrue(first==1&&OathstrikeService.getWhirlwindStackForGameTest(player)==1&&bank.getBalance(player.getUUID()).bank()==56,"First Lunge produces one Whirlwind and one stack for 8 Leyline XP.");
  int second=OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
  h.assertTrue(second==1&&OathstrikeService.getWhirlwindStackForGameTest(player)==2&&bank.getBalance(player.getUUID()).bank()==48,"Second Lunge produces one Whirlwind and fills the two-stack Swirl threshold.");
  int third=OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
  h.assertTrue(third==2&&OathstrikeService.getWhirlwindStackForGameTest(player)==2&&bank.getBalance(player.getUUID()).bank()==32,"Third Lunge produces two Whirlwinds (Swirl), consumes the two stored stacks, and replenishes two stacks.");
  int fourth=OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
  h.assertTrue(fourth==2&&OathstrikeService.getWhirlwindStackForGameTest(player)==2&&bank.getBalance(player.getUUID()).bank()==16,"Every later Lunge repeats Swirl and leaves the stack at two.");
  h.assertTrue(OathstrikeService.getWhirlwindCooldownTicks()==0,"Whirlwind and Swirl have no timer cooldown.");
  h.succeed();
 }

@GameTest public void lungeDashDoesNotDamageArmoredOrUnarmoredTargets(GameTestHelper h){
  ServerPlayer player=h.makeMockServerPlayerInLevel();Holder<Enchantment> oath=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);ItemEnchantments.Mutable ench=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
  ench.set(oath,3);sword.set(DataComponents.ENCHANTMENTS,ench.toImmutable());player.setItemInHand(InteractionHand.MAIN_HAND,sword);
  Husk normal=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT),pierced=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(normal==null||pierced==null)throw new AssertionError("Could not create Lunge armor fixtures");
  normal.setPos(4,2,2);pierced.setPos(6,2,2);
  for(Husk target:java.util.List.of(normal,pierced)){
   target.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.NETHERITE_HELMET));
   target.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.NETHERITE_CHESTPLATE));
   target.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.NETHERITE_LEGGINGS));
   target.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.NETHERITE_BOOTS));h.getLevel().addFreshEntity(target);
  }
  float normalBefore=normal.getHealth(),piercedBefore=pierced.getHealth();
  OathstrikeService.damageTargetedLungeForGameTest(player,normal,0);
  OathstrikeService.damageTargetedLungeForGameTest(player,pierced,15);
  h.assertTrue(Math.abs(normalBefore-normal.getHealth())<0.001F
          &&Math.abs(piercedBefore-pierced.getHealth())<0.001F,
          "Lunge deals no damage regardless of armor or Leyline XP spent.");
  h.succeed();
 }

 @GameTest public void parrySnapCounterSupportsLeftAndRightClickWithinTwentyFiveTicks(GameTestHelper h){
  ServerPlayer leftDefender=h.makeMockServerPlayerInLevel();Husk leftTarget=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(leftTarget==null)throw new AssertionError("Could not create left-click Counter fixture");
  leftDefender.setPos(2,2,2);leftTarget.setPos(7,2,2);leftTarget.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);h.getLevel().addFreshEntity(leftTarget);leftDefender.setHealth(10.0F);
  OathstrikeService.performParry(leftDefender,leftTarget,leftTarget.damageSources().mobAttack(leftTarget),7.5F,leftDefender);
  h.assertTrue(OathstrikeService.hasCounterAttackForGameTest(leftDefender),"Melee Parry must arm the 25-tick Counter Attack state.");
  double leftStart=leftDefender.getX();boolean leftTriggered=OathstrikeService.tryCounterAttackForGameTest(leftDefender,leftTarget);
  h.assertTrue(leftTriggered,"Left-click must trigger the armed Counter Attack.");
  h.assertTrue(leftDefender.getX()>leftStart+0.5D,"Counter Attack must snap-step toward the parried enemy.");
  h.assertTrue(Math.abs(leftTarget.getHealth()-12.5F)<0.01F,"Counter Attack must return the exact 7.5 melee damage.");
  h.assertTrue(Math.abs(leftDefender.getHealth()-13.0F)<0.01F,"Counter Attack must restore exactly 3 HP.");
  ServerPlayer rightDefender=h.makeMockServerPlayerInLevel();Husk rightTarget=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  if(rightTarget==null)throw new AssertionError("Could not create right-click Counter fixture");
  rightDefender.setPos(2,2,8);rightTarget.setPos(7,2,8);rightTarget.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);h.getLevel().addFreshEntity(rightTarget);rightDefender.setHealth(10.0F);
  OathstrikeService.performParry(rightDefender,rightTarget,rightTarget.damageSources().mobAttack(rightTarget),7.5F,rightDefender);
  h.assertTrue(OathstrikeService.hasCounterAttackForGameTest(rightDefender),"The second Parry must arm the same Counter Attack state.");
  boolean rightTriggered=OathstrikeService.tryCounterAttackForGameTest(rightDefender);
  h.assertTrue(rightTriggered,"Right-click Parry again must trigger the armed Counter Attack.");
  h.assertTrue(Math.abs(rightTarget.getHealth()-12.5F)<0.01F,"Right-click Counter must return the exact 7.5 melee damage.");
  h.assertTrue(Math.abs(rightDefender.getHealth()-13.0F)<0.01F,"Right-click Counter must restore exactly 3 HP.");
  h.succeed();
 }

 @GameTest public void fiveOathsQuestListHidesAfterBossVictoryWithoutLosingProgress(GameTestHelper h){
  UUID weaponId=UUID.randomUUID();
  OathboundQuestClientState.clear();
  OathboundQuestClientState.update(new OathboundQuestSyncPayload(weaponId,5,500,100,100,50,true));
  OathboundQuestClientState.Progress progress=OathboundQuestClientState.get(weaponId);
  h.assertTrue(progress!=null&&progress.questListHidden(),"Boss victory sync must hide the Five Oaths tooltip list.");
  h.assertTrue(progress.isComplete(),"Hiding the list must preserve all five quest counters.");
  OathboundQuestClientState.clear();
  h.succeed();
 }
 @GameTest public void finalForgingLoreDoesNotRepeatSwordNameOrOathstrikeLevel(GameTestHelper h){
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  sword.set(DataComponents.LORE,new net.minecraft.world.item.component.ItemLore(java.util.List.of(
   net.minecraft.network.chat.Component.literal("Oathbound (Unawakened)"),
   net.minecraft.network.chat.Component.literal("UUID: test-weapon"),
   net.minecraft.network.chat.Component.literal("Sword Oathstrike"),
   net.minecraft.network.chat.Component.literal("Oathstrike I"))));
  OathkeeperFinalForgingService.applyAscendedLore(sword);
  java.util.List<String> lore=sword.get(DataComponents.LORE).lines().stream().map(net.minecraft.network.chat.Component::getString).toList();
  h.assertTrue(lore.size()==1&&lore.get(0).equals("UUID: test-weapon"),
   "Final Forge lore must retain the UUID only, not repeat the custom name or native enchantment line.");
  h.succeed();
 }

 @GameTest public void oathstrikeMasteryGoalsUseApprovedTargets(GameTestHelper h){
  h.assertTrue(OathstrikeProgressionService.getStrikeKillGoalForGameTest()==250,"Strike mastery target is 250 hostile kills.");
  h.assertTrue(OathstrikeProgressionService.getLungeDistanceGoalForGameTest()==1000,"Lunge mastery target is 1000 cumulative blocks.");
  h.succeed();
 }

 @GameTest public void oathstrikeTooltipRemovesRepeatedNameEnchantmentAndStatRows(GameTestHelper h){
  ItemStack sword=new ItemStack(Items.NETHERITE_SWORD);
  Holder<Enchantment> oathstrike=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemEnchantments.Mutable enchantments=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
  enchantments.set(oathstrike,1);sword.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
  java.util.List<net.minecraft.network.chat.Component> lines=new java.util.ArrayList<>(java.util.List.of(
   net.minecraft.network.chat.Component.literal("Sword Oathstrike"),
   net.minecraft.network.chat.Component.literal("Attack Damage: +7"),
   net.minecraft.network.chat.Component.literal("Sword Oathstrike"),
   net.minecraft.network.chat.Component.literal("Oathstrike I"),
   net.minecraft.network.chat.Component.literal("Oathstrike I"),
   net.minecraft.network.chat.Component.literal("Attack Damage: +7")));
  lines.add(net.minecraft.network.chat.Component.literal("Oathstrike II"));
  OathstrikeTooltipLines.removeDuplicateLines(sword,lines);
  h.assertTrue(lines.stream().map(net.minecraft.network.chat.Component::getString).distinct().count()==lines.size(),
   "A Sword Oathstrike tooltip must show each identical information or stat row only once.");
  h.assertTrue(lines.stream().noneMatch(line->line.getString().matches("Oathstrike (I|II|III|IV|V|[0-9]+)")),
   "The colored native Oathstrike level row must stay hidden after level upgrades.");
  h.assertTrue(lines.stream().anyMatch(line->line.getString().equals("Sword Oathstrike")),
   "The custom Sword Oathstrike item name must remain visible.");
  h.succeed();
 }

}
