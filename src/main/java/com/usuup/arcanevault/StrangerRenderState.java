package com.usuup.arcanevault;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public final class StrangerRenderState extends HumanoidRenderState {
    public StrangerEntity.Phase phase = StrangerEntity.Phase.REFLECTION;
    public boolean holdingBow;
    public boolean holdingCrossbow;
    public boolean chargingCrossbow;
}
