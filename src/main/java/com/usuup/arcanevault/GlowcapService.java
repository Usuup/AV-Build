package com.usuup.arcanevault;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
public final class GlowcapService {
    public static final int LIGHT_LEVEL=14, COST_INTERVAL_TICKS=2400;
    public static int costIntervalTicks(int level) { return Math.max(1200, COST_INTERVAL_TICKS - (Math.max(1, Math.min(3, level)) - 1) * 300); }
    private static final Map<UUID,Boolean> TOGGLED=new HashMap<>(), ACTIVE=new HashMap<>();
    private static final Map<UUID,Integer> REMAINING_TICKS=new HashMap<>();
    private GlowcapService() {}
    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(GlowcapTogglePayload.TYPE,GlowcapTogglePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GlowcapStatePayload.TYPE,GlowcapStatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GlowcapTogglePayload.TYPE,(payload,context)->toggle(context.player()));
        ServerTickEvents.END_SERVER_TICK.register(GlowcapService::tick);
    }
    public static boolean isDark(int light) { return light>=0 && light<=7; }
    public static void onJoin(ServerPlayer p) { TOGGLED.put(p.getUUID(),false); REMAINING_TICKS.put(p.getUUID(),costIntervalTicks(GlowcapEnchantment.getLevel(p.getItemBySlot(EquipmentSlot.HEAD)))); setActive(p,false); }
    public static void onDisconnect(ServerPlayer p) { UUID id=p.getUUID(); TOGGLED.remove(id); ACTIVE.remove(id); REMAINING_TICKS.remove(id); }
    private static void toggle(ServerPlayer p) {
        if (GlowcapEnchantment.getLevel(p.getItemBySlot(EquipmentSlot.HEAD))<=0) {
            p.sendSystemMessage(Component.literal("Glowcap requires an enchanted helmet."),true); return;
        }
        UUID id=p.getUUID(); boolean enabled=!TOGGLED.getOrDefault(id,false); TOGGLED.put(id,enabled);
        if(!enabled) REMAINING_TICKS.put(id,costIntervalTicks(GlowcapEnchantment.getLevel(p.getItemBySlot(EquipmentSlot.HEAD))));
        p.sendSystemMessage(Component.literal(enabled?"Glowcap enabled":"Glowcap disabled"),true);
        if(!enabled) setActive(p,false);
    }
    private static void tick(MinecraftServer server) {
        for(ServerPlayer p:server.getPlayerList().getPlayers()) {
            UUID id=p.getUUID();
            if(GlowcapEnchantment.getLevel(p.getItemBySlot(EquipmentSlot.HEAD))<=0) {
                TOGGLED.remove(id); REMAINING_TICKS.remove(id); setActive(p,false); continue;
            }
            if(!TOGGLED.getOrDefault(id,false)||!isDark(p.level().getMaxLocalRawBrightness(p.blockPosition()))) {
                setActive(p,false); continue;
            }
            int level=GlowcapEnchantment.getLevel(p.getItemBySlot(EquipmentSlot.HEAD));
            int interval=costIntervalTicks(level);
            int remaining=REMAINING_TICKS.getOrDefault(id,interval);
            if(remaining>0) { REMAINING_TICKS.put(id,remaining-1); setActive(p,true); continue; }
            LeylineSavedData leyline=LeylineSavedData.get(p.level().getServer());
            if(leyline.getBalance(id).bank()>=1 && leyline.spend(id,1)) {
                REMAINING_TICKS.put(id,interval); setActive(p,true);
            } else setActive(p,false);
        }
    }
    private static void setActive(ServerPlayer p,boolean active) {
        UUID id=p.getUUID(); if(ACTIVE.getOrDefault(id,false)==active) return;
        ACTIVE.put(id,active); ServerPlayNetworking.send(p,new GlowcapStatePayload(active));
    }
}
