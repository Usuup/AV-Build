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
    private static final int RADIUS=36, MARKER_SIZE=4;
    private EcholocatorHud(){}
    public static void register(){HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,ID,EcholocatorHud::render);}
    private static void render(GuiGraphicsExtractor g,net.minecraft.client.DeltaTracker delta){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||EcholocatorEnchantment.getLevel(mc.player.getItemBySlot(EquipmentSlot.HEAD))<=0)return;
        Vec3 forward=mc.player.getLookAngle().normalize();Vec3 right=forward.cross(new Vec3(0,1,0));
        if(right.lengthSqr()<1.0E-6D)right=new Vec3(1,0,0);else right=right.normalize();
        Vec3 up=right.cross(forward).normalize();Vec3 origin=new Vec3(mc.player.getX(),mc.player.getEyeY(),mc.player.getZ());
        // Anchor to the vanilla GUI reticle location without drawing a second crosshair.
        int cx=g.guiWidth()/2,cy=g.guiHeight()/2;
        for(EcholocatorSyncPayload.Contact c:EcholocatorClientState.contacts()){
            Vec3 offset=new Vec3(c.x(),c.y(),c.z()).subtract(origin);double distance=offset.length();
            if(distance<0.01D||distance>EcholocatorService.RANGE)continue;
            Vec3 dir=offset.scale(1.0D/distance);double depth=Math.min(1.0D,distance/EcholocatorService.RANGE);
            double screenX=dir.dot(right),screenY=-(dir.dot(forward)*0.75D+dir.dot(up)*0.25D);
            int px=cx+(int)Math.round(screenX*RADIUS*depth),py=cy+(int)Math.round(screenY*RADIUS*depth);
            int color=switch(c.category()){case EcholocatorService.HOSTILE->0xFFFF4545;case EcholocatorService.NEUTRAL->0xFFFFD34E;case EcholocatorService.PLAYER->0xFF54A8FF;default->0xFF55D879;};
            drawArrow(g,px,py,screenX,screenY,color);
        }
    }
    private static void drawArrow(GuiGraphicsExtractor g,int x,int y,double dx,double dy,int color){
        double length=Math.sqrt(dx*dx+dy*dy);
        if(length<1.0E-5D){dx=0.0D;dy=-1.0D;}else{dx/=length;dy/=length;}
        double px=-dy,py=dx,tipX=x+dx*MARKER_SIZE,tipY=y+dy*MARKER_SIZE;
        double baseX=x-dx*MARKER_SIZE*0.65D,baseY=y-dy*MARKER_SIZE*0.65D,half=MARKER_SIZE*0.72D;
        double ax=tipX,ay=tipY,bx=baseX+px*half,by=baseY+py*half,cx=baseX-px*half,cy=baseY-py*half;
        int minX=(int)Math.floor(Math.min(ax,Math.min(bx,cx))),maxX=(int)Math.ceil(Math.max(ax,Math.max(bx,cx)));
        int minY=(int)Math.floor(Math.min(ay,Math.min(by,cy))),maxY=(int)Math.ceil(Math.max(ay,Math.max(by,cy)));
        for(int yy=minY;yy<=maxY;yy++)for(int xx=minX;xx<=maxX;xx++){
            double p1=(bx-ax)*(yy-ay)-(by-ay)*(xx-ax),p2=(cx-bx)*(yy-by)-(cy-by)*(xx-bx),p3=(ax-cx)*(yy-cy)-(ay-cy)*(xx-cx);
            if((p1>=0&&p2>=0&&p3>=0)||(p1<=0&&p2<=0&&p3<=0))g.fill(xx,yy,xx+1,yy+1,color);
        }
    }
}
