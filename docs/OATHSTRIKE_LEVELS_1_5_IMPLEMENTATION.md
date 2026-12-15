# Oathstrike — Levels 1–5 Implementation Record

**Status:** Implemented on the `feature/oathstrike-levels-1-5` work branch and mirrored to `Usuup/AV-Build`.  
**Target:** Minecraft 26.3 · Fabric Loader 0.20.1 · Fabric API 0.167.0+26.3 · Java 25.  
**Authority:** This record supersedes older Oathstrike values in `ArcaneVault_idea.md`.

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
- Server validates melee damage only: direct melee attacker must be the damage source; projectile and environmental damage are excluded.
- Timing request window: three server ticks after the Parry input arrives.
- Successful Parry cancels the incoming hit, applies Slowness for 40 ticks, and applies knockback.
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
- When an enemy is targeted, Lunge acts as a gap-closer. It is rejected if the target surface is at most **2.5 blocks** away. At that close range the client does not cancel the vanilla attack, so the player can still swing normally. During a targeted dash, the server continuously tracks the target and clamps movement so the player stops at a **2.75-block surface gap**, avoiding passing through the target. Target tracking expires safely if the target dies, unloads, or the player starts Elytra flight.
- If no enemy is targeted, the original short forward dash remains available.
- Costs **15 Leyline XP** per successful use.
- Dash follows the player's look direction or the validated target direction. It damages hostile enemies and non-allied players crossed by the dash segment for **50% of the held weapon's base attack damage**; potion, enchantment, and other player attack bonuses are excluded. Lunge is disabled during Elytra flight.
- Each player-attributed LivingEntity kill while holding any Oathstrike level restores **+1 Lunge charge**, capped at the current dynamic maximum. This includes normal attacks, Lunge dash hits, and Whirlwind hits.
- A MISS resets the current streak to zero; the saved personal-best streak remains. Entity-targeted Lunge attempts are not treated as misses. No Lunge status or cost messages are sent through the Action Bar; the dedicated HUD is the sole Lunge status display.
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
## Lunge balance, controls, and restrictions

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

## Implementation result — December 15, 2026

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

## Final CI and artifact record — December 15, 2026

- Build #448: https://github.com/Usuup/AV-Build/actions/runs/49494291466 — **success**.
- GameTest #294: https://github.com/Usuup/AV-Build/actions/runs/49494291415 — **70/70 required tests passed**.
- Artifact: AV-test-Oathstrike-Final-Revision (artifact ID 16857920659).
- Extracted JAR SHA-256: 3d578bd100ca69e0bed268cc2cf3d7b940e937eb6d4e4f65c307bf2e0d369028.
- Metadata verified: mod ID arcanevault, version 2.0.0, test display name AV-test-Oathstrike-Final-Revision, Minecraft 26.3, Java >=25, Fabric API =0.167.0+26.3.
- JAR inspection: Oathstrike max_level 5; only the root plus Levels 1–5 Advancement JSON are packaged; Levels 6–10 are absent. Targeted Lunge, SavedData XP remainder, Samsara status sync, and client input guard classes are present.
- Manual visual/gameplay verification is still pending and must be completed by loading the JAR in Minecraft.
