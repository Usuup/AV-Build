# Oathstrike — Levels 1–5 Implementation Record

**Status:** Implemented on the `feature/oathstrike-levels-1-5` work branch and mirrored to `Usuup/AV-Build`.  
**Target:** Minecraft 26.3 · Fabric Loader 0.20.1 · Fabric API 0.167.0+26.3 · Java 25.  
**Authority:** This record supersedes older Oathstrike values in `ArcaneVault_idea.md`.

## Global decisions

- Oathstrike's maximum enchantment level is **X**. This implementation covers Levels I–V only; Levels VI–X remain undecided.
- Talent and Enchantment remain separate systems.
- **Default level:** Oathstrike starts at **Level I** when obtained; it must not start unenchanted or at Level 0.
- **Upgrade storage and progression:** Oathstrike's level upgrades are managed through the item's **NBT data**. Penchant is not the progression or upgrade system for Oathstrike.
- **Penchant visibility — explicit requirement:** Oathstrike must be completely absent from the Penchant menu/UI. It must not appear as `Strange Enchant`, as a listed enchantment, or as a progression/upgrade path. Keep the actual ArcaneVault/Minecraft Oathstrike enchantment registered for its own item/runtime behavior. Penchant 0.6.2 exposes `penchant:disabled` to hide an enchantment from its menu and `penchant:no_leveling` to prevent its use-based progression; ArcaneVault supplies Oathstrike in both tags. Do not remove or alter Penchant entries or progression for other enchantments.
- **Display name:** The player-facing enchantment name is **Oathstrike**; do not expose the raw translation key `ENCHANTMENT.ARCANEVAULT.OATHSTRIKE`.
- First Forging costs 200 XP levels; Final Forging costs 500 XP levels. These forging transactions and Oathkeeper's Sigil acquisition are not part of this ability-runtime implementation.
- The enchantment data is registered for vanilla swords. For development verification, a sword can be enchanted with `/enchant @s arcanevault:oathstrike 5` (with commands enabled). This command is a testing shortcut, not the intended player upgrade flow.
- Sound and particle effects are emitted server-side so nearby players receive them.

## Level I — Parry

- Input: configurable keybind, default **G**. Right Click remains untouched.
- Client pose: vanilla Shield Blocking arm pose, applied as a render-state pose override; no Shield needs to be held.
- Server validates melee damage only: direct melee attacker must be the damage source; projectile and environmental damage are excluded.
- Timing request window: three server ticks after the Parry input arrives.
- Successful Parry cancels the incoming hit, applies Slowness for 40 ticks, and applies knockback.
- Cooldown is half the current vanilla Sword attack-strength recharge interval, rounded up to whole ticks.
- Custom Parry OGG plus vanilla anvil sound; vanilla flash, crit, and indicator particles. The Parry and all other Oathstrike sound playback volumes were increased after the user reported that nearly all mod sounds were too quiet; audio remains on the `PLAYERS` category.
- Saved quest counters: successful Parries and kills of targets marked as stunned by that player's Parry.

## Level II — Strike

- 75% Strike Critical chance.
- Adds 200% of Sword base attack damage to the incoming melee hit. Vanilla Critical remains enabled, so both bonuses can apply to the same attack.
- Strike Critical does not multiply enchantment, potion, or unrelated extra damage.
- Each Strike Critical consumes 25 Sword durability in the original Level I–V implementation. The approved follow-up revision below reduces this cost to **5 durability**.
- Double Critical adds the respawn-anchor sound and soul-fire particles.
- Strike Critical final blows are tracked for the 700-kill quest.

## Level III — Lunge

