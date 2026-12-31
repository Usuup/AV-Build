# ArcaneVault-Origin — Initial Dependency Audit

Audit target: baseline `041830f3dc4e7fc01531034d034d3d3740825bbe`.
Audit documentation commit: `21b04adee2583d8998d46d9e0a07c6c61f551ef7`.

This is a source-level audit only. No gameplay code was changed in this audit pass, and no build/GameTests/playtest have been run.

## 1. Bootstrap and active runtime wiring

### Server initializer
`src/main/java/com/usuup/arcanevault/ArcaneVault.java` currently:
- Registers the built-in `talent_tree` resource pack as DEFAULT_ENABLED.
- Registers `TalentProgressSyncService`, `UtilityTalentProgressionService`, `ToolTalentsService`, `BroadworkService`, `OathstrikeProgressionService`, and other talent-dependent services.
- Calls Talent/tool/Broadwork synchronization on player join, respawn, and disconnect.
- Registers Wellspring Vessel, Alveus repair, Magnetism, Photosynthesis, enchantment upgrade, Leyline, Oathstrike, and Oathvolley systems.

### Client initializer
`ArcaneVaultClient.java` currently registers Talent GUI/input, Talent progress sync, Tool Talent preview, Broadwork input/networking, and Utility Talent progress UI/state alongside enchantment UIs.

### Mixin configuration
`src/main/resources/arcanevault.mixins.json` currently activates:
- `TalentTreeNodeOrderMixin` and `TalentTreeVisibilityMixin`.
- Oathstrike combat mixins, including Parry renderer and Lunge client mixin.
- Broadwork mining mixins.
- Leyline, Magnetism, Bastion, Photosynthesis, and anvil mixins.

Disabling the Talent UI alone would not remove runtime dependencies: services and feature logic still query Talent advancements directly.

## 2. Built-in tool mechanics are currently Talent-gated

File: `ToolTalentsService.java`.
- Timber, Veinminer, and Harvester are identified by advancement IDs under `talent_tree/skill/utility/`.
- Timber and Veinminer require `isUnlocked(player, ...)` inside `breakMode`.
- Harvester requires its unlock advancement in the block-use callback.
- Preview rendering repeats the same unlock checks.
- The service calls `UtilityTalentProgressionService.onJoin(player)` through `unlockTalentsFromInventory`, including during its server tick.
- Tool chain behavior itself is already implemented in this service; the main architectural change is removing Talent/Advancement gating without breaking protection, tool compatibility, durability, and preview behavior.

Implication: do not merely remove the resource pack. Convert the service to always-on behavior, remove progression callbacks and update GameTests together.

## 3. Broadwork baseline finding and conversion status

File: `BroadworkService.java`.
- `isUnlocked` checks the Broadwork Talent advancement.
- Mining and queued work require both `isEnabled` and `isUnlocked`.
- Toggle and orientation controls reject players without the Talent.
- The current behavior is a player toggle, not an armor-equipped passive effect.

Conversion completed on `main`: Broadwork is now a passive Level I armor enchantment. The service checks worn armor directly, no Talent advancement or live ON/OFF keybinding is required, and client/server mining scaling reads the same equipped-armor condition. The 3×3 area, visibility, mining scaling, vanilla interaction, and durability-safety logic were retained.

## 4. Magnetism baseline finding and conversion status

File: `MagnetismService.java`.
- Magnetism is active only when the player has unlocked the Magnetism Talent and carries the custom Magnet item.
- It registers an unlock payload and uses a Talent advancement ID.
- Pickup/XP behavior is implemented separately in mixins and services.

Conversion completed on `main`: the active item-pickup and XP-orb attraction hooks now read the Magnetism enchantment from worn armor. The old Magnet item and unlock payload are no longer part of activation; the existing pickup extension, XP follow range, and manual-drop exclusion remain.

## 5. Oathstrike is a coupled multi-ability implementation

Files: `OathstrikeService.java`, `OathstrikeProgressionService.java`, Oathstrike networking/HUD/mixins/GameTests.
- Parry is now a built-in mechanic with no enchantment requirement and no counterattack. Its existing guard timing, cooldown, defensive knockback, sound, and particles remain.
- Strike critical logic reads the independent Strike enchantment; Iaido dash/charge reads Iaido; Whirlwind/Swirl combo reads Swirl; Samsara Karma/activation reads Samsara from worn armor.
- The old Oathstrike enchantment data definition has been removed. Its Java key/helper and old progression implementation remain in the source tree only as inactive legacy/reference code.
- `OathstrikeProgressionService` is no longer registered, and its quest-sync payload is no longer registered.

