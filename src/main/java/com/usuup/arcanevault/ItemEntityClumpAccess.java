package com.usuup.arcanevault;

import java.util.UUID;

/** Access to ItemEntity pickup ownership and the client-synchronized clump total. */
public interface ItemEntityClumpAccess {
    UUID arcanevault$getTarget();
    int arcanevault$getSyncedClumpCount();
    void arcanevault$setSyncedClumpCount(int count);
}
