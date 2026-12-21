# Oathstrike — Levels 1–5 Implementation Record

**Status:** Implemented on the `feature/oathstrike-levels-1-5` work branch and mirrored to `Usuup/AV-Build`.  
**Target:** Minecraft 26.3 · Fabric Loader 0.20.1 · Fabric API 0.167.0+26.3 · Java 25.  
**Authority:** This record supersedes older Oathstrike values in `ArcaneVault_idea.md`.

## Current combat override — Stage 4.9 (20 December 2026)

This section is authoritative over older historical snapshots later in this record, including the historical Level II and Level III details below:

- **Parry Counter Attack:** after a successful Parry, the parrier has **25 ticks** to counter. Melee counter mirrors the parried damage and heals **3 HP**; projectile Parry reflects to its shooter and heals **2 HP**. Thorns reflection is excluded from Parry to prevent recursive handling. The Fallen Oathkeeper has a **160-tick** internal Parry cooldown.
- **Lunge:** spends 0–15 available Leyline XP, but recharge remains fixed at **30 ticks** regardless of spend. The dash is movement-only and deals no weapon or bonus damage. Speed II and Absorption I last **20 ticks**, including zero-bank use. Targeted gap-close requires a surface gap greater than **3.0** and at most **7.0** blocks, stopping at a **3.0-block** surface gap.
- **Strike Critical:** chance is **90%**; the bonus remains 200% of Sword base attack damage and the additional durability surcharge remains 5.
- **Samsara:** cooldown is **6,000 ticks (300 seconds)**.
- **Whirlwind:** two successful Sweeping Attack credits are required before the next successful Targeted Lunge reaches a target. Target identities need not match. The Lunge contact triggers Whirlwind even though the dash itself deals no damage; each activation costs 8 Leyline XP, has no timer cooldown, and leaves one sweep credit.

## Global decisions

- Oathstrike's maximum enchantment level for this stage is **V**. Levels VI–X are deferred until the next lore and mechanics update; their empty Advancement placeholder nodes are removed from the active tree.
- Talent and Enchantment remain separate systems.
- **Default level:** Oathstrike starts at **Level I** when obtained; it must not start unenchanted or at Level 0.
- **Upgrade storage and progression:** Oathstrike's level upgrades are managed through the item's **NBT data**. Penchant is not the progression or upgrade system for Oathstrike.
- **Penchant visibility — explicit requirement:** Oathstrike must be completely absent from the Penchant menu/UI. It must not appear as `Strange Enchant`, as a listed enchantment, or as a progression/upgrade path. Keep the actual ArcaneVault/Minecraft Oathstrike enchantment registered for its own item/runtime behavior. Penchant 0.6.2 exposes `penchant:disabled` to hide an enchantment from its menu and `penchant:no_leveling` to prevent its use-based progression; ArcaneVault supplies Oathstrike in both tags. Do not remove or alter Penchant entries or progression for other enchantments.
- **Display name:** The player-facing enchantment name is **Oathstrike**; do not expose the raw translation key `ENCHANTMENT.ARCANEVAULT.OATHSTRIKE`.
- First Forging costs 200 XP levels; Final Forging costs 500 XP levels. These forging transactions and Oathkeeper's Sigil acquisition are not part of this ability-runtime implementation.
- The enchantment data is registered for vanilla swords and is capped at Level V. For development verification, a sword can be enchanted with `/enchant @s arcanevault:oathstrike 5` (with commands enabled). This command is a testing shortcut, not the intended player upgrade flow.
- Sound and particle effects are emitted server-side so nearby players receive them.

## Level I — Parry

- Input: configurable keybind, default **G**. Right Click remains untouched.
- Client pose: vanilla Shield Blocking arm pose, applied as a render-state pose override; no Shield needs to be held.
- Server validates eligible direct melee and projectile damage; environmental and explicitly non-parryable damage remain excluded.
- Timing request window: three server ticks after the Parry input arrives.
- Successful Parry cancels the incoming hit. The existing melee response applies a 30-tick attacker Blindness/vulnerability window and knockback; a parried projectile is reflected toward its original shooter.
- Cooldown is half the current vanilla Sword attack-strength recharge interval, rounded up to whole ticks.
- Custom Parry OGG plus vanilla anvil sound; vanilla flash, crit, and indicator particles. The Parry and all other Oathstrike sound playback volumes were increased after the user reported that nearly all mod sounds were too quiet; audio remains on the `PLAYERS` category so user sound-category settings remain respected.
- Saved quest counters: successful Parries and kills of targets marked as stunned by that player's Parry.

## Level II — Strike

- 75% Strike Critical chance.
- Adds 200% of Sword base attack damage to the incoming melee hit. Vanilla Critical remains enabled, so both bonuses can apply to the same attack.
- Strike Critical does not multiply enchantment, potion, or unrelated extra damage.
- Each Strike Critical consumes **5 additional Sword durability**. This surcharge is applied directly and is not reduced by Unbreaking; normal vanilla attack durability wear remains unchanged.
- Double Critical adds the respawn-anchor sound and soul-fire particles.
- Strike Critical final blows are tracked for the 700-kill quest.

## Level III — Lunge

- Input: configurable Left Click by default. Lunge can trigger when the crosshair points into air (MISS) or at an entity; block interaction remains vanilla.
- When an enemy is targeted, Lunge may act as a gap-closer only when the target surface gap is **greater than 2.5 blocks and at most 7.0 blocks**, and the player has an unobstructed block line of sight to the target. At <=2.5 blocks, the client does not cancel the vanilla attack, so the player can still swing normally. Targets beyond 7.0 blocks do not attract the player; Lunge falls back to the ordinary short forward dash. A block obstruction cancels the targeted gap-closer (no pulling through walls); the implementation must not silently treat an occluded target as a valid destination. During an accepted targeted dash, the server continuously tracks the target and clamps movement so the player stops at a **2.75-block surface gap**, avoiding passing through the target. Target tracking expires safely if the target dies, unloads, or the player starts Elytra flight.
- If no enemy is targeted, the original short forward dash remains available.
- Lunge consumes **0–15 Leyline XP dynamically**, capped by the available Leyline bank. Each XP spent removes **4 ticks** from the charge-refill interval (30-tick base, 4-tick minimum) and grants Speed II + Absorption I for **20 ticks**. A zero-bank Lunge remains usable without XP-funded buffs.
- Dash follows the player's look direction or the validated target direction. It damages hostile enemies and non-allied players crossed by the dash segment for **50% of the held weapon's base attack damage**; potion, enchantment, and other player attack bonuses are excluded. Lunge is disabled during Elytra flight.
- Each player-attributed LivingEntity kill while holding any Oathstrike level restores **+1 Lunge charge**, capped at the current dynamic maximum. This includes normal attacks, Lunge dash hits, and Whirlwind hits.
- A MISS resets the current streak to zero; the saved personal-best streak remains. Entity-targeted Lunge attempts are not treated as misses. No Lunge status or cost messages are sent through the Action Bar; the dedicated HUD is the sole Lunge status display.
- Uses vanilla cloud/sweep particles and vanilla sweep/orb sounds. All Oathstrike sounds are audited for audible volume while retaining the `PLAYERS` category so user sound-category settings remain respected.
- A timing miss resets the streak only; it must not reset the vanilla attack-strength ticker or move the timing anchor, preventing a hidden repeat-use lockout. Successful Lunge still resets the Sword attack-strength ticker as part of its timing cycle.
- Current and best streaks are stored in world SavedData.
- **Original gameplay feedback / superseded:** The user previously reported that Lunge could only be used once. A later gameplay session established that repeat Lunge was enjoyable and working well; see the latest milestone below. Do not treat the earlier one-use report as the current gameplay status.

## Level IV — Whirlwind

- Whirlwind activates when the user lands **two basic melee hits on the same target** and then lands a **targeted Lunge** on that same target. The combo counter resets after activation; no timer-based cooldown remains. No Right Click activation.
- Base radius: 3 blocks. Each target is hit at most once per activation.
- Base damage: 60% of Sword base damage per target. Sweeping Edge increases both damage and radius.
- Whirlwind damage is explicitly excluded from Strike Critical and vanilla critical processing.
- Player Whirlwind retains its **8 Leyline XP** activation cost; the time-based cooldown is removed. The Fallen Oathkeeper uses the same combo gate without a Leyline bank.
- The Master of Blades quest counts an activation only when at least three unique enemies are hit.
- **Historical gameplay feedback:** The user previously attempted to activate Whirlwind by right-clicking an enemy and observed no effect. This is consistent with the documented trigger not being right-click. Later overall gameplay feedback reported the abilities as working well; retain the three-sweep trigger unless a separate design decision changes it.

## Level V — Samsara

- **Karma is the Samsara charge meter**, capped at 100. Karma has two independent sources: Oathstrike combat actions and raw XP Orb absorption.
- **Combat Karma (while holding Oathstrike V+ and Karma < 100):**
  - Successful Parry: **+15**.
  - Strike Critical activation: **+10**.
  - Each enemy successfully hit by Whirlwind: **+10**.
  - Player-credited LivingEntity kill: **+5**.
