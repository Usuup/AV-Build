package com.usuup.arcanevault;
import java.util.List;
public final class EcholocatorClientState {
    private static List<EcholocatorSyncPayload.Contact> contacts=List.of();
    private EcholocatorClientState(){}
    public static void update(EcholocatorSyncPayload p){contacts=p.contacts();}
    public static List<EcholocatorSyncPayload.Contact> contacts(){return contacts;}
    public static void clear(){contacts=List.of();}
}
