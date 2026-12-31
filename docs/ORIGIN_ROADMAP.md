# ArcaneVault-Origin — Roadmap & Initial Audit

> **Scope override for Origin 1.0.0:** this edition is vanilla-progression-only. No active Quest, boss/miniboss, Talent/SubTalent, Oathbound, UnboundDungeon, Riftvault, or custom Enchantment Upgrade progression is permitted. The authoritative task and implementation checklist is [ORIGIN_1.0.0_TASK.md](ORIGIN_1.0.0_TASK.md). Older roadmap entries below are historical migration records, not permission to re-enable those systems.

Baseline: `main` at `041830f3dc4e7fc01531034d034d3d3740825bbe` (2026-12-31).

This document records the agreed direction for Origin. It is a plan and audit record, not a claim that the listed gameplay changes have already been implemented.

## Design rules

- Keep the existing enchantments unchanged for now: Bastion, Echolocator, Glowcap, Leyline, Oathvolley, Preservation, Quarry, Tailwind, and Thermal Glide. Oathstrike has been retired from active gameplay; its four former abilities now have independent enchantments.
- Keep the existing Progression implementation in the repository for possible future reuse, but do not use it as an active gameplay progression system in this version.
- There is no active Talent system in Origin gameplay. Legacy Talent code/resources may remain as archived/reference material, but new systems must not depend on them.
- Do not delete legacy files merely to hide or disable a feature. First map dependencies and preserve reusable code.

## Agreed feature direction

### Built-in mod mechanics (always available)
- Harvester — active without unlock; requires an appropriate tool.
- Timber — active without unlock; requires an appropriate tool.
- Veinminer — active without unlock; requires an appropriate tool.
- Parry — built-in mechanic, not an enchantment; no Oathstrike requirement and no counterattack.

### Enchantments to create or convert
- [x] Wellspring + Alveus effects → one Leyline enchantment.
- [x] Photosynthesis → always-on built-in passive.
- Smart Mine Selector → built-in toggleable mining utility; no Talent unlock.
- [x] Broadwork → toggleable armor enchantment; 3×3 plane (9 blocks), enabled with V while wearing an enchanted chestplate.
- [x] Magnetism → armor enchantment.
- Strike → enchantment.
- Lunge → Iaido, a sword enchantment.
- Whirlwind → Swirl, a sword enchantment.
- Samsara → armor enchantment.

## Work plan

1. **Repository audit and baseline**
   - Inventory source, resources, mixins, registrations, networking, data files, and GameTests.
   - Trace dependencies between Talent/Progression and features intended to survive.
   - Identify existing enchantment behavior that must remain unchanged.
   - Record build configuration and current verification status.
2. **Separate legacy Talent/Progression**
   - Ensure no new Origin gameplay feature depends on Talent unlocks or Talent UI.
   - Retain old implementation as reference/archive; do not delete it in this pass.
   - Keep Progression code present but inactive in gameplay.
3. **Implement always-on built-ins**
   - Harvester, Timber, Veinminer, and Parry.
   - Add/adjust tests for tool requirements, safety limits, and multiplayer behavior.
4. **Convert abilities into enchantments**
   - [x] Retire Oathstrike and split Strike, Iaido, Swirl, and Samsara into independent enchantments.
   - [x] Convert Broadwork into a passive armor enchantment.
   - [x] Convert Magnetism into a passive armor enchantment.
   - [x] Consolidate Wellspring + Alveus into the existing Leyline enchantment.
   - Preserve the other existing enchantments unchanged unless a separate approval is given.
5. **Integration and verification**
   - Validate registration, tags, loot/enchanting availability, equipment detection, networking, translations, and client/server behavior.
   - Run build and GameTests; report exact results. A successful CI build is not a substitute for in-game playtesting.

## Initial audit snapshot

The baseline tree contains 304 entries. It includes:
- Existing enchantment definitions under `src/main/resources/data/arcanevault/enchantment/`.
- Talent implementation classes, Talent GUI/client networking, Talent advancement resource-pack JSON, and Talent-related mixins.
- Legacy feature classes for Broadwork, Magnetism, Harvester/Timber/Veinminer, Wellspring/Alveus, and Oathstrike.
- GameTests for enchantment upgrade, Oathstrike, Photosynthesis, tool talents, and Wellspring.

