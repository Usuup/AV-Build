# Enchantment Upgrade System — Design & Decision Record

**Project:** ArcaneVault  
**Target branch:** `develop/3.0.0`  
**Related plan:** [NEXT_UPDATE_3.1.0-A1_PLAN.md](NEXT_UPDATE_3.1.0-A1_PLAN.md), section 6  
**Status:** Approved design baseline; recipe catalogue, UI, material definitions, and implementation follow-up remain in progress.  
**Scope:** Documentation only. This record does not authorize implementation or changes to the existing transaction core.

This document consolidates the owner's decisions and delegated design choices for the Enchantment Upgrade System. It is the current design reference for this system. Where older notes conflict with this document, the newer owner-approved direction here takes precedence for Enchantment Upgrade only. Existing enchantment effects, loot rarity, and unrelated progression systems are not silently changed by the upgrade-rarity labels below.

---

## 1. System goal and reusable recipe template

The system must use **one reusable recipe/transaction template for every enchantment**. Do not create a separate upgrade engine, screen, or hardcoded transaction for each enchantment.

The template is generic; its requirements are data-driven. When the player selects an enchantment and target level, the registry supplies the exact requirements for that combination.

### 1.1 Transaction inputs

1. Target equipment, with the selected enchantment already applied.
2. Equipment material, resolved from the equipment family.
3. Upgrade Tile, selected by the enchantment's custom rarity.
4. Enchantment material, resolved from the selected enchantment and target level.
5. One selected XP source: Player XP **or** Leyline XP.

The Upgrade Tile is the rarity-specific form of the generic Upgrade Item described by the A1 prototype; it is not an additional sixth ingredient.

### 1.2 One-level atomic transaction

- Upgrade exactly one selected enchantment by exactly one level per transaction.
- Never upgrade all enchantments on the equipment automatically.
- The selected enchantment must already exist on the target item.
- Validate item compatibility, current and next level, rarity, all material requirements, chosen XP source, sufficient XP, and server-side transaction state before consuming anything.
- If any check fails, consume nothing and deduct no XP.
- Preserve every unrelated enchantment, item component, durability value, custom data field, and item identity.
- The server is authoritative. The UI only displays registry requirements and submits a selection; it does not own transaction rules.
- A new enchantment should be supported by registry data, not a new upgrade engine.

### 1.3 Generic registry record

The registry must be able to describe, at minimum:

- Enchantment ID.
- Equipment family / compatible target item family.
- Current level and target level.
- Upgrade rarity and corresponding Upgrade Tile.
- Equipment material and quantity.
- Enchantment material and quantity.
- Upgrade Tile quantity.
- Player XP cost.
- Leyline XP cost.
- Whether the enchantment/level is eligible for upgrading.

The UI and transaction preview must read the same authoritative registry entry. No recipe values should be duplicated in GUI code.

---

## 2. XP payment — Hybrid Choice

The player chooses **one** XP source for each transaction:

- **Player XP:** uses the normal Minecraft player XP pool.
- **Leyline XP:** uses the player's Leyline XP Bank.

Both source costs may be configured for a recipe, but the player pays only the source they selected. The system must not combine the two sources and must not require both.

- If the selected source is insufficient, reject the transaction atomically.
- Do not silently switch to the other XP source.
- Display the selected source and its exact cost before confirmation.
- The A1 prototype currently represents Player XP cost in **XP levels**, not raw XP points. Keep that unit explicit in the registry/UI until a later approved change; do not label levels as raw XP points.
- Leyline XP is measured in Leyline Bank XP, separate from vanilla Player XP.

---

## 3. Upgrade rarity and Upgrade Tiles

The upgrade system uses its own custom rarity classification. It is not a direct copy of vanilla enchantment rarity, and it does not automatically alter loot rarity or the enchantment's existing gameplay behavior.

Rarity tiers:

1. Common
2. Uncommon
3. Rare
4. Epic
5. Legendary
6. Mythic
7. Unique
8. Cursed

Rules:

