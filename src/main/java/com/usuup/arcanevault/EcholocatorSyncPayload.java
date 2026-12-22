package com.usuup.arcanevault;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record EcholocatorSyncPayload(List<Contact> contacts) implements CustomPacketPayload {
    public static final int MAX_CONTACTS=64;
    public static final Type<EcholocatorSyncPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"echolocator_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf,EcholocatorSyncPayload> CODEC=StreamCodec.of(
        (buf,p)->{int n=Math.min(MAX_CONTACTS,p.contacts().size());buf.writeVarInt(n);for(int i=0;i<n;i++){Contact c=p.contacts().get(i);buf.writeDouble(c.x());buf.writeDouble(c.y());buf.writeDouble(c.z());buf.writeByte(c.category());buf.writeVarInt(c.count());}},
        buf->{int n=Math.max(0,Math.min(MAX_CONTACTS,buf.readVarInt()));List<Contact> list=new ArrayList<>(n);for(int i=0;i<n;i++)list.add(new Contact(buf.readDouble(),buf.readDouble(),buf.readDouble(),buf.readUnsignedByte(),Math.max(1,buf.readVarInt())));return new EcholocatorSyncPayload(List.copyOf(list));});
    public EcholocatorSyncPayload { contacts=List.copyOf(contacts); }
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public record Contact(double x,double y,double z,int category,int count){}
}
