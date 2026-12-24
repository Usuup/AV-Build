# ArcaneVault 2.9.0 — Stable Release

An enchantment-focused Fabric mod for Minecraft Java Edition 26.3.

**Release status: STABLE — 22 December 2026.** ArcaneVault 2.9.0 is the approved stable baseline. It includes the completed Oathbound Gen 1 progression, Glowcap I, Echolocator I, Bastion I–V, and the Magnetism Talent. The release record is available in [RELEASE_2.9.0.md](docs/RELEASE_2.9.0.md). AV-Build Build #980 and GameTest #826 both succeeded; see the release record for exact verification boundaries.

ArcaneVault 2.9.0 builds on the Oathbound gameplay foundation and existing enchantment/Talent systems. The legacy Gacha Repair system, custom Talent screens, inventory buttons, and GUI demo catalogue are not part of this release line.

**Next major development line: 3.0.0.** New feature work should proceed from the 2.9.0 stable baseline on a separate development branch. Do not silently alter the stable release snapshot.

## Enchantments

| Enchantment | Core effect | Main acquisition routes |
|---|---|---|
| **Quarry** | Efficiency-dependent mining progression. Successful block breaks add hardness-based points; stacks decay and increase the Efficiency contribution. | Enchanting Table, random loot, Penchant Common |
| **Thermal Glide** | Applies a vertical lift impulse while gliding near configured heat sources. | Nether Bridge chest loot (45%), Penchant Unique |
| **Tailwind** | Adds a horizontal glide impulse when the player is moving in a direction aligned with their look direction. | Trial Chambers reward/reward_unique/reward_ominous chest loot (50%), Wandering Trader (50%), Penchant Unique |
| **Preservation** | Shield-only. Holding the shield grants Speed; a successful block grants matching Resistance and Absorption effects. | Penchant Common; directly rollable on Shields without a physical book |
| **Leyline** | Equipment-wide XP accounting and Leyline XP Bank capacity. Active Repair belongs exclusively to the Alveus Talent. Supported items are controlled by the `leyline_supported` tag. | Ancient City chest loot (15%), Penchant Unique |

## Oathstrike — Sword progression

Oathstrike is acquired through the dedicated Oathbound forging progression, not Penchant. The complete ACC-approved Stage 1–4 design is recorded in [Oathstrike implementation & master specification](docs/OATHSTRIKE_LEVELS_1_5_IMPLEMENTATION.md) and [ArcaneVault idea](ArcaneVault_idea.md). **The current branch contains Oathbound Stages 1–4.9:** First Forging, The Five Oaths, the three-phase Void Arena duel, Final Forging, and the Stage 4.5 safety/combat revisions.

| Level | Technique | Core behavior |
|---|---|---|
| I | Parry | Timed defensive counter. |
| II | Strike | Critical sword technique with 90% Strike Critical chance and its approved extra durability cost. |
| III | Lunge | Consumes 0–15 available Leyline XP but keeps a fixed 30-tick charge refill; Lunge is movement-only, deals no dash damage, and grants Speed II + Absorption I for 20 ticks. Up to three charges; targeted gap-close only when the target surface gap is over 3.0 and at most 7.0 blocks, stopping at a 3.0-block surface gap. |
| IV | Whirlwind | After two successful Sweeping Attack credits, the next successful Targeted Lunge triggers Whirlwind; target identities need not match. Whirlwind counts as one sweep credit toward the next activation, while Lunge itself is not a sweep. Costs 8 Leyline XP and has no timer-based cooldown. Inherits 75% of Sharpness/Smite/Bane damage bonus, Fire Aspect duration, and Knockback strength. Critical effects are excluded. |
| V | Samsara | Karma-based emergency recovery with its approved cooldown and effects. |

- During the 40-tick Lunge mitigation window, vertical ascent is excluded until the apex is reached (vertical velocity becomes non-positive). A descent of 3.5 blocks or less from the tracked apex deals no fall damage; a greater descent consumes the one-use 70% reduction (0.30 multiplier) on the first landing. The rule applies to ordinary and Targeted Lunge.
- Parry opens a 25-tick Counter Attack window: a melee counter mirrors the parried damage and heals 3 HP; a projectile is reflected to its shooter and heals 2 HP. The attacker is Blinded and takes 1.5× damage vulnerability for 30 ticks. The Fallen Oathkeeper shares the LivingEntity combat path with a 160-tick Parry cooldown.
- Whirlwind has no timer-based cooldown; each activation leaves one sweep credit for the next two-sweep + Targeted-Lunge cycle.
- Oathstrike remains capped at Level V. Levels VI–X are not part of this release.


