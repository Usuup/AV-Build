package com.usuup.arcanevault;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
public final class MagnetismService {
    public static final String MANUAL_DROP_TAG="arcanevault:manual_drop";
    public static final double ITEM_PICKUP_EXTENSION=1.5D,XP_FOLLOW_RANGE=9.5D;
    private static final Identifier ADVANCEMENT_ID=Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"talent_tree/skill/utility/magnetism");
    private static final Map<ItemEntity,Boolean> MANUAL_DROPS=Collections.synchronizedMap(new WeakHashMap<>());
    private MagnetismService(){}
    public static void register(){
        PayloadTypeRegistry.serverboundPlay().register(MagnetismUnlockPayload.TYPE,MagnetismUnlockPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MagnetismUnlockPayload.TYPE,(p,c)->unlock(c.player()));
    }
    public static boolean hasMagnet(Player p){
        if(p==null)return false;
        for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(MagnetismItems.MAGNET))return true;
        return false;
    }
    public static boolean isUnlocked(ServerPlayer p){
        AdvancementHolder a=p.level().getServer().getAdvancements().get(ADVANCEMENT_ID);
        return a!=null&&p.getAdvancements().getOrStartProgress(a).isDone();
    }
    public static boolean isActive(ServerPlayer p){return isUnlocked(p)&&hasMagnet(p);}
    public static boolean unlock(ServerPlayer p){
        if(!hasMagnet(p)){p.sendSystemMessage(Component.literal("Keep a Magnet in your inventory to unlock Magnetism."),true);return false;}
        AdvancementHolder a=p.level().getServer().getAdvancements().get(ADVANCEMENT_ID);
        if(a==null||p.getAdvancements().getOrStartProgress(a).isDone())return false;
        p.getAdvancements().award(a,"unlock");
        TalentProgressSyncService.syncPlayer(p);
        p.sendSystemMessage(Component.literal("Magnetism unlocked. Keep the Magnet in your inventory to use its effect."),true);
        return true;
    }
    public static void markManualDrop(ItemEntity item){MANUAL_DROPS.put(item,Boolean.TRUE);}
    public static void clearManualDrop(ItemEntity item){MANUAL_DROPS.remove(item);}
    public static boolean isManualDrop(ItemEntity item){return MANUAL_DROPS.containsKey(item);}
    public static boolean isWithinExtendedPickupRange(ItemEntity item,ServerPlayer player){
        return !isManualDrop(item)&&item.getBoundingBox().intersects(player.getBoundingBox().inflate(ITEM_PICKUP_EXTENSION));
    }
    public static double getXpFollowRange(){return XP_FOLLOW_RANGE;}
}
