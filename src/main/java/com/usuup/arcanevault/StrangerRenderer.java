package com.usuup.arcanevault;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class StrangerRenderer extends MobRenderer<StrangerEntity, StrangerRenderState, StrangerModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "textures/entity/the_stranger.png");
    private static final Identifier EMISSIVE_TEXTURE = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "textures/entity/the_stranger_emissive.png");

    public StrangerRenderer(EntityRendererProvider.Context context) {
        super(context, new StrangerModel(context.bakeLayer(StrangerModel.LAYER_LOCATION)), 0.42F);
        addLayer(new EmissiveLayer(this, context));
    }

    @Override
    public StrangerRenderState createRenderState() { return new StrangerRenderState(); }

    @Override
    public void extractRenderState(StrangerEntity entity, StrangerRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.stateId = entity.getStateId();
        state.chargeCount = entity.getChargeCount();
        state.anomalyColor = entity.getAnomalyColor();
    }

    @Override
    public Identifier getTextureLocation(StrangerRenderState state) { return TEXTURE; }

    private static final class EmissiveLayer extends RenderLayer<StrangerRenderState, StrangerModel> {
        private final StrangerGlowModel head;
        private final StrangerGlowModel[] orbits;

        private EmissiveLayer(StrangerRenderer renderer, EntityRendererProvider.Context context) {
            super(renderer);
            head = new StrangerGlowModel(context.bakeLayer(StrangerGlowModel.HEAD_LAYER), -1);
            orbits = new StrangerGlowModel[] {
                    new StrangerGlowModel(context.bakeLayer(StrangerGlowModel.ORBIT_1_LAYER), 0),
                    new StrangerGlowModel(context.bakeLayer(StrangerGlowModel.ORBIT_2_LAYER), 1),
                    new StrangerGlowModel(context.bakeLayer(StrangerGlowModel.ORBIT_3_LAYER), 2)
            };
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                           StrangerRenderState state, float yRot, float xRot) {
            int activeColor = 0xFF000000 | (state.anomalyColor & 0x00FFFFFF);
            head.setupAnim(state);
            collector.order(1).submitModel(head, state, poseStack, RenderTypes.eyes(EMISSIVE_TEXTURE),
                    0xF000F0, OverlayTexture.NO_OVERLAY, activeColor, null, state.outlineColor);

            for (int i = 0; i < orbits.length; i++) {
                StrangerGlowModel orbit = orbits[i];
                orbit.setupAnim(state);
                int color = i < state.chargeCount ? 0xFF38E8FF : 0xFF1B4D66;
                collector.order(1).submitModel(orbit, state, poseStack, RenderTypes.eyes(EMISSIVE_TEXTURE),
                        0xF000F0, OverlayTexture.NO_OVERLAY, color, null, state.outlineColor);
            }
        }
    }
}