- **XP Orb Karma:** every **5 base XP points** absorbed while holding Oathstrike V+ grants **+1 Karma**. The remaining 0–4 points are stored in samsaraOrbXpRemainder in world SavedData and carried into later orb pickups.
- The XP Orb hook reads the orb's original repairPlayerItems amount before WellspringVesselService.applyLeylineOrbMultiplier runs. In the current source, Alveus is an active-repair Talent rather than an XP multiplier; Wellspring supplies the current Leyline orb multiplier. The test unlocks Alveus and Wellspring III together to guard the combined state: Samsara still reads only base orb XP, while normal Wellspring XP accounting remains unchanged. Any future Alveus XP modifier must remain after this raw-value hook. Karma processing does not consume or subtract player XP.
- Karma is capped at 100. Once full, further Karma sources are ignored and new orb XP is not accumulated; any 0–4 XP remainder already earned remains stored for the next charge cycle.
- Karma can continue accumulating during the 90-second cooldown. If it reaches 100 early, it remains capped and waits; it does not decay or reset until Samsara activates.
- **Ready state:** Karma = 100 and the cooldown deadline has passed. The rotating three-color aura (red `#E53935`, dark green `#145A32`, purple `#8E44AD`) appears while the player is holding Oathstrike V+; it does not wait for low health.
- **Automatic activation:** requires Oathstrike V+ in the main hand, health above zero and at or below 20% Max Health, 100 Karma, and a completed cooldown. It is checked after player damage and at the end of each server tick; no button or XP payment is required.
- Activation consumes all 100 Karma and starts a **1,800-tick (90-second)** cooldown.
- **Immediate recovery:** restores the player to 100% Max Health, sets food to 20 and saturation to 20, and grants Resistance V for **40 ticks (2 seconds)**. This replaces the former five-second healing pulse sequence.
- Activation also removes removable negative effects, knocks back nearby LivingEntities within a five-block inflated bounding box, and retains the existing sound and particle burst, now with the red/dark-green/purple dust colors.
- No Leyline XP or Sword durability is consumed by Karma generation or Samsara activation.
- Cycle of Rebirth quest: after activation, kill ten enemies within 30 seconds; complete five cycles.
- Karma, raw XP remainder, cooldown deadline, cycle deadline, and quest progress are stored in world SavedData.
- **Resource validator regression — fix applied:** The old validator compared Advancement display.title and display.description as single JSON objects, while ArcaneVault's Talent Tree uses colored Minecraft Text Component arrays. This caused a false failure at Wellspring I. Added require_component_array and restored array-aware Wellspring, Alveus, and Talent Tree checks; Oathstrike checks are layered on top without weakening existing validation.
- **Build mirror policy:** Follow the established mirror SOP; only sync the approved source snapshot and its required workflow files.
## Historical Lunge balance, controls, and restrictions — superseded by final Level I–V revision

> Historical snapshot: its 25 Leyline XP cost and older activation wording are superseded by the final 15 XP / targeted-gap-closer rules below. Retain only as implementation history.


- Increase the cost of each successful Lunge from **4 to 25 Leyline XP**.
- Make the Lunge activation input configurable through Minecraft Controls/keybind settings. Default input remains **Left Click**.
- Lunge must not activate while the player is flying with an Elytra.
- Keep existing Lunge charge/recharge mechanics unless separately approved for change.
- Dash Lunge must damage enemies crossed by the dash. Damage per affected enemy is **50% of the weapon's base attack damage**. Do not substitute total attack damage or add enchantment/potion bonuses unless separately approved.

## Lunge HUD

- Add a dedicated, minimal Lunge HUD directly **above the Action Bar**.
- Exact text format: `Lunge [current Charge/maximum Charge] refill duration | cooldown duration`.
- Example: `Lunge [2/3] 0.8s | 0.5s`.
- Raise the HUD slightly farther above the Action Bar to avoid XYZ/other mod overlays.
- Display text, numbers, and simple symbols only. **No progress bars, icons, decorative graphics, braces, or separate HUD panels.**
- Show current/max Charge, Charge refill duration, and cooldown duration as compact text values.
- The maximum Charge count must remain dynamic/configurable in implementation so a future update can change the maximum without rewriting HUD layout logic.
- Position is approved: immediately above the Action Bar. The compact text-only presentation is approved; do not add bars or visual embellishments without asking the user.

## Strike durability balance

- Reduce Strike Critical's additional Sword durability cost from **25 to 5 durability** per Strike Critical.

## Historical implementation result — December 15, 2026 (superseded by final Level I–V revision)

> This snapshot predates entity-target activation, the 15 XP cost, kill-charge restoration, Samsara Karma revision, and the final HUD format. The final scope and subsequent client verification sections below are authoritative.


- Lunge remains a MISS-only activation: Left Click triggers only when the crosshair points into air. Entity attacks and block interactions are left to vanilla. The Lunge key is configurable in Minecraft Controls, with the Minecraft 26.3 SDL left-button constant as its default. Rebinding to a keyboard key still requires the crosshair to be on MISS.
- Successful Lunge costs 25 Leyline XP and is rejected by the server while the player is Elytra-flying.
- Dash collision checks use the forward dash corridor and calculate damage from the held weapon's `ATTRIBUTE_MODIFIERS` component with a zero base attribute value, excluding player potion/effect bonuses. Strike Critical is suppressed for Lunge dash damage.
- Added a text-only HUD above the Action Bar: `Lunge [current/max]refill | cooldown`, with one-decimal-second timers. The HUD receives server-authoritative charge/timer state; maximum charge is carried as state data rather than hard-coded into HUD layout.
- Strike Critical now applies a direct 5-point durability surcharge without running the Unbreaking durability pipeline. The normal vanilla attack durability cost remains separate.
- Added GameTests for Lunge XP cost, Elytra restriction, base weapon damage, dash corridor hit detection, dynamic charge maximum, HUD timer formatting, and Strike durability cost.
- **Source code commit:** `eae04c990e820d2c9de90cb32b2d23d0e9c2473b`.
- **Build #435:** passed; the test JAR's mod metadata, required classes, and mixin entries were inspected successfully.
- **GameTest #281:** all **60 required tests passed**.
- **Artifact:** `AV-test-Oathstrike-Buff-Nerf`, GitHub artifact ID `16844770569`; JAR SHA-256 `7b2c650c0e2e15896380229b7c94bdcbacf427e17262d038dc2fd69252c62896`.
- **Manual client verification:** still pending. Automated GameTests do not replace the in-game check for MISS-only activation, rebinding, dash collision behavior, HUD placement, XP cost, Elytra restriction, and Strike durability wear.

## Implementation and verification boundaries

- Implement these changes only on `Usuup/ArcaneVault` branch `feature/oathstrike-levels-1-5`; do not create a new branch and do not alter `main` or stable.
- After source changes, audit and sync the approved source snapshot to `Usuup/AV-Build`.
- Run Build and GameTest workflows only in `Usuup/AV-Build`, following the repository SOP. Never trigger CI in the private source repository.
- Keep the already verified Oathstrike I–V milestone as the baseline; the follow-up revision must be separately built, tested, and manually checked in-game.


## Samsara charge tooltip and ready aura — December 15, 2026

- The server sends Karma, remaining cooldown ticks, and charge-ready state to the client every five ticks. The client clears stale status on disconnect.
- The Oathstrike V+ tooltip shows a 10-segment Karma bar and exact numeric value, cooldown remaining to one decimal second, and charging / waiting-for-cooldown / READY state. It waits for server sync instead of displaying a fabricated zero.
- The ready aura is a rotating ring of six Dust particles emitted every four ticks while the player holds Oathstrike V+, has 100 Karma, and the cooldown has ended. Colors: **red** `#E53935`, **dark green** `#145A32`, and **purple** `#8E44AD`.
- The same colored ring is emitted once at the start of Samsara activation too, so the visual is not skipped if full charge and the low-health trigger occur in the same tick.
- Readiness is distinct from the health trigger: the aura can be visible while the player is healthy; Samsara itself still activates automatically only when health is above zero and at or below 20% Max Health.
- No Leyline XP or Sword durability is spent for Karma generation or Samsara activation. Karma may continue to refill during the cooldown and remains capped at 100 while waiting.
- **Source code commit:** `93b9561d569f7214d418ba25618c7a62614c7239`.
- **Build #439:** passed — [workflow](https://github.com/Usuup/AV-Build/actions/runs/49485139541).
- **GameTest #285:** passed — all **64 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/49485139509)).
- **Artifact:** `AV-test-Oathstrike-Buff-Nerf`, GitHub artifact ID `16853501718`; extracted JAR size 227,405 bytes; SHA-256 `533ddd95cad9568af888b48a5fb366f155b0ae9846f92de5b4d2c8192784a7c7`.
- JAR inspection confirmed Minecraft 26.3, Java 25, Fabric API 0.167.0+26.3, release build profile, Samsara status payload/client-state classes, and all Samsara tooltip localization keys.
- **Manual client verification remains pending:** inspect tooltip display and timer refresh, confirm aura colors/rotation/readiness gating, and test the immediate activation visual in Minecraft. Automated tests and JAR inspection do not prove the visual result in a live client.