### Oathbound — Stage 1: First Forging

- Craft the marked Oathkeeper's Heirloom using the approved 3×3 recipe and place it with an eligible Diamond or Netherite Sword in a vanilla Anvil.
- Taking the preview performs First Forging for a fixed 200 XP levels, bypassing the vanilla 39-level cap and prior-work surcharge only for this transaction.
- The resulting Oathbound Sword receives a unique UUID registered in world-persistent data. Soulbound recovery and Diamond-to-Netherite Smithing transfer preserve that UUID.
- Stage 2 tracks five parallel quests by the same Oathbound Sword UUID: 5 Raid victories, 500 hostile melee kills, 100 successful Preservation III Shield blocks, 100 Illager kills, and 50 completed Zombie Villager cures.
- Raid credit is multiplayer-safe and idempotent by dimension + Raid ID. Illager final blows may credit both Slayer's Duty and Guardian of the Village once each; Witch and Ravager are excluded from Guardian. Cure progress is captured at start and credited on successful completion even if the initiator logs out.
- Stage 3 eligibility is checked on the server against all five counters for one registered Sword UUID and current ownership. The challenger then faces The Fallen Oathkeeper through Phase 1 (300 HP), Phase 2, and Phase 3 Samsara Awakening (1,000 HP). Each phase begins with 20 custom-named E'Gapple; victory grants +100 XP levels, +500 Karsha, and the bound Oathkeeper's Sigil.
- Karsha is a persistent, UUID-keyed placeholder currency. The initial gameplay source is exclusively The Fallen Oathkeeper's final duel victory; `/arcanevault karsha` displays the balance, while OP2-only `add` and `set` commands support administration. The `arcanevault:karsha` ancient-coin item is a concept placeholder and is not a second earning source.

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
- Use the final **1-step direct right-click unlock** on the vanilla Advancement screen. Right-click Wellspring I/II/III to request that exact level; right-click Alveus to invoke its own direct unlock payload. Left-click remains vanilla navigation and does not establish a persistent Wellspring selection.
- Keep the latest Alveus, Leyline Repair responsibility split, and Penchant integration direction. Alveus continues to use its own right-click Advancement payload.
- Restore the older Wellspring Vessel behavior: it can be manually dropped or moved, while stored XP/progress remains attached to the item.
- Defer special compatibility for Paginated Advancements for now; use the latest version's approach.
- Make Talent node placement **stable and deterministic**. Branch/category order and node coordinates must not shift between screen openings, game restarts, or sessions. Do not rely on unstable registration/iteration order or random placement. Audit the actual layout mechanism before assuming the latest tree is random.
- Apply **Reveal All**: every Talent node is visible from the start so players can inspect the full progression tree. Visibility must not grant unlocks. Locked nodes remain locked until their XP cost and prerequisites are met; eligible nodes can be unlocked through the latest interaction; unlocked nodes display as unlocked.
- Keep the older unlock interaction concept only as a possible future QoL idea. Do not replace the latest unlock system with it now.
- Talent Tree layout/order and Reveal All were implemented and reviewed before Alveus work resumed; both milestones are now recorded as stable baselines. Future Talent Tree changes must preserve their verified behavior and be regression-tested.

