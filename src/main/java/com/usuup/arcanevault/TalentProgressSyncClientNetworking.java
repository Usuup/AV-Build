package com.usuup.arcanevault;
import com.usuup.arcanevault.client.TalentInterfaceScreen;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
public final class TalentProgressSyncClientNetworking {
 private TalentProgressSyncClientNetworking(){}
 public static void register(){ClientPlayNetworking.registerGlobalReceiver(TalentProgressSyncPayload.TYPE,(payload,context)->TalentInterfaceScreen.applyServerSync(payload.unlockedAdvancements()));}
}