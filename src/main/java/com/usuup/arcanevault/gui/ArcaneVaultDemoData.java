package com.usuup.arcanevault.gui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Immutable, client-independent placeholder catalogue for the first ArcaneVault GUI prototype.
 *
 * <p>This class deliberately contains no gameplay hooks, persistence, networking, or client imports.
 * It is safe to inspect from dedicated-server GameTests.</p>
 */
public final class ArcaneVaultDemoData {
    private static final List<Entry> ENTRIES = createEntries();

    private ArcaneVaultDemoData() {
    }

    public enum MainTab {
        SKILL("skill", "Skill", "Learned techniques and trained actions.", 0xFFB98A55),
        PASSIVE("passive", "Passive", "Automatic traits and effects that remain active.", 0xFF78A88A),
        ABILITY("ability", "Ability", "Special powers with active or conditional activation.", 0xFFAA88D4);

        private final String id;
        private final String label;
        private final String description;
        private final int accentColor;

        MainTab(String id, String label, String description, int accentColor) {
            this.id = id;
            this.label = label;
            this.description = description;
            this.accentColor = accentColor;
        }

        public String id() { return id; }
        public String label() { return label; }
        public String description() { return description; }
        public int accentColor() { return accentColor; }
    }

    public enum Category {
        OFFENSIVE(
                "offensive",
                "Offensive",
                "Combat-focused content designed to deal damage and pressure enemies.",
                "minecraft:redstone_block",
                0xFFD17B50
        ),
        DEFENSIVE(
                "defensive",
                "Defensive",
                "Protective abilities focused on survival and damage mitigation.",
                "minecraft:shield",
                0xFF719BD3
        ),
        MOBILITY(
                "mobility",
                "Mobility",
                "Movement enhancements for speed, jumping, and aerial traversal.",
                "minecraft:potion",
                0xFF55BFC7
        ),
        SUPPORT(
                "support",
                "Support",
                "Helpful effects that assist allies and improve team performance.",
                "custom:heart",
                0xFFD4778C
        ),
        UTILITY(
                "utility",
                "Utility",
                "Practical functions that improve interaction and everyday activities.",
                "minecraft:scaffolding",
                0xFFC5A05E
        ),
        EXPLORATION(
                "exploration",
                "Exploration",
                "Tools and abilities designed to improve navigation and discovery.",
                "minecraft:compass",
                0xFF82A9D2
        ),
        RESOURCE(
                "resource",
                "Resource",
                "Mechanics focused on gathering, managing, and optimizing resources.",
                "minecraft:hay_block",
                0xFF88B66A
        );

        private final String id;
        private final String label;
        private final String description;
        private final String iconItemId;
        private final int accentColor;

        Category(String id, String label, String description, String iconItemId, int accentColor) {
            this.id = id;
            this.label = label;
            this.description = description;
            this.iconItemId = iconItemId;
            this.accentColor = accentColor;
        }

        public String id() { return id; }
        public String label() { return label; }
        public String description() { return description; }
        public String iconItemId() { return iconItemId; }
        public int accentColor() { return accentColor; }
    }

    /**
     * A display-only content entry. Progress values are intentionally independent per entry.
     */
    public record Entry(
            String id,
            MainTab tab,
            Category category,
            String code,
            String title,
            String description,
            boolean unlocked,
            int level,
            int maxLevel,
            int progressPercent,
            String unlockRequirement,
            String progressionMethod,
            String effectPreview
    ) {
    }

    public record UnlockProgress(int unlocked, int total) {
        public int percent() {
            return total <= 0 ? 0 : (int) Math.round(unlocked * 100.0D / total);
        }
    }

    public static List<Entry> allEntries() {
        return ENTRIES;
    }

    public static List<Entry> entriesFor(MainTab tab, Category category) {
        return ENTRIES.stream()
                .filter(entry -> entry.tab() == tab && entry.category() == category)
                .toList();
    }

    public static UnlockProgress unlockProgress(MainTab tab, Category category) {
        List<Entry> entries = entriesFor(tab, category);
        int unlocked = (int) entries.stream().filter(Entry::unlocked).count();
        return new UnlockProgress(unlocked, entries.size());
    }