**Talent visibility verification (12/12/2026):** Reveal All visibility is implemented; the release-profile JAR build and packaged-resource/profile checks passed in [AV-Build workflow #232](https://github.com/Usuup/AV-Build/actions/runs/48978110232), and the user confirmed in-game that all Talent nodes are visible while still locked.

**Advancement GUI and unlock verification (15/12/2026): VERIFIED IN CLIENT.** The owner confirmed direct right-click unlock for Wellspring I–III and Alveus, plus zoom 0.5×–1.6×, panning, top-tab switching, nine-slice frame, and End Gateway background using the Build #420 test JAR. Automated evidence: [Build #420](https://github.com/Usuup/AV-Build/actions/runs/49455175601), [GameTest #266 — 54/54](https://github.com/Usuup/AV-Build/actions/runs/49455175657), [Build #421](https://github.com/Usuup/AV-Build/actions/runs/49455565341), and [GameTest #267](https://github.com/Usuup/AV-Build/actions/runs/49455565516). See [Wellspring direct unlock design](docs/WELLSPRING_DESIGN.md) and [ERROR_LESSONS.md](ERROR_LESSONS.md). Dedicated-server startup and multiplayer remain separate verification states.



### Vanilla Advancement GUI — final client verification (15 December 2026)

**Status: VERIFIED IN CLIENT.** Wellspring I/II/III and Alveus use direct right-click on their respective Advancement nodes. Wellspring sends the exact clicked node ID after a client-side Vessel presence check; the server independently validates Vessel presence, next-level order, and stored XP before consuming XP and awarding the Advancement. Alveus retains its separate direct-right-click payload and server validation. Left-click remains vanilla navigation; there is no persistent Wellspring selection or Inventory Vessel click-to-unlock flow.

The owner confirmed the complete client checklist: Wellspring I–III unlock and validation, Alveus direct unlock, zoom 0.5×–1.6×, canvas panning, top-tab switching, nine-slice frame, and End Gateway background. CI evidence: [Build #420](https://github.com/Usuup/AV-Build/actions/runs/49455175601), [GameTest #266 (54/54)](https://github.com/Usuup/AV-Build/actions/runs/49455175657), [Build #421](https://github.com/Usuup/AV-Build/actions/runs/49455565341), and [GameTest #267](https://github.com/Usuup/AV-Build/actions/runs/49455565516). Dedicated-server startup and multiplayer are not included in this client verification claim.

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

- Tailwind and Thermal Glide chest additions each use a 5% book chance (19 empty weight : 1 book weight).
- Each newly created Wandering Trader has a 7% chance to receive one Tailwind enchanted-book offer.
- The Wandering Trader offer costs 24 emeralds and has one stock.
- No custom Librarian offer is registered. Preservation is now Penchant Common for direct Shield enchanting and is not part of the Uncommon/Librarian pool. Quarry remains Common; Thermal Glide, Tailwind, and Leyline remain Unique.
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


### Oathbound → Oathstrike progression

**Stage 1 — First Forging implementation is CI-verified** on `feature/oathbound-stage-1-first-forging`. Build #479 succeeded and GameTest #325 passed all 93 required tests. The test JAR was inspected for its mod metadata, Oathbound classes, Heirloom recipe, and both milestone advancements. Owner-side in-game verification is still pending. Stage 2–4 remain design-only and are not part of this branch's implementation scope; `stable/2.5.0` remains untouched.


### Stage 2 pre-playtest tuning (17 December 2026)

The Remnant uses a 7.5-block weapon switch: Iron Sword at or inside the threshold and Crossbow beyond it. Normal three-arrow Crossbow volleys are spaced by 40 ticks. Rapid Fire keeps a five-second firing phase and three arrows per burst; burst spacing is 4 ticks (0.2 seconds), followed by a 400-tick (20-second) cooldown that starts only after the firing phase ends. Natural spawn candidates are placed 50 blocks from the selected living Overworld player. Its Lunge uses three charges, a 20-tick use delay, and 60-tick recharge.

Liquid Walker temporarily converts Water/Lava in a 5×5 footprint (feet and support layers) to tracked Basalt and restores the original fluid when the boss moves away or dies. Spawn events broadcast coordinates and a global Wither-spawn sound. OP level 2 manual testing commands are `/arcanevault summon remnant` and `/arcanevault summon remnant <x> <y> <z>`.

Damaged Heirloom global drop cooldown is **7 real-life days (604,800,000 ms)**. Manual gameplay and multiplayer playtesting remain pending; CI success must not be described as manual verification.


**Pre-playtest CI snapshot (17 December 2026):** Build #522 succeeded, the release-profile JAR content/resource checks passed, and GameTest #368 passed all 131 required tests. See [Build #519](https://github.com/Usuup/AV-Build/actions/runs/49958592333) and [GameTest #365](https://github.com/Usuup/AV-Build/actions/runs/49958592351). The owner has not yet performed manual gameplay or multiplayer playtesting.

The active Remnant UUID lock is retained while its entity is in an unloaded chunk, preventing duplicate natural or admin spawns.

**Remnant combat tuning verification (20 December 2026):** Rapid Fire uses a five-second firing phase, three arrows per burst, 4-tick (0.2-second) spacing, then a 400-tick (20-second) cooldown. Normal Crossbow volleys are spaced by 40 ticks, the Sword is retained through 7.5 blocks, and natural spawn candidates are placed 50 blocks from the selected player. Build #866 succeeded and GameTest #712 passed all 187 required tests. [Build artifact](https://github.com/Usuup/AV-Build/actions/runs/50583837272/artifacts/17349060776). This is automated verification; manual in-game balance and multiplayer checks remain pending.


### Stage 2 — Universal Parry & combat polish (17 December 2026)

The latest 2.7.0 candidate adds a nine-tick Universal Parry window, four-tick cooldown after a successful deflection, and the normal attack-speed cooldown after a whiff. Parry accepts every non-bypass-invulnerability damage source except starvation, including melee, projectiles, explosions, magic and area damage.

Oathstrike holders receive a target-specific attack telegraph for hostile mobs and incoming projectiles. The Remnant now uses reactive Parry, a 4.5–14 block gap-closing Lunge, and a low-health / repeated-hit evasive Lunge before preferring its Flame + Multishot Crossbow. Lunge Safe Fall now uses activation originY: landing within 3.5 blocks below originY is fully safe, independent of apex height; deeper falls use only the distance below originY and retain the 70% reduction.

Damaged Heirloom now has a red non-italic name and three requested lore lines. Spawn chat highlights coordinates in aqua bold. Stage 1 v2.6.0 is unchanged except the authorized shared Parry and telegraph path; Stage 3 and Stage 4 remain unimplemented. Automated tests passed 134/134 on the validated runtime snapshot. Manual playtest observations for this update have not yet been supplied.


## Overworld Sanctuary — dedicated template and dynamic marker

The current Sanctuary system uses a separate structure template at `src/main/resources/data/arcanevault/structure/sanctuary.nbt`. It no longer fragments or scatters the old Oathkeeper arena template.

- The template must contain at least one `minecraft:crying_obsidian` block. The service scans the template palette and chooses the marker nearest the geometric center across X, Y, and Z; no fixed local-Y coordinate is assumed.
- The marker's world position is the saved Sanctuary center and the only Oathkeeper Gate interaction point. Stage 3 UUID validation, five-Oath quest checks, confirmation, and Void Arena teleport remain in `OathkeeperStage3Service`.
- The marker must be at least 1,000 horizontal blocks from world spawn. The full candidate footprint must also remain at least 500 blocks from living players, inside the world border and build height.
- Generation remains lazy: a plan starts within 512 blocks, never force-loads chunks, and waits until all footprint chunks are naturally loaded.
- Before any block is placed, the complete template footprint is preflighted. One occupied non-replaceable block, fluid, block entity, ore, or existing structure rejects the entire candidate; no partial placement begins.
- Placement never overwrites existing blocks. Sanctuary does not synthesize Gate pedestals, rune lamps, or a sword display, and does not spawn entity records embedded in the template.
- The legacy `oathkeeper_arena.nbt` remains unchanged for `VoidArenaService` only. It is not a Sanctuary fallback or a Sanctuary template reference.
- The new `sanctuary.nbt` asset was not included with the current source snapshot. Until it is added at the exact path above, the service logs a warning and safely leaves Sanctuary generation disabled.


Oathstrike, Fallen Oathkeeper combat, the original arena NBT, and the Void Arena dimension are outside this change.


**Automated verification — 20 December 2026:** Build #870 **SUCCESS** and GameTest #716 **SUCCESS (193/193 required tests)**. The six Sanctuary tests are registered in the dedicated `fabric-gametest` entrypoint. Artifact: [AV-test-Oathbound-Stage2-Combat-Revision — ID 17350866800](https://github.com/Usuup/AV-Build/actions/runs/50588527589/artifacts/17350866800), containing `arcane-vault-2.7.0.jar`. Artifact ZIP SHA-256: `15cea1349186cb513fbb01c50337cea1525af6d69f653f2b6c19a716e0cac897`. Source commit: `623df214c2a17efea0869bc9b7ee1faeaa9a9b3c`; AV-Build mirror commit: `ead89a7afaa6b7405e9994cfdfaaf2aea606a127`. Manual in-game exploration, visual balance, and multiplayer behavior remain unverified.
