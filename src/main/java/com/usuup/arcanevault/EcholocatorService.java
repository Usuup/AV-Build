package com.usuup.arcanevault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
public final class EcholocatorService {
    public static final double BASE_RANGE=30.0D;
    public static double rangeForLevel(int level) { return BASE_RANGE + Math.max(0, Math.min(2, level - 1)) * 6.0D; }
    public static final int SCAN_INTERVAL_TICKS=5, HOSTILE=0, NEUTRAL=1, PASSIVE=2, PLAYER=3;
    private static final int SURFACE_BUFFER_BLOCKS=6;
    private static final Map<UUID,Boolean> ACTIVE=new HashMap<>();
    private EcholocatorService() {}
    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(EcholocatorSyncPayload.TYPE,EcholocatorSyncPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(EcholocatorService::tick);
    }
    public static void onJoin(ServerPlayer p){ACTIVE.put(p.getUUID(),false);}
    public static void onDisconnect(ServerPlayer p){ACTIVE.remove(p.getUUID());}
    public static int classify(LivingEntity e) {
        if(e instanceof Player) return PLAYER;
        if(e instanceof Enemy) return HOSTILE;
        if(e instanceof NeutralMob n&&n.isAngry()) return HOSTILE;
        if(e instanceof NeutralMob) return NEUTRAL;
        return PASSIVE;
    }
    private static void tick(MinecraftServer server) {
        for(ServerPlayer p:server.getPlayerList().getPlayers()) {
            UUID id=p.getUUID(); boolean equipped=EcholocatorEnchantment.getLevel(p.getItemBySlot(EquipmentSlot.HEAD))>0;
            boolean was=ACTIVE.getOrDefault(id,false);
            if(!equipped){if(was)ServerPlayNetworking.send(p,new EcholocatorSyncPayload(List.of()));ACTIVE.put(id,false);continue;}
            ACTIVE.put(id,true);
            if(p.level().getGameTime()%SCAN_INTERVAL_TICKS==0) ServerPlayNetworking.send(p,new EcholocatorSyncPayload(scan(p)));
        }
    }
    private static boolean isSurfaceLayer(ServerLevel level,LivingEntity entity) {
        BlockPos pos=entity.blockPosition();
        int surfaceY=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX(),pos.getZ());
        // Sky-exposed ravines count as Surface; a covered position well below local terrain counts as Cave.
        return level.canSeeSky(pos)||pos.getY()>=surfaceY-SURFACE_BUFFER_BLOCKS;
    }
    public static List<EcholocatorSyncPayload.Contact> scan(ServerPlayer p) {
        ServerLevel level=p.level(); double x=p.getX(),y=p.getY(),z=p.getZ();
        int enchantmentLevel = EcholocatorEnchantment.getLevel(p.getItemBySlot(EquipmentSlot.HEAD));
        double range = rangeForLevel(enchantmentLevel);
        boolean playerOnSurface=isSurfaceLayer(level,p);
        AABB bounds=new AABB(x-range,y-range,z-range,x+range,y+range,z+range);
        List<LivingEntity> entities=level.getEntitiesOfClass(LivingEntity.class,bounds,e->e!=p&&e.isAlive()
                &&(e instanceof Player other?!other.isSpectator():e instanceof Mob)
                &&e.distanceToSqr(p)<=range*range
                &&isSurfaceLayer(level,e)==playerOnSurface);
        entities.sort(Comparator.comparingDouble(e->e.distanceToSqr(p)));
        List<EcholocatorSyncPayload.Contact> result=new ArrayList<>();
        for(int i=0;i<Math.min(EcholocatorSyncPayload.MAX_CONTACTS,entities.size());i++){
            LivingEntity e=entities.get(i);Vec3 v=e.position();
            result.add(new EcholocatorSyncPayload.Contact(v.x,v.y,v.z,classify(e),1));
        }
        return List.copyOf(result);
    }
}
