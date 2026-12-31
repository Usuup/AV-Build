# ArcaneVault-Origin 1.0.0

ArcaneVault-Origin is a standalone Fabric mod for Minecraft Java Edition 26.3. It focuses on enchantments and lightweight mechanics that fit **vanilla Minecraft progression**.

## Origin scope

Origin has no active custom Quest system, boss or miniboss encounters, Talent/SubTalent tree, Oathbound progression, UnboundDungeon, Riftvault, or custom enchantment-upgrade menu. Enchantments are acquired and advanced through vanilla enchanting, generated loot, enchanted books, and vanilla anvil combination.

Legacy source for retired systems may remain in the repository as archive/reference material. Legacy item IDs needed to load existing saves may stay registered, but their old services and acquisition routes are disabled.

## Enchantments

| Enchantment | Core behavior |
|---|---|
| Bastion | Reduces incoming damage and restores a portion of prevented damage; the highest level across worn armor is used consistently. |
| Broadwork | Armor enchantment that enables expanded-area mining while worn. |
| Echolocator | Reveals nearby entities through its HUD. |
| Glowcap | Toggleable helmet utility enchantment. |
| Iaido | Sword Lunge technique. |
| Leyline I | Equipment XP accounting and a personal Leyline XP Bank; capacity scales with the number of Leyline-enchanted inventory items. |
| Magnetism | Armor enchantment that attracts nearby items and XP orbs. |
| Oathvolley | Crossbow volley enchantment; available through vanilla enchanting and random loot. |
| Preservation | Shield-focused defensive enchantment. |
| Quarry | Mining progression based on block hardness and Efficiency. |
| Samsara | Armor enchantment that grants its recovery mechanic. |
| Strike | Sword critical technique. |
| Swirl | Sword Whirlwind combo; no Leyline XP activation cost. |
| Tailwind | Elytra glide movement enchantment. |
| Thermal Glide | Elytra lift near configured heat sources. |

## Built-in mechanics

- **Parry** — built-in timed defense; it does not require Oathstrike and has no counterattack mechanic.
- **Timber** — connected-tree harvesting with an appropriate tool.
- **Veinminer** — connected-ore mining with an appropriate tool.
- **Harvester** — crop harvesting and replanting with an appropriate tool.
- **Photosynthesis** — passive sunlight-based equipment repair and crop-growth support.
- **Alveus repair** — Shift + right-click a vanilla Anvil while holding a damaged Leyline-enchanted item; repair consumes Leyline Bank XP. The old Wellspring Vessel ID remains registered only for old-world compatibility; its progression service and crafting recipe are disabled.
- **Ground Item Clumps** — reduces excessive item-entity clutter.

## Compatibility

| Component | Version |
|---|---|
| Minecraft Java Edition | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.167.0+26.3 |

Penchant is optional. It is not bundled and is not required for the core mod.

## Build and verification

Source of truth: `Usuup/ArcaneVault-Origin`. Build/test mirror: `Usuup/AV-Build`. Builds must run through AV-Build; no workflow is maintained in this source repository.

Build, GameTests, packaged-JAR inspection, and manual Minecraft playtesting are separate verification states. A successful CI run does not establish that a feature has been manually playtested.

## Task record

See [Origin 1.0.0 scope, audit, and implementation task](docs/ORIGIN_1.0.0_TASK.md) for the authoritative scope, audit findings, checklist, and verification status.

## Rights

ArcaneVault is distributed under **All Rights Reserved**. No permission is granted to redistribute, modify, sublicense, or create derivative works except where the copyright holder gives separate written permission. Third-party dependencies remain subject to their own licenses.
