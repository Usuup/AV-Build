package com.usuup.arcanevault;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry; import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
public final class OathstrikeNetworking { private OathstrikeNetworking(){} public static void register(){PayloadTypeRegistry.serverboundPlay().register(OathstrikeParryPayload.TYPE,OathstrikeParryPayload.CODEC); ServerPlayNetworking.registerGlobalReceiver(OathstrikeParryPayload.TYPE,(p,c)->{if(p.pressed())OathstrikeService.requestParry(c.player());});} }
