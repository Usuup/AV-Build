package com.usuup.arcanevault;

public final class OathstrikeQuestClientState {
    private static boolean available;
    private static boolean hasFinalSword;
    private static int swordLevel;
    private static int parries, counterKills, strikeKills, whirlwindKills;
    private static double lungeDistance;

    private OathstrikeQuestClientState() {}

    public static void update(OathstrikeQuestSyncPayload payload) {
        available = true;
        hasFinalSword = payload.hasFinalSword();
        swordLevel = Math.max(0, Math.min(5, payload.swordLevel()));
        parries = Math.max(0, Math.min(50, payload.parries()));
        counterKills = Math.max(0, Math.min(20, payload.counterKills()));
        strikeKills = Math.max(0, Math.min(250, payload.strikeKills()));
        lungeDistance = Math.max(0.0D, Math.min(1000.0D, payload.lungeDistance()));
        whirlwindKills = Math.max(0, Math.min(200, payload.whirlwindKills()));
    }

    public static void clear() {
        available = false;
        hasFinalSword = false;
        swordLevel = 0;
        parries = counterKills = strikeKills = whirlwindKills = 0;
        lungeDistance = 0.0D;
    }

    public static boolean isAvailable() { return available; }
    public static boolean hasFinalSword() { return hasFinalSword; }
    public static int swordLevel() { return swordLevel; }
    public static int parries() { return parries; }
    public static int counterKills() { return counterKills; }
    public static int strikeKills() { return strikeKills; }
    public static double lungeDistance() { return lungeDistance; }
    public static int whirlwindKills() { return whirlwindKills; }

    public static String getNodeProgressText(int level) {
        if (!available) return "Progress: waiting for server sync";
        return switch (level) {
            case 1 -> "Progress: Parry " + parries + "/50 | Counter " + counterKills + "/20 kills";
            case 2 -> "Progress: " + strikeKills + "/250 kills";
            case 3 -> "Progress: " + (int) lungeDistance + "/1000 blocks";
            case 4 -> "Progress: " + whirlwindKills + "/200 kills";
            case 5 -> "No additional mastery requirement; Samsara follows Oathstrike IV";
            default -> "No additional mastery requirement";
        };
    }
}
