package com.usuup.arcanevault;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
public final class GlowcapClientInput {
    private static final KeyMapping.Category CATEGORY=KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"utility"));
    private static KeyMapping toggleKey;
    private GlowcapClientInput() {}
    public static void register() {
        toggleKey=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanevault.glowcap_toggle",InputConstants.Type.KEYBOARD,InputConstants.KEY_MINUS,CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            while(toggleKey.consumeClick()) if(client.player!=null&&client.level!=null
                    &&GlowcapEnchantment.getLevel(client.player.getItemBySlot(EquipmentSlot.HEAD))>0
                    &&ClientPlayNetworking.canSend(GlowcapTogglePayload.TYPE)) ClientPlayNetworking.send(new GlowcapTogglePayload());
            GlowcapClientState.tick(client);
        });
    }
}