## Final Level I–V scope and balance revision — December 15, 2026

- Oathstrike is capped at Level V in both the registered enchantment data and runtime constant. The five placeholder Advancement files for Levels VI–X are removed from the active built-in Talent Tree; no speculative Level VI–X skills or lore are added.
- Lunge uses **15 Leyline XP**, restores one charge per player-attributed kill while holding Oathstrike, supports both MISS and entity-target activation without intercepting block interaction, rejects enemies within 2.5 blocks, and stops targeted movement at a 2.75-block surface gap. Its Action Bar messages are removed; the text-only HUD is raised and formatted with a space after the charge count.
- Samsara combat charge values are +15 Parry, +10 Strike Critical, +10 per Whirlwind hit, and +5 per kill. Raw XP Orb conversion is one Karma per five base orb XP, with a persistent 0–4 remainder. The orb hook executes before Alveus/Wellspring multipliers.
- Samsara now restores full health and food/saturation immediately and applies Resistance V for 40 ticks. The 90-second cooldown and three-color ready aura remain.
- Final automated verification, including the close-range input guard: **Build #448 passed** and **GameTest #294 passed 70/70**. Build artifact ID: 16857920659. Source HEAD: de85807f069a85360700e9a7cbdf6f213d9f5356. Mirror HEAD: de9edfc64a8ac792b9f9316f7e20213a193c58d2. JAR SHA-256: 3d578bd100ca69e0bed268cc2cf3d7b940e937eb6d4e4f65c307bf2e0d369028. JAR inspection confirms max_level=5 and no Level 6–10 Advancement JSON. Manual Minecraft client verification remains pending.

## Post-release client verification and Lunge correction specification — December 15, 2026

### Client verification report

The owner tested `AV-test-Oathstrike-Final-Revision.jar` directly in Minecraft Java 26.3 and confirmed the following are **VERIFIED IN CLIENT**:

- Lunge HUD placement, text formatting, and live values.
- Lunge cost of 15 Leyline XP per successful use.
- Lunge +1 charge restoration on kills and the charge cap.
- Samsara Karma gain sources, XP Orb accumulation, and Alveus/Wellspring non-multiplication.
- Samsara full health, full hunger/saturation, and brief Resistance protection.
- Samsara READY aura with red, dark-green, and purple particles.
- Oathstrike progression cap at Level V; Levels VI–X remain hidden/disabled.

Two Lunge defects were found and remain **OPEN / NOT YET FIXED**:
1. Targeted Lunge attracts the player from excessive distances (including 50+ blocks) and does not currently reject targets behind solid block obstructions.
2. Lunge does not mitigate the fall damage incurred after its movement, causing full fall damage on uneven terrain.

The report verifies the listed features in the tested JAR, not the proposed fixes below. Do not mark the two defects fixed until a new implementation has passed Build, GameTest, JAR inspection, and owner client verification.

### Locked Lunge correction specification — awaiting implementation

These requirements are approved design constraints for the next code change. Documentation is updated first; no Java implementation or JAR build is authorized by this documentation-only step.

**1. Targeted Gap-Closer maximum range**
- Define the targeted activation range using the target's **surface gap** (entity-to-entity distance minus the two collision widths' half-width contribution).
- Targeted Gap-Closer is eligible only for **surface gap > 2.5 blocks and <= 7.0 blocks**.
- If the target surface gap is **> 7.0 blocks**, do not pull/track the player toward that entity. Execute the existing ordinary short forward dash instead.
- Preserve the <=2.5-block rejection and the client-side guard that lets the normal vanilla sword attack proceed.

**2. Block line of sight**
- Before starting a targeted dash, the server must perform an authoritative block-collision raycast from the player toward a visible point on the target (preferably target center/closest valid point).
- The raycast must use solid/collidable block shapes; an intervening solid block must prevent the targeted gap-closer.
- If the ray intersects a blocking block before reaching the target, cancel the targeted gap-closer. Do not pull the player through, around, or beyond the obstruction. Do not allow a client-only visibility result to authorize the server movement.
- Entity visibility alone is insufficient if it does not prove that the block path is clear.

**3. Post-Lunge fall-damage mitigation**
- On each successful Lunge activation, open a **40-tick (2.0-second)** mitigation window.
- If the player lands during that window, reduce the resulting vanilla fall damage by **70%** (the player receives 30% of the otherwise calculated fall damage).
- Consume the mitigation on that landing and clear the window. If no landing occurs within 40 ticks, expire it without affecting later falls.
- This is mitigation, not immunity: extreme falls must still inflict damage. Do not reset fall distance to zero or cancel fall damage entirely.
- The damage adjustment must be server-authoritative and must not reduce unrelated damage types.

**4. State lifecycle and edge cases**
- Track the mitigation window per player and clear it on landing, expiry, death/disconnect, and world/server lifecycle as appropriate.
- Ensure consecutive Lunge uses refresh/extend the window deterministically without stacking reductions above the approved 70%.
- Target tracking and fall mitigation must not interfere with the existing charge, Leyline XP cost, dash hit detection, kill-charge, Elytra restriction, or HUD state.
- Keep ordinary non-targeted Lunge behavior unchanged apart from the approved fall mitigation.

**5. Required regression coverage for the implementation phase**
- Target surface gaps at 2.49, 2.5, just above 2.5, 7.0, and just above 7.0 blocks.
- A target at 50+ blocks must not pull the player; it must use ordinary short-dash behavior.
- A clear corridor permits targeted movement and stops at the existing 2.75-block surface gap.
- A solid block between player and target prevents targeted movement; include at least a full-block obstruction and a partial/collision-shape case.
- Fall mitigation applies only to the next landing within 40 ticks and leaves 30% of vanilla fall damage; expiry, unrelated damage, and extreme-fall damage are covered.
- Repeated Lunge activation does not stack mitigation beyond 70%, and disconnect/death clears transient state.

### Historical specification note

The earlier 32-block target search and any earlier statements implying unlimited target attraction are superseded by the 7.0-block maximum above. The current 2.75-block safe-stop gap and 2.5-block close-range threshold remain unchanged. The client verification report above supersedes earlier documentation that marked Lunge/Samsara client checks as pending; only the newly reported target-range/occlusion and fall-damage defects remain open.

## Final CI and artifact record — December 15, 2026

- Build #448: https://github.com/Usuup/AV-Build/actions/runs/49494291466 — **success**.
- GameTest #294: https://github.com/Usuup/AV-Build/actions/runs/49494291415 — **70/70 required tests passed**.
- Artifact: AV-test-Oathstrike-Final-Revision (artifact ID 16857920659).
- Extracted JAR SHA-256: 3d578bd100ca69e0bed268cc2cf3d7b940e937eb6d4e4f65c307bf2e0d369028.
- Metadata verified: mod ID arcanevault, version 2.0.0, test display name AV-test-Oathstrike-Final-Revision, Minecraft 26.3, Java >=25, Fabric API =0.167.0+26.3.
- JAR inspection: Oathstrike max_level 5; only the root plus Levels 1–5 Advancement JSON are packaged; Levels 6–10 are absent. Targeted Lunge, SavedData XP remainder, Samsara status sync, and client input guard classes are present.
- The owner subsequently confirmed the listed Lunge HUD/cost/kill-charge, Samsara, and Level V behavior in Minecraft 26.3. Targeted Lunge max-range/LOS and post-Lunge fall-damage defects were discovered and are documented above as open.

## Additional Lunge & Whirlwind combat specification — December 15, 2026

**Status: DOCUMENTED — awaiting owner ACC.** This section records the requested follow-up design. It is not an implementation claim and does not authorize Java changes, build-mirror synchronization, GameTests, or JAR creation. These rules supplement the existing Level III Lunge and Level IV Whirlwind sections; all previously approved range, line-of-sight, fall-mitigation, cost, charge, and trigger rules remain in force unless this section explicitly adds to them.

### 1. Targeted Lunge impact damage and slash feedback

- When a **Targeted Gap-Closer** successfully completes and clamps the player at the existing **2.75-block surface gap** in front of the selected enemy, that selected target must receive **50% of the Sword's base attack damage**.
- This is the same base-damage basis and 50% multiplier already specified for enemies crossed by Lunge. Do not substitute the player's total attack damage; do not add potion, critical, or Sword-enchantment bonuses to this Lunge impact.
- Emit a light slash sound and particle effect when this targeted impact hit is successfully applied. Keep the feedback lighter than a major ability activation effect and consistent with the existing vanilla sweep/cloud visual language.
- A target must not receive duplicate Lunge impact damage from the same activation merely because it is both detected along the dash segment and is the final targeted destination. Treat the selected target as one Lunge hit per activation; other eligible enemies crossed by the dash retain the existing hit behavior.
- If the targeted movement is rejected, obstructed, interrupted, or fails to reach its valid safe-stop completion, do not apply the final targeted-impact hit or its success feedback. Existing dash-segment hits remain governed by their existing collision rules.

### 2. Immediate Lunge → Whirlwind combo

