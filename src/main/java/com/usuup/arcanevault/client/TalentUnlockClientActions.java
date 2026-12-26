package com.usuup.arcanevault.client;

import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.MagnetismService;
import com.usuup.arcanevault.MagnetismUnlockPayload;
import com.usuup.arcanevault.OathstrikeQuestClientState;
import com.usuup.arcanevault.OathstrikeUnlockPayload;
import com.usuup.arcanevault.PhotosynthesisUnlockPayload;
import com.usuup.arcanevault.RiftvaultUnlockPayload;
import com.usuup.arcanevault.WellspringUnlockPayload;
import com.usuup.arcanevault.WellspringVesselService;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class TalentUnlockClientActions {
    private TalentUnlockClientActions() {
    }

    public record RequirementStatus(boolean manual, boolean canUnlock, int completed, int total,
                                    List<Component> lines) {
        public RequirementStatus {
            lines = List.copyOf(lines);
        }
    }

    public static boolean isManualUnlockNode(Identifier id) {
        if (id == null) return false;
        String path = id.getPath();
        return path.matches("talent_tree/skill/utility/riftvault_[1-7]")
                || path.matches("talent_tree/passive/resource/wellspring_[1-3]")
                || path.matches("talent_tree/skill/offensive/oathstrike_[1-4]")
                || path.equals("talent_tree/skill/utility/magnetism")
                || path.equals("talent_tree/skill/utility/alveus")
                || path.equals("talent_tree/passive/survival/photosynthesis");
    }

    /** Evaluates the same player-facing prerequisites that the server unlock handlers validate. */
    public static RequirementStatus evaluate(AdvancementHolder holder, boolean parentUnlocked,
                                             Component parentTitle) {
        if (holder == null || !isManualUnlockNode(holder.id())) {
            return new RequirementStatus(false, false, 0, 0, List.of());
        }

        RequirementBuilder requirements = new RequirementBuilder();
        String path = holder.id().getPath();
        if (parentTitle != null) {
            if (path.equals("talent_tree/passive/resource/wellspring_1")) {
                requirements.check(Component.translatable(
                        "gui.arcanevault.talents.requirement_parent_category", parentTitle), true);
            } else if (!path.equals("talent_tree/skill/utility/riftvault_1")) {
                requirements.check(Component.translatable("gui.arcanevault.talents.requirement_parent",
                        parentTitle), parentUnlocked);
            }
        }
        if (path.equals("talent_tree/skill/utility/riftvault_1")) {
            requirements.check(Component.translatable("gui.arcanevault.talents.riftvault_first_level"), true);
        } else if (path.startsWith("talent_tree/skill/utility/riftvault_")) {
            // Previous Riftvault level is represented by the parent requirement above.
        } else if (path.equals("talent_tree/passive/survival/photosynthesis")) {
            Identifier riftvaultOne = Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/riftvault_1");
            requirements.check(Component.translatable("gui.arcanevault.talents.requirement_riftvault"), isAdvancementUnlocked(riftvaultOne));
        } else if (path.startsWith("talent_tree/passive/resource/wellspring_")) {
            int level = parseLevel(path);
            ItemStack vessel = findWellspringVessel();
            boolean hasVessel = !vessel.isEmpty();
            int storedXp = hasVessel ? WellspringVesselService.getStoredExperience(vessel) : 0;
            int storedLevel = hasVessel ? WellspringVesselService.getStoredLevel(vessel) : 0;
            int cost = WellspringVesselService.requiredExperience(level);
            requirements.check(Component.translatable("gui.arcanevault.talents.requirement_vessel"),
                    hasVessel);
            requirements.progress("gui.arcanevault.talents.requirement_stored_xp", storedXp, cost);
            requirements.check(Component.translatable("gui.arcanevault.talents.requirement_vessel_level",
                    storedLevel, level - 1), hasVessel && storedLevel == level - 1);
        } else if (path.equals("talent_tree/skill/utility/magnetism")) {
            Minecraft minecraft = Minecraft.getInstance();
            boolean hasMagnet = minecraft.player != null && MagnetismService.hasMagnet(minecraft.player);
            requirements.check(Component.translatable("gui.arcanevault.talents.requirement_magnet"),
                    hasMagnet);
        } else if (path.equals("talent_tree/skill/utility/alveus")) {
            ItemStack vessel = findWellspringVessel();
            boolean hasVessel = !vessel.isEmpty();
            int storedXp = hasVessel ? WellspringVesselService.getStoredExperience(vessel) : 0;
            requirements.check(Component.translatable("gui.arcanevault.talents.requirement_vessel"),
                    hasVessel);
            requirements.progress("gui.arcanevault.talents.requirement_stored_xp",
                    storedXp, WellspringVesselService.ALVEUS_UNLOCK_COST);
        } else if (path.startsWith("talent_tree/skill/offensive/oathstrike_")) {
            int level = parseLevel(path);
            boolean synced = OathstrikeQuestClientState.isAvailable();
            int swordLevel = OathstrikeQuestClientState.swordLevel();
            requirements.check(Component.translatable("gui.arcanevault.talents.requirement_oathstrike_sync"),
                    synced);
            requirements.check(Component.translatable("gui.arcanevault.talents.requirement_oathstrike_sword",
                    swordLevel, level), synced && OathstrikeQuestClientState.hasFinalSword()
                    && swordLevel == level);
            switch (level) {
                case 1 -> {
                    requirements.progress("gui.arcanevault.talents.requirement_parries",
                            OathstrikeQuestClientState.parries(), 50);
                    requirements.progress("gui.arcanevault.talents.requirement_counter_kills",
                            OathstrikeQuestClientState.counterKills(), 20);
                }
                case 2 -> requirements.progress("gui.arcanevault.talents.requirement_strike_kills",
                        OathstrikeQuestClientState.strikeKills(), 250);
                case 3 -> requirements.progress("gui.arcanevault.talents.requirement_lunge_distance",
                        (int) OathstrikeQuestClientState.lungeDistance(), 1_000);
                case 4 -> requirements.progress("gui.arcanevault.talents.requirement_whirlwind_kills",
                        OathstrikeQuestClientState.whirlwindKills(), 200);
                default -> { }
            }
        }

        return requirements.build();
    }

    public static boolean request(AdvancementHolder holder) {
        if (holder == null || !isManualUnlockNode(holder.id())) return false;
        Identifier id = holder.id();
        String path = id.getPath();

        if (path.startsWith("talent_tree/skill/utility/riftvault_")) {
            int level = parseLevel(path);
            return send(new RiftvaultUnlockPayload(level), RiftvaultUnlockPayload.TYPE,
                    "Riftvault unlock request sent");
        }

        if (path.startsWith("talent_tree/passive/resource/wellspring_")) {
            if (findWellspringVessel().isEmpty()) return false;
            if (!ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
                message("Wellspring unlock channel is unavailable.");
                return false;
            }
            ClientPlayNetworking.send(new WellspringUnlockPayload(id.toString()));
            message("Wellspring unlock request sent.");
            return true;
        }

        if (path.startsWith("talent_tree/skill/offensive/oathstrike_")) {
            return send(new OathstrikeUnlockPayload(id.toString()), OathstrikeUnlockPayload.TYPE,
                    "Oathstrike mastery unlock request sent");
        }

        if (path.equals("talent_tree/skill/utility/magnetism")) {
            return send(new MagnetismUnlockPayload(), MagnetismUnlockPayload.TYPE,
                    "Magnetism unlock request sent");
        }

        if (path.equals("talent_tree/skill/utility/alveus")) {
            return send(new AlveusUnlockPayload(), AlveusUnlockPayload.TYPE, "Alveus unlock request sent");
        }
        if (path.equals("talent_tree/passive/survival/photosynthesis")) {
            return send(new PhotosynthesisUnlockPayload(), PhotosynthesisUnlockPayload.TYPE, "Photosynthesis unlock request sent");
        }
        return false;
    }

    private static boolean isAdvancementUnlocked(Identifier id) {
        if (id == null) return false;
        if (synchronizedUnlockedTalentIds.contains(id.toString())) return true;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return false;
        for (var node : connection.getAdvancements().tree().nodes()) {
            if (!node.holder().id().equals(id)) continue;
            var progress = connection.getAdvancements().progress().get(node.holder());
            return progress != null && progress.isDone();
        }
        return false;
    }
    private static ItemStack findWellspringVessel() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null
                ? ItemStack.EMPTY
                : WellspringVesselService.findVessel(minecraft.player);
    }

    private static int parseLevel(String path) {
        try {
            return Integer.parseInt(path.substring(path.lastIndexOf('_') + 1));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload>
    boolean send(T payload, net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<T> type,
                 String successMessage) {
        if (!ClientPlayNetworking.canSend(type)) {
            message("Talent unlock channel is unavailable.");
            return false;
        }
        ClientPlayNetworking.send(payload);
        message(successMessage);
        return true;
    }

    private static void message(String value) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.gui.hud.setOverlayMessage(Component.literal(value), false);
        }
    }

    private static final class RequirementBuilder {
        private final List<Component> lines = new ArrayList<>();
        private int completed;
        private int total;

        private void check(Component requirement, boolean met) {
            total++;
            if (met) completed++;
            lines.add(Component.translatable(met
                    ? "gui.arcanevault.talents.requirement_met"
                    : "gui.arcanevault.talents.requirement_missing", requirement)
                    .withStyle(met ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED));
        }

        private void progress(String key, int current, int target) {
            check(Component.translatable(key, Math.max(0, current), target), current >= target);
        }

        private RequirementStatus build() {
            return new RequirementStatus(true, total > 0 && completed == total,
                    completed, total, lines);
        }
    }
}
