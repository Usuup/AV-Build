package com.usuup.arcanevault;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public final class StrangerRenderState extends HumanoidRenderState {
    public int stateId = StrangerEntity.State.IDLE.ordinal();
    public int chargeCount;
    public int anomalyColor = StrangerRngController.Anomaly.PHYSICAL.color();
}