Implication: the requested split is a substantial refactor, not a rename:
- Parry must no longer require Oathstrike on a sword.
- Strike, Iaido, Swirl, and Samsara each need their own enchantment-level source and item applicability.
- Shared mechanics/state can be reused, but ability checks and progression must be separated so one enchantment does not implicitly grant another ability.
- Existing Oathstrike GameTests are coupled to the current level ladder and will need redesign alongside the split.

## 6. Wellspring + Alveus baseline finding and conversion status

Relevant files include:
- `LeylineEnchantment.java`, `LeylineSavedData.java`, Leyline networking/HUD/flex-data classes.
- `WellspringVesselService.java`, `WellspringVesselItem.java`, `AlveusRepairService.java`.
- `ExperienceOrbLeylineMixin`, `ServerPlayerLeylineExperienceMixin`, `LeylineLoot`, and Wellspring GameTests.

Current code still contains a Wellspring Vessel XP/level unlock flow and Alveus unlock/repair requirements. Alveus repair checks both the Alveus unlock and Wellspring level. The existing Leyline enchantment already has its own eligibility/capacity logic and data bank.

Conversion completed on `main`: Leyline I–III now carry the former Wellspring XP multipliers and Alveus repair uses the existing Leyline XP bank without Wellspring/Alveus unlocks. The legacy Vessel item/service source remains inactive for reference; the Vessel service is no longer registered.

## 7. Build configuration and verification

- Minecraft: 26.3.
- Fabric Loader: 0.20.1.
- Fabric API: 0.167.0+26.3.
- Java toolchain/release: 25.
- Mod version in baseline: 3.1.0-A4.
- GameTest source set is configured; Penchant is declared as GameTest-only runtime dependency.
- No build, GameTests, or in-game playtest result is established by this audit.

## 8. Recommended implementation order after audit

1. Refactor Harvester/Timber/Veinminer to always-on built-ins; update previews and tests; remove their Talent progression callbacks.
2. [x] Separate Parry from Oathstrike gating and remove all counterattack behavior.
3. [x] Split Strike, Iaido, Swirl, and Samsara into independent enchantments and remove the active Oathstrike enchantment definition.
4. [x] Convert Broadwork to armor-enchantment activation.
5. [x] Convert Magnetism to armor-enchantment activation.
6. [x] Consolidate Wellspring + Alveus into the existing Leyline enchantment.
7. [x] Deactivate Talent resource pack/UI registrations while retaining source files as archive/reference.

## Audit status

- [x] Repository tree inventory.
- [x] Server/client bootstrap and mixin registration inspected.
- [x] Tool Talent, Broadwork, Magnetism, Oathstrike, and Leyline/Wellspring service dependencies inspected.
- [ ] Full registration/tag/loot/translation audit.
- [ ] GameTest inventory and dependency audit.
- [ ] Baseline build and GameTests.
- [ ] In-game verification.


## 9. GameTest assumptions found

- `ToolTalentsGameTests.toolAcquisitionAloneDoesNotUnlockUtilityTalents` explicitly asserts that Timber, Harvester, Veinminer, Smart Mine Selector, and Broadwork remain locked behind separate Talent advancements. This test must be replaced when the three tool features become always-on built-ins; Smart Mine Selector/Broadwork should not be silently converted as part of that change.
- The remaining tool tests cover useful behavior that should be preserved: connected-tree boundaries, ore identity/diagonal connections, vanilla Silk Touch/Fortune drops and XP, and crop replanting.
- `OathstrikeGameTests` currently validates the combined five-level Oathstrike enchantment and Parry mechanics, so those tests must be split by ability as the new enchantments are introduced.
- `WellspringGameTests` currently asserts the Vessel XP/level ladder and Alveus unlock cost. These are legacy assumptions and must be rewritten only after the exact retained Leyline behavior is specified and implemented.
- At the initial audit baseline, Oathstrike was a five-level sword enchantment. Its data definition has since been removed and its abilities split. Leyline remains a durability-category enchantment with a 512-level cap.

## 10. Audit conclusion