- Lunge must not impose a **shared/global skill lockout** that prevents the player from proceeding directly into Whirlwind.
- After a successful Lunge, Whirlwind may trigger as soon as its own normal activation condition is satisfied. Lunge's own charge/refill/cooldown state must not block Whirlwind, and Whirlwind's cooldown must not retroactively block a Lunge.
- Preserve Whirlwind's established activation model: three successful vanilla Sweeping Attacks charge and automatically trigger it; no new Right Click activation or alternate input is introduced by this combo rule.
- Preserve Whirlwind's own **160-tick (8-second)** cooldown, 8 Leyline XP cost, radius, per-target hit limit, and normal damage calculation. “No delay between skills” means no additional cross-skill/shared cooldown; it does not remove Whirlwind's own cooldown, its three-sweep charge requirement, or vanilla attack timing.
- Once the three-sweep condition is met and Whirlwind is otherwise ready, it must be allowed to activate immediately after Lunge without an extra combo delay. Whirlwind damage remains its normal output, with the enchantment inheritance defined below.

### 3. Whirlwind inherits 50% of selected Sword enchantment effects

Whirlwind's area hits inherit **half of the applicable effect strength** from the Sword used for the activation. This is an effect-strength multiplier, not a reduction of the enchantment's displayed level. Apply the inherited effect only to Whirlwind's own hit resolution:

- **Bonus-damage enchantments — Sharpness, Smite, and Bane of Arthropods:** add **50% of the normal bonus damage** that the Sword's enchantment level would contribute against that target. Smite and Bane bonuses apply only to their normal eligible target categories. If more than one listed damage enchantment is present and applicable, calculate each normal bonus and apply the 50% multiplier to each; do not convert this into a full-strength bonus.
- **Fire Aspect:** ignite each successfully hit target for **50% of the normal fire duration** produced by the Sword's Fire Aspect level. Do not apply full vanilla Fire Aspect duration through Whirlwind.
- **Knockback:** apply additional knockback equal to **50% of the normal Knockback strength** supplied by the Sword's Knockback level. This is half-strength inheritance, not the full enchantment impulse.
- Preserve Whirlwind's existing **60% Sword base attack damage** as its base hit damage and its existing Sweeping Edge scaling of damage and radius. The listed 50% enchantment effects are additional inherited effects; do not replace or multiply the base 60% damage with them.
- Do not inherit full-strength effects for these enchantments, and do not apply them twice through both vanilla attack processing and custom Whirlwind processing. Each Whirlwind target is still hit at most once per activation.
- **Strike Critical and vanilla critical processing remain excluded.** Whirlwind must not invoke Strike Critical, must not roll its critical chance, and must not add critical damage on top of the base hit or inherited enchantment bonus. Samsara's existing +10 Karma per enemy successfully hit by Whirlwind remains one award per successful target hit.

### 4. Required regression coverage for this addition

- A successful targeted Lunge reaches the 2.75-block safe-stop gap, applies exactly one 50%-base-Sword-damage hit to its selected target, and emits the light slash sound/particles.
- A selected target hit along the dash segment and also identified as the final destination does not receive duplicate Lunge damage from one activation.
- Rejected, obstructed, or interrupted targeted Lunge does not emit the final-impact success feedback or apply its final-impact hit.
- A successful Lunge does not add a shared cooldown that blocks a ready Whirlwind; Whirlwind still requires its normal three successful Sweeping Attacks and respects its own 8-second cooldown and 8 Leyline XP cost.
- Whirlwind Sharpness, Smite, and Bane of Arthropods each contribute half of their normal applicable bonus damage; inapplicable target categories receive no Smite/Bane bonus.
- Whirlwind Fire Aspect applies half the normal duration, and Knockback applies half the normal strength.
- Whirlwind retains its 60%-base-damage baseline and Sweeping Edge scaling; each target is hit once; Strike Critical and vanilla critical processing remain excluded; Samsara Karma is not awarded more than once per target hit.

### 5. ACC boundary

The numerical values and behavior in this section are recorded for owner review. **Do not implement these additions or start any build/test workflow until the owner explicitly grants ACC.** The previously documented Lunge 7.0-block maximum range, block line-of-sight requirement, 70% post-Lunge fall-damage mitigation window, and their regression requirements remain separately documented and unchanged.

## Oathbound weapon architecture and Option B Sword-first roadmap — December 15, 2026

**Status: DOCUMENTED DESIGN DIRECTION — implementation still requires explicit owner ACC.** The owner selected **Option B: complete the full Sword progression cycle first**. The Sword path is the reference blueprint for later weapon paths. This roadmap does not authorize Java changes, AV-Build synchronization, CI, GameTests, or JAR builds.

### 1. Shared Oathbound identity and per-weapon enchantment names

**Oathbound** is a shared forging/progression status, not an enchantment name and not a separate replacement weapon item.

- During **First Forging**, one eligible vanilla weapon is combined with the valid **Oathkeeper's Heirloom**. The chosen original weapon receives the Oathbound status and a unique UUID.
- The supported weapon choices are Sword, Axe, Hoe, Shield, and Crossbow. The player makes one permanent weapon-path choice for that Heirloom/forging progression; First Forging does not create five bound weapons or allow the same Heirloom to branch into multiple weapon paths.
- The approved Heirloom/First Forging material requirements are shared across all five weapon paths. Do not add weapon-specific ingredients or extra material costs; the selected vanilla weapon is the only path-specific input.
- The UUID is attached to the original ItemStack as its identity marker. The world-persistent registry is authoritative for the progression record; names, lore, display text, slot, or client UI are never identity proof.
- Oathbound is the shared pre-awakening state. It does not itself grant the final weapon enchantment or its combat abilities.
- After the required trials and **Final Forging** with a valid, matching **Oathkeeper's Sigil**, Oathbound awakens into the enchantment assigned to that weapon type:

| Weapon path | Official enchantment name after Final Forging | Scope |
|---|---|---|
| Sword | **Oathstrike** | Current reference path; Level I–V design/runtime is the active focus. |
| Axe | **Oathbreaker** | Separate Axe enchantment identity; five weapon-specific skill levels to be designed later. |
| Shield | **Oathaegis** | Separate Shield enchantment identity; five weapon-specific skill levels to be designed later. |
| Hoe | **Oathreap** | Separate Hoe enchantment identity; five weapon-specific skill levels to be designed later. |
| Crossbow | **Name pending** | Do not invent or register a name until the ranged-weapon development stage begins; its eventual path will have five weapon-specific skill levels. |

- **Oathstrike is Sword-only.** Do not apply the Oathstrike registry enchantment or name to Axe, Hoe, Shield, or Crossbow.
- The five-level structure is a shared progression pattern, not permission to copy Sword mechanics onto other weapons. Each weapon's five skills must reflect its own combat identity and receive separate design approval.
- The Oathbound status, UUID, Heirloom validation, world-persistent identity registry, and one-time Sigil transaction are intended as reusable shared infrastructure. Per-weapon enchantment registries, skill mechanics, progression details, and balance remain separate.
- The existing Sword concept's Diamond/Netherite eligibility must not be blindly applied as an item-tier rule to Shield or Crossbow, which do not have equivalent vanilla material tiers. Shared ingredient/forging rules must not invent new weapon-specific materials; exact valid-item predicates for non-Sword paths must be explicitly mapped before those paths are implemented.

### 2. Shared forging and identity invariants

- First Forging uses the existing vanilla Anvil interface with ArcaneVault's narrowly scoped special transaction. It must not replace normal Anvil behavior for unrelated operations.
- The accepted First Forging cost is **200 player XP levels**. The earlier 30-level value in the historical concept text is superseded.
- The accepted Final Forging cost is **500 player XP levels**. The earlier 35-level value in the historical concept text is superseded.
- Because these fixed costs exceed the vanilla Anvil's normal 39-level cost ceiling, the special forging transaction must implement its own server-authoritative cost display/validation/payment path for these two recognized recipes only. Do not globally remove or raise the vanilla Anvil limit for ordinary combinations.
- Costs are fixed totals, not additive to vanilla enchantment combination cost or prior-work penalty. Creative follows the approved Creative XP behavior while all item, progression, UUID, and transaction validations remain mandatory.
- UUID creation, XP payment, Heirloom/Sigil consumption, and status transformation happen only when the player commits by taking the output. Preview must never create active UUIDs, pay XP, consume inputs, or duplicate results.
- Transactions must be atomic and server-authoritative. Any failed validation leaves the input weapon, catalyst, XP, UUID registry, and progression unchanged.
- A single valid Oathkeeper's Sigil is bound to one Target Weapon UUID and can awaken only that exact Oathbound weapon path. It is consumed once; duplicate copies carrying the same Sigil UUID cannot be reused.
- The existing approved Sword progression remains the first implementation target. Its quest/boss/Sigil/Final Forging path must not be generalized by simply applying Oathstrike to every weapon.

### 3. Option B — ordered execution roadmap

The following sequence is the selected project roadmap. Complete and verify each stage before moving to the next.

#### Stage 0 — Finish and approve the current Sword combat correction

