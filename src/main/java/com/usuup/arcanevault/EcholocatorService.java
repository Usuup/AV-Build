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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
public final class EcholocatorService {
    public static final double RANGE=30.0D, CLUSTER_RANGE=2.0D;
    public static final int SCAN_INTERVAL_TICKS=5, HOSTILE=0, NEUTRAL=1, PASSIVE=2, PLAYER=3;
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
    public static List<EcholocatorSyncPayload.Contact> scan(ServerPlayer p) {
        ServerLevel level=p.level(); double x=p.getX(),y=p.getY(),z=p.getZ();
        AABB bounds=new AABB(x-RANGE,y-RANGE,z-RANGE,x+RANGE,y+RANGE,z+RANGE);
        List<LivingEntity> entities=level.getEntitiesOfClass(LivingEntity.class,bounds,e->e!=p&&e.isAlive()
                &&(e instanceof Player other?!other.isSpectator():e instanceof Mob)&&e.distanceToSqr(p)<=RANGE*RANGE);
        List<Cluster> clusters=new ArrayList<>();
        for(LivingEntity e:entities){
            int category=classify(e);EntityType<?> type=e.getType();Cluster found=null;
            for(Cluster c:clusters)if(c.type==type&&c.category==category&&e.position().distanceToSqr(c.anchor)<=CLUSTER_RANGE*CLUSTER_RANGE){found=c;break;}
            if(found==null)clusters.add(new Cluster(type,category,e.position()));else found.add(e.position());
        }
        clusters.sort(Comparator.comparingDouble(c->c.center().distanceToSqr(p.position())));
        List<EcholocatorSyncPayload.Contact> result=new ArrayList<>();
        for(int i=0;i<Math.min(EcholocatorSyncPayload.MAX_CONTACTS,clusters.size());i++){Cluster c=clusters.get(i);Vec3 v=c.center();result.add(new EcholocatorSyncPayload.Contact(v.x,v.y,v.z,c.category,c.count));}
        return List.copyOf(result);
    }
    private static final class Cluster {
        final EntityType<?> type;final int category;final Vec3 anchor;double x,y,z;int count=1;
        Cluster(EntityType<?> t,int c,Vec3 p){type=t;category=c;anchor=p;x=p.x;y=p.y;z=p.z;}
        void add(Vec3 p){x+=p.x;y+=p.y;z+=p.z;count++;}
        Vec3 center(){return new Vec3(x/count,y/count,z/count);}
    }
}