- Trigger in the original implementation: Left Click while the crosshair points into air (MISS); normal attacks on entities and normal block interaction remain available.
- No enemy target is required.
- Costs 4 Leyline XP per successful use in the original implementation. The approved follow-up revision below increases this cost to **25 Leyline XP**.
- Dash follows the player's look direction. Timing accepts a two-tick early/late window around the current Sword attack cooldown.
- A miss resets the current streak to zero; the saved personal-best streak remains.
- Uses vanilla cloud/sweep particles and vanilla sweep/orb sounds. All Oathstrike sounds are audited for audible volume while retaining the `PLAYERS` category so user sound-category settings remain respected.
- A timing miss resets the streak only; it must not reset the vanilla attack-strength ticker or move the timing anchor, preventing a hidden repeat-use lockout. Successful Lunge still resets the Sword attack-strength ticker as part of its timing cycle.
- Current and best streaks are stored in world SavedData.
- **Original gameplay feedback / superseded:** The user previously reported that Lunge could only be used once. A later gameplay session established that repeat Lunge was enjoyable and working well; see the latest milestone below. Do not treat the earlier one-use report as the current gameplay status.

## Level IV — Whirlwind

- Three successful vanilla Sweeping Attacks automatically charge and trigger Whirlwind. No Right Click activation.
- Base radius: 3 blocks. Each target is hit at most once per activation.
- Base damage: 60% of Sword base damage per target. Sweeping Edge increases both damage and radius.
- Whirlwind damage is explicitly excluded from Strike Critical and vanilla critical processing.
- Costs 8 Leyline XP; cooldown is 160 ticks (8 seconds).
- The Master of Blades quest counts an activation only when at least three unique enemies are hit.
- **Historical gameplay feedback:** The user previously attempted to activate Whirlwind by right-clicking an enemy and observed no effect. This is consistent with the documented trigger not being right-click. Later overall gameplay feedback reported the abilities as working well; retain the three-sweep trigger unless a separate design decision changes it.

## Level V — Samsara

- Sword kill: +1 Karma. Successful Parry: +2 Karma. Karma is capped at 100.
- Automatically triggers when health is at or below 20% Max Health, Karma is 100, and the cooldown is ready.
- Consumes all Karma; restores 50% Max Health in ten pulses over five seconds.
- Removes removable negative status effects and knocks back enemies in a five-block radius.
- Cooldown: 1,800 ticks (90 seconds).
- Cycle of Rebirth quest: after each activation, kill ten enemies within 30 seconds; complete five cycles.
- Karma, cooldown, cycle deadline, and quest progress are stored in world SavedData.
- **Gameplay status:** The documented activation method is automatic; it is not activated by a button.
- **Resource validator regression — fix applied:** The old validator compared Advancement `display.title` and `display.description` as single JSON objects, while ArcaneVault's Talent Tree uses colored Minecraft Text Component arrays. This caused a false failure at Wellspring I. Added `require_component_array` and restored array-aware Wellspring, Alveus, and Talent Tree checks; Oathstrike checks are layered on top without weakening existing validation.
- **Build mirror policy:** Follow the current repository access/build SOP. Source development stays on the private ArcaneVault feature branch; build and GameTest execution must use the designated `Usuup/AV-Build` mirror only. Never trigger CI in the private source repository.

## Post-gameplay observations and follow-up fixes

- **Localization — fix applied:** Added `enchantment.arcanevault.oathstrike: Oathstrike` to `en_us.json`; resource validation requires it.
- **Penchant UI — fix applied:** The user clarified that the issue is not bookshelf/discovery. Oathstrike appeared in the Penchant menu as `Strange Enchant` and exposed a progression path. ArcaneVault adds Oathstrike to Penchant's `disabled` and `no_leveling` enchantment tags. GameTest and resource validation check both exclusions. Oathstrike remains a native ArcaneVault/Minecraft enchantment; its level remains stored in the item's enchantment component/NBT. Other enchantments are unchanged.
- **Audio/effects — gameplay verified stable:** The user confirmed that the revised ability effects and sounds are stable/working well in gameplay. Keep the increased sound volumes and the `PLAYERS` category. No further audio/effect changes are requested at this time. A source-wide scan of main Java classes and mixins found playback calls only in `OathstrikeService` and `AlveusRepairService`.
- **Latest gameplay milestone — Oathstrike I–V:** The user reported that the Oathstrike abilities are working well and specifically praised Lunge's movement as highly enjoyable ("loncat sana sini"). Treat this as a successful user gameplay milestone for the current I–V implementation. This is user-reported gameplay verification, distinct from automated GameTest results; it does not mean every possible edge case has been exhaustively tested.
- **Latest repeat-use status:** The user's later gameplay feedback supersedes the earlier report that Lunge only worked once. Lunge is now reported as usable/enjoyable in the current play session; do not reopen the old repeat-use issue without new evidence.
- **Strike sound — gameplay verified stable:** Included in the user's confirmation that revised Oathstrike effects and sounds are now working well. No additional sound changes requested.
- **Whirlwind:** Earlier right-click attempt did not activate it; the intended trigger remains three successful vanilla Sweeping Attacks. The later overall positive gameplay feedback is recorded, but does not independently document a controlled test of every Whirlwind edge case.
- **Samsara:** Its activation remains automatic. The latest general positive feedback is recorded, but does not independently document a controlled test of every Samsara edge case.

