# ArcaneVault 2.8.1 — Oathstrike Mastery Hotfix

**Date:** 21 December 2026  
**Base:** Stable 2.8.0  
**Status:** Candidate; automated verification pending  
**Minecraft:** Java Edition 26.3  
**Java:** 25  
**Fabric Loader:** 0.20.1  
**Fabric API:** 0.167.0+26.3

## Scope

- Strike mastery target: 250 hostile kills while Strike is unlocked. Progress counts direct hostile hits regardless of whether the random Strike Critical proc occurs; the player must still land the final blow.
- Lunge mastery target: 1,000 cumulative horizontal blocks.
- Parry 50, Attack Counter 20 kills, and Whirlwind 200 kills remain unchanged.
- Numeric progress is synchronized from the server and shown in each Oathstrike Advancement hover tooltip and the Sword Oathstrike item tooltip. No progress bars are used.
- Player Lunge schedules Whirlwind two ticks (0.1 seconds) after activation.
- Direct Whirlwind hits may trigger Strike Critical. Lunge damage and Thorns reflection cannot. Strike does not require vanilla jump-critical conditions.
- Whirlwind enchantment inheritance is reduced from 75% to 50% for bonus damage, Fire Aspect duration, and Knockback. Existing base Whirlwind damage and radius remain unchanged.
- The colored native Oathstrike level row is hidden after enchantment level upgrades; the custom weapon name remains visible.

## Preserved boundaries

- This is a hotfix on the 2.8.0 stable baseline; Stage 3/4, Final Forge, Void Arena assets, and oathkeeper_arena.nbt are not redesigned.
- Usuup/ArcaneVault remains source of truth. Usuup/AV-Build remains build/test mirror.
- CustomAnvilTransaction.java remains source-only. GitHub Actions workflow files remain exclusive to AV-Build.

## Verification

Build, resource validation, and the complete required GameTest suite must pass in AV-Build before this candidate can be called stable. Manual in-game verification of the Lunge delay, Whirlwind-to-Strike interaction, mastery sync, and tooltip rendering remains a separate owner-side acceptance check.