Complete the already documented Lunge and Whirlwind work first:
1. Lunge targeted range capped at 7.0-block surface gap, server-authoritative clear block line of sight, and 70% fall-damage mitigation for the next landing within 40 ticks.
2. Targeted Lunge final impact at the 2.75-block safe-stop applies one 50%-base-Sword-damage hit and light slash feedback, without duplicate target damage.
3. Lunge can flow into a ready Whirlwind without a shared cross-skill cooldown.
4. Whirlwind inherits 50% Sharpness/Smite/Bane bonus damage, Fire Aspect duration, and Knockback strength; Strike Critical and vanilla critical remain excluded.
5. Run the approved Build/GameTest/JAR inspection and obtain owner in-client verification. Do not start the forging stages until these combat changes are ACC'd and accepted.

#### Stage 1 — First Forging: Oathkeeper's Heirloom → Oathbound weapon

**Goal:** create the first real, uniquely identified Oathbound weapon.

Existing approved design foundation:
- Oathkeeper's Heirloom uses a vanilla Echo Shard as its physical item, with an ArcaneVault marker that distinguishes it from an ordinary Echo Shard.
- The approved 3×3 Heirloom recipe and its existing lore remain the starting specification.
- First Forging uses the vanilla Anvil interface and a fixed **200-level XP** cost.
- The original weapon receives Oathbound status and a newly generated UUID only when the output is taken.
- The player's chosen weapon path is permanent for that progression; no alternate weapon path is generated from the same Heirloom.

Implementation order within this stage:
1. Define versioned item data/component keys for the Heirloom marker and Oathbound weapon UUID/status.
2. Implement the world-persistent UUID registry and record schema before enabling forging. The registry must track weapon type, forging state, quest counters, boss/Sigil state, final enchantment activation, and duplicate/conflict state.
3. Implement Heirloom recipe/marker validation, preserving the approved vanilla Echo Shard physical item.
4. Implement the narrowly scoped Anvil transaction: exact eligible weapon + valid Heirloom, fixed 200-level cost, server revalidation, atomic consumption, and UUID/status commit.
5. Preserve identity and registry continuity through inventory moves, containers, player transfer, save/reload, and vanilla Smithing transformations where applicable. Existing Sword Smithing preservation requirements remain mandatory.
6. Add duplicate UUID detection/recovery before exposing the feature in survival. Do not let copied stacks independently mutate one registry record or duplicate a progression.

**Existing repository foundation:** OathstrikeSavedData provides a starting example of world-persistent Oathstrike state, while OathstrikeService contains the current Sword ability logic. Neither is yet the shared Oathbound weapon registry or First Forging transaction. No dedicated Oathkeeper's Heirloom/First Forging implementation class was found in the audited source tree.

#### Stage 2 — Five parallel opening quests

**Goal:** after First Forging, unlock all five opening quests simultaneously and track them against the same Oathbound Sword UUID.

| Quest | Approved objective | Attribution rule |
|---|---|---|
| **Defender of the Realm** | Win 5 Raids. | Oathbound Sword in main hand when the Raid victory is recorded. |
| **Slayer's Duty** | Kill 500 hostile mobs. | Direct final-hit melee kill using the bound Oathbound Sword. |
| **Shield of the Realm** | Successfully block 100 attacks. | Bound Oathbound Sword in main hand and Shield with Preservation III in offhand; count only attacks actually blocked. |
| **Guardian of the Village** | Kill 100 Illagers. | Direct final-hit melee kill using the same bound Oathbound Sword. An eligible Illager kill can also advance Slayer's Duty. |
| **A Cure for the Plague** | Cure 50 Zombie Villagers. | Capture the bound Sword UUID when curing begins; award once only after that entity successfully becomes a Villager. |

Implementation order within this stage:
1. Add five independent persistent counters to the Oathbound UUID registry record.
2. Implement server-authoritative event attribution for Raid victory, direct Sword final-hit kills, successful Shield blocks, and completed Zombie Villager curing.
3. Keep all five quests active in parallel; never gate one quest behind completion of another.
4. Allow one valid Illager kill to increment both Slayer's Duty and Guardian of the Village where classifications overlap.
5. Prevent duplicate credit for one Raid victory, one entity kill, one successful block event, or one cured Zombie Villager.
6. Add five quest Advancements plus their root/parent relationships and test save/reload, item transfer, and simultaneous progress.
7. Unlock the boss challenge only when all five counters are complete for the same Sword UUID.

**Existing repository foundation:** the current Oathstrike Advancement tree and OathstrikeSavedData are useful references, but the audited tree contains no implementation of these five Oathbound quest counters or their event attribution. The current Oathstrike ability GameTests are not evidence that these quest systems exist.

#### Stage 3 — The Fallen Oathkeeper boss and guaranteed Sigil

**Goal:** introduce the Sword-path final challenge and award the correct one-time catalyst.

Approved scope:
- Boss identity: **The Fallen Oathkeeper**.
- The first encounter is the **Sword mode**.
- The boss has an **Adaptive Counter** weapon behavior: its counter/response system must account for the weapon style used by the challenger. Exact counter rules and weapon-mode details must be designed and approved before implementation.
- The boss's defeat for a Sword progression must produce **one 100%-guaranteed Oathkeeper's Sigil** bound to that Sword UUID. This is not a random loot chance.
- Oathkeeper's Sigil uses a vanilla Enchanted Book as its physical carrier, with an ArcaneVault marker, unique Sigil UUID, Target Sword UUID, Oathstrike I payload, and consumed state. It is not a normal Oathstrike enchanted book and cannot apply Oathstrike through ordinary Anvil book combination.
- The Sigil can be transferred between players, but only the matching Target Sword UUID can consume it.

Implementation order within this stage:
1. Design and approve the encounter arena/summon flow, boss attributes, health/phase model, attacks, telegraphs, and Adaptive Counter rules. These encounter details remain open; do not invent them during coding.
2. Define boss encounter ownership/target linkage to the Sword UUID and persist encounter completion safely.
3. Implement the server-side boss entity and Sword-mode AI; keep boss behavior independent from the player's client.
4. Implement defeat validation and a guaranteed reward transaction that creates a Sigil with a unique Sigil UUID and the exact Target Sword UUID.
5. Persist reward-issued/consumed state to prevent duplicate Sigils from repeated death callbacks, reloads, or multiplayer races.
6. Test boss death, unload/reload, disconnect/reconnect, multiplayer kill attribution, and reward recovery.

**Existing repository foundation:** no dedicated Fallen Oathkeeper entity, boss AI, summon encounter, Adaptive Counter implementation, or Sigil item/data implementation was found in the audited source tree. This is a new subsystem, not a small extension of OathstrikeService.

#### Stage 4 — Final Forging: Oathkeeper's Sigil → Oathstrike I

**Goal:** awaken the exact Sword that completed the quest and boss path.

- Input: the same valid Oathbound Sword UUID plus a valid Oathkeeper's Sigil whose Target Sword UUID matches exactly.
- Requirements: all five opening quests complete, the Fallen Oathkeeper defeated for that same Sword UUID, Sigil not consumed, and **500 player XP levels** available.
- The vanilla Anvil interface is reused through a narrowly scoped special transaction.
- On output take, atomically validate and consume the Sigil, charge 500 levels, transform the same Sword from Oathbound to Oathstrike, and apply **Oathstrike I**. Preserve the Sword UUID, all other enchantments, item data, and registry progress.
- The Sigil must not work on another Sword UUID, another weapon type, or through ordinary enchanted-book application.
- Failed or interrupted transactions must not partially consume the Sigil, XP, or Sword state.
- Successful Final Forging releases the existing Oathbound manual-drop lock and enables the already specified Sword fire/lava protection.

**Existing repository foundation:** the current OathstrikeEnchantment and OathstrikeService supply the Sword enchantment/runtime foundation, but the audited source tree has no Final Forging, Sigil validation, quest-completion gate, or UUID-bound awakening transaction.

#### Stage 5 — Sword end-to-end acceptance and blueprint freeze

Before calling the Sword path complete:
- Test the full survival flow from crafting Heirloom through First Forging, all five parallel quests, Sword-mode boss defeat, Sigil transfer/matching, and Final Forging to Oathstrike I.
- Test persistence through save/reload, relog, death, inventory/container movement, player transfer, and Smithing upgrade.
- Test duplicate/copy conflicts, replayed output take, insufficient XP, invalid catalyst, wrong weapon, wrong UUID, already-consumed Sigil, and interrupted transactions.
- Confirm all quest and boss state follows the UUID rather than the player or inventory slot.
- Verify the existing Oathstrike I–V combat system remains intact after awakening.
- Only after this Sword path is accepted should the shared Oathbound framework be treated as a reusable blueprint for Oathbreaker (Axe), Oathreap (Hoe), Oathaegis (Shield), and the still-unnamed Crossbow enchantment.

### 4. Repository audit snapshot — current feature branch

Audited branch: feature/oathstrike-levels-1-5, HEAD 69fe5c7f441062247d031b7808577d2fe62c4ce8.