The initial tree inspection alone does not establish runtime dependency safety. The next audit must inspect registrations, event hooks, mixin configuration, feature services, data definitions, and test assumptions before implementation.

## Baseline verification

- Repository: `Usuup/ArcaneVault-Origin`
- Branch: `main`
- Baseline commit: `041830f3dc4e7fc01531034d034d3d3740825bbe`
- Build: not yet run/verified in this task.
- GameTests: not yet run/verified in this task.
- In-game playtest: not yet run/verified in this task.


## Progress log

### 2026-12-31 — Initial audit and first implementation slice
- Added `docs/ORIGIN_INITIAL_AUDIT.md` with runtime dependency findings and GameTest assumptions.
- Implemented always-on Harvester, Timber, and Veinminer activation by removing their Talent unlock checks.
- Removed the active Utility Talent progression registration and runtime update hooks. Legacy implementation remains in source for reference.
- At the initial transfer checkpoint, Smart Mine Selector, Broadwork, and Talent UI/resource pack were preserved. Subsequent implementation converted Broadwork and deactivated the Talent UI/resource-pack runtime.
- Verification is pending: this repository currently has no `.github/workflows/` files, so no Origin CI build or GameTest workflow is available. No local Gradle build was run.
- Current `main` head after this slice: `6f3cefa472b18bc06941ce2dbd6b3dd255bbd5d9`.

Next: final source audit, then establish a verified build/GameTest workflow for Origin before any JAR is declared ready.


### 2026-12-31 — Parry separated from Oathstrike

- Removed the Oathstrike requirement from player Parry activation.
- Preserved the hold/heartbeat window, cooldown, damage filtering, impact audio, and particles.
- Removed player counterattack behavior: no melee counter window, projectile reflection, counter-healing, Blindness, or vulnerability buff.
- Removed the player attack/right-click counterattack hooks while retaining the melee-hit hook used by the future Swirl conversion.
- Updated GameTests for built-in Parry behavior.
- At this checkpoint Oathstrike was still registered; the later split-combat-enchantment implementation below removes its data definition and replaces all active ability checks.
- Build/GameTests remain unverified.


### 2026-12-31 — Oathstrike ability split

Implemented on `main`:
- Added independent Level I enchantments: Strike (sword), Iaido (sword), Swirl (sword), and Samsara (armor).
- Strike criticals now read Strike; Lunge/Iaido input, dash, and charge logic now read Iaido; Whirlwind/Swirl combo logic now reads Swirl; Samsara activation and Karma now require Samsara on worn armor.
- Parry remains built-in and now has no counterattack path for players or Oathkeeper/boss defenders. Projectiles are discarded, not reflected; existing defensive knockback, Parry sound, particles, guard timing, and cooldown remain.
- Removed the active Oathstrike enchantment data definition and its tag references. The old Java key/helper and progression implementation remain only as inactive legacy/reference code.
- Stopped registering Oathstrike Progression and its quest-sync payload.
- Added the four enchantments to enchanting-table and random-loot/book tags, and registered them in the upgrade catalogue (Level I definitions have no level-up recipes).
- Updated combat GameTests for the split definitions, Samsara armor activation, Iaido, Swirl, and built-in Parry.

Verification:
- Source-level review only.
- Build and GameTests have not been run; Origin still has no GitHub Actions workflow.
- No in-game playtest has been performed.


### 2026-12-31 — Broadwork converted to armor enchantment

Implemented on `main`:
- Added the Level I Broadwork armor enchantment and registered it in enchanting-table, random-loot/book, and upgrade-catalogue data.
- Broadwork now activates automatically while its enchantment is present on any worn armor piece.
- Removed the Talent advancement requirement and the live ON/OFF keybinding/network handlers.
- Client/server mining scaling now checks the worn armor enchantment directly; AUTO orientation remains the default.
- Kept the 3×3 geometry, visibility filtering, block compatibility, vanilla loot handling, right-click tool interaction, durability protection, and bounded server job processing.
- Updated Broadwork GameTests to equip the enchantment through their fixture helper instead of unlocking the Talent.

