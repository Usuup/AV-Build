# ArcaneVault-Origin 1.0.0 — Scope, Audit & Implementation Task

Date: 2026-12-31  
Repository: `Usuup/ArcaneVault-Origin`  
Branch: `main`  
Starting source commit: `d16b1223886277bae40475c0c9288886a23b89cf`

## Product definition

Origin is the clean, standalone ArcaneVault edition built around **vanilla Minecraft progression** and the mod's enchantments / lightweight mechanics.

Origin must not contain active custom progression systems:
- Quest systems and quest objectives.
- Bosses or minibosses, including Oathkeeper encounter / Stage 3 / Final Forging.
- Talent or SubTalent trees, unlocks, and Talent GUI.
- UnboundDungeon, Riftvault, and any Unbound-only progression.
- Custom enchantment-upgrade menu / custom upgrade-token progression.
- Oathbound forging progression and its custom anvil UI hooks.

Enchantment acquisition and level progression should use vanilla enchanting, loot, books, and anvil combination. Existing source for excluded systems may remain archived for reference, but it must not be registered, reachable, or affect gameplay.

## Keep in Origin

- Existing enchantments: Bastion, Broadwork, Echolocator, Glowcap, Iaido, Leyline, Magnetism, Oathvolley, Preservation, Quarry, Samsara, Strike, Swirl, Tailwind, Thermal Glide.
- Built-in mechanics: Parry, Timber, Veinminer, Harvester, Photosynthesis.
- Leyline XP bank and Alveus anvil repair.
- Ground Item Clumps and the existing enchantment HUD/QoL.
- Optional Penchant integration, isolated so it cannot become a required dependency.

## Audit findings at starting commit

- Server bootstrap still registered Oathbound quest networking/service and Oathkeeper Final Forging.
- Player join/respawn/disconnect hooks still restored Oathbound items and synced quest state.
- Alveus repair had a special branch that delegated the same anvil interaction to Oathbound Stage 3.
- Client bootstrap still registered Oathbound quest networking/state.
- Anvil mixins still exposed Oathbound First/Final Forging.
- Custom Enchantment Upgrade menu/items/catalogue were still registered.
- Leyline data allowed level 255 although the intended enchantment maximum is I.
- Leyline inventory capacity counted at most five enchanted stacks.
- Swirl / Whirlwind still spent 8 Leyline XP per activation.
- Bastion damage reduction used the highest level across armor, but healing feedback read only the chest slot.
- Oathvolley remained in a quest-gated tag and had no vanilla enchanting / random-loot acquisition route.
- Version metadata still read `3.1.0-A4`, not Origin `1.0.0`.

## Implementation checklist