Relevant existing code/resources:
- OathstrikeService, OathstrikeSavedData, OathstrikeEnchantment: current Sword ability, persistence, and enchantment foundation.
- Oathstrike networking, input, HUD, and Mixin classes: current ability controls and runtime integration.
- OathstrikeGameTests: automated coverage for the current Sword abilities.
- resourcepacks/talent_tree/data/arcanevault/advancement/talent_tree/skill/offensive/oathstrike_1.json through oathstrike_5.json: existing Oathstrike Level I–V Advancement content.

No dedicated implementation was found in the audited source tree for:
- Oathkeeper's Heirloom item marker/recipe and First Forging transaction.
- Shared Oathbound weapon UUID registry or multi-weapon progression records.
- The five parallel opening quests and their event-attribution handlers.
- The Fallen Oathkeeper entity, Sword-mode AI, Adaptive Counter, or encounter system.
- Oathkeeper's Sigil marker/UUID/target binding/guaranteed reward.
- Final Forging and UUID-bound Oathstrike I activation.

This is a source-tree presence audit, not a claim that no historical concept or design exists. The approved concept details are retained in ArcaneVault_idea.md; the implementation roadmap here is based on the currently audited branch.

### 5. ACC boundary and open design decisions

- Option B and the five official enchantment names listed above are recorded as the selected long-term direction.
- The current Lunge/Whirlwind correction remains the immediate next implementation target, but it still requires explicit owner ACC before code or build.
- This roadmap is documentation and sequencing only. It does not grant coding/build authorization for First Forging, quests, boss, Sigil, or Final Forging.
- Boss encounter details (arena, summon method, attributes, attacks, phases, telegraphs, and exact Adaptive Counter behavior) remain unapproved and must be designed separately before Stage 3 coding.
- Crossbow enchantment name remains intentionally undecided.
- Exact eligible-item predicates for non-Sword weapon types must be settled before those paths are developed; do not invent tier requirements for vanilla Shield/Crossbow.
- The accepted XP costs are 200 levels for First Forging and 500 levels for Final Forging. Any older 30/35-level references are historical and superseded.


---

# Oathbound → Oathstrike — Final Master Specification (ACC 2026-12-15)

> **Status:** FULL DESIGN ACC by Usuup. Stage 1 is now authorized for implementation on `feature/oathbound-stage-1-first-forging`; Stage 2–4 remain design-only until their own execution turns. `stable/2.5.0` remains an untouched release baseline.

## Stage 1 — First Forging: Oathkeeper's Heirloom

### Heirloom item and acquisition
- Physical carrier: vanilla Echo Shard, carrying the dedicated `arcanevault:oathkeeper_heirloom` marker and approved identity/lore. It is not a new registered item.
- Official three lore lines (exact): “A remnant of an oath sworn long ago.” / “The legacy of a knight who once protected the realm.” / “Required for First Forging.”
- Approved 3×3 recipe: Gold Ingot / Totem of Undying / Gold Ingot; vanilla Shield / Echo Shard / vanilla Shield; Gold Ingot / Iron Block / Gold Ingot.
- The Heirloom marker, not display name alone, determines validity.

### First Forging transaction
- First Forging uses the vanilla Anvil UI with one eligible vanilla weapon and the valid Heirloom.
- The Sword path accepts Diamond Sword or Netherite Sword. Shared Oathbound architecture supports five permanent weapon choices (Sword, Axe, Hoe, Shield, Crossbow); exact vanilla item predicates for non-Sword paths must be validated when those stages are implemented and must not be guessed.
- Fixed cost: **200 player XP levels**. This dedicated forging transaction bypasses the vanilla 39-level Anvil cap and all additional vanilla prior-work/combination surcharge. Ordinary Anvil operations remain unchanged.
- Preview is read-only. Only taking output may atomically validate inputs and requirements, create/assign the unique weapon UUID, debit XP, consume the Heirloom, and register Oathbound state. Failure leaves inputs, XP, item data, and registry unchanged.
- Weapon path choice is permanent for that Heirloom progression; one Heirloom cannot branch into multiple Oathbound weapons. Shared material requirements are identical for all five weapon choices; no weapon-specific ingredients or extra costs may be added.

### Oathbound identity and visual state
- Oathbound is a shared pre-awakening **status**, not an enchantment and not a new weapon item. The original vanilla weapon remains the same ItemStack identity with a unique UUID attached; progression follows that UUID, not player, inventory slot, or current holder.
- Display name is `Oathbound Sword` in gold (§6) with enchantment glint. Tooltip explicitly shows `Oathbound (Unawakened)` and the weapon UUID.
- Manual dropping is allowed (Q and drag-out). Do not install a manual-drop lock.
- As a dropped Item Entity, Oathbound weapon is immune to fire, lava, explosions, and cactus, and never despawns.
- It is Soulbound on player death: death must not destroy or lose it. It may move through containers or transfer to another player; UUID and progression remain attached.

## Stage 2 — Five parallel opening quests

All five quests activate in parallel after First Forging and are stored against the Oathbound weapon UUID.

| Quest | Target | Credit conditions |
|---|---:|---|
| Defender of the Realm | 5 Raid victories | Bound Sword in main hand when victory is recorded. |
| Slayer's Duty | 500 hostile mobs | Direct final-hit melee kill using the bound Sword. |
| Shield of the Realm | 100 successful blocks | Bound Sword in main hand and Shield with Preservation III in offhand; count actual blocked attacks only. |
| Guardian of the Village | 100 Illagers | Direct final-hit melee kill using the same bound Sword. An eligible Illager may also count toward Slayer's Duty. |
| A Cure for the Plague | 50 Zombie Villagers | Capture Sword UUID when curing begins; award once when conversion successfully completes. |

- Quest counters are server-authoritative, persistent, and attached to the bound weapon UUID. Transfer to another player preserves progress.
- Show numeric real-time progress directly in the Oathbound Sword tooltip, e.g. “Slayer's Duty: 145/500 Hostiles”. A completed quest changes to green ✓.
- Each quest independently unlocks its corresponding one of the five opening Advancement milestones at 100%. Advancement milestones do not replace UUID-bound numeric counters.
- These five opening quests are not the separate Oathstrike Level I–V ability progression.

## Stage 3 — The Fallen Oathkeeper

### Access, summon, and arena dimension
- Boss becomes summonable only after all five opening quests are complete for the exact Oathbound weapon UUID.
- Summon interaction: while holding that Oathbound Sword, **Shift + Right Click a vanilla Anvil**. Present one confirmation step before committing summon/teleport.
- Teleport player into a dedicated, empty **Void Arena Dimension** with no terrain generation and no natural mob spawning, to keep it lightweight.
- Save the player's exact origin location/dimension before entry. Return player to that origin after boss victory, defeat, or surrender.
- Arena architecture is supplied later by Usuup as a self-built Structure Block NBT file at data/arcanevault/structure/oathkeeper_arena.nbt. Do not implement a permanent arena generator or fabricate an arena structure before that asset is supplied. Dimension/encounter must be designed to load/use the supplied NBT when it arrives.

### Boss entity, equipment, attributes, phases, and bar
- Entity base: Skeleton, immune to sunlight burning.
- Equipment: full Netherite Armor with Protection IV and Unbreaking X.
- Max health: **300 HP (150 hearts)**.
- Knockback Resistance: **0.7**.
- Two phases: Phase 1 from 100% through 50% HP; Phase 2 below 50% HP.
- Custom boss bar title: **The Fallen Oathkeeper**. Render a three-stop gradient: dark green #145A32 → red #E53935 → purple #8E44AD.

### Adaptive Counter observation and response
Observe the player's actions and weapon over a rolling 5-second window:
- Shield blocks **≥2 times** → equip Axe and use the Axe response set: **Shatter Guard**, **Iron Cleave**, **Earth Slam**.
- Player surface distance **>7.0 blocks for ≥3 seconds**, or player holds Bow/Crossbow → equip Crossbow and use: **Piercing Volley**, **Suppressing Shot**, **Scatter Bolt**.
- Repeated melee offense (**≥4 hits within 3 seconds**) → equip Shield and use: **Aegis Bash**, **Oath Wall**, **Deflect Stance**.
- Player remains in almost the same position (**movement <1.5 blocks over ≥4 seconds**) → equip Hoe and use: **Reaper's Pull**, temporary Cobweb **Root Snare**, **Harvest Strike**.
- If none of those patterns dominates / behavior is balanced → equip Sword and use: **Oathbound Dash**, **Twin Oath**, **Fallen Retinue**.
- Minimum weapon-switch cooldown: **6 seconds in Phase 1**, **4 seconds in Phase 2**.
- Before a heavy attack, play a metallic clang and emit particles for a **1.0-second telegraph**.
- Thresholds and response names are final. Detailed per-skill damage, reach, duration, projectile properties, and exact AI execution must remain within these approved response families; any new mechanic or changed threshold requires renewed ACC.

### Victory and Oathkeeper's Sigil
- Defeating the boss guarantees exactly one Oathkeeper's Sigil targeted to the challenger Sword UUID.
- Give it directly to the player's inventory. If inventory is full, drop it as an Item Entity immune to destruction and never despawning.
- Record victory in the World Persistent Registry against the Sword UUID. Reward delivery and victory persistence must be duplicate-safe and recoverable.

## Stage 4 — Final Forging: Oathkeeper's Sigil

