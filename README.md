# ArcaneVault 2.8.1 — Stable Build/Test Mirror

An enchantment-focused Fabric mod for Minecraft Java Edition 26.3.

**Stable release: 2.8.1 (21 December 2026).** This public repository is the audited build/test mirror, not the development source. The latest mirrored source snapshot is `e2551ce4ea3e3009698e5c7fb423bd120f84829f`. Release implementation details and the authoritative design remain in the private `Usuup/ArcaneVault` repository.

ArcaneVault 2.0.0 is rebuilt from the `oathbound` gameplay foundation. This release line contains five implemented enchantments and their gameplay systems. The legacy Gacha Repair system, custom Talent screens, inventory buttons, and GUI demo catalogue are not part of this branch.

## Oathstrike 2.8.1 hotfix

- Strike mastery: 250 hostile kills while Strike is unlocked.
- Lunge mastery: 1,000 cumulative blocks.
- Other mastery targets are unchanged.
- Oathstrike node hover tooltips and the weapon tooltip show numeric progress only.
- Lunge is followed by Whirlwind after 0.1 seconds. Whirlwind hits can trigger Strike; Thorns cannot.
- Whirlwind inherits 50% of enchantment bonus damage, Fire Aspect duration, and Knockback.

## Enchantments

| Enchantment | Core effect | Main acquisition routes |
|---|---|---|
| **Quarry** | Efficiency-dependent mining progression. Successful block breaks add hardness-based points; stacks decay and increase the Efficiency contribution. | Enchanting Table, random loot, Penchant Common |
| **Thermal Glide** | Applies a vertical lift impulse while gliding near configured heat sources. | Nether Bridge chest loot (45%), Penchant Unique |
| **Tailwind** | Adds a horizontal glide impulse when the player is moving in a direction aligned with their look direction. | Trial Chambers reward/reward_unique/reward_ominous chest loot (50%), Wandering Trader (50%), Penchant Unique |
| **Preservation** | Shield-only. Holding the shield grants Speed; a successful block grants matching Resistance and Absorption effects. | Penchant Common; direct Shield enchanting without a physical book |
| **Leyline** | Equipment-wide XP accounting and Leyline XP Bank capacity. Active Repair belongs exclusively to the Alveus Talent. Supported items are controlled by the `leyline_supported` tag. | Ancient City chest loot (15%), Penchant Unique |

## Talent

### Wellspring — Passive / Resource

Wellspring has three Advancement nodes. Each level requires XP stored in a Wellspring Vessel; unlocking consumes the required stored XP but keeps the Vessel.

| Talent level | Stored XP required |
|---|---:|
| Wellspring I | 1,500 XP |
| Wellspring II | 3,000 XP |
| Wellspring III | 5,500 XP |

- Craft a **Wellspring Vessel** in a Crafting Table using the shaped recipe `IDI / IAI / IWI` (I = Iron Ingot, D = Diamond, A = vanilla Experience Bottle, W = Water Bucket).
- Craft a vanilla **Experience Bottle** by holding a Glass Bottle and sneaking + right-clicking an Anvil. The transaction consumes 7 raw XP points and one Glass Bottle.
- XP awarded to the player is automatically added to the first Wellspring Vessel found in the player's inventory. The Vessel must be directly in an inventory slot; a Vessel stored in a Chest does not collect XP.
- Right-click directly on Wellspring I, II, or III in the vanilla Advancement screen (`L`). The client checks for a Wellspring Vessel in the player's inventory and sends the requested node ID. The server independently validates Vessel presence, the next required level, and stored XP before consuming XP and awarding the Advancement. Stored progress resets to zero after each unlock; the Vessel itself is not consumed.
- The Vessel is non-stackable and can be manually dropped or moved between inventory slots and containers, including Chests. It remains a plain item and cannot be launched like a vanilla Experience Bottle. Dropping it preserves its stored XP and Wellspring progress.
- Unlocked Wellspring effects are tied to the player's Advancement progress and remain active even when the Vessel is not held or carried.

### Talent Tree — approved direction

These decisions are approved and should be treated as the current design baseline:

- Use the **latest version's Talent descriptions and information**.
- Restore the **End Gateway background/texture from the older version**. Do not redesign it as part of the Talent Tree work.
- Keep the **latest version's unlock interaction** as the primary system. Left-click selects a node; right-click requests unlocking according to the latest implementation and its validation rules.
- Keep the latest Alveus, Leyline Repair responsibility split, and Penchant integration direction. Alveus continues to use its own right-click Advancement payload.
- Restore the older Wellspring Vessel behavior: it can be manually dropped or moved, while stored XP/progress remains attached to the item.
- Defer special compatibility for Paginated Advancements for now; use the latest version's approach.
- Make Talent node placement **stable and deterministic**. Branch/category order and node coordinates must not shift between screen openings, game restarts, or sessions. Do not rely on unstable registration/iteration order or random placement. Audit the actual layout mechanism before assuming the latest tree is random.
- Apply **Reveal All**: every Talent node is visible from the start so players can inspect the full progression tree. Visibility must not grant unlocks. Locked nodes remain locked until their XP cost and prerequisites are met; eligible nodes can be unlocked through the latest interaction; unlocked nodes display as unlocked.
- Keep the older unlock interaction concept only as a possible future QoL idea. Do not replace the latest unlock system with it now.
- Talent Tree layout/order and Reveal All were implemented and reviewed before Alveus work resumed; both milestones are now recorded as stable baselines. Future Talent Tree changes must preserve their verified behavior and be regression-tested.

