package com.usuup.arcanevault;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.Identifier;

public final class StrangerRenderer extends HumanoidMobRenderer<
        StrangerEntity, StrangerRenderState, StrangerModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");

    public StrangerRenderer(EntityRendererProvider.Context context) {
        super(context, new StrangerModel(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(),
                        part -> new HumanoidModel<StrangerRenderState>(part)),
                context.getEquipmentRenderer()));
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
}