- Physical carrier: vanilla Enchanted Book with dedicated ArcaneVault marker, unique Sigil UUID, Target Sword UUID, Oathstrike I payload, consumed state, and approved lore. It is a forging catalyst, not a normal Oathstrike enchanted book.
- Final Forging combines the matching Oathbound Sword and Sigil in the vanilla Anvil UI.
- Requirements: same target Sword UUID, all five quests complete for that UUID, boss victory recorded for that UUID, Sigil valid/unconsumed, and player has **500 XP levels**.
- Use a dedicated transaction to bypass the vanilla 39-level Anvil cap and vanilla prior-work surcharge without changing ordinary Anvil behavior.
- Preview changes nothing. Taking output atomically validates, deducts exactly 500 levels, consumes the Sigil once, and transforms the same weapon into **Oathstrike Sword (Oathstrike I)**. Preserve Sword UUID and all other item data/enchantments. Wrong UUID, wrong weapon, invalid/consumed Sigil, missing prerequisite, or insufficient XP must fail without partial mutation.
- On success play an Anvil impact followed by Totem/Beacon chime and emit gold/purple particles. Sword's Oathbound visual state becomes Oathstrike; UUID remains unchanged.

## Stage 0 — Lunge & Whirlwind correction acceptance criteria (release 2.5.0)

Stage 0 is the only implementation scope currently authorized:
1. Targeted Lunge is eligible only when target surface gap is **>2.5 and ≤7.0 blocks**. A target beyond 7.0 must not be pulled; perform the ordinary short forward dash instead.
2. Targeted gap-closer requires server-side clear line of sight. A solid-block obstruction cancels targeted pulling; never pull the player through a wall.
3. Successful Targeted Lunge stops at **2.75-block surface gap** and deals **50% of the weapon's base Sword attack damage** to the targeted enemy at safe-stop completion, with the approved light slash sound/particles. It must not double-hit the target along the travel segment.
4. During the exclusive **40-tick Lunge window**, both ordinary and Targeted Lunge suppress fall damage for falls **at or below 7.0 blocks**. A fall **greater than 7.0 blocks** receives **70% fall-damage reduction** (0.30 multiplier) on the first landing only. Vanilla Feather Falling and Protection mitigation may stack afterward. The rule affects fall damage only, clears on death/disconnect, and repeated Lunge refreshes the window without stacking beyond 70%.
5. Whirlwind may activate immediately after Lunge when its own requirements are ready. Lunge must not create a shared cross-skill cooldown. Whirlwind retains its own trigger (3 Sweeping Attacks), cost (8 Leyline XP), and cooldown (8 seconds).
6. Whirlwind inherits **50% of Sword enchantment effects** for Sharpness/Smite/Bane bonus damage, Fire Aspect duration, and Knockback strength. Strike Critical and vanilla critical effects are excluded from Whirlwind.
7. Preserve existing Oathstrike mechanics outside these corrections, including Lunge XP cost/charges, Samsara, level cap, and unrelated Advancement behavior.
8. Add GameTests for target range boundaries (2.5, 7.0, just outside), >7.0 fallback, clear/blocked line of sight, safe-stop damage exactly once, fall suppression at/below 7.0 for both Lunge paths, mitigation above 7.0, normal falls without Lunge, 40-tick expiry/single-use/cleanup/refresh, immediate Lunge→Whirlwind availability, enchantment scaling, and critical-effect exclusion.
9. Ordinary and Targeted Lunge must emit lightweight server-sent dash particles ahead of the player along the look/dash direction. Keep particle volume bounded and do not alter Whirlwind or Samsara particle systems.
10. The Samsara tooltip must show the `Samsara` title, `stack : current/maximum`, live cooldown/status, Karma gain sources, and XP Orb conversion details.
9. No Stage 1–4 code, registry, dimension, boss, quest, forging transaction, item marker, or structure generation may be included in the 2.5.0 implementation.



---

## Stage 0 — 2.5.0 release verification

- **Release Build:** #461 — passed using the release profile.
- **GameTest:** #307 — 81/81 required tests passed.
- **Artifact:** arcane-vault-2.5.0.jar, 228,037 bytes.
- **SHA-256:** 831dfddad8c665bbb531623122485534a257ae7a0eb12461163b837d9d60031a.
- **Client verification:** pending owner in-game checklist.
- **Scope boundary:** Stage 1–4 are fully documented and ACC-approved but remain unimplemented in 2.5.0.



## Stage 1 — implementation record (feature/oathbound-stage-1-first-forging)

**Status: Stage 1 implementation and automated verification complete; owner-side client verification pending.** The feature branch is `feature/oathbound-stage-1-first-forging`; `stable/2.5.0` remains unchanged.

- Added the marked Echo Shard recipe using the approved 3×3 Gold / Totem / Shield / Echo Shard / Iron Block arrangement. Ordinary Echo Shards are rejected by marker validation.
- Added the special vanilla Anvil First Forging preview/take path: fixed 200-level cost, bypass only for this marked recipe, no prior-work surcharge, and ordinary Anvil behavior left on the vanilla path.
- Preview is non-mutating. UUID generation, registry registration, and Oathbound state are committed only when the output is taken; the vanilla Anvil result-take path then debits exactly 200 levels, consumes one Heirloom, and preserves ordinary Anvil wear/sound behavior.
- Added `OathboundSavedData` as the initial world-persistent identity registry, with a Sword-path record and pending Soulbound recovery storage.
- Oathbound display uses gold `Oathbound Sword`, enchantment glint, `Oathbound (Unawakened)`, and the unique UUID in lore. It does not grant Oathstrike I.
- Manual dropping remains allowed. Dropped Oathbound Item Entities are protected from fire, lava, explosions, cactus, and despawn. Death capture removes the Sword from ordinary drops and restores it after respawn or reconnect.
- Added a narrow Smithing output hook to preserve the identity components when a Diamond Oathbound Sword is upgraded to Netherite, and eight Stage 1 GameTests integrated into the registered `ArcaneVaultGameTests` suite for recipe, marker validation, 200-level Anvil cost / 39-cap bypass, prior-work penalty bypass, UUID registry, item-entity protection, Soulbound recovery, and container / Smithing transfer.
- **Source snapshot:** `e1ac74abbdf95b9d52b241897ed3f23c5017e717`. **Build mirror snapshot:** `4f96fde699135f52d7f2273f1f217e5ce623f692`.
- **Build #479:** success, release profile, artifact verification passed ([run 49542871526](https://github.com/Usuup/AV-Build/actions/runs/49542871526)).
- **GameTest #325:** all **93/93 required tests passed** ([run 49542871605](https://github.com/Usuup/AV-Build/actions/runs/49542871605)).
- **Test artifact:** `AV-test-Oathbound-Stage1`, JAR `arcane-vault-2.5.0.jar`, 252,826 bytes, SHA-256 `0a8dc133e81d6ebac24ea08b6a3447de6efc92957193cfdc57612cfcb5de98dc`.
- **JAR inspection:** mod ID `arcanevault`, test display name `AV-test-Oathbound-Stage1`, version `2.5.0`, release build profile; Oathbound Stage 1 classes, recipe, and two advancements are present. No Stage 2–4 runtime classes were found.
- **Client verification:** pending owner in-game checklist. Automated CI does not replace client verification.
- Stage 2 quest counters and tooltip progress, Stage 3 boss / arena, and Stage 4 Sigil / Final Forging remain design-only and are not implemented by this Stage 1 change.


## 2.6.0 Stage 1 finalization — December 16, 2026

- Stage 1 remains the only Oathbound progression stage implemented in this baseline. Stage 2–4 remain deferred.
- Lunge safe-fall threshold, forward dash particles, and Samsara tooltip polish are included in the 2.6.0 candidate.
- **Source snapshot:** `42c4184d1087078b54306bd53b667c41cab789df`; **mirror workflow commit:** `1617c06e33a2c94bf474a1699c5822830c213f5d`.
- **Build #488:** passed (AV-Build run `49771899144`); release profile, resource validation, and packaged-JAR validation passed.
- **GameTest #334:** **108/108 required tests passed** (AV-Build run `49771899182`).
- **Artifact:** `arcane-vault-2.6.0.jar`, 257,257 bytes; SHA-256 `56cd0eb67a18b4bb22b648d62f1c7fac79e66c753de03dea568d02108a06583d`.
- **JAR inspection:** mod ID `arcanevault`, version `2.6.0`, release profile, expected Stage 1 classes and resources present.
- Owner-side Minecraft client verification remains a separate acceptance step.


## Stage 2 — The Five Oaths (2.7.0)