- Every vanilla and ArcaneVault enchantment must appear in the catalogue and receive one upgrade rarity.
- Not every enchantment is necessarily upgradeable.
- There is one logical Upgrade Tile type per rarity.
- The number of Tiles required can increase with the target level.
- Upgrade Tiles are obtained **only from UnboundDungeon**.
- Tile item names are not finalized. Names such as "Common Tile" or "Rare Tile" are working labels only; do not treat them as final registry IDs or display names.
- The current asset inventory lists `tile000.png` through `tile006.png` (seven files), while the design has eight rarity categories. Inspect the actual PNGs and intended tile layout before assigning assets. Do not silently drop a rarity or assume an image can be reused.
- Tile assets must be inspected for dimensions, transparency, and visual differences before item/resource registration or GUI implementation.

---

## 4. Rarity cost progression

Use the approved progressive rarity index:

| Rarity | Base index |
|---|---:|
| Common | 1 |
| Uncommon | 2 |
| Rare | 3 |
| Epic | 5 |
| Legendary | 8 |
| Mythic | 12 |
| Unique | 16 |
| Cursed | Not upgradeable |

The level progression multiplier is based on the **target level**:

| Target level | Multiplier |
|---|---:|
| II | ×1 |
| III | ×2 |
| IV | ×3 |
| V | ×5 |
| VI | ×8 |
| VII | ×12 |
| VIII and above | Continue progressive growth; registry remains authoritative |

The base index and level multiplier form the balancing index:

`CostIndex = RarityBase × TargetLevelMultiplier`

This index is a balancing input, not automatically a literal item count. The registry converts it into the actual Tile quantity, equipment-material quantity, enchantment-material quantity, Player XP level cost, and Leyline XP cost. Keep each cost channel independently configurable. Do not hardcode the formula into the transaction core.

---

## 5. Equipment material resolver

Use the owner's exact equipment-to-material mapping:

| Equipment family / item | Required equipment material |
|---|---|
| Wooden equipment | Planks |
| Iron equipment | Iron Ingot |
| Chainmail armor | Chain |
| Copper equipment | Copper Ingot |
| Gold equipment | Gold Ingot |
| Diamond equipment | Diamond |
| Netherite equipment | Diamond |
| Leather armor | Leather |
| Turtle Shell | Scute |
| Bow / Crossbow | Iron Ingot |
| Mace | Breeze Rod |
| Trident | Trident |

Important clarifications:

- Netherite equipment deliberately uses **Diamond**, not Netherite Ingot.
- Chainmail deliberately uses **Chain**, not Iron Ingot.
- Bow and Crossbow deliberately use **Iron Ingot**, not String.
- Mace uses Breeze Rod.
- Trident uses a Trident as its equipment material.
- Do not add mappings for unrelated equipment families without a need and an approved design update.
- The equipment resolver must reject unsupported equipment rather than guessing a substitute.

---

## 6. Enchantment material catalogue — Hybrid model

Use a hybrid catalogue combining:

1. **Universal material** — used by multiple enchantments across different equipment families.
2. **Family material** — used by a group of enchantments with a shared theme or mechanic.
3. **Individual material** — reserved for an enchantment when its identity or progression justifies a dedicated material.

Do not force every enchantment to have a unique ingredient, and do not make every enchantment use one universal ingredient. Choose the smallest coherent set that gives materials a clear gameplay purpose.

### 6.1 Existing assets and decisions

- **Azure Ingot:** already has a Magnetism-related purpose. Do not directly repurpose it as the universal upgrade material.
- **Refined Azure Ingot:** approved as a candidate universal material, produced by processing Azure Ingot. Its exact processing recipe and final balance still need to be recorded in the material catalogue.
- **Crimson Ingot:** its role is not finalized. Do not assign arbitrary enchantments to it.
- **Karsha Coin:** an asset exists, but its role in Enchantment Upgrade is not finalized. Do not assume it is a generic currency or ingredient.
- **Azure Crystal / Crimson Crystal and their ores:** must have distinct, intentional functions. Do not assign them to enchantments arbitrarily.
- No generic "rare material" catch-all category should be invented. Special materials should exist only when a specific enchantment or progression system needs them.

### 6.2 Ore generation direction

- Azure Crystal Ore and Crimson Crystal Ore generate in the **Overworld only**.
- Their generation may occur across the normal world height range; do not constrain them to one narrow height band by default.
- The owner's condition is that ore placement should be exposed and adjacent to other ores. Preserve this requirement for the worldgen design; clarify and technically validate the intended meaning of exposure/ore adjacency before implementing a placement feature.
- Do not add these ores to the Nether or End.

### 6.3 Dungeon source

