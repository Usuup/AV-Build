package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;

import java.util.List;

public final class ToolTalentPreviewClientState {
    private static volatile int mode = ToolTalentPreviewPayload.MODE_NONE;
    private static volatile List<BlockPos> positions = List.of();

    private ToolTalentPreviewClientState() {}

    public static void update(ToolTalentPreviewPayload payload) {
        mode = payload.mode();
        positions = payload.positions();
    }

    public static int mode() {
        return mode;
    }

    public static List<BlockPos> positions() {
        return positions;
    }

    public static void clear() {
        mode = ToolTalentPreviewPayload.MODE_NONE;
        positions = List.of();
    }
}