## Approved follow-up revision — December 14, 2026

These are approved design changes for the next implementation iteration. They are **not yet implemented or verified** and must not be described as part of the already-tested JAR.

### Advancement screen / Better Advancements compatibility

- The user's concern is the overall Advancement screen being too small, not the Talent tree viewport itself.
- Adapt the ArcaneVault Talent Tree to the **Better Advancements** mod rather than deleting or replacing the existing ArcaneVault Talent/Advancement data and unlock system.
- Better Advancements becomes the presentation layer for the Advancement screen. Preserve Talent node definitions, routes, prerequisites, progression, and Wellspring Vessel unlock behavior.
- Investigate Better Advancements' screen and interaction lifecycle, then add/adjust ArcaneVault Mixin compatibility as needed so selecting a node and using the Wellspring Vessel continue to work.
- Do not assume vanilla screen interaction hooks remain unchanged; inspect the target Better Advancements version and verify click, selection, tooltip, and navigation behavior.
- Do not remove the old Talent implementation or silently migrate/delete its data.

#### Source implementation added — Build and GameTest verified; client runtime pending

- Target version inspected: Better Advancements **0.6.0.81 for Fabric 26.3** (client-side beta; Modrinth version ID `FQp3HIDr`, Maven coordinate `maven.modrinth:Q2OqKxDG:FQp3HIDr`).
- Added a compile-only dependency. Better Advancements remains a separate client mod and is listed as a suggestion, not a hard server dependency.
- Added `ArcaneVaultMixinPlugin` to apply Better Advancements compatibility mixins only when mod ID `betteradvancements` is present. Vanilla Advancement compatibility mixins remain available when it is absent.
- Added Better Advancements screen/tab accessors and actual widget hit-testing. **Left-clicking Wellspring I/II/III selects that node**; it does not unlock it.
- Right-clicking the **Wellspring Vessel in the player's Inventory screen** sends the selected Advancement node ID to the server. A dedicated client Mixin intercepts this inventory click and prevents the ordinary right-click split action.
- The Wellspring unlock payload now carries the exact Advancement ID, not only a numeric level. The server validates the ID against Wellspring I/II/III, the next sequential level, the Vessel's presence, and the required stored XP before changing item state or awarding the Advancement.
- Alveus retains its separately approved direct right-click-on-node activation and its existing 3,000 XP server validation.
- The same left-click selection / Vessel inventory activation flow is preserved on the vanilla Advancement fallback. The selected Wellspring node is client-side transient state and clears on disconnect.
- Added a Better Advancements tab background redirect to retain the Talent root's End Gateway shader.
- Existing Talent node ordering and visibility mixins operate on the shared Advancement tree and are intentionally retained. Existing vanilla screen mixins are also retained as fallback.
- **Earlier draft verification (superseded):** source snapshot `5b0f4f78f674c3faa48cff353ea9c2c82d5a0866` passed AV-Build Build #350 and GameTest #196 (54/54), and produced artifact `16743097604`. That draft still used the obsolete direct right-click-on-Wellspring-node flow; do not treat its JAR as the current selected-node implementation.
- **Current selected-node implementation:** source commit `260f224495103718a10786949772387f251376c2`. It changes the Wellspring payload to carry the selected Advancement ID and adds the Inventory-screen Vessel click handler. Build, GameTest, packaged-JAR inspection, and manual client checks for this newer commit are pending.
- **Still required for client verification:** launch Minecraft 26.3 with Better Advancements 0.6.0.81 installed; confirm left-click selection, right-click Vessel unlock, Alveus direct activation, hover/zoom/resize hit testing, End Gateway background rendering, and startup/fallback without Better Advancements. Server GameTests do not verify client-only GUI behavior.