Verification:
- Source-level review only.
- Build/GameTests and in-game playtest have not been run.


### 2026-12-31 — Magnetism converted to armor enchantment

Implemented on `main`:
- Added the Level I Magnetism armor enchantment and registered it in enchanting-table, random-loot/book, and upgrade-catalogue data.
- Item pickup extension and XP-orb attraction now activate automatically while Magnetism is present on worn armor.
- Removed the Talent advancement and legacy Magnet-in-inventory requirement from the active effect path.
- Removed the Magnetism unlock payload registration; legacy item/payload source remains inactive for reference.
- Added a GameTest proving the old Magnet item alone does not activate the effect and wearing/removing enchanted armor activates/deactivates it.

Verification:
- Source-level review only.
- Build/GameTests and in-game playtest have not been run.


### 2026-12-31 — Wellspring and Alveus merged into Leyline

Implemented on `main`:
- Leyline levels I–III now carry the former Wellspring XP multipliers: player XP 2×/3×/4× and Leyline orb accounting 3×/5×/7×. Levels above III retain the capped III multiplier.
- XP multipliers now read the highest Leyline level on any eligible carried item.
- Alveus repair is integrated into Leyline: Shift + right-click an anvil while holding a Leyline-enchanted damageable item repairs it by spending Leyline XP. No Wellspring level or Alveus Talent unlock is required.
- Deactivated Wellspring Vessel service registration and its anvil bottle-crafting/XP accumulation path. The old Vessel item and service source remain as inactive legacy/reference code.
- Removed the Wellspring Vessel tooltip callback.
- Added GameTests for the Leyline level multipliers and repair without Wellspring/Alveus unlocks; updated the Samsara orb XP test to use Leyline III.

Verification:
- Source-level review only.
- Build/GameTests and in-game playtest have not been run.


### 2026-12-31 — Built-in passives and Talent runtime deactivation

Implemented on `main`:
- Photosynthesis is now always-on: direct sunlight repairs held/armor durability by 5% every 30 seconds, heals two health points only without a helmet, and enables the persistent +40% crop-growth multiplier globally.
- Photosynthesis no longer requires Riftvault or an Advancement; its unlock payload is not registered.
- Timber, Veinminer, and Harvester runtime paths remain always-on with their appropriate tools and existing input rules.
- Removed builtin Talent-tree resource-pack registration, Talent GUI/key input, progress-sync registrations, and Talent tree visibility/order mixins.
- Utility Talent progression and old Talent UI/resource files remain in the repository as inactive archive/reference; they are no longer registered in gameplay.
- Origin bootstrap now registers enchantments and built-in mechanics only.

Verification:
- Source-level review only.
- Build/GameTests and in-game playtest have not been run.


### 2026-12-31 — Retire unmapped Talent-only test/runtime paths

- Removed the missing/unmapped Smart Mine Selector preview path from active tool preview generation; its old advancement/progression code remains archived.
- Deactivated GameTest annotations for Talent-tree UI and legacy Talent progression tests, and archived the old Wellspring progression tests. New Leyline and built-in mechanic GameTests cover the active design instead.


### 2026-12-31 — Final source audit and CI preparation

- Audited the complete `main` tree at the migration checkpoint.
- Found stale GameTest entrypoints that named test classes absent from `src/gametest/java`; replaced the list with the six existing active GameTest classes: ArmorEnchantment, EnchantmentUpgrade, Leyline, Oathstrike, Photosynthesis, and ToolTalents.
- Updated the GameTest mod metadata version to `3.1.0-A4`.
- Updated the main mod description to describe enchantments and built-in mechanics rather than Talent progression.
- Removed the source-repository CI workflow so Origin builds are routed through the separate AV-Build CI repository.
- Fabric's server GameTests are wired into the Gradle `build` lifecycle through `fabricApi.configureTests`; this workflow therefore executes the server GameTests as part of the build.
- The Talent tree resource pack remains in the source tree as archived reference data. It is not registered as a built-in pack and is not activated by Origin bootstrap.
- Static source/configuration audit only. Compilation, GameTest runtime results, and in-game playtest remain pending until AV-Build CI completes and the mod is tested in Minecraft.
