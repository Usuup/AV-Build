package com.usuup.arcanevault;

import java.util.UUID;

/** Access to ItemEntity's pickup-target UUID so clumping preserves vanilla pickup ownership. */
public interface ItemEntityClumpAccess {
    UUID arcanevault$getTarget();
}