- [x] Define Origin 1.0.0 scope and exclusions.
- [x] Disable Oathbound quest, Stage 3, Final Forging, Heirloom/Sigil runtime registration and join/respawn/disconnect hooks.
- [x] Remove Oathbound Stage 3 interception from Alveus.
- [x] Remove Oathbound-only anvil mixin registrations.
- [x] Disable the custom Enchantment Upgrade menu, its runtime registration, and its obsolete GameTest entrypoint; keep vanilla anvil progression.
- [x] Remove the optional Talent Tree resource pack and its advancement payload from Origin.
- [x] Set Leyline max level to I.
- [x] Remove the five-item Leyline capacity cap; capacity doubles for every additional Leyline-enchanted inventory stack, with saturation only at the current int-backed bank representation.
- [x] Make Swirl / Whirlwind free of Leyline XP cost.
- [x] Make Bastion's damage reduction and healing use the same highest equipped armor level.
- [x] Remove Oathvolley from quest-gated data and make it obtainable through vanilla enchanting and random loot.
- [x] Set mod and GameTest metadata version to 1.0.0.
- [x] Replace README with the Origin 1.0.0 product definition and accurate feature list.
- [x] Keep legacy Wellspring Vessel / Magnetism item registry IDs loadable for old saves while disabling their former progression services and loot/crafting acquisition routes.
- [ ] Full source/resource/tag/loot/translation/GameTest dependency audit.
- [x] Add and pass a Bastion cross-slot regression test; verify disabled progression through bootstrap, mixin, resource-pack, and GameTest entrypoint audits.
- [x] Sync the exact source snapshot to AV-Build and run the release build + server GameTests (run #24, 109/109 required tests passed).
- [x] Inspect the produced JAR metadata, excluded resource packs, enchantment data, and artifact contents.
- [ ] Manual Minecraft playtest by the owner. CI success is not manual playtest.

## Verification rules

A source edit is not a passing build. A passing build is not a passing GameTest run. Passing CI is not manual Minecraft verification. Do not publish or call a JAR final until AV-Build succeeds and the remaining manual checks are clearly reported.

## Change log

### 2026-12-31 — First Origin 1.0.0 realignment pass

The associated implementation commit deactivates quest/boss/Oathbound runtime, custom enchantment-upgrade UI, and the Oathbound anvil path; aligns Leyline, Swirl, and Bastion behavior with the approved vanilla-progression direction; and corrects Oathvolley acquisition and version metadata. Legacy source files are retained unless explicitly stated otherwise.

### Build diagnosis — first CI attempt

The first Origin 1.0.0 build compiled Java and GameTest sources, but the headless server could not load datapacks because the legacy `arcanevault:magnet` and `arcanevault:wellspring_vessel` item IDs were no longer registered while old recipe JSON still referenced them. The follow-up fix restores registry compatibility only, removes the retired recipes and disables the old Trial Chamber pole loot injection. The Wellspring service remains inactive.

### Build diagnosis — second CI attempt

After restoring legacy item registry compatibility and removing the old item recipes, datapack loading succeeded. GameTests then exposed two obsolete Enchantment Upgrade tests that were still listed in the GameTest mod entrypoint after the custom upgrade system had been intentionally deactivated. The follow-up removes that obsolete entrypoint; the test source remains archived but is no longer executed as part of Origin.

### Verification result — 2026-12-31

- Origin source snapshot: `379e140a49a040d7979431af92517c6e1ab1fb5e`.
- AV-Build branch: `ci/origin-1.0.0`.
- AV-Build run: [#24 — Origin 1.0.0 Build + Server GameTests](https://github.com/Usuup/AV-Build/actions/runs/52904789674).
- Result: Build successful; all 109 required GameTests passed.
- Artifact: `ArcaneVault-Origin-1.0.0-24.zip`; JAR: `arcane-vault-1.0.0.jar`.
- JAR SHA-256: `ed953529c64d0706ca6db2bfef3db27d925b7972e16edd4333805c33237b61e4`.
- Artifact archive SHA-256: `ba61211f550876249c56c9dc69df26b92425cbf4b3f30e665a66eaa1a941f53f`.
- JAR inspection confirms version 1.0.0, no Talent Tree resource pack or advancement payload, and the expected Origin enchantment data.
- Manual Minecraft playtest remains pending; CI success does not replace it.


## Follow-up implementation — combat, equipment, and Leyline

Approved requirements from the owner on 2026-12-31:

- [x] Restrict Broadwork to chestplates only.
- [x] Set Broadwork's default key binding to V.
- [x] Keep Bastion as a standalone armor enchantment compatible with vanilla Protection; apply its additional reduction after vanilla mitigation and use the highest worn Bastion level for the prevented-damage recovery effect.
- [ ] Make Wellspring and Alveus automatically active whenever the player has at least one Leyline-enchanted item. No Wellspring Vessel, Talent unlock, advancement unlock, or separate progression gate.
- [x] Rework Parry to a right-click, press-once input that only works while the player holds a sword. Holding right-click must not repeatedly activate it.
- [x] Parry timing tolerance: a 0.5-second early/late window around enemy melee attacks, including a recent-hit recovery path for late presses.
- [x] Remove Parry Action Bar text feedback and use the owner's supplied particle.
- [ ] Restore the exact Parry sound asset from ArcaneVault-Unbound and map it through `assets/arcanevault/sounds.json`; the current Origin source has no audio asset or sound mapping.
- [x] Preserve the user's supplied particle art without redrawing or replacing it.
- [ ] Audit Broadwork, Bastion damage-pipeline behavior, Leyline, Wellspring/Alveus, and Parry GameTests and add regression coverage.

The two checked Broadwork changes are committed on branch `origin/parry-leyline-polish`. Remaining unchecked items are still pending; source edits do not count as complete until CI verification passes.


## Additional mining scope — 2026-12-31

- [x] Add/restore Smart Mine Selector (SMS) as a built-in mining system in Origin, without the removed Talent Tree dependency.
- [ ] Unify block-break duration/progress handling across Broadwork, Timber, Veinminer, Harvester, and SMS. SMS now uses vanilla per-block destroy-progress, but Timber/Veinminer/Harvester still use immediate chained processing and need the shared timed queue.
- [ ] Add GameTests for break-progress parity and interruption/cancel behavior across all five systems.

## Audit correction

- Wellspring XP multipliers are already derived from the highest carried Leyline level in `LeylineEnchantment` and applied by `LeylineXpAccounting`; no Wellspring Vessel or Talent unlock is required for those XP effects.
- Alveus repair is already available through `AlveusRepairService` when using a Leyline-enchanted eligible item at an anvil; no Alveus Talent unlock is checked. This behavior should be regression-tested rather than duplicated.
- Bastion remains a standalone armor enchantment (`bastion.json`) and is compatible with Protection. Its definition was present, but its enchanting-table, random-loot, and Penchant book-loot tags were missing; those acquisition tags are now restored. The runtime uses the highest worn Bastion level.
- Parry's right-click/timing/particle implementation and six-frame supplied particle sprite sheet are present. The exact Unbound sound asset is still absent from Origin and remains a release blocker until copied and mapped.