- Upgrade Tiles are exclusive to UnboundDungeon.
- Dungeon loot should transition toward the finalized Enchantment Upgrade material catalogue after each material's purpose, source, and drop weight have been decided.
- Do not finalize Dungeon drop weights while the material catalogue is still incomplete.

---

## 7. Enchantment catalogue and upgrade eligibility

All vanilla and ArcaneVault enchantments must be represented in the catalogue. The rarity below is the **Enchantment Upgrade rarity**.

### 7.1 Vanilla enchantments — Java 26.3

| Rarity | Enchantments |
|---|---|
| Common | Efficiency, Power, Protection, Sharpness, Unbreaking |
| Uncommon | Aqua Affinity, Bane of Arthropods, Blast Protection, Feather Falling, Fire Protection, Impaling, Knockback, Loyalty, Projectile Protection, Respiration, Smite |
| Rare | Depth Strider, Fire Aspect, Fortune, Frost Walker, Looting, Luck of the Sea, Lure, Piercing, Punch, Quick Charge, Sweeping Edge, Thorns, Lunge, Density |
| Epic | Breach, Channeling, Flame, Infinity, Mending, Multishot, Riptide, Silk Touch, Soul Speed, Swift Sneak |
| Legendary | Wind Burst |
| Cursed | Curse of Binding, Curse of Vanishing |
| Mythic | No vanilla entry currently assigned |
| Unique | No vanilla entry currently assigned |

Eligibility rules:

- A vanilla enchantment whose maximum level is I cannot be upgraded beyond its vanilla maximum.
- **Mending** is explicitly locked at Level I and cannot be upgraded, even though it remains in the catalogue. Its upgrade rarity is Epic.
- Cursed enchantments are catalogue entries but cannot be upgraded.
- Enchantments that are not compatible with the target equipment must be rejected.
- Do not remove unupgradeable enchantments from the catalogue; the UI should show their rarity and explain why no upgrade is available.

### 7.2 ArcaneVault enchantments

| Enchantment | Upgrade rarity | Compatible equipment | Upgrade status |
|---|---|---|---|
| Bastion | Legendary | All armor pieces | Upgradeable |
| Echolocator | Rare | Helmet | Upgradeable |
| Glowcap | Uncommon | Helmet | Upgradeable |
| Oathstrike | Legendary | Sword | Quest-only; locked |
| Oathvolley | Legendary | Crossbow | Quest-only; locked |
| Quarry | Rare | Mining tools | Upgradeable |
| Preservation | Rare | Shield | Upgradeable |
| Thermal Glide | Rare | Elytra | Upgradeable |
| Tailwind | Epic | Elytra | Upgradeable |
| Leyline | Unique | All items | Special unlimited-level rule; see section 8 |

Bastion applies to **all armor**, not only Chest Armor.

Any enchantment obtained through a quest is not upgradeable through this system. Oathstrike and Oathvolley are explicitly locked. Their presence in the catalogue does not make them eligible.

The rarity labels in this table are for Enchantment Upgrade. They do not, by themselves, rewrite existing loot tables, trader pools, or other rarity classifications.

---

## 8. Leyline — Enchantment and Talent are separate

Leyline exists as **both an Enchantment and a Talent**. They are not mutually exclusive and neither replaces the other.

### 8.1 Leyline Enchantment

- Universal: can be applied to all items.
- The old fixed maximum of **Level 32 is removed**.
- Do not introduce another arbitrary fixed maximum.
- Its effective usage/level constraint follows the number of Leyline-enchanted items in the player's inventory.
- Reuse the existing Leyline item-count multiplier/progression calculation; do not invent a separate linear formula or duplicate a new cap formula.
- The current Leyline system already uses an item-count-based doubling progression for its bank capacity (1 item: 2,000; 2: 4,000; 3: 8,000; 4: 16,000; 5 or more: 32,000). This is the existing progression reference, not a statement that the bank-capacity numbers are themselves enchantment levels. The implementation must reuse the established multiplier logic for the Leyline constraint and keep the distinction between bank capacity and enchantment level clear.

### 8.2 Leyline Talent

- A separate Talent, **Level I only**.
- Unlock cost: **1,000 Player XP**.
- Its effect increases the relevant loot-table chance to **55%**.
- The exact loot table affected by this 55% bonus must be identified from the existing feature context before implementation; do not guess or apply the bonus to every loot table.
- Unlocking the Talent does not remove, replace, or alter the Leyline Enchantment.

