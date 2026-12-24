package com.usuup.arcanevault;

/** Per-player Broadwork plane selection, synchronized with the server. */
public enum BroadworkOrientationMode {
    AUTO, HORIZONTAL, VERTICAL;

    public BroadworkOrientationMode next() {
        return switch (this) {
            case AUTO -> HORIZONTAL;
            case HORIZONTAL -> VERTICAL;
            case VERTICAL -> AUTO;
        };
    }

    public static BroadworkOrientationMode fromNetworkId(int id) {
        return switch (id) {
            case 1 -> HORIZONTAL;
            case 2 -> VERTICAL;
            default -> AUTO;
        };
    }

    public int networkId() { return ordinal(); }
}
