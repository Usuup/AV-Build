package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.TalentNodeTooltipFormatter;
import com.usuup.arcanevault.UtilityTalentProgressClientState;
import com.usuup.arcanevault.OathstrikeQuestClientState;
import com.usuup.arcanevault.client.AdvancementScreenLayout;
import com.usuup.arcanevault.client.AdvancementZoomState;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetSelectionMixin {
    @ModifyConstant(method = "extractHover", constant = @Constant(intValue = 113))
    private int arcanevault$zoomTooltipVerticalBoundary(int original) {
        return AdvancementScreenLayout.visibleHeight();
    }

    @Inject(method = "extractHover", at = @At("TAIL"))
    private void arcanevault$appendOathstrikeMasteryProgress(
            GuiGraphicsExtractor graphics, int xo, int yo, float fade,
            int screenxo, int screenyo, int screenWidth, CallbackInfo ci) {
        AdvancementWidget widget = (AdvancementWidget) (Object) this;
        Identifier id = widget.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())) return;
        var display = widget.getDisplay();
        if (TalentNodeTooltipFormatter.isUtilityNode(id.getPath())) {
            boolean leftShiftDown = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT);
            boolean leftControlDown = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL);
            List<Component> utilityTooltip = TalentNodeTooltipFormatter.format(
                    id.getPath(), display.title(), display.description(),
                    UtilityTalentProgressClientState.get(), leftShiftDown, leftControlDown);
            float utilityZoom = AdvancementZoomState.getZoom();
            int utilityX = screenxo + Math.round((widget.getX() - xo) * utilityZoom) + 24;
            int utilityY = screenyo + Math.round((widget.getY() - yo) * utilityZoom) + 24;
            graphics.setTooltipForNextFrame(Minecraft.getInstance().font, utilityTooltip,
                    Optional.empty(), utilityX, utilityY);
            return;
        }
        int level = switch (id.getPath()) {
            case "talent_tree/skill/offensive/oathstrike_1" -> 1;
            case "talent_tree/skill/offensive/oathstrike_2" -> 2;
            case "talent_tree/skill/offensive/oathstrike_3" -> 3;
            case "talent_tree/skill/offensive/oathstrike_4" -> 4;
            case "talent_tree/skill/offensive/oathstrike_5" -> 5;
            default -> 0;
        };
        if (level == 0) return;
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(display.title());
        tooltip.add(Component.literal(display.description().getString() + "\n" + OathstrikeQuestClientState.getNodeProgressText(level)));
        float zoom = AdvancementZoomState.getZoom();
        int tooltipX = screenxo + Math.round((widget.getX() - xo) * zoom) + 24;
        int tooltipY = screenyo + Math.round((widget.getY() - yo) * zoom) + 24;
        graphics.setTooltipForNextFrame(Minecraft.getInstance().font, tooltip, Optional.empty(), tooltipX, tooltipY);
    }
}