The first implementation slice should be limited to Harvester, Timber, and Veinminer. Their connected-block algorithms and safety/durability logic are already present, while their Talent dependencies are localized in `ToolTalentsService` plus the old GameTest assertion and progression callbacks. This is the smallest useful conversion to validate the new no-Talent architecture.

At the initial audit checkpoint, the Talent resource pack and GUI were still active. Subsequent implementation converted the dependent features and deactivated those registrations; see section 17.


## 11. First implementation slice — always-on tool mechanics

Implemented on `main` after the audit:
- Removed Talent advancement checks from Timber and Veinminer activation.
- Removed the Talent advancement check from Harvester activation.
- Removed Talent checks from the corresponding client preview paths.
- Removed runtime calls that fed Timber/Veinminer block counts into `UtilityTalentProgressionService`.
- Removed the runtime registration of `UtilityTalentProgressionService` from `ArcaneVault.onInitialize`.
- Removed the progression auto-sync call from the tool service's join/tick runtime paths.
- Retained the legacy progression hook and source implementation for archived/reference GameTests only; the production initializer and runtime paths do not invoke it.
- Updated the old test name to clarify that acquiring tools does not award legacy Talent advancements. Existing detailed legacy progression tests remain as reference tests.

Safety logic retained: shift activation, correct tool checks, protected/player-placed tree checks, durability protection, connected-block scanning, vanilla loot calculation, crop replant behavior, and preview payloads.

Verification status for this slice:
- Source-level reference check: no `UtilityTalentProgressionService` registration remains in `ArcaneVault.java`; no advancement-gating checks remain in the runtime Timber/Veinminer/Harvester paths.
- Build: not run.
- GameTests: not run.
- In-game playtest: not run.

At the initial implementation checkpoint, Smart Mine Selector and Broadwork were not yet converted and Talent UI/resource pack remained active. Subsequent sections document their conversion/deactivation status.


### Follow-up regression coverage
- Added a GameTest that exercises the actual server-side activation decision and verifies Timber activates with Shift + axe and Veinminer with Shift + a correct pickaxe, without awarding or checking Talent advancements.
- The test also verifies Timber still rejects a non-axe tool.
- This is source-level test coverage only until the repository has a build/GameTest workflow and the test suite is run.


## 12. Built-in Parry implementation slice

Implemented on `main`:
- Removed the Oathstrike main-hand enchantment requirement from Parry input requests and the server damage guard.
- Kept the existing hold duration, heartbeat validation, successful-parry cooldown, damage-source filtering, impact sound, and particle effects.
- Removed player counterattack activation from right-click and the player attack mixin.
- Parry stops incoming projectiles instead of reflecting them, and no longer grants projectile/melee counterattack healing.
- Removed the old counterattack Blindness and damage-vulnerability buff.
- Kept defensive knockback and existing Parry presentation.
- Removed the active Parry reward callback into Oathstrike Progression.
- Removed counterattack behavior from the boss/Oathkeeper Parry path as well.

GameTests updated to cover:
- Parry guard activation without Oathstrike.
- No melee follow-up counterattack or counter damage.
- Incoming projectile is discarded rather than reflected.
- No counterattack healing, Blindness, or vulnerability.
- No left/right-click follow-up counterattack.

Verification:
- Source and GameTest edits committed.
- Build and GameTests have not been run.
- Old Oathstrike remains temporarily registered because Strike, Iaido, Swirl, and Samsara have not yet been migrated to their own enchantments. It is not yet correct to claim Oathstrike has been fully removed from active gameplay.


## 13. Split combat enchantment implementation

Implemented on `main`:
- Added `CombatEnchantmentKeys` and `CombatEnchantmentLevels` for independent lookups.
- Added `strike.json`, `iaido.json`, `swirl.json`, and `samsara.json`; each is currently Level I. Strike/Iaido/Swirl support swords; Samsara supports armor slots.
- Rewired the combat service so no active ability check reads the old Oathstrike key:
  - Strike critical logic → Strike.
  - Iaido input, dash, targeted dash, and kill charge → Iaido.
  - Whirlwind combo/animation and Leyline-cost activation → Swirl.
  - Samsara Karma, orb XP, kill Karma, ready aura, and recovery → Samsara on worn armor.
- Removed Oathstrike's data definition and removed its references from Penchant disabled/no-leveling, quest-gated, enchanting-table, and loot tags.
- Added the four new enchantments to enchanting-table and random-loot/book tags and the upgrade catalogue. They have no level-up recipes while their maximum level is I.
- Deactivated Oathstrike Progression registration and its quest-sync payload.
- Reworked Oathstrike GameTests to assert that the old key is not registered and the four independent enchantments are registered.

