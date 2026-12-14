# ArcaneVault 2.0.0

An enchantment and Talent progression Fabric mod for Minecraft Java Edition 26.3.

ArcaneVault 2.0.0 uses the vanilla Advancement screen as its Talent Tree. The public mirror contains only audited runtime source, release resources, and the release build workflow. GameTests, test sources, and private QA notes remain in the source repository.

## Enchantments

| Enchantment | Core effect | Main acquisition routes |
|---|---|---|
| **Quarry** | Efficiency-dependent mining progression. Successful block breaks add hardness-based points; stacks decay and increase the Efficiency contribution. | Enchanting Table, random loot, Penchant Common |
| **Thermal Glide** | Applies a vertical lift impulse while gliding near configured heat sources. | Nether Bridge chest loot, Penchant Unique |
| **Tailwind** | Adds a horizontal glide impulse when the player is moving in a direction aligned with their look direction. | Trial Chambers rare reward chest loot, Wandering Trader, Penchant Unique |
| **Preservation** | Shield-only. Holding the shield grants Speed; a successful block grants matching Resistance and Absorption effects. | Penchant Uncommon |
| **Leyline** | Equipment-wide XP accounting and Leyline Bank capacity. Leyline does not perform Active Repair. | Ancient City chest loot, Penchant Unique |
| **Oathstrike** | Sword combat enchantment. Levels I–V are implemented; Level X remains the ceiling. Level is stored on the item and Oathstrike is excluded from Penchant's menu and progression. | Intended forging flow is pending; `/enchant` is a development-only test shortcut |

## Talent Tree

The vanilla Advancement screen contains three main branches: **Passive**, **Skill**, and **Ability**. Subcategories are path markers; individual Talent nodes are unlocked by right-clicking the selected node after meeting its requirements.

### Wellspring — Passive / Resource

Wellspring has three Advancement nodes. Each level requires XP stored in a Wellspring Vessel; unlocking consumes the required stored XP but keeps the Vessel.

| Talent level | Stored XP required | Player XP | Leyline XP |
|---|---:|---:|---:|
| Wellspring I | 1,500 XP | 2x | 3x |
| Wellspring II | 3,000 XP | 3x | 5x |
| Wellspring III | 5,500 XP | 4x | 7x |

- Craft a **Wellspring Vessel** in a Crafting Table using the shaped recipe `IDI / IAI / IWI` (I = Iron Ingot, D = Diamond, A = vanilla Experience Bottle, W = Water Bucket).
- Craft a vanilla **Experience Bottle** by holding a Glass Bottle and sneaking + right-clicking an Anvil. The transaction consumes 7 raw XP points and one Glass Bottle.
- XP awarded to the player is automatically added to the first Wellspring Vessel found in the player's inventory. The Vessel must be directly in an inventory slot; a Vessel stored in a Chest does not collect XP.
- Right-click a Wellspring node in the vanilla Advancement screen to unlock it when its stored XP requirement is met. The required XP is consumed; the Vessel itself is not.
- After Wellspring III, the same Vessel continues storing XP for the Alveus unlock cost.
- The Vessel is non-stackable and can be manually dropped or moved between inventory slots and containers, including Chests. It remains a plain item and cannot be launched like a vanilla Experience Bottle. Dropping it preserves its stored XP and Wellspring progress.
- Unlocked Wellspring effects are tied to the player's Advancement progress and remain active even when the Vessel is not held or carried.

### Alveus — Skill / Utility

**Alveus** is a single-level Active Repair Talent. Unlock it by right-clicking its Advancement node while a Wellspring Vessel is in your inventory and contains at least **3,000 XP**. The cost is deducted from the Vessel's existing XP reserve; there is no separate Alveus currency.

To use Alveus:

- Unlock **Wellspring I or higher**.
- Have at least one Leyline-enchanted item in your inventory.
- Hold a damaged Leyline-enchanted item in the **Main Hand**.
- Sneak + Right Click a normal, Chipped, or Damaged Anvil within interaction reach.
- **Unbreaking is not required.**
- A single tap consumes 1 Leyline Bank XP. Holding Right Click channels after 0.5 seconds and consumes 1 Bank XP every 0.1 seconds.
- Each Bank XP repairs `2 × (15 + N)` durability, where N is the number of Leyline-enchanted items counted for efficiency (maximum 5; armor and Elytra count).

Leyline is only the XP bank and equipment-count system. Alveus is the sole Active Repair implementation.

## Release balance

- Thermal Glide and Tailwind chest additions each use a 5% book chance (19 empty weight : 1 book weight).
- Each newly created Wandering Trader has a 7% chance to receive one Tailwind enchanted-book offer.
- The Wandering Trader offer costs 24 emeralds and has one stock.
- No custom Librarian offer is registered. Preservation is classified as Penchant Uncommon, the category Penchant uses for natural Librarian purchases. Quarry remains Common; Thermal Glide, Tailwind, and Leyline remain Unique and are not added to the Librarian pool.

## Compatibility

| Component | Version |
|---|---|
| Minecraft Java Edition | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.167.0+26.3 |
| Optional Penchant | 0.6.2+mc26.3 |

Penchant is an optional companion mod. It is not bundled with ArcaneVault and is not a Java compile-time dependency for the main mod. When Penchant is available at player login, eligible Penchant enchantments on all six equipment slots receive +5 progress per absorbed XP Orb. Oathstrike is explicitly excluded from Penchant's menu and use-based progression; its item level is managed by ArcaneVault.

## Build and verification

The public mirror runs only the release JAR build and package/resource validation with Java 25 / Gradle 9.8.1. GameTest source, workflows, reports, and QA artifacts remain in the private source repository. Build success does not replace manual in-world or multiplayer verification.

Private source snapshot used for this build: `af1af1a6d84ab14a905fb07a86cefb616053f92a`.

Snapshot note: this revision includes Oathstrike Levels I–V, Penchant menu/progression exclusion, Oathstrike localization, louder combat sound feedback, the Lunge timing-miss fix, and a corrected Text Component-aware resource validator. The forging acquisition flow and manual in-game verification remain pending.

## Repository role

- `Usuup/ArcaneVault` is the private source of truth for design, implementation, GameTests, and QA.
- `Usuup/AV-Build` is a public curated **build-only mirror**. It contains audited runtime source, release resources, and the release build workflow only; it excludes GameTests, test-only dependencies, internal design documents, private QA records, and unrelated development artifacts.
- `UPSTREAM_SOURCE_COMMIT` records the exact private source commit used for the runtime snapshot.

## Rights

ArcaneVault is distributed under **All Rights Reserved**. No permission is granted to redistribute, modify, sublicense, or create derivative works except where the copyright holder gives separate written permission. Third-party dependencies remain subject to their own licenses.
