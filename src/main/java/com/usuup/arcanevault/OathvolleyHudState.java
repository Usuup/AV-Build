package com.usuup.arcanevault;
public final class OathvolleyHudState {
 private static boolean visible; private static int level,charges,skyfallCooldown,pinningCooldown;
 private OathvolleyHudState(){}
 public static void update(OathvolleyHudSyncPayload p){visible=p.visible();level=Math.max(0,Math.min(3,p.level()));charges=Math.max(0,Math.min(500,p.charges()));skyfallCooldown=Math.max(0,p.skyfallCooldownTicks());pinningCooldown=Math.max(0,p.pinningCooldownTicks());}
 public static void clear(){visible=false;level=charges=skyfallCooldown=pinningCooldown=0;}
 public static boolean isVisible(){return visible;} public static int level(){return level;} public static int charges(){return charges;} public static int skyfallCooldown(){return skyfallCooldown;} public static int pinningCooldown(){return pinningCooldown;}
}