- All five quest counters are stored by the unique Oathbound Sword UUID in the world-persistent OathboundSavedData registry. Progress never merges across Sword UUIDs and survives death, disconnect, restart, dimension travel, item transfer, and the existing Smithing Table identity transfer.
- **Defender of the Realm:** 5 Raid victories. At the Raid victory transition, all online eligible players in the Raid's vanilla participant area with a registered Oathbound Sword in mainhand receive credit. A dimension + Raid ID key is persisted before awarding, preventing duplicate callbacks and restart replay.
- **Slayer's Duty:** 500 hostile mob final blows from direct player melee while a registered Oathbound Sword is in mainhand. Projectile, pet, and environmental kills do not count.
- **Shield of the Realm:** 100 successful damage blocks with a Preservation III Shield in offhand and the registered Oathbound Sword in mainhand. Raising the Shield without blocking damage does not count.
- **Guardian of the Village:** 100 AbstractIllager final blows. Illusioner qualifies through AbstractIllager; Witch and Ravager are excluded. A qualifying Illager death may increment Slayer's Duty and Guardian of the Village once each in the same death callback.
- **A Cure for the Plague:** 50 completed Zombie Villager conversions. The Sword UUID and initiating player UUID are captured when curing starts; progress is credited only on successful conversion, and completion does not require the initiator to remain online.
- Each quest awards its own Advancement milestone at completion. Advancements are presentation only; they are not the progress source of truth. No item or XP rewards are added.
- The Stage 3 gate is a central server check of registered Sword UUID, current inventory ownership, and all five completed counters for that same UUID. No Void Arena, NBT structure, boss, or Final Forging implementation is included in Stage 2.
- Build/GameTest/JAR provenance will be appended after the final 2.7.0 mirror CI run.


### Stage 2 verification record

- Source runtime commit: `0d932578446290e01d084ecd8e6ea5804f0c3de6`; AV-Build runtime mirror commit: `8f8e5511c174829f3b5f4534b747ed8e1ec1d220`.
- Build #493 passed (run `49774685931`); GameTest #339 passed with **117/117 required tests** (run `49774685859`).
- JAR `arcane-vault-2.7.0.jar`, 281,332 bytes; SHA-256 `cc5d23d6d2bd541178cac6ff324f784e1e2d99bcf94ee1555ff4f504e872be64`.
- JAR inspection confirmed the Stage 2 quest service, client sync, Raid and Zombie Villager mixins, and all five quest Advancement resources.
- Live multiplayer and in-client gameplay verification remain owner-side acceptance checks.


## 2.7.0 Stage 2 post-playtest update — 17 December 2026

This candidate updates only the shared Oathstrike Parry and threat-telegraph behavior permitted by the Stage 1 boundary, plus Stage 2 Remnant combat, Lunge landing logic, and Damaged Heirloom presentation. Stage 1 v2.6.0 remains unchanged outside the explicitly authorized shared Parry/telegraph path.

### Universal Parry
- Parry input window is 9 ticks (0.45 seconds from input).
- Any positive incoming DamageSource is eligible unless it has the bypass-invulnerability damage tag or is starvation.
- Covers melee, projectiles, explosions, magic, and area damage. A successfully parried projectile is discarded; a living attacker/owner is stunned and knocked back when available.
- Successful Parry cooldown is 4 ticks. A whiff applies the normal attack-speed-based cooldown; at attack speed 1.6 this is 7 ticks.
- The same server-side resolution is used for the Remnant's active/reactive boss Parry windows.

### Universal Attack Telegraph
- Only players currently holding an Oathstrike weapon receive threat cues.
- Hostile Mob target lock within 3.8 blocks triggers target-only End Rod particles and Amethyst Block Chime, with a five-tick Glowing cue on the attacker.
- Projectiles are checked within 6.5 blocks. A trajectory predicted to intersect a 1.25-block player-centered radius within seven ticks triggers target-only particles and sound.
- Per player/threat rate limit is eight ticks to prevent cue spam. Melee detection is a target-and-proximity wind-up heuristic; projectile detection uses predicted trajectory.

### Lunge originY landing
- The immutable originY is captured at activation; upward travel continues to track the apex until vertical velocity becomes non-positive.
- A landing at or above originY − 3.5 blocks suppresses all Lunge fall damage regardless of apex height.
- Below that boundary, vanilla fall distance is replaced with max(0, originY − landingY), then the one-use 0.30 damage multiplier is applied.

Automated verification for the runtime snapshot is recorded in the AV-Build Actions history. Owner-side in-game and multiplayer behavior remains a separate acceptance check.


## 2.7.0 Stage 4 playtest update — 18 December 2026

### Parry (G) impact presentation
- A successful Parry now emits a dense impact-point burst: 40 CRIT particles, 28 ENCHANTED_HIT particles, 18 SOUL_FIRE_FLAME particles, and 3 SWEEP_ATTACK particles.
- The burst is centered on the server-calculated collision point rather than the defender's feet, so melee and projectile parries share the same impact presentation.
- Audio is layered: the custom Oathstrike Parry cue is reinforced by a louder Anvil Land and a sharp Anvil Use metallic accent. All three sounds use the impact position and are broadcast to nearby clients.
- The change is visual/audio only; Parry timing, cooldown, damage eligibility, and Stage 1 quest/progress rules remain unchanged.


## Stage 4.9 combat update — 20 December 2026

The following mechanics supersede earlier Oathstrike notes that describe the older fixed Lunge recharge, same-target Whirlwind combo, or 50% Whirlwind enchantment inheritance.

- **Lunge Leyline scaling:** a Lunge spends up to 15 available Leyline XP. Each XP spent reduces charge recharge by 4 ticks from the 30-tick base, with a 4-tick minimum. The existing armor-piercing bonus remains +0.4 damage per XP (maximum +6.0). Every Lunge grants Speed II and Absorption I for 20 ticks, including a zero-bank Lunge.
- **Whirlwind trigger:** two successful Sweeping Attack credits must be accumulated before the next successful Targeted Lunge. The two sweeps and the Lunge may involve different targets. Lunge is the trigger and does not add a sweep credit.
- **Whirlwind carry-over:** each Whirlwind activation contributes one sweep credit toward the next activation. One additional successful sweep followed by another successful Targeted Lunge can therefore activate the next Whirlwind; there is no timer-based cooldown. Each player activation costs 8 Leyline XP.
- **Whirlwind enchantment inheritance:** Whirlwind inherits 75% of the Sword's Sharpness/Smite/Bane bonus damage, Fire Aspect duration, and Knockback strength. Strike Critical and vanilla critical effects remain excluded.
- **Parry Counter Attack:** a successful melee Parry opens a 25-tick counter window. The counter mirrors the parried melee damage and heals the defender by 3 HP. A parried projectile is reflected to its shooter and heals the defender by 2 HP. The attacker receives Blindness and 1.5× incoming damage vulnerability for 30 ticks.

These values are covered by the Oathstrike and aggregate ArcaneVault GameTests. Build/GameTest and manual gameplay remain separate verification states.


## 2.8.0 Player Lunge → Whirlwind / Swirl correction — 20 December 2026

- Every accepted Player Lunge at Oathstrike IV or higher triggers Whirlwind directly, without requiring a target hit, ordinary melee hits, or Sweeping Attack credits. The trigger is attached to the accepted Lunge activation, so a Targeted Lunge does not depend on its later collision/damage result.
- Lunge remains mobility-only and deals no direct damage. Whirlwind is the damage executor.
- Each Whirlwind activation costs 8 Leyline XP. The first two Lunge activations each produce one Whirlwind and build one stack apiece. Once two stacks are present, every later Lunge produces **Swirl: two separate Whirlwind activations**, costing 16 Leyline XP.
- Swirl consumes the two stored stacks and replenishes them through its two Whirlwind activations. The resulting stack remains at two, allowing the next Lunge to Swirl again. There is no timer reset, failure reset, target-change reset, or cooldown.
- If the Leyline bank can pay for one Whirlwind but not both Swirl activations, one Whirlwind is produced and the two-stack state is retained for a later Lunge. No unpaid activation is executed.
- Player melee hits and Sweeping Attacks no longer generate Whirlwind stacks. Non-player Oathstrike combo behavior is unchanged.
- Added a GameTest for the exact one → one → double → double sequence, stack carry-over, and Leyline XP cost. Automated Build/GameTest and in-client checks are pending.


## 2.8.1 Oathstrike mastery and delayed Whirlwind hotfix — 21 December 2026

This hotfix supersedes the earlier Stage 4.9/2.8.0 mastery target values for Sword Oathstrike II and III.

- Strike mastery now requires **250 hostile kills while Strike is unlocked**. Every direct player hit against a hostile target is marked for mastery, regardless of whether the random Strike Critical proc occurs; only a final kill by that same player is counted.
- Lunge mastery now requires **1,000 cumulative horizontal blocks** travelled during accepted Lunge tracking windows.
- Other mastery targets remain unchanged: Parry 50, Attack Counter kills 20, and Whirlwind kills 200.
- Mastery progress is server-authoritative and synchronized to the client. The Advancement hover tooltip for each Oathstrike mastery node and the Sword Oathstrike item tooltip show numeric current/target values only; no progress bars are used.
- Player Lunge schedules its Whirlwind follow-up **two server ticks (0.1 seconds)** after activation.
- Direct Whirlwind hits may trigger Strike Critical. Lunge damage and Thorns reflection cannot. Strike does not require vanilla jump-critical conditions.
- To offset the added Strike interaction, Whirlwind inherits 50% of Sharpness/Smite/Bane bonus damage, Fire Aspect duration, and Knockback strength instead of 75%. Its existing base damage and radius remain unchanged.