---

## 9. UI and assets

- The Upgrade UI is one reusable screen for every enchantment.
- It must let the player select the target item/enchantment and the XP source, then show the exact registry-derived requirements for the next one-level upgrade.
- It must show rarity and the matching Upgrade Tile.
- It must clearly distinguish Player XP levels from Leyline Bank XP.
- The UI must not calculate or authorize the transaction independently. Server-side registry validation remains authoritative.
- Use the owner-authored `tile000.png`–`tile006.png` assets only after inspecting the actual files and confirming their roles.
- Existing asset inventory under `NextUpdate3.1.0-A1/`:
  - `azure_crystal.png`
  - `azure_crystal_ore.png`
  - `azure_ingot.png`
  - `crimson_crystal.png`
  - `crimson_crystal_ore.png`
  - `crimson_ingot.png`
  - `deepslate_azure_crystal_ore.png`
  - `deepslate_crimson_crystal_ore.png`
  - `karsha_coin.png`
  - `tile000.png` through `tile006.png`
- Asset filenames do not establish item IDs, recipe roles, or final display names.

---

## 10. Existing prototype and implementation boundary

The A1 source already contains the reusable transaction foundation:

- `EnchantmentUpgradeService` with a server-authoritative transaction path.
- A recipe registry keyed by enchantment and current level, with equipment-family filtering and preview getters.
- Equipment material resolution.
- Four input slots: target equipment, generic Upgrade Item, equipment material, and enchantment material.
- Validation of all four slots and XP before mutation.
- Exactly one level upgraded per transaction.
- Preservation of unrelated enchantments and item components.
- Atomic rejection for insufficient XP.
- GameTests for successful one-level upgrade, preservation, material consumption, and insufficient-XP rejection.
- The prototype currently charges Player XP in levels.
- The recipe registry has no default real recipes; no material costs were invented.

The rarity-specific Upgrade Tile is the data-driven form of the generic Upgrade Item input. The UI and actual recipe catalogue still need to be aligned with the final material and tile data.

**Do not claim the system is complete:** the actual recipe catalogue, final costs, item/resource definitions, Upgrade UI, and dungeon material loot integration remain outstanding.

---

## 11. Remaining design/implementation checklist

- [ ] Inspect all owner-authored PNGs, including dimensions, transparency, and tile identities.
- [ ] Resolve the eight logical rarity tiles against the seven currently listed tile PNGs.
- [ ] Finalize the Refined Azure Ingot processing recipe and material role.
- [ ] Assign a deliberate role to Crimson Ingot and the Azure/Crimson crystal materials.
- [ ] Decide whether and where Karsha Coin participates; do not force it into the system.
- [ ] Build the complete enchantment-to-material registry using the hybrid catalogue.
- [ ] Convert the approved rarity/level progression index into actual per-recipe quantities for equipment materials, enchantment materials, and Upgrade Tiles.
- [ ] Populate separate Player XP-level and Leyline Bank XP costs.
- [ ] Reuse the established Leyline item-count multiplier calculation and verify its interaction with the unlimited-level rule.
- [ ] Identify the exact loot table affected by the Leyline Talent's 55% chance.
- [ ] Confirm ore exposure/adjacency semantics and validate Overworld-only worldgen.
- [ ] Design the reusable Upgrade UI and acceptance criteria.
- [ ] Add Dungeon material drops only after the material catalogue and weights are approved.
- [ ] Add regression GameTests for every transaction path, including both XP sources, all material slots, unsupported/locked enchantments, compatibility, and failed atomic transactions.
- [ ] Perform client/manual verification separately from CI/GameTests.

---

## 12. Non-goals and safeguards

- No separate upgrade engine per enchantment.
- No automatic upgrade of every enchantment on one item.
- No payment using both XP sources in one transaction.
- No consumption on failed validation.
- No upgrade of quest-only enchantments.
- No upgrade of Cursed enchantments.
- No arbitrary fixed Leyline Level 32 cap.
- No arbitrary assignment of Crimson, Karsha, or crystal materials.
- No Upgrade Tile source outside UnboundDungeon.
- No changes to existing enchantment effects, loot rarity, or unrelated systems merely because an upgrade rarity is assigned.