Verification:
- Source-level review only; no build, GameTests, or in-game playtest has been run.


## 14. Broadwork armor-enchantment implementation

Implemented on `main`:
- Added `arcanevault:broadwork` as a Level I armor enchantment.
- Added its translation, upgrade-catalogue entry, enchanting-table and random-loot/book availability.
- Replaced both `isEnabled` and `isUnlocked` runtime decisions with the worn Broadwork armor-enchantment check.
- Removed serverbound ON/OFF and orientation-cycle payload registration, and stopped registering the Broadwork toggle key on the client.
- Updated mining progress scaling to check worn armor directly on both client and server.
- Updated Broadwork GameTest setup so the helper equips/removes the enchantment instead of setting a toggle or awarding a Talent advancement.

Retained:
- 3×3 block geometry and AUTO orientation.
- Visibility and occlusion checks.
- Pickaxe/axe/shovel/hoe compatibility.
- Vanilla drop calculation and right-click tool interaction.
- Final-durability protection and bounded server-side break jobs.

Verification:
- Source-level review only; build/GameTests and in-game playtest remain unverified.


## 15. Magnetism armor-enchantment implementation

Implemented on `main`:
- Added `arcanevault:magnetism` as a Level I armor enchantment.
- Added its translation, upgrade-catalogue entry, enchanting-table and random-loot/book availability.
- Changed `MagnetismService.isActive` to check the worn armor enchantment; the legacy Magnet inventory item and Talent advancement no longer activate it.
- Removed the serverbound unlock payload registration.
- Kept item pickup extension, XP-orb follow behavior, and manual-drop protection.
- Added a GameTest that verifies the legacy Magnet item alone has no effect and the armor enchantment activates/deactivates the passive behavior.

Verification:
- Source-level review only; build/GameTests and in-game playtest remain unverified.


## 16. Wellspring + Alveus → Leyline implementation

Implemented on `main`:
- Added Leyline carried-level lookup and XP multipliers: Leyline I/II/III+ give player XP 2×/3×/4× and Leyline orb accounting 3×/5×/7×.
- XP multiplier tier is the highest Leyline level on any eligible carried stack; multiplier is capped at former Wellspring III behavior.
- Alveus repair now requires only a Leyline-enchanted damageable item in the main hand, an anvil interaction, and Leyline XP in the existing bank. The existing hold-to-channel, durability-per-unit, sound/particle, and Oathbound Stage 3 anvil coexistence paths remain.
- Removed Wellspring Vessel service registration, so the old Vessel no longer collects XP, crafts bottles, or unlocks Wellspring/Alveus in active gameplay. The item registration and legacy service source remain for reference/backward compatibility; the client tooltip callback is removed.
- Added `LeylineGameTests` for the merged multipliers and anvil repair without Talent unlocks. Updated the Samsara raw-orb-XP test and legacy Vessel XP-accounting test.

Verification:
- Source-level review only; build/GameTests and in-game playtest remain unverified.


## 17. Talent runtime deactivation

Implemented on `main`:
- Removed builtin Talent-tree resource-pack registration from Origin bootstrap.
- Removed Talent progress-sync registration and join/respawn sync calls.
- Removed client Talent GUI, Talent key input, progress-sync clients, and utility-progress client state registration.
- Removed Talent tree advancement visibility/order mixins from `arcanevault.mixins.json`.
- Confirmed remaining gameplay features use their new forms: Parry built-in; Strike/Iaido/Swirl/Samsara enchantments; Broadwork/Magnetism armor enchantments; Wellspring + Alveus merged into Leyline; Timber/Veinminer/Harvester built-in; Photosynthesis built-in.
- Utility progression, old Talent advancements/resource files, unlock payloads, and old services remain in source as inactive archive/reference. They are not registered by Origin runtime.

Verification:
- Source-level review only; build/GameTests and in-game playtest remain unverified.


## 18. Remaining unmapped Talent feature: Smart Mine Selector

- Smart Mine Selector was present in the legacy utility progression tests but was not part of the user's approved Origin conversion list.
- Its preview path is now inactive/removed from active tool preview generation; the old advancement/progression source remains in the repository as archive/reference.
- Its legacy GameTests are no longer registered as active GameTests. It is not currently an Origin gameplay feature.
