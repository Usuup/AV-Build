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

## Repository role

- `Usuup/ArcaneVault` is the private source of truth and development repository.
- `Usuup/AV-Build` is a public build/test mirror only. It receives an audited snapshot of the source commit and only the files required for approved build and test workflows.

## Rights

ArcaneVault is distributed under **All Rights Reserved**. No permission is granted to redistribute, modify, sublicense, or create derivative works except where the copyright holder gives separate written permission. Third-party dependencies remain subject to their own licenses.
