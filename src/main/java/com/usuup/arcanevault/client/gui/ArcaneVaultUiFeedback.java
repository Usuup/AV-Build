package com.usuup.arcanevault.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Small client-only audio layer for Talent UI interactions.
 * Uses vanilla UI audio so no custom sound assets or sounds.json entries are required.
 */
public final class ArcaneVaultUiFeedback {
    private ArcaneVaultUiFeedback() {
    }

    public static void playOpen() {
        play(0.78F, 0.28F);
    }

    public static void playLocked() {
        play(0.62F, 0.24F);
    }

    public static void playClick() {
        play(1.0F, 0.20F);
    }

    private static void play(float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, volume)
        );
    }
}
