# ArcaneVault 2.0.0

An enchantment-focused Fabric mod for Minecraft Java Edition 26.3.

ArcaneVault 2.0.0 is rebuilt from the `oathbound` gameplay foundation. This release line contains five implemented enchantments and their gameplay systems. The legacy Gacha Repair system, custom Talent screens, inventory buttons, and GUI demo catalogue are not part of this branch.

## Enchantments

| Enchantment | Core effect | Main acquisition routes |
|---|---|---|
| **Quarry** | Efficiency-dependent mining progression. Successful block breaks add hardness-based points; stacks decay and increase the Efficiency contribution. | Enchanting Table, random loot, Penchant Common |
| **Thermal Glide** | Applies a vertical lift impulse while gliding near configured heat sources. | Nether Bridge chest loot (5%), Penchant Unique |
| **Tailwind** | Adds a horizontal glide impulse when the player is moving in a direction aligned with their look direction. | Trial Chambers rare reward chest loot (5%), Wandering Trader (7%), Penchant Unique |
| **Preservation** | Shield-only. Holding the shield grants Speed; a successful block grants matching Resistance and Absorption effects. | Penchant Uncommon (natural Librarian pool) |
| **Leyline** | Equipment-wide XP accounting and bank capacity, plus Active Repair using stored XP. Supported items are controlled by the `leyline_supported` tag. | Ancient City chest loot (15%), Penchant Unique |

## Talent

### Talent tree visual

- The `arcanevault:talent_tree` Advancement tab renders the built-in animated End Gateway pipeline instead of tiling its static background PNG.
- Vanilla Advancement tabs and other modded tabs retain their normal background rendering.
- The portal effect is drawn inside a nested scissor region. Paginated Advancements uses its live viewport dimensions so the effect remains clipped when its larger window is resized.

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
- Left-click a Wellspring node in the vanilla Advancement screen to select it. Then open the player Inventory and right-click the Wellspring Vessel to request that selected level's unlock. The server validates the selected Advancement ID, stored XP, and strict I → II → III progression; one activation unlocks only one selected level. Stored progress resets to zero after each successful unlock; the Vessel itself is not consumed.
- The Vessel is non-stackable and can be manually dropped with the normal drop control (Q). A dropped Vessel retains its stored XP and Wellspring level data; it is not throwable and cannot be launched like a vanilla Experience Bottle. It can also be moved between inventory slots and containers, including Chests, and another player can take it.
- Unlocked Wellspring effects are tied to the player's Advancement progress and remain active even when the Vessel is not held or carried.

| Wellspring level | Player XP award | Leyline Orb accounting |
|---|---:|---:|
| I | ×2 | ×3 |
| II | ×3 | ×5 |
| III | ×4 | ×7 |

The Wellspring Vessel tooltip explains the selection-and-activation flow. Its crafting recipe is unlocked in the Recipe Book when the player obtains an Iron Ingot.

See [Wellspring manual testing record](WELLSPRING_TESTING.md) for the user-confirmed in-game verification and outstanding input/compatibility follow-ups.

### Release balance

- Tailwind and Thermal Glide chest additions each use a 5% book chance (19 empty weight : 1 book weight).
- Each newly created Wandering Trader has a 7% chance to receive one Tailwind enchanted-book offer.
- The Wandering Trader offer costs 24 emeralds and has one stock.
- No custom Librarian offer is registered. Preservation is classified as Penchant Uncommon, the category Penchant uses for natural Librarian purchases. Quarry remains Common; Thermal Glide, Tailwind, and Leyline remain Unique and are not added to the Librarian pool.
- The `test-100` profile is for automated testing only and is uploaded as a separately named artifact. It must never be distributed as the release JAR.

## Compatibility

| Component | Version |
|---|---|
| Minecraft Java Edition | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.167.0+26.3 |
| Optional Penchant | 0.6.2+mc26.3 |

Penchant is an optional companion mod. It is not bundled with ArcaneVault and is not a Java compile-time dependency for the main mod.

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
