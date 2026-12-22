package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
public final class EcholocatorHud {
    private static final Identifier ID=Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"echolocator_hud");
    private static final int RADIUS=42;
    private EcholocatorHud(){}
    public static void register(){HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,ID,EcholocatorHud::render);}
    private static void render(GuiGraphicsExtractor g,net.minecraft.client.DeltaTracker delta){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||EcholocatorEnchantment.getLevel(mc.player.getItemBySlot(EquipmentSlot.HEAD))<=0)return;
        Vec3 forward=mc.player.getLookAngle().normalize();Vec3 right=forward.cross(new Vec3(0,1,0));
        if(right.lengthSqr()<1.0E-6D)right=new Vec3(1,0,0);else right=right.normalize();
        Vec3 up=right.cross(forward).normalize();Vec3 origin=new Vec3(mc.player.getX(),mc.player.getEyeY(),mc.player.getZ());
        int cx=g.guiWidth()/2,cy=g.guiHeight()/2;g.fill(cx-1,cy-1,cx+2,cy+2,0x99FFFFFF);
        for(EcholocatorSyncPayload.Contact c:EcholocatorClientState.contacts()){
            Vec3 offset=new Vec3(c.x(),c.y(),c.z()).subtract(origin);double distance=offset.length();
            if(distance<0.01D||distance>EcholocatorService.RANGE)continue;
            Vec3 dir=offset.scale(1.0D/distance);double depth=Math.min(1.0D,distance/EcholocatorService.RANGE);
            int px=cx+(int)Math.round(dir.dot(right)*RADIUS*depth);
            int py=cy-(int)Math.round((dir.dot(forward)*0.75D+dir.dot(up)*0.25D)*RADIUS*depth);
            int size=Math.min(6,3+c.count()/2);
            int color=switch(c.category()){case EcholocatorService.HOSTILE->0xFFFF4545;case EcholocatorService.NEUTRAL->0xFFFFD34E;case EcholocatorService.PLAYER->0xFF54A8FF;default->0xFF55D879;};
            g.fill(px-size/2,py-size/2,px+(size+1)/2,py+(size+1)/2,color);
        }
    }
}