    /**
     * Validates the prototype fixture: 3 tabs × 7 categories × 3 entries,
     * with stable unique IDs and a mixture of locked/unlocked/level states.
     */
    public static boolean validate() {
        if (ENTRIES.size() != MainTab.values().length * Category.values().length * 3) {
            return false;
        }

        Set<String> ids = new HashSet<>();
        for (Entry entry : ENTRIES) {
            if (entry == null || !ids.add(entry.id())) {
                return false;
            }
            if (entry.level() < 0 || entry.maxLevel() < 1 || entry.level() > entry.maxLevel()) {
                return false;
            }
            if (entry.progressPercent() < 0 || entry.progressPercent() > 100) {
                return false;
            }
            if (!entry.unlocked() && (entry.level() != 0 || entry.progressPercent() != 0)) {
                return false;
            }
            if (entry.level() == entry.maxLevel() && entry.progressPercent() != 100) {
                return false;
            }
        }

        for (MainTab tab : MainTab.values()) {
            for (Category category : Category.values()) {
                List<Entry> entries = entriesFor(tab, category);
                long unlocked = entries.stream().filter(Entry::unlocked).count();
                if (entries.size() != 3 || unlocked != 2) {
                    return false;
                }
            }
        }
        return ids.size() == ENTRIES.size();
    }

    private static List<Entry> createEntries() {
        List<Entry> entries = new ArrayList<>();
        String[] codes = {"A1", "B1", "C1"};

        for (MainTab tab : MainTab.values()) {
            for (Category category : Category.values()) {
                String[] names = namesFor(category);
                for (int i = 0; i < codes.length; i++) {
                    String code = codes[i];
                    boolean unlocked = i != 1;
                    int maxLevel = switch (i) {
                        case 0 -> 5;
                        case 1 -> 4;
                        default -> 3;
                    };
                    int level = switch (i) {
                        case 0 -> 2;
                        case 1 -> 0;
                        default -> maxLevel;
                    };
                    int progress = switch (i) {
                        case 0 -> 45;
                        case 1 -> 0;
                        default -> 100;
                    };

                    String id = tab.id() + "/" + category.id() + "/" + code.toLowerCase();
                    String description = "Prototype entry for the " + tab.label()
                            + " collection in the " + category.label()
                            + " category. This sample is display-only and has no gameplay effect.";
                    String requirement = unlocked
                            ? "Unlocked in the demonstration profile."
                            : "Locked placeholder. Example requirement: complete the " + category.label()
                                    + " introduction objective.";
                    String progression = switch (tab) {
                        case SKILL -> "Demo method: perform the related technique in a controlled test scenario.";
                        case PASSIVE -> "Demo method: accumulate qualifying activity while this passive is active.";
                        case ABILITY -> "Demo method: complete ability-specific objectives in the demonstration profile.";
                    };
                    String effect = "Preview only: this entry shows how an effect summary will appear. No effect is applied.";

                    entries.add(new Entry(
                            id,
                            tab,
                            category,
                            code,
                            names[i],
                            description,
                            unlocked,
                            level,
                            maxLevel,
                            progress,
                            requirement,
                            progression,
                            effect
                    ));
                }
            }
        }

        return List.copyOf(entries);
    }

    private static String[] namesFor(Category category) {
        return switch (category) {
            case OFFENSIVE -> new String[] {"Arcane Pulse", "Pressure Wave", "Final Resonance"};
            case DEFENSIVE -> new String[] {"Aegis Ward", "Stoneheart", "Last Bastion"};
            case MOBILITY -> new String[] {"Windstep", "Skybound", "Swift Current"};
            case SUPPORT -> new String[] {"Kindred Pulse", "Vital Chorus", "Shared Grace"};
            case UTILITY -> new String[] {"Handy Craft", "Quick Arrangement", "Masterwork"};
            case EXPLORATION -> new String[] {"Wayfinder", "Echo Trace", "Far Horizon"};
            case RESOURCE -> new String[] {"Wellspring Seed", "Harvest Cycle", "Leyline Attunement"};
        };
    }
}
