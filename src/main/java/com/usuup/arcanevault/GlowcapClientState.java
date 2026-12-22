package com.usuup.arcanevault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
public final class GlowcapClientState {
    private static boolean active;
    private static ClientLevel placedLevel;
    private static BlockPos placedPosition;
    private static BlockState originalState, placedState;
    private GlowcapClientState() {}
    public static void setActive(boolean value) { active=value; }
    public static void tick(Minecraft client) {
        if(!active||client.player==null||client.level==null) { clearLight(); return; }
        ClientLevel level=client.level; if(placedLevel!=null&&placedLevel!=level) clearLight();
        BlockPos target=client.player.blockPosition(); if(target.equals(placedPosition)) return;
        clearLight();
        if(!level.hasChunkAt(target)||!level.getBlockState(target).isAir()) {
            BlockPos found=null;
            for(BlockPos pos:BlockPos.withinManhattan(target,1,1,1)) {
                if(level.hasChunkAt(pos)&&level.getBlockState(pos).isAir()) { found=pos.immutable(); break; }
            }
            if(found==null) return; target=found;
        }
        BlockState previous=level.getBlockState(target);
        BlockState light=Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,GlowcapService.LIGHT_LEVEL);
        if(level.setBlock(target,light,3)) {
            placedLevel=level; placedPosition=target.immutable(); originalState=previous; placedState=light;
        }
    }
    public static void clear() { active=false; clearLight(); }
    private static void clearLight() {
        if(placedLevel!=null&&placedPosition!=null&&originalState!=null&&placedState!=null
                &&placedLevel.getBlockState(placedPosition).equals(placedState)) placedLevel.setBlock(placedPosition,originalState,3);
        placedLevel=null; placedPosition=null; originalState=null; placedState=null;
    }
}
