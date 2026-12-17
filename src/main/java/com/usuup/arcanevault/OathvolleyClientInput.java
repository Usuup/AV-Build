package com.usuup.arcanevault;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
public final class OathvolleyClientInput {
 private static final KeyMapping.Category CATEGORY=KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathstrike"));
 private static KeyMapping rapid,skyfall,pinning;
 private OathvolleyClientInput(){}
 public static void register(){
  rapid=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanevault.oathvolley_rapid_fire",InputConstants.Type.KEYBOARD,InputConstants.KEY_H,CATEGORY));
  skyfall=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanevault.oathvolley_skyfall",InputConstants.Type.KEYBOARD,InputConstants.KEY_J,CATEGORY));
  pinning=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanevault.oathvolley_pinning",InputConstants.Type.KEYBOARD,InputConstants.KEY_K,CATEGORY));
  ClientTickEvents.END_CLIENT_TICK.register(mc->{while(rapid.consumeClick())request(mc,0);while(skyfall.consumeClick())request(mc,1);while(pinning.consumeClick())request(mc,2);});
 }
 private static void request(Minecraft mc,int ability){
  if(mc.player==null||mc.level==null||mc.gui==null||mc.gui.screen()!=null||!mc.player.getMainHandItem().is(Items.CROSSBOW)||OathvolleyEnchantment.getLevel(mc.player.getMainHandItem())<=0||!ClientPlayNetworking.canSend(OathvolleyActivationPayload.TYPE))return;
  ClientPlayNetworking.send(new OathvolleyActivationPayload(ability));
 }
}
