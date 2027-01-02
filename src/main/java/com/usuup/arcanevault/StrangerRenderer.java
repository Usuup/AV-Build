package com.usuup.arcanevault;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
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
        public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                          StrangerRenderState state, float yRot, float xRot) {
            VertexConsumer consumer = buffers.getBuffer(RenderType.eyes(EMISSIVE_TEXTURE));
            getParentModel().renderToBuffer(poseStack, consumer, 0xF000F0,
                    OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }
    }
}