**Verification status (12/12/2026):** Reveal All visibility is implemented, the release-profile JAR build and packaged-resource/profile checks passed in [AV-Build workflow #232](https://github.com/Usuup/AV-Build/actions/runs/48978110232), and the user confirmed in-game that the full Talent Tree nodes are visible while still locked. This confirms the Talent visibility behavior only; unlock interactions, vanilla-tab regression, dedicated-server startup, and multiplayer remain separate checks.

### Alveus — Active Repair Talent

Alveus is a single-level Talent and the **only Active Repair implementation**. It repairs a damaged Main Hand item carrying Leyline by consuming XP from the Leyline Bank. Unbreaking is not required. Unlocking Wellspring I or higher and carrying at least one Leyline-enchanted item are prerequisites for activation.

- Activate with **Shift + Right Click** near a vanilla Anvil (normal, Chipped, or Damaged) and within vanilla interaction range.
- A completed tap performs exactly one repair pulse (1 Leyline Bank XP) and must never start or leave Channeling active.
- Channeling starts only after the same Right Click has remained continuously held for 0.5 seconds. It consumes 1 Bank XP every 0.1 seconds and must stop immediately when the physical input is released or any activation condition ceases.
- Repair efficiency is based on the player's Leyline-enchanted item count, capped at five; details and validation rules are in the [Alveus & Leyline design document](docs/ALVEUS_LEYLINE_DESIGN.md).
- Optional Penchant synergy: for each absorbed XP Orb, award +2 progress to every levelable Penchant enchantment on each equipped item in Main Hand, Off Hand, Head, Chest, Legs, and Feet. This is once per orb regardless of orb XP value, is not multiplied by Wellspring bonuses, and safely skips when Penchant is absent.
- Leyline itself only accounts for XP and stores the bank; it no longer owns Active Repair.

**Stable verification (2026-12-12):** The user confirmed that Alveus works in Minecraft after the hold-state correction. The release build, packaged-resource/profile checks, and all 45 required GameTests passed in AV-Build workflows [#251](https://github.com/Usuup/AV-Build/actions/runs/48983096345) and [#104](https://github.com/Usuup/AV-Build/actions/runs/48983096376). The final JAR was independently inspected. Optional Penchant runtime behavior has not been separately confirmed.

### Release balance

- Tailwind uses a 50% book chance in Trial Chambers reward, reward_unique, and reward_ominous tables. Thermal Glide uses a 45% book chance in Nether Bridge chests.
- Each newly created Wandering Trader has a 50% chance to receive one Tailwind enchanted-book offer.
- The Wandering Trader offer costs 24 emeralds and has one stock.
- No custom Librarian offer is registered. Preservation is Penchant Common for direct Shield enchanting and is not in the Uncommon/Librarian pool. Quarry remains Common; Thermal Glide, Tailwind, and Leyline remain Unique.
- The `test-100` profile is for automated testing only and is uploaded as a separately named artifact. It must never be distributed as the release JAR.

## Compatibility

| Component | Version |
|---|---|
| Minecraft Java Edition | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.167.0+26.3 |
| Optional Penchant | 0.6.2+mc26.3 |

Penchant is an optional companion mod. It is not bundled with ArcaneVault and is not a Java compile-time dependency for the main mod. When present, the Alveus/Leyline integration grants +2 progress per absorbed XP Orb to every levelable Penchant enchantment on each of the six equipment slots; it is not random and is not multiplied by Wellspring bonuses. See the design document.

## Build and verification

Run the resource validator and build with Java 25:

```bash
python3 tools/configure_profile.py --profile release
python3 tools/validate_resources.py --root src/main/resources --loot-profile release
./gradlew --no-daemon clean assemble
```

The release workflow separately builds and labels `release` and `test-100` artifacts. The GameTest workflow runs only against the `release` profile. Automated validation, JAR assembly, GameTests, manual in-world testing, and multiplayer testing are separate verification states.


### Final regression review

Before treating a release candidate as ready, perform a focused regression review against the most recent previously successful, known-good ArcaneVault version:

1. Run the release build, resource validation, and the applicable automated GameTests. Confirm the resulting JAR contains the expected release profile, mod metadata, enchantments, configuration/resources, and data files.
2. Compare the current source and resource changes with the known-good baseline. Review changed code paths and data files for regressions; do not rely on a successful build alone.
3. Test and audit all non-legacy-GUI functionality for crashes, functional bugs, visual defects, and unusual or inconsistent behavior. Existing non-GUI files and features remain in scope; only legacy GUI-related files/screens and their old prototypes are excluded from this review.
4. Reuse existing successful test evidence for unchanged behavior where it remains applicable. Re-test changed or affected behavior, and investigate any suspicious differences rather than repeating every previously safe test without cause.
5. Open Minecraft for manual verification only when a behavior cannot be established reliably through source review, resource/JAR inspection, automated validation, or GameTests. Record any remaining unverified behavior explicitly.

A passing build or GameTest suite is not, by itself, proof of manual in-world or multiplayer behavior. Keep those verification states distinct and do not claim them as completed unless they were actually performed.

## Repository role

- `Usuup/ArcaneVault` is the private source of truth and development repository.
- `Usuup/AV-Build` is a public build/test mirror only. It receives an audited snapshot of the source commit and only the files required for approved build and test workflows.

## Rights

ArcaneVault is distributed under **All Rights Reserved**. No permission is granted to redistribute, modify, sublicense, or create derivative works except where the copyright holder gives separate written permission. Third-party dependencies remain subject to their own licenses.


## ArcaneVault 2.9.0

The 2.9.0 source snapshot adds three vanilla-style enchantments and one Skill/Utility Talent:

- **Glowcap I**: toggleable helmet light at block-light levels 0–7, emitting level 14 and consuming one Leyline XP per 120 seconds of active darkness.
- **Echolocator I**: a 30-block 3D radar with hostile, neutral, passive, and player contacts, including two-block same-type clustering.
- **Bastion I**: halves post-mitigation incoming damage above 5 HP and heals half of the prevented damage, rounded up.
- **Magnetism**: a single-level Talent unlocked by right-clicking its node while carrying a Magnet. Item pickup and XP-orb attraction ranges extend by 1.5 blocks; hand-dropped player items are excluded.

Crimson Pole and Azure Pole are Trial Chambers container drops (30% each in release); the `test-100` profile guarantees both drops for testing and is never the release profile. Crystals are not loot drops: each Pole is crafted vertically from its matching Crystal with Iron Ingots above and below. The Magnet is crafted from one Crimson Pole and one Azure Pole, and is not consumed by the Talent unlock.
