package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
public final class OathvolleyHud {
 private static final Identifier HUD_ID=Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathvolley_hud");
 private static final int ACTION_BAR_OFFSET=82;
 private OathvolleyHud(){}
 public static void register(){HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,HUD_ID,OathvolleyHud::extract);}
 private static void extract(GuiGraphicsExtractor g,net.minecraft.client.DeltaTracker delta){
  Minecraft mc=Minecraft.getInstance();
  if(mc.player==null||mc.level==null||!OathvolleyHudState.isVisible()||!mc.player.getMainHandItem().is(Items.CROSSBOW)||OathvolleyEnchantment.getLevel(mc.player.getMainHandItem())<=0)return;
  int level=OathvolleyHudState.level();StringBuilder s=new StringBuilder("Arrow ["+OathvolleyHudState.charges()+"/500]");
  if(level>=2)s.append(" | Skyfall Volley [").append(format(OathvolleyHudState.skyfallCooldown())).append("]");
  if(level>=3)s.append(" | Pinning Bolt [").append(format(OathvolleyHudState.pinningCooldown())).append("]");
  String text=s.toString();int x=(g.guiWidth()-mc.font.width(text))/2;int y=g.guiHeight()-ACTION_BAR_OFFSET;g.text(mc.font,text,x,y,0xFFFFFFFF,true);
 }
 private static String format(int ticks){return ticks<=0?"READY":String.format(java.util.Locale.ROOT,"%.0fs",Math.ceil(ticks/20.0D));}
}