### Lunge balance, controls, and restrictions

- Increase the cost of each successful Lunge from **4 to 25 Leyline XP**.
- Make the Lunge activation input configurable through Minecraft Controls/keybind settings. Default input remains **Left Click**.
- Lunge must not activate while the player is flying with an Elytra.
- Keep existing Lunge charge/recharge mechanics unless separately approved for change.
- Dash Lunge must damage enemies crossed by the dash. Damage per affected enemy is **50% of the weapon's base attack damage**. Do not substitute total attack damage or add enchantment/potion bonuses unless separately approved.

### Lunge HUD

- Add a dedicated, minimal Lunge HUD directly **above the Action Bar**.
- Exact text format: `Lunge [current Charge/maximum Charge]refill duration | cooldown duration`.
- Example: `Lunge [2/3]0.8s | 0.5s`.
- Display text, numbers, and simple symbols only. **No progress bars, icons, decorative graphics, braces, or separate HUD panels.**
- Show current/max Charge, Charge refill duration, and cooldown duration as compact text values.
- The maximum Charge count must remain dynamic/configurable in implementation so a future update can change the maximum without rewriting HUD layout logic.
- Position is approved: immediately above the Action Bar. The compact text-only presentation is approved; do not add bars or visual embellishments without asking the user.

### Strike durability balance

- Reduce Strike Critical's additional Sword durability cost from **25 to 5 durability** per Strike Critical.

### Implementation and verification boundaries

- Implement these changes only on `Usuup/ArcaneVault` branch `feature/oathstrike-levels-1-5`; do not create a new branch and do not alter `main` or stable.
- After source changes, audit and sync the approved source snapshot to `Usuup/AV-Build`.
- Run Build and GameTest workflows only in `Usuup/AV-Build`, following the repository SOP. Never trigger CI in the private source repository.
- Keep the already verified Oathstrike I–V milestone as the baseline; the follow-up revision must be separately built, tested, and manually checked in-game.

## Verification record

- Latest verified public mirror Build workflow **#333** (run ID `49251911057`) passed.
- Latest verified public mirror GameTest workflow **#179** (run ID `49251911192`) passed; **54/54 required tests passed**.
- Source snapshot used for that verified milestone: `2e3efd0ae1f5b93c51edacb4897f3541ae1e03af` on `Usuup/ArcaneVault:feature/oathstrike-levels-1-5`.
- Mirror commit for that build/test snapshot: `95171b711f300f9406c72d5550e7478afce8d26c` on `Usuup/AV-Build:main`.
- Artifact: `AV-test-Oathstrike-1-5-2.0.0`, artifact ID `16734212489`. JAR size: 198,882 bytes. JAR SHA-256: `be3911428e479b7fa851362c9fe101a34fc4e9fe7c438f5cd4a76470d5b541df`. ZIP SHA-256: `418f645c8cf8a13e488f4c0d277a9307282f91d2dbebbd80ceeccb98f626dd9efa`.
- JAR inspection confirmed mod ID `arcanevault`, version `2.0.0`, test profile display name `AV-test-Oathstrike-Revision`, Oathstrike runtime classes/resources, Penchant exclusion tags, and required resource metadata.
- **Verification distinction:** 54/54 is the automated GameTest result. The user's report that Lunge feels excellent and the abilities are working well is separate manual gameplay feedback. The newly approved Better Advancements, Lunge balance/control/HUD, Elytra restriction, Dash damage, and Strike durability changes have not yet been implemented or tested.
