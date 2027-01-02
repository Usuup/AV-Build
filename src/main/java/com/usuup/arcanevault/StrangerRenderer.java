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
        addLayer(new EmissiveLayer(this));
    }

    @Override
    public StrangerRenderState createRenderState() {
        return new StrangerRenderState();
    }

    @Override
    public void extractRenderState(StrangerEntity entity, StrangerRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.phase = entity.getPhase();
    }

    @Override
    public Identifier getTextureLocation(StrangerRenderState state) {
        return TEXTURE;
    }

    private static final class EmissiveLayer extends RenderLayer<StrangerRenderState, StrangerModel> {
        private EmissiveLayer(StrangerRenderer renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                           StrangerRenderState state, float yRot, float xRot) {
            collector.order(1).submitModel(getParentModel(), state, poseStack,
                    RenderTypes.eyes(EMISSIVE_TEXTURE), 0xF000F0,
                    OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, null, state.outlineColor);
        }
    }
}
