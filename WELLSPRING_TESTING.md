# Wellspring — Manual Testing Record

**Version:** ArcaneVault 2.0.0  
**Date:** 2026-12-12  
**Target:** Minecraft Java 26.3 · Fabric Loader 0.20.1 · Fabric API 0.167.0+26.3 · Java 25

## Wellspring III — confirmed in-game results

| Effect | Expected multiplier | Status | Test notes |
|---|---:|---|---|
| Player XP awards | ×4 | **Passed — user-confirmed** | Tested by smelting Cobblestone into Stone in a Furnace and collecting the output. User confirmed it worked; exact XP before/after values were not recorded. |
| Leyline Orb XP accounting | ×7 | **Passed — user-confirmed** | User separately confirmed the Leyline multiplier worked in-game. Exact test procedure and numeric before/after values were not recorded. |

The user had unlocked Wellspring I, II, and III. These manual results specifically verify the Wellspring III effects; they do not establish manual verification of Wellspring I/II multipliers.

## Expected multiplier progression

| Wellspring level | Player XP awards | Leyline Orb accounting |
|---|---:|---:|
| I | ×2 | ×3 |
| II | ×3 | ×5 |
| III | ×4 | ×7 |

## Repeatable Player XP test

1. Unlock Wellspring III.
2. Keep a Wellspring Vessel directly in the player's inventory.
3. Smelt Cobblestone into Stone in a Furnace.
4. Collect the output and observe the XP award.
5. Compare against the normal smelting XP baseline; record exact before/after values if possible.

## Leyline Orb test

Wellspring III should make one Leyline Orb count as seven times its normal XP value. The user's manual confirmation is recorded above. For a future quantitative record, note the number of orbs and the exact XP before and after use.

## Known interaction follow-ups

- **Intended unlock input:** right-click directly on a Wellspring Advancement node. Left-click must remain vanilla navigation and must not unlock anything.
- **Restoration:** the latest source snapshot removes the selected-node / right-click-Vessel workflow and restores direct right-click on the node. The server still validates the node ID, Vessel XP, and sequential I → II → III progression.
- **Minecraft 26.3 input correction:** the client mixin pins `AdvancementsScreen.mouseClicked(MouseButtonEvent, boolean)`, logs callback entry for mouse buttons, logs Wellspring widget hits, and logs payload sends. Left-click is passed through to vanilla; only right-click on Wellspring I–III is consumed.
- **Hit-test:** vanilla `AdvancementTab.tick` receives coordinates relative to the actual Advancement page origin; vanilla applies the 26x26 widget bounds and current scroll offsets. No `AbstractContainerScreenAccessor` is used for AdvancementsScreen.
- **Paginated Advancements:** helper moved to `com.usuup.arcanevault.compat`, outside the Mixin package.
- **Background:** the Talent tab uses `minecraft:block/chiseled_bookshelf_empty`; other Advancement tabs retain their normal backgrounds.
- **Manual retest pending:** verify left/right mouse routing, payload/server acceptance, texture loading, and Paginated Advancements 2.9.0+26.3 in-game.

## Verification boundaries

- Manual in-world: Wellspring III Player XP ×4 and Leyline Orb ×7 are user-confirmed.
- Automated GameTests: recorded separately in CI; do not substitute CI success for manual gameplay verification.
- Not yet manually verified here: Wellspring I/II effect multipliers, dedicated server, and multiplayer behavior.
