package com.usuup.arcanevault;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** Immutable release profile embedded in each public build JAR. */
public final class ArcaneVaultBuildProfile {
    private static final String PROFILE;
    private static final float TAILWIND_TRADER_OFFER_CHANCE;

    static {
        Properties properties = new Properties();
        try (InputStream input = ArcaneVaultBuildProfile.class
                .getResourceAsStream("/arcanevault-build.properties")) {
            if (input == null) {
                throw new IllegalStateException("Missing arcanevault-build.properties in the mod JAR.");
            }
            properties.load(input);
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }

        PROFILE = properties.getProperty("profile", "").trim();
        if (!PROFILE.equals("release")) {
            throw new IllegalStateException("Unsupported ArcaneVault build profile: " + PROFILE);
        }

        float expected = 0.07F;
        try {
            TAILWIND_TRADER_OFFER_CHANCE = Float.parseFloat(
                    properties.getProperty("tailwind_trader_offer_chance", "NaN").trim());
        } catch (NumberFormatException exception) {
            throw new ExceptionInInitializerError(exception);
        }
        if (!Float.isFinite(TAILWIND_TRADER_OFFER_CHANCE)
                || Math.abs(TAILWIND_TRADER_OFFER_CHANCE - expected) > 1.0E-6F) {
            throw new IllegalStateException("Tailwind trader chance does not match build profile " + PROFILE);
        }
    }

    private ArcaneVaultBuildProfile() {
    }

    public static String name() { return PROFILE; }
    public static float tailwindTraderOfferChance() { return TAILWIND_TRADER_OFFER_CHANCE; }
}
