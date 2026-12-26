## [3.0.0-A22] — Global Passive & Photosynthesis Fix

- Added the requested Passive → Global Passive SubTalent and moved Photosynthesis beneath it; removed the replaced Nature & Survival category.
- Updated both client-side manual-unlock routing and the server advancement ID to the new Photosynthesis path, preserving the Riftvault I prerequisite.
- Preserved A21 unlock progress through a hidden legacy advancement alias; old IDs are migrated to the new node on player join and never shown in the Talent interface.
- Relaxed the direct-sunlight sky-brightness threshold to include normal clear daytime rather than requiring maximum sky brightness.
- Added a GameTest that invokes vanilla CropBlock growth-speed calculation and verifies the real mixin applies the persistent +40% world bonus.
- Kept Photosynthesis effects unchanged: 5% maximum durability repair for the main-hand item and worn armor every 30 seconds in direct sunlight; one heart of healing every 30 seconds without a helmet; and a persistent global +40% CropBlock growth bonus after unlock.

## [3.0.0-A21] — Photosynthesis Passive Talent

### Added
- Added Photosynthesis under Passive → Nature & Survival, with a manual Talent unlock gated by Riftvault I.
- Added server-authoritative sunlight regeneration: every 600 consecutive ticks in direct daylight, repair the main-hand item and equipped armor by 5% of each item's maximum durability; restore 1 heart only when no helmet is equipped.
- Added a persistent world-wide 40% vanilla crop growth-speed bonus after Photosynthesis is unlocked by a player.
- Added progression, sunlight-cycle, durability, healing, and crop-growth regression GameTests.

### Verified by
- Pending synchronized AV-Build Build and Fabric GameTests.

## [3.0.0-A20] — Talent Tree 30px custom icon buttons (25 December 2026)

### Changed
- Replaced the wide rectangular node controls with dedicated 30×30 px inner-class controls derived from Minecraft 26.3 AbstractButton.
- Node controls now use a dynamic multi-column grid with 10 px horizontal/vertical spacing and retain the existing row-based vertical scrolling.
- Each node draws a dark #1E1B16 plate, a 2 px status-colored border, a thin white hover/selection highlight, and its Advancement ItemStack icon centered at x+7/y+7.
- Added hover tooltips containing the node name and current status, plus the standard button narration callback required by Minecraft 26.3. The existing Wellspring requirement evaluation, unlock eligibility, request payload, and server-side XP handling are unchanged.

### Verified by
- Pending synchronized AV-Build Build and Fabric GameTests.

## [3.0.0-A20] — Wellspring I requirement evaluation and off-hand Vessel lookup (25 December 2026)

### Fixed
- Wellspring I no longer treats its structural Resource category parent as an unlock prerequisite; the four visible requirement rows now align with the server unlock contract.
- Client progress evaluation and server XP collection/unlock now use the same shared Wellspring Vessel lookup across inventory and off-hand.
- Added an off-hand regression GameTest proving an exact 1,500 XP reserve unlocks Wellspring I, advances the Vessel to level I, and consumes exactly 1,500 XP without consuming the Vessel.

### Verified by
- Pending synchronized AV-Build Build and Fabric GameTests.

## [3.0.0-A20] — Requirement-aware Talent unlock controls

### Added
- Connected the bottom action in `NODE DETAILS` to the existing server-authoritative unlock payloads for Wellspring, Riftvault, Magnetism, Alveus, and Sword Oathstrike mastery.
- Added live prerequisite evaluation for Vessel presence and stored XP, Vessel progression level, Magnet inventory, and server-synchronized Sword Oathstrike level/mastery progress. The action is enabled only when all requirements are met.
- Added complete requirement feedback and live progress counts; updated Talent descriptions to direct players to the `UNLOCK` button instead of right-clicking nodes.

### Fixed
- Replaced the unresolved `TALENT NODES: %s` placeholder with the actual node count and shortened the panel footer so the full unlock guidance is readable.

## [3.0.0-A20] — Talent Interface animation and test-100 GameTest repair

### Fixed
- Removed the Smart Mine Selector Fortune GameTest's pre-roll of live Gravel loot positions, which consumed RNG state before the real chain. The fixture now seeds the actual vanilla trigger and SMS chain once.

### Added
- Added a 200 ms ease-out panel transition with fade, subtle scale, and vertical slide on Talent screen open/close.
- Added a short node scale pulse and border glow, eased horizontal shake for locked nodes, and a low-volume success chime when the server confirms an unlock.
- Retained the existing `MouseButtonEvent` handling, node layout/reflow, panel geometry, and vanilla sound event choices.

## [3.0.0-A20] — Hoardhold independent reserve drawers and refill conservation (25 December 2026)

- Reserve drawer entries now retain independent UUID identities and equal item/component templates are not coalesced.
- Legacy drawer counts are decoded without clamping to current capacity; over-capacity data remains intact.
- Refill remains bounded by the observed exact item/component count decrease and removes reserve only after destination insertion succeeds.
- Added GameTests for independent drawer identities, legacy count preservation, partial consumption, split/move/swap conservation, and full destination inventory.

## [3.0.0-A20] — Hoardhold inventory conservation and reserve-full fallback (25 December 2026)

**Status: CI VERIFIED.** Source implementation commit `db81b3ee4d832a11eea32ee2338410a4cef0dc20` passed Build #1237 (release and test-100) and Fabric GameTests #1083 (285/285 required tests in each profile). Hoardhold now detects consumption from changes in the total exact-identity count across the active menu slots and cursor, instead of refilling unconditionally every server tick. Slot moves, splits, drags, hotbar swaps, and container transfers preserve that total and do not withdraw from reserve. Intentional player drops are excluded. When reserve capacity is full, pickup and generic inventory insertion fall back to ordinary vanilla inventory slots; when both reserve and inventory are full, unaccepted pickup items remain at the source. Legacy over-limit inventory stacks are normalized transactionally on join/respawn, with rollback if every excess item cannot be placed. Added GameTests for these invariants.

## [3.0.0-A20] — Sanctuary Spawn Exclusion, Vanilla Locate & Support Columns
### Verification
- AV-Build Build #1362 and Fabric GameTests #1209 passed on the synchronized A20 snapshot.
- Release and test-100 profiles each passed all 270 required GameTests (540/540 total executions).
 (24 December 2026)

**Status: implementation prepared; CI verification pending.** Sanctuary's vanilla `random_spread` structure set now uses its vanilla `exclusion_zone` hook to enforce a live 1,000-block clearance from the actual Overworld world spawn, with an additional 160-block structure-footprint margin. The exclusion-zone mixin is scoped only to `arcanevault:spawn_exclusion`; its marker set uses a biome-eligible `minecraft:empty` pool and places no blocks. GameTests exercise the real vanilla exclusion hook for candidate chunks inside and outside the safety radius. The Sanctuary locate command uses vanilla-style coordinate suggestion clicks. Support generation finds the lowest non-air block independently in each X/Z column and fills only air below it, stopping at the first non-air block. The center-most transformed crying-obsidian marker remains dynamically selected from the template, without a fixed Y coordinate.


## [3.0.0-A10] — Vanilla Sanctuary Worldgen (24 December 2026)

**Status: implementation complete; release is gated by the synchronized AV-Build Build and Fabric GameTest workflows.** Sanctuary is registered as a vanilla jigsaw structure with a rigid single-template pool, a `WORLD_SURFACE_WG - 1` start height, and an Overworld land-biome tag. A vanilla random-spread structure set uses concentric-ring empty anchors and the maximum vanilla exclusion zone to keep Sanctuary placement at least 1,000 blocks from the default world-spawn area. The legacy manual chunk-generation path and manual placement command are retired. Gate detection resolves the center-most crying-obsidian marker from the rotated template at its actual world coordinates, while legacy saved anchors remain supported. Vanilla structure placement retains the NBT entity list (`ignoreEntities=false`); no additional sword display is created. Loaded structure chunks fill only air beneath occupied base columns with stone until the first non-air block. Added GameTests for registry/locate integration, start-height and pool configuration, spawn exclusion coverage, entity retention, dynamic marker selection, and support columns.

## [3.0.0-A9] — Generic Inventory Overflow Capture (24 December 2026)

**Status: implementation prepared; CI verification pending.** Extended Hoardhold capture beyond ground pickups by intercepting generic player Inventory.add insertions on the server. Stackable incoming items now enter the active vanilla-valid stack first, then the player's exact-identity reserve; full reserve capacity leaves the unaccepted remainder with the caller instead of silently creating extra vanilla stacks. Added a GameTest for non-ground inventory insertion overflow.

## [3.0.0-A8] — UUID Hoardhold Inventory Reserve (24 December 2026)

**Status: implementation prepared; CI verification pending.** Hoardhold is now represented by seven sequential Talent nodes. Its persistent player attachment stores unlimited exact item/component identities with a separate integer reserve count and one-count ItemStack templates. All stackable ground pickups can overflow into a per-item reserve; non-stackable items are rejected. Capacity scales from 2x to 8x each item's base stack size, inventory ItemStacks remain vanilla-valid, and reserve items refill available inventory slots after use/placement. Added changed-only per-player inventory synchronization, two-line item tooltips, and a compact held-item HUD aligned to the Lunge HUD. Death drops follow keep_inventory. Added GameTests for capacity, item identity, refill, serialization-safe counts, display formatting, death handling, and UUID isolation.

## [3.0.0-A7] — Stable Utility Baseline, Ground Item Clumps & Hoardhold (24 December 2026)

**Status: OWNER-APPROVED BASELINE EXTENDED WITH NEW FEATURES.** The stable starting snapshot is `d2c77518f7a4c549a26d95e8422da2171892d21b`, preserving Harvester, Smart Mine Selector (SMS), Timber, Veinminer, Broadwork, compact hover tooltips, and the scrollable lower-right Talent information panel. The A7 candidate extends that baseline with:

- **Ground Item Clumps:** enabled by default without a Talent unlock; merges only identical item IDs and components within a close radius; caps each pile at 512; stores the true total in a persistent ItemEntity attachment while visible ItemStack counts remain within `getMaxStackSize()`; splits pickup into valid stacks and leaves any unaccepted remainder on the ground.
- **Compatibility:** ArcaneVault ground-item merging and custom pickup interception are delegated to the `item_clumps` mod when it is detected.
- **Hoardhold:** one seven-level Utility node, unlocked one level at a time by right-click after exact per-level requirements are met. A persistent per-player attachment tracks level, processed utility blocks, and two component-aware raw-material drawers. Total reserve capacity progresses through 128, 192, 256, 320, 384, 448, and 512 items.
- **Inventory safety:** drawer templates and visible ItemEntity stacks use vanilla-valid counts; excess totals are stored separately in attachments. Inventory slots refill automatically when space becomes available. With `keep_inventory=false`, reserve contents drop at the death location while Hoardhold level and processed-block progress remain permanent.
- **Talent UI:** Hoardhold reuses the compact hover tooltip; Left Ctrl shows next-level X/N requirements and progress in the scrollable lower-right panel.
- **Verification:** added GameTests for clump merging, component separation, the 512 cap, attachment serialization, `item_clumps` compatibility, Hoardhold Levels 1–7, drawer capacity/refill, death rules, UUID isolation, and requirement-panel layout/formatting.

Full baseline and implementation notes: [RELEASE_3.0.0-A7.md](docs/RELEASE_3.0.0-A7.md) and [HOARDHOLD_AND_GROUND_ITEM_CLUMPS.md](docs/HOARDHOLD_AND_GROUND_ITEM_CLUMPS.md).

## [3.0.0-A6] — Effective-hardness Broadwork and Utility Talent requirements (24 December 2026)

**Status: CI VERIFIED.** Build #1166 and GameTest #1012 passed for release and test-100 profiles (245/245 required GameTests in each profile). Changes are isolated to `develop/3.0.0`; `stable/2.9.0` is not modified.

- Broadwork mining now scales vanilla `getDestroyProgress` on both client and server using the reciprocal total-time formula across valid 3×3 cells. Server destruction-stage packets mirror crack progress to the same valid cells; the vanilla target and its surrounding cells complete together without a separate mining accumulator or heartbeat.
- The nine-cell break completion remains within one server tick after the vanilla target break, retains the multi-point visibility/tool filter, and continues to use `Block.getDrops()` plus the centralized durability guard. The four-tool restriction, orientation modes, no-Sneak behavior, safeplace independence, Silk Touch, and Fortune remain.
- Utility advancement criteria are now separate and persisted by vanilla advancement progress per player UUID: Harvester 8 mature manual Hoe harvests; SMS 16 tagged blocks with matching Pickaxe/Shovel; Timber 24 logs plus Iron Axe+; Veinminer 24 ores plus Iron Pickaxe+; Broadwork two of the four preceding utility talents plus ownership of one supported tool.
- Utility node hover tooltips now have compact default, Left Shift full-description, and Left Ctrl per-criterion requirement/progress views.
- Updated GameTests cover the effective-hardness ratio, mixed soft/hard cells, same-tick plane completion, all five unlock requirements, Harvester Hoe/no-durability behavior, and the three tooltip states.
- Verification: source implementation commit `82928463fabda127fb22a44b6e0058a8d8ed0ec1`; Build run #1166 (`51528711030`) SUCCESS; GameTest run #1012 (`51528711006`) SUCCESS, 245/245 required tests in release and 245/245 in test-100.
- No new weapons/armor, workflow files in the source repository, arena NBT, Soul Lantern layout, or source-only `CustomAnvilTransaction.java` changes.

## [3.0.0-A4] — Broadwork plane selection and held mining lifecycle (24 December 2026)

**Status: VERIFIED.** Code/test snapshot `c2d7113a2ad693a8da3df5905208ada72ac0e5d1`; verified mirror snapshot `6691b8555ff7746f77796cd642c005c251e71ab0` pins source `782e83dea7520a13a3636ad3a2735aa9f4bdc92a`. Changes remain isolated to `develop/3.0.0`; `stable/2.9.0` is untouched.

- AUTO uses the actual server ray hit face as well as absolute pitch; shallow UP/DOWN hits choose the X-Z plane. Horizontal top-face visibility samples use the upper surface and ignore selected cells in the same plane as ray obstructions.
- Ctrl + the currently bound Broadwork KeyMapping cycles AUTO → HORIZONTAL → VERTICAL → AUTO; the unmodified key still toggles ON/OFF and server feedback remains in the action bar.
- Left-click mining now uses a client hold heartbeat and explicit release packet. Vanilla STOP correction restores the predicted center block while the server accumulates the reciprocal total-time progress across valid 3x3 cells.
- GameTests now exercise a real shallow-angle UP-face ray, all-nine-cell visibility, nine-cell reciprocal progress, mixed soft/hard cells, Ctrl chord routing, and release behavior.
- Final documentation-pinned Build #1163 succeeded for both release and test-100 profiles. GameTest #1009 passed **243/243 required tests** in both release and test-100.
- Intermediate test-100 attempts exposed an unrelated SMS Fortune Gravel fixture with nondeterministic Flint output; the fixture now fixes the world RNG seed and verifies queue completion before checking drops. Final #1009 passed.
- No weapon/armor, arena NBT, Soul Lantern layout, safeplace behavior, SMS runtime code, or stable-branch changes were made.

## [3.0.0-A1] — Early Tool Progression Baseline (23 December 2026)

**Status: BASELINE RECORDED — source-only milestone.** This milestone freezes the existing Timber, Harvester, Veinminer, and shared block-breaking durability guard behavior before Smart Mine Selector work. It does not modify `stable/2.9.0`.

### Baseline behavior
- **Timber:** connected tree logs/foliage are processed immediately in the same server execution; player-placed/protected tree positions remain excluded; replant logic remains as implemented.
- **Harvester:** connected mature crops are processed immediately; Hoe durability is intentionally unchanged.
- **Veinminer:** connected blocks match the exact same ore Block ID and use vanilla loot/XP behavior.
- **Shared durability guard:** Timber and Veinminer cancel the trigger break in BEFORE when only one durability remains; chain jobs stop at one remaining durability; each extra block uses a pre-damage backup plus normal `hurtAndBreak(..., onEquippedItemBroken)`; inventory changes are broadcast on stop/completion. Unbreaking and Penchant progress are preserved.
- No SMS, Min3, new weapon/armor, arena NBT, or Soul Lantern layout changes are part of A1.

### Verification carried into the baseline
- Source snapshot: `5e8021ae17ecd771c2b656f07e990bbdde135394`.
- AV-Build Build #1128 and Fabric GameTest #974 passed; both `release` and `test-100` profiles reported 222/222 required GameTests.
- This records the existing automated evidence only; manual client gameplay/multiplayer checks remain separate.

### Next milestone
- 3.0.0-A2: Smart Mine Selector (SMS), implemented independently on `develop/3.0.0` and tested against this A1 baseline.

## [2.9.0] — Stable Release (22 December 2026)

**Status: STABLE — owner-approved baseline.** ArcaneVault 2.9.0 is the stable release line; new feature development proceeds toward 3.0.0 on a separate branch.

### Included

- Completed Oathbound Gen 1 progression and the approved Oathstrike I–V implementation.
- Added **Glowcap I** and **Echolocator I** using the approved vanilla-style enchantment direction.
- Added **Bastion I–V**. Its approved level percentages are I = 25%, II = 30%, III = 45%, IV = 55%, and V = 75%; these values apply to all Bastion calculations.
- Added the **Magnetism** Talent and its crafting/progression content. Its crafting components are **Crimson Crystal** and **Azure Crystal**; the crafted item is **Magnet**. Keep these names exact.
- Preserved the established Oathbound, Sanctuary, arena, and world data boundaries. Do not modify `oathkeeper_arena.nbt`, the Soul Lantern layout, or the source-only `CustomAnvilTransaction.java` boundary as part of unrelated work.
- GitHub Actions workflow files remain exclusive to `Usuup/AV-Build`; `Usuup/ArcaneVault` remains the private source of truth.

### Verification

- AV-Build mirror commit: `bae8268195af6fa6271b595b6d45e168af7e318f`.
- Build **#980 — SUCCESS**.
- GameTest **#826 — SUCCESS**.
- These results establish the recorded automated build and GameTest status. They do not automatically claim additional manual client, dedicated-server, or multiplayer checks beyond those actually performed.

The stable baseline is recorded in [docs/RELEASE_2.9.0.md](docs/RELEASE_2.9.0.md). The Gradle project version is `2.9.0`.

## [2.8.0] — Stable Release (20 December 2026)

- Declared the current Oathbound Stage 4.9 implementation the stable ArcaneVault 2.8.0 baseline.
- Advanced Gradle `mod_version` from 2.7.0 to 2.8.0; Fabric metadata continues to receive its version through the existing Gradle resource expansion.
- Froze Oathbound progression, Oathstrike I–V, the Fallen Oathkeeper encounter, Final Forging, current loot weights, and the Stage 4.9 Void Arena cleanup optimization.
- Preserved the Sanctuary generation behavior, `oathkeeper_arena.nbt`, and the existing Soul Lantern layout.
- Kept `CustomAnvilTransaction.java` source-only and workflow files exclusive to AV-Build.
- Full release scope, compatibility baseline, behavior summary, and verification boundaries: [docs/RELEASE_2.8.0.md](docs/RELEASE_2.8.0.md).

## Stage 4.9 — Oathstrike, Remnant, Loot & Arena Performance Corrections (20 December 2026)

- Oathstrike: Strike Critical chance is 90%; Samsara cooldown is 6,000 ticks (300 seconds); Thorns reflection is excluded from Parry to prevent recursive handling.
- Lunge: retains dynamic 0–15 Leyline XP spending and Speed II + Absorption I for 20 ticks, while recharge is fixed at 30 ticks, dash damage is disabled, and targeted movement stops at a 3-block surface gap. Reaching the target still triggers the Level IV Whirlwind follow-up.
- Oathbound Remnant: preserves vanilla Husk goal selectors and movement-speed attribute; melee approach and attack thresholds are tightened without replacing vanilla navigation goals.
- Loot: Wandering Trader Tailwind offer 50%; Tailwind book loot 50% in Trial Chambers reward/reward_unique/reward_ominous; Thermal Glide book loot 45% in Nether Bridge chests.
- Void Arena: ordinary Lantern cleanup filters the authored StructureTemplate block list rather than scanning the full 98×135×98 volume; Soul Lanterns remain untouched.
- GameTests aligned to these values. Sanctuary generation, oathkeeper_arena.nbt, and the existing Soul Lantern layout are unchanged.

## Stage 4.9 — Oathbound Gate & Fallen Oathkeeper Combat Revision (19 December 2026)

- Replaced the anvil-based Stage 3 entry path with a physical **Oathbound Gate** built into Overworld Sanctuaries. The Gate presents five sequentially lit Oath emblems, forms a portal particle effect, and requires explicit player confirmation before teleporting; the Fallen Oathkeeper is spawned only after teleport succeeds.
- Gate access validates the player's registered Oathbound Sword UUID and all five completed Stage 2 oaths. The Oathkeeper's Sigil is deliberately **not required or consumed** on entry because it is awarded after the trial and remains bound to Final Forging.
- Fallen Oathkeeper now has independent **300 HP Phase 1** and **300 HP Phase 2** pools. Phase 2 begins only when Phase 1 is depleted; Phase 3 Samsara raises maximum/current health to **1,000 HP** and is guarded against a second activation in the same encounter.
- Removed the generic 20-tick countdown telegraph for ordinary boss combos. Skyfall and Rain Arrow retain their area warning/target-location indicators so those attacks remain readable.
- Twin Oath now spaces its six sequential dash charges by eight ticks. Added **Twin Volley**: six single-arrow shots alternating between two loaded Crossbows, six ticks apart, with an 8–32 block range/LOS check and 20-tick recovery; no Multishot is applied.
- Source code/test snapshot: `ef1a34036c940a923b21c87ca2b9252a5383ed8d`; AV-Build mirror: `0afec63d5282d2f5b020500e0f4fbbfebbf3bd16`.
- AV-Build Build **#857 — SUCCESS** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50503279046)); GameTest **#703 — SUCCESS, 185/185 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50503278937)).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar` ([artifact](https://github.com/Usuup/AV-Build/actions/runs/50503279046/artifacts/17315464035)).
- Preservation: `oathkeeper_arena.nbt`, Soul Lantern layout, and `CustomAnvilTransaction.java` were not changed; the latter remains excluded from AV-Build. Workflow files remain exclusive to AV-Build. Dedicated-server CI passed; manual client startup and in-world multiplayer playtesting were not performed.

## Stage 1 — Combat, Fallen Oathkeeper & Night Remnant Regression (19 December 2026)

- Confirmed the Stage 1 combat contract already present in the current source: Whirlwind costs 8 Leyline XP and activates through either two consecutive successful Sweeping Attacks or any successful player Targeted Lunge hit; no cooldown is introduced. Consecutive sweeps may hit different enemies, while a non-sweep attack breaks the sequence.
- Lunge remains a 0–15 Leyline XP spend with a fixed 30-tick recharge; each XP adds +0.4 armor-piercing damage up to +6.0, with Speed II and Absorption I lasting 20 ticks.
- Parry Counter retains its 25-tick response window, left/right-click activation and snap-step; melee counters return the parried damage and heal 3 HP, while projectile parries reflect and heal 2 HP.
- Fallen Oathkeeper checks Line of Sight for Crossbow attacks, uses the three-tick Rapid Fire cadence, and retains the 24-direction Scatter Bolt and 30-tick-telegraphed Rain Arrow from +22 blocks (radius 5.0, 0.5-block spacing).
- Natural Oathbound Remnant spawning remains night-only. Added focused night-spawn, exact loot/idempotency, and full-inventory queue tests to the registered core GameTest suite; unrelated Remnant roaming/pillar tests remain outside this Stage 1 run.
- Preserved existing rewards: Remnant 10 Diamonds, 5 Gold Blocks, 2 Totems and +50 Karsha; Fallen Oathkeeper 30 Diamonds, 30 Gold Blocks, 10 Totems, +100 XP levels and +500 Karsha, in addition to the Sigil.
- Stage 4.8 regression fixes remain intact: boss weapon-slot handling, Trial Oathstrike V rollback, Preservation direct-enchanting/Penchant compatibility, and shield disable only after a successful shield hit.
- Source code/test snapshot: `00dcfbc21d891da19aee223d4e4d2e68616f6dec`; AV-Build `UPSTREAM_SOURCE_COMMIT` points to the same snapshot.
- AV-Build Build **#852 — SUCCESS** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50497432736)); GameTest **#698 — SUCCESS, 185/185 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50497432738)).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar` ([artifact](https://github.com/Usuup/AV-Build/actions/runs/50497432736/artifacts/17313910552)).
- Mirror boundary preserved: no edits to `oathkeeper_arena.nbt`, Soul Lantern layout, or source-only `CustomAnvilTransaction.java`; workflow files remain exclusively in AV-Build.

## Stage 4.8 — Oathstrike Combo GameTest Alignment & Regression Pass (19 December 2026)

- Replaced obsolete sweep-credit and Lunge-origin Whirlwind expectations with the current combo contract: **two successful basic hits on the same target, followed by a successful Targeted Lunge hit**. The test verifies that activation resets the combo and a second completed cycle can activate immediately without a timer cooldown.
- Kept focused regression coverage for Parry Counter Attack: a ten-tick melee counter returns the exact parried damage and heals 3 HP; projectile parry reflects toward the original shooter and heals 2 HP; The Fallen Oathkeeper's internal Parry cooldown remains 160 ticks.
- Kept Lunge Leyline scaling coverage: spending 0–15 available bank XP reduces the next recharge by four ticks per XP down to a four-tick minimum, while XP-funded use applies Speed II and Absorption I for 20 ticks. Zero-bank Lunge remains usable without XP-funded buffs.
- Updated Preservation tests for the intended direct-enchanting path: Penchant Common + `minecraft:in_enchanting_table`, excluded from Penchant Uncommon and disabled pools; Shield compatibility and Preservation effects remain Shield-only.
- Removed assumptions that a Samsara burst must affect exactly one hostile mob when unrelated hostile entities may share the test world. The regression now verifies the intended hostile target takes the specified damage and the user is excluded.
- Primed the Fallen Oathkeeper Piercing Volley test's clear-air fixture and sensing cache so the test measures the five-tick, three-arrow volley cadence rather than an obstructed test-world setup.
- Source code/test snapshot: `f807c1011f2164b73d65e8a13d11cabd6614d0f5`. AV-Build mirror: `73c27d06eb6d1b005bd2b968581ef4f32ef03c87`.
- AV-Build Build **#831 — SUCCESS** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50459419658)); GameTest **#677 — SUCCESS, 177/177 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50459419637)).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar` ([artifact](https://github.com/Usuup/AV-Build/actions/runs/50459419658/artifacts/17298690292)).
- Mirror boundary remains unchanged: `CustomAnvilTransaction.java` is source-only; `oathkeeper_arena.nbt` is restored from the existing Base64 payload and was not edited; Soul Lantern wall layout is unchanged; workflow files remain exclusive to AV-Build.

## Stage 4.7 — Client-Safe Samsara, Bounded Oathkeeper Combat & Soulbound Recovery (19 December 2026)

- Fixed the client death-packet crash: the `LivingEntity.die()` Samsara mixin now exits on the logical client, and `interceptBossDeathForSamsara` rejects non-`ServerLevel` entities before boss/SavedData lookup. `OathkeeperStage3SavedData.get(null)` and `OathstrikeSavedData.get(null)` are null-safe.
- Bounded The Fallen Oathkeeper's Crossbow attacks: Basic Ranged Attack and Pinning Bolt use **6–36 blocks + Line of Sight**; Rapid Fire uses **8–32 blocks + Line of Sight**, rechecked during its active volley; Skyfall uses **8–40 blocks** and intentionally ignores Line of Sight so it can target players behind arena pillars. Out-of-range or obstructed attacks make the boss navigate closer; delayed dash/combo impacts revalidate Line of Sight.
- Hoe summons now search for safe floor positions **2–4 blocks around the boss**, never at the challenger. The Stage 3 damage hook cancels boss-to-owned-summon and summon-to-boss damage, including direct, AoE, and owner-attributed projectile damage.
- Added persistent weapon-owner resolution and an ItemEntity pickup guard. The registered owner is always allowed to recover their own Oathbound sword; JOIN/AFTER_RESPAWN recovery reconciles Soulbound and Void Arena queues by weapon UUID, restores a missing inventory copy, and discards duplicate ground entities.
- Revalidated Stage 4 Final Forging at **500 XP levels** through the existing First Forge high-cost Anvil path: UUID-bound Sword/Sigil preview, permanent Oathstrike V ascension, server-side result pickup, and normal Anvil XP/input consumption remain intact.
- Regression coverage includes null-server SavedData and server Skeleton death, Crossbow distance/cover, safe summon placement and friendly-fire, owner pickup and duplicate recovery, and the 499/500-level Final Forging threshold.
- Preservation check: `oathkeeper_arena.nbt`, `VoidArenaService.java`, and the existing Soul Lantern wall layout were not changed. `CustomAnvilTransaction.java` remains excluded from AV-Build.
- Source snapshot: `a2672226656bb4888cc5c56d8b25418fb3196d1c`; AV-Build mirror: `9be658182ee25054773fbc0b6d9d3c75d71969ae`.
- Build **#822 — SUCCESS** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50447618563)); GameTest **#668 — SUCCESS, 171/171 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50447618575)).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar` ([artifact](https://github.com/Usuup/AV-Build/actions/runs/50447618563/artifacts/17293645926)).
- Client packet behavior is protected by the explicit client-side mixin guard; automated validation here is the dedicated-server Build/GameTest profile, not a manual client startup or in-world multiplayer session.

## Stage 4 — Final Forging Anvil Transaction (19 December 2026)

- Final Forging now uses the active high-cost Anvil result-slot path shared with First Forge: explicit Anvil cost synchronization, server-side `mayPickup` validation, a numeric client cost label instead of vanilla “Too Expensive!”, and vanilla `AnvilMenu.onTake` for XP debit and one-Sigil consumption.
- Fixed the Stage 4 cost at **500 XP levels**. Survival pickup validation rejects 499 levels and accepts exactly 500; Creative retains the vanilla no-cost behavior.
- The preview requires the Oathbound Sword at Oathstrike IV and a bound Oathkeeper's Sigil matching both the sword UUID and current player UUID. The preview shows permanent Oathstrike V and Stage 4 lore without mutating either input.
- On result extraction, the server persists `stage4_ascended` in `OathboundSavedData`, commits the ascended output, and triggers the Anvil/thunder sounds plus gold and Soul Fire particles. Normal click and Shift + click share the same result-slot take path.
- GameTest verifies the 499/500 Survival threshold, matching-owner preview, UUID/owner rejection, and permanent ascension.
- Source implementation commit: `c5ad4e78c8483dc5d326d8b4484ff7c1939d3d1a`; AV-Build mirror commit: `a38998222d25c4392b673eca6329d59847f69ea8`.
- AV-Build Build **#812 — SUCCESS** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50439644720)); GameTest **#658 — SUCCESS, 167/167 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50439644747)).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar` ([artifact](https://github.com/Usuup/AV-Build/actions/runs/50439644720/artifacts/17289134530)).
- `CustomAnvilTransaction.java` remains exclusive to ArcaneVault and is not copied to AV-Build; the currently active First Forge implementation is in `OathboundService` + the Anvil mixins. AV-Build retains only its two workflow files and the pinned upstream source commit.

## Stage 4.6 — Oathkeeper Duel Supplies & Karsha Currency (19 December 2026)

- Each duel phase grants exactly 20 custom-named enchanted golden apples (E'Gapple): Phase 1 on boss spawn, Phase 2 on the 50% health transition, and Phase 3 on Samsara Awakening. Any inventory remainder is stored in the existing persistent Soulbound queue.
- A final Phase 3 victory grants the challenger giveExperienceLevels(100) and +500 Karsha in addition to the existing Oathkeeper's Sigil flow. Reward claims are idempotent per boss encounter; no other mob or mini-boss grants Karsha.
- Added UUID-keyed KarshaSavedData, pending XP recovery for offline recipients, and the arcanevault:karsha ancient gold-coin placeholder with lore marking it as the initial currency foundation.
- Added /arcanevault karsha for every player and /arcanevault karsha add <player> <amount> / set for OP level 2+. The currency item is a placeholder, not an independent earning source.
- Added GameTests for all three phase supplies, idempotent +100 XP/+500 Karsha victory rewards, and player/admin command permissions.
- Source implementation: 2d26cbda7dcd196606d912b2d19f5cc1e5debb85; AV-Build mirror: 47a66ee030cec52f4388107052e93a354f371e76.
- Build #809 — SUCCESS: https://github.com/Usuup/AV-Build/actions/runs/50437981509.
- GameTest #655 — SUCCESS, 167/167 required tests passed: https://github.com/Usuup/AV-Build/actions/runs/50437981566.
- Artifact AV-test-Oathbound-Stage2-Combat-Revision contains arcane-vault-2.7.0.jar: https://github.com/Usuup/AV-Build/actions/runs/50437981509/artifacts/17288029362.
- oathkeeper_arena.nbt remains byte-for-byte unchanged; AV-Build retains its Base64 restoration mechanism, workflow-only mirror boundary, and exclusion of CustomAnvilTransaction.java.

## Stage 4.5 — Universal Leyline, Void Arena Death Safety & Samsara Oathkeeper (19 December 2026)

- Leyline now uses vanilla `#minecraft:enchantable/durability` as `supported_items`, with its runtime flex helper/mixin and resource validator aligned. Durability tools, armor, shields, bows and other vanilla durability equipment are eligible.
- On death in `arcanevault:void_arena` with `keepInventory=false`, snapshot every non-empty main-inventory, armor and offhand slot into `OathboundSavedData` before vanilla death drops, clear the original slots, and restore the full snapshot on respawn/rejoin. Trial Oathstrike metadata is then restored across inventory/equipment slots so temporary V returns to each sword's recorded original level.
- The Shift + Right Click portal ritual now sends a clickable chat confirmation using `ClickEvent.RunCommand("/arcanevault arena confirm")`; `/arcanevault arena enter` and `/arcanevault arena confirm` remain available.
- Duel spawn coordinates are now player `(-43.5, 65, -43.5)`, facing diagonally toward the altar, and boss `(0.5, 66, 0.5)`. Admin-spawned Oathkeepers are tracked as active encounters and are excluded from idle cleanup while their target remains online in the arena.
- Existing Void Arenas receive a one-time fortress-wall lighting migration. Standing `minecraft:soul_lantern` blocks (`HANGING=false)) are placed every four coordinates along all four wall tops; the highest solid wall surface is detected independently (Y=75 at corners, Y=74 along the middle).
- The Fallen Oathkeeper now has three phases: Phase 1 (300 HP), Phase 2 (150–1 HP), and Phase 3 Samsara (1,000 HP). The Phase 2 lethal transition is intercepted; each two successful Phase 3 summons cost 1 HP, and every six owned summons killed restore 1 HP.
- Added five 20-tick-telegraphed dual-wield combos: Twin Oath (two Oathstrike V swords, 14-block maximum dash distance and six dash charges), Oathbreaker's Charge (axe + offhand Oathstrike V Lunge sword), Volley Rush (Multishot Crossbow + Lunge sword), Necrotic Bastion (Hoe + Shield), and Grave Cleave (Axe + Hoe). Shield returns to OFFHAND after each combo.
- Boss FOLLOW_RANGE is 128; health-aware behavior prioritizes Twin Oath/Charge against players at or below 35% HP and evasive Crossbow/Shield/Hoe summon behavior when the boss is at or below 30% HP in Phase 1/2. Boss Parry negates player damage and returns 20-tick Blindness plus knockback.
- Crossbow Multishot is now computed as `1 + 2 * level`: Multishot X produces 21 projectiles with a proportional horizontal fan. The Oathbound Remnant's legacy three-arrow volley remains unchanged.
- Added regression coverage for universal Leyline durability, full-slot death inventory restoration and trial enchantment rollback, three-phase Samsara/summon economy, all dual-wield loadouts, offhand Lunge, 21-arrow Volley Rush, boss parry, spawn/follow range, and fortress Soul Lantern placement.
- AV-Build Build **#803 — SUCCESS**; GameTest **#649 — SUCCESS, 164/164 required tests passed**.
- ArcaneVault source code snapshot: `f7d12c495a1f95e33145d70a68b2bfd3d6c016b4`. AV-Build mirror commit: `ffe78aead9dcb4013bba00e780313d4d386fb5d7`.
- Build: https://github.com/Usuup/AV-Build/actions/runs/50435816025. GameTest: https://github.com/Usuup/AV-Build/actions/runs/50435816033.
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar`: https://github.com/Usuup/AV-Build/actions/runs/50435816025/artifacts/17288745413.
- The committed `oathkeeper_arena.nbt` was not changed or re-uploaded. AV-Build retains NBT restoration from its stored Base64 payload, keeps `.github/workflows` only in the mirror, and continues to exclude `CustomAnvilTransaction.java` and its source-only GameTest references.

## Stage 4.4 — Void Arena Floor Grid & Oathkeeper Ranged Separation (18 December 2026)

- Immediately after the authored 98 × 135 × 98 Oathkeeper Arena template is placed at (-49, -56, -49), post-process its exact bounding box: remove ordinary `minecraft:lantern` blocks while preserving `minecraft:soul_lantern`.
- Add a courtyard floor-light grid anchored to the template origin at seven-block intervals on X/Z. Eligible positions require a solid-rendering floor at Y=64 and air at Y=65; install Redstone Block Y=62, lit Redstone Lamp Y=63, and Black Stained Glass flush at Y=64. Skip the altar's six-block radius around (0, 64, 0).
- Keep Survival/Adventure block protection while allowing Creative edits.
- Route The Fallen Oathkeeper's basic Crossbow ranged attack through a dedicated direct-shot path: arrows originate at the boss's eye position and use Smart Ballistic hitbox-center prediction, movement lead and gravity compensation. Multishot X forms the horizontal three-arrow fan; Piercing IV and Flame I are applied. The overhead Skyfall path is executed by the Oathkeeper's `SCATTER_BOLT` skill after its 20-tick telegraph. Stage 2 Husk/Remnant legacy volley behavior remains unchanged.
- Add GameTest regression coverage for lantern cleanup, preserved Soul Lanterns, seven-block grid placement, altar exclusion, Creative permission, direct boss-origin ballistic arrows, enchantment application, and Scatter Bolt Skyfall.
- Final AV-Build Build **#797 — SUCCESS**; GameTest **#643 — SUCCESS, 159/159 required tests passed**.
- Source code snapshot: `a22d9250462f491936602f3b737b6e5d19e458bc`. AV-Build mirror snapshot: `5e2e5f0fc98da817379e30eb07f427071fd8b6d8`.
- Build: https://github.com/Usuup/AV-Build/actions/runs/50344862973. GameTest: https://github.com/Usuup/AV-Build/actions/runs/50344862949.
- Artifact: `AV-test-Oathbound-Stage2-Combat-Revision`, containing `arcane-vault-2.7.0.jar`; https://github.com/Usuup/AV-Build/actions/runs/50344862973/artifacts/17248941476.
- AV-Build retains the NBT restoration-from-payload workflow, keeps `.github/workflows` only in the mirror, and excludes `CustomAnvilTransaction.java`. The committed `oathkeeper_arena.nbt` was not changed or uploaded again.

## Stage 4.3 — Final Mirror Pin & CI Verification (18 December 2026)

- Final ArcaneVault source commit pinned by `Usuup/AV-Build/UPSTREAM_SOURCE_COMMIT`: `4c567924ed029e99eb1728f6f3b8a28b1c6663aa`. The later ArcaneVault branch-head changes are documentation-only; the mirrored code snapshot remains this exact source commit.
- AV-Build mirror/workflow commit at verification: `dcfdddba6869865518c0e3199e977a5e89a35969`; `UPSTREAM_SOURCE_COMMIT` matches the source SHA above.
- Latest verified Build **#788 — SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50323275857
- Latest verified GameTest **#634 — SUCCESS, 157/157 required tests passed**: https://github.com/Usuup/AV-Build/actions/runs/50323275557
- Release artifact: `AV-test-Oathbound-Stage2-Combat-Revision`, containing `arcane-vault-2.7.0.jar`; artifact page: https://github.com/Usuup/AV-Build/actions/runs/50323275857/artifacts/17238641667
- Final checks: upstream pin validation, custom arena payload restoration, release resource validation, combat invariants, Build, artifact contents/profile, and 157 GameTests all passed.
- The mirror keeps workflow files only in AV-Build and excludes `CustomAnvilTransaction.java`.

## Stage 4.3 — Oathkeeper Combat Finalization & Authored Arena (18 December 2026)

- Commit and activate `src/main/resources/data/arcanevault/structure/oathkeeper_arena.nbt` (98 × 135 × 98; 3,832,792 bytes). The template origin is (-49, -56, -49), player spawn (0.5, 65, 21.5), and boss spawn (0.5, 65, 8.5); Circular Sanctum remains the fallback only when the authored template is unavailable.
- Finalize Oathvolley Rapid Fire at 100 ticks / 2-tick interval for players and The Fallen Oathkeeper. The boss fires 50 cycles; Multishot X fans each Crossbow cycle into three arrows. Preserve the Stage 2 Oathbound Remnant's legacy 3-shot / 5-tick volley.
- Add Smart Ballistic aiming for boss basic ranged shots, Rapid Fire, and Pinning Bolt: hitbox-center aim, velocity-based lead from distance/projectile speed, and gravity compensation 0.05.
- Mark every skill/boss-Crossbow arrow `CREATIVE_ONLY` and discard it after 40 in-ground ticks. Apply Piercing IV and Flame I; the boss Crossbow loadout is Oathvolley III, Multishot X, Quick Charge III, Piercing IV, Flame I.
- Restore the original approved Oathreap summon concept from repository history: 2 adult Zombies (25s cooldown), 2 adult Skeletons (25s), or 2 Zombies + 2 Skeletons (60s). Each summon has 0.5 max HP and an Iron Helmet; Skeletons use a vanilla Bow; all target the challenger. Enforce a shared 20-summon cap and remove the retinue on duel end/reset.
- Preserve all 15 boss skills and the five weapon identities. Axe values are Shatter Guard 9, Iron Cleave 10 + 3 cleave, and Earth Slam 8. Oathaegis remains offhand-only (never in MAIN_HAND), with Unbreaking V + Thorns V and no Preservation.
- Add regression tests for arena template presence, axe values, summon composition/cooldowns/cap/cleanup, Rapid Fire cadence, Smart Ballistic, Multishot/Piercing/Flame/Oathvolley behavior, and arrow pickup/despawn.
- AV-Build Build #733: **SUCCESS**. GameTest #579: **SUCCESS — 157/157 required tests passed**.
- ArcaneVault code snapshot: `8c89ae6a71a757893921be221c230bfaa989fcbc`. AV-Build code snapshot: `e9e63316182a870ea4c93782c410e97769e65648`; mirror tree at verification time: `862ec6ebf15e972cd6e8db54bb9d3fbe776bab4f`.
- Build run: https://github.com/Usuup/AV-Build/actions/runs/50322801464. GameTest run: https://github.com/Usuup/AV-Build/actions/runs/50322801632.
- AV-Build restores the NBT from repository-stored Base64 parts before resource validation and GameTests; `.github/workflows` remains only in AV-Build, and `CustomAnvilTransaction.java` remains excluded from the mirror.
- Automated CI does not replace dedicated-server, multiplayer, and client-side visual testing.

## Stage 4.2 — Arena, Vanilla Anvil Final Forging & Oathkeeper Balance (18 December 2026)

- Prepare the custom arcanevault:oathkeeper_arena structure loader for the authored 98×135×98 template at origin (-49, -56, -49). The courtyard floor maps from local Y=120 to world Y=64; player and boss spawn points are calibrated to (0.5, 65, 21.5) north and (0.5, 65, 8.5) south. The NBT file is not yet present in this branch, so Circular Sanctum remains the safe fallback until it is committed.
- Protect arcanevault:void_arena against player block breaking and BlockItem/BucketItem placement. Keep /arcanevault arena enter public, add the Shift + Right Click air oath-raising ritual, and add /arcanevault boss spawn oathkeeper [target] for OP level 2+.
- Move Final Forging to the vanilla Anvil result slot: Oathstrike IV plus the owner/weapon-bound Oathkeeper's Sigil previews permanent Oathstrike V at 30 XP levels. Server-side pickup validation commits stage4_ascended, ascended lore and effects; vanilla Anvil consumption removes one Sigil only when the output is taken. CustomAnvilTransaction.java remains source-only and is excluded from AV-Build.
- Harden Trial Oathstrike restoration at death and after respawn. Scan all loaded ItemEntity drops without the former 4,096-entity cutoff and restore inventory, offhand, ender chest and dropped stacks to their original enchantment level.
- Rebalance The Fallen Oathkeeper: offhand Shield keeps Unbreaking V and Thorns V without Preservation; right hand uses Sword/Axe/Crossbow/Hoe only (defensive stance keeps a Sword equipped); close range prioritizes Sword except the shield-breaking Axe counter. Phase movement/navigation values are 0.26/0.85 and 0.32/0.98.
- Replace Parry (G) burst with 1 FLASH, 10 radial END_ROD, 8 SOUL_FIRE_FLAME and 1 SWEEP_ATTACK at the impact point, with cleaner metallic audio.
- Add the shaped data/arcanevault/recipe/egapple.json recipe: eight Gold Ingots around one Golden Apple, producing one custom-named E'Gapple enchanted Golden Apple. Resource validation checks the recipe structure, result and name.
- Add regression coverage for the Anvil preview/commit, Void Arena protection/origin, boss weapon policy and phase speeds, plus a 4,101-entity ItemEntity scan proving Trial Oathstrike restoration has no 4,096-entity cutoff. AV-Build Build #707: SUCCESS. GameTest #553: SUCCESS — 153/153 required tests passed.
- Source snapshot: a5024df41ac0fae3f72a31af2b8f8d52fadbceee. Build run: https://github.com/Usuup/AV-Build/actions/runs/50307234528. GameTest run: https://github.com/Usuup/AV-Build/actions/runs/50307234450.
- Automated CI does not replace manual dedicated-server, multiplayer, Anvil GUI, Carry On/Inventory Interactions compatibility, or client-side visual testing.

## Stage 4.1 — Universal LivingEntity Combat, Boss Victory Flow & Parry FX (18 December 2026)

- Generalize Oathstrike Lunge, Whirlwind, critical bonus damage, and Samsara; Preservation Shield effects; and Oathvolley Rapid Fire, Skyfall, and Pinning Bolt to server-side `LivingEntity`. `ServerPlayer` retains existing quest/progress and UUID ownership validation; non-player entities activate from the enchantment level on equipped items.
- Give The Fallen Oathkeeper a persistent offhand Shield across all five loadouts, with Unbreaking V, Thorns V, and Preservation V. The AI actively raises the Shield while guarding/anticipating pressure and re-equips it if lost or broken.
- Route boss Lunge, Whirlwind, Rapid Fire, Skyfall, and Pinning Bolt through the same shared executors used by players.
- Add a persistent 100-tick victory phase: title/subtitle, victory sound, Totem/Soul-Fire/End-Rod particles, UUID-bound Sigil drop and magnet pickup, Soulbound fallback when inventory is full, then return teleport. Reconnect recovery is preserved.
- Strengthen Void Arena cleanup to discard every non-player LivingEntity and projectile in the loaded dimension before a new duel and while idle; Sigil item drops remain protected.
- Increase successful Parry (G) impact feedback with 40 CRIT, 28 ENCHANTED_HIT, 18 SOUL_FIRE_FLAME, and 3 SWEEP_ATTACK particles, plus layered loud Parry/Anvil Land/Anvil Use metal sounds at the collision point.
- Migrate Heirloom and Sigil to registered `arcanevault:` item IDs, with rarity colors, multi-line EN/ID lore and item definitions. Preserve compatibility with marked legacy Echo Shard/Nether Star items.
- Remove the one-weapon-per-category restriction; every Oathbound weapon has an independent UUID. Keep Diamond and Netherite Sword eligible for Stage 4, including Diamond-to-Netherite identity preservation through Smithing.
- Harden Anvil Final Forging against GUI/mod interception with the early block-use callback and priority-2000 `BlockBehaviour` Mixin; retain `/arcanevault forge final` as the radius-5 command fallback.
- AV-Build Build #690: **SUCCESS**. GameTest #536: **SUCCESS — 149/149 required tests passed**. Resource validation and release artifact verification also passed.
- Source commit: `2f16de41601e2ae636eb60829bcf82f4fc34ae11`. AV-Build snapshot commit: `21165c64492e262c3132c07d0840d790df3c63f4`.
- Release JAR: `arcane-vault-2.7.0.jar`, SHA-256 `7b155b9a434b8fca707d8fd1c32d81f11a0910ff887149a5f6a0290176fcc365`.
- CI does not replace dedicated-server, multiplayer, and client-side visual playtesting.

## Stage 4 — Final Forging & Oathkeeper's Sigil Protection (18 December 2026)

- Add direct **Shift + Right Click on an Anvil** Final Forging for the registered Oathbound Sword. The server validates the sword UUID, registered owner UUID, matching Oathkeeper's Sigil binding, completed Stage 3 Sigil claim, and exact Oathstrike IV prerequisite.
- Consume exactly one matching Sigil, permanently upgrade `arcanevault:oathstrike` to Level V, and persist `stage4_ascended` in `OathboundSavedData` plus the sword's custom-data component and ascended lore.
- Play the Anvil impact and thunder accent with gold/soul-flame particles. Reject a second forge attempt and prevent an ascended sword from reopening the Stage 3 duel portal or command flow.
- Protect the Nether-Star-based Sigil from Beacon payment, vanilla crafting-result extraction/ingredient consumption, furnace ingredient/fuel slots, and small non-Oathbound transaction inputs. Existing dropped-item protection remains in place.
- Add three Stage 4 GameTests covering Beacon/crafting/furnace protection, successful owner-and-sword-bound forging with Sigil consumption and permanent Oathstrike V, repeat-forge rejection, and mismatched sword/owner UUID rejection.
- AV-Build Build #673: **SUCCESS**. AV-Build GameTest #519: **SUCCESS — 141/141 required tests passed**.
- Verified artifact: `arcane-vault-2.7.0.jar`, SHA-256 `9a06bc5cea2035964fa909d4579c8e789aa3127a3be03f5df96552aa787ce746`.
- Automated CI does not replace manual dedicated-server, in-game Anvil interaction, and multiplayer validation.

## Stage 3 — Parry Impact FX & Oathbound Quest Admin Tools (18 December 2026)

- Restore sharp metallic parry audio and collision-point visual feedback: the registered Oathstrike parry sound, a high-pitched anvil-metal accent, Crit/Enchanted Hit sparks, and a Sweep impact particle. The client pose remains on the player's main-hand arm; no offhand swing or animation path is added.
- Preserve Stage 2 combat values: a successful parry still deals **0 damage**, applies **Blindness for 30 ticks**, and grants **1.5× Vulnerable for 30 ticks**. No cooldown, knockback, projectile-deflection, or Stage 1/Stage 3 Core progression behavior is intentionally changed.
- Add OP level 2+ /arcanevault quest administration/testing commands: complete, status, reset, ready, five set commands, and five add commands (**14 executable sub-commands** total).
- quest complete operates on the held Diamond/Netherite Sword. It creates an Oathbound UUID only for an unmarked eligible sword, never replaces an existing marked identity, and fills the five UUID-bound Stage 2 counters to **5 Raids / 500 hostile kills / 100 Shield blocks / 100 Illager kills / 50 Zombie Villager cures**.
- Add GameTests for automatic sword identity initialization, all five exact quest caps, idempotent completion, the full admin command set, and OP permission gating.
- Register FallenOathkeeperGameTests in src/gametest/resources/fabric.mod.json. This activates the Stage 3 gate, Trial Oathstrike restoration, Adaptive Counter, boss loadout/phase, Sigil, and new quest-command tests in the official Fabric GameTest run.
- Source commit: 51a746a1438bac7f650dade2897927e60bd1ad1d; AV-Build snapshot: 3a827e818bf2a50cc060d42331f46c215540ff10.
- AV-Build Build #621: **SUCCESS** ([run 50221118582](https://github.com/Usuup/AV-Build/actions/runs/50221118582)).
- AV-Build GameTest #467: **SUCCESS — 132/132 required tests passed** ([run 50221118462](https://github.com/Usuup/AV-Build/actions/runs/50221118462)).
- Artifact: AV-test-Oathbound-Stage2-Combat-Revision; JAR arcane-vault-2.7.0.jar, **398,662 bytes**, SHA-256 77091f716a906b66d5f2768dff984d498aef3a285a36f0e1a8dbd577522e7c6c.
- Automated CI does not replace manual in-game, dedicated-server, Punchy compatibility, and multiplayer validation.

## Stage 3 Core — Knight's Trial & The Fallen Oathkeeper (18 December 2026)

- Add the Shift + Right Click vanilla Anvil entry gate and `/arcanevault arena confirm`; entry requires all five Stage 2 quests completed for the exact Oathbound sword UUID. Add `/arcanevault arena surrender`.
- Persist the challenger's original dimension/position and duel record in overworld `SavedData`. Apply temporary Oathstrike V with the `TrialOathstrike` custom-data marker and preserve the original Oathstrike level.
- Restore the original enchantment from the player's inventory, offhand, ender chest, and loaded dropped-item entities on victory, death, surrender, arena exit, disconnect, and recovery after re-login.
- Spawn **The Fallen Oathkeeper** as a 300-HP Skeleton host at the altar, with full Netherite armor (Protection IV + Unbreaking X), 0.7 knockback resistance, a dedicated boss bar, and two phases.
- Add five synchronized weapon loadouts and fifteen named skills. Adaptive Counter uses shield-block, attack, ranged-distance, and passive-movement signals with the approved 6-second / 4-second weapon-swap cooldowns.
- Add 20-tick heavy-attack telegraphs, Trial Oathstrike V parry resolution, Crossbow projectile skills, Oath Wall guard, and Deflect Stance.
- Add one Oathkeeper's Sigil bound to the challenger sword UUID, persistent one-time claim tracking, and Item Entity protection against fire, void-tagged damage, explosions, and despawn.
- Add `FallenOathkeeperGameTests.java` for the UUID-bound five-quest gate, original Trial Oathstrike restoration, Adaptive Counter thresholds, boss attributes/equipment/phases, and sigil idempotency.
- Verified source commit: `bd26ddfd154e273fe5a427dc5826ca92f2a24b41`; AV-Build snapshot: `9ff6f55b11a1622f122a78eb2f1082d3dbbb322a`.
- AV-Build Build #615: **SUCCESS** ([run 50212180584](https://github.com/Usuup/AV-Build/actions/runs/50212180584)).
- AV-Build GameTest #461: **SUCCESS — 125/125 required tests passed** ([run 50212180597](https://github.com/Usuup/AV-Build/actions/runs/50212180597)).
- CI does not replace manual dedicated-server and multiplayer validation; Stage 2 behavior remains unchanged apart from a read-only parry-window query used by Stage 3.

## 2.7.0 Stable — Stage 2 Final Parry Counter (18 December 2026)\n\n- Successful player Hold Parry now applies 30 ticks of Blindness and a 30-tick Parry Vulnerable state to the attacker; positive damage received during that state is multiplied by 1.5×.\n- The counter buff is restricted to player Hold Parry. Boss/non-player parry resolution does not grant the buff to its attacker.\n- Parry remains free of Slowness and MOVEMENT_SPEED modifiers. Existing knockback, projectile deflection, cooldown and attribution behavior are preserved.\n- Regression coverage verifies the 30-tick effect, 1.5× incoming damage, and absence of Slowness/speed modifiers.\n- Verified source SHA: `2bc21ce47c023628b741f8fea772b8ab5ad44bb9`; AV-Build snapshot: `7ebcc34d0e96e0eac2cdaa439421bc668041613e`.\n- Build #595 SUCCESS (run `50189478700`); GameTest #441 SUCCESS (**122/122 required tests passed**, run `50189478743`).\n- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` (309,187 bytes), SHA-256 `acd9d700d95550e503851b086a68f0c207b3180787f57eff8d967f12768c8927`.\n- Manual in-game and multiplayer playtesting remains separate. Stage 3 boss code is not part of this release.\n\n## 2.7.0 — Oathbound Stage 2: The Five Oaths

### Included
- Add five parallel UUID-bound quests: Defender of the Realm (5 Raid victories), Slayer's Duty (500 hostile melee kills), Shield of the Realm (100 successful blocks with Preservation III Shield offhand and Oathbound Sword mainhand), Guardian of the Village (100 AbstractIllager kills), and A Cure for the Plague (50 successful Zombie Villager cures).
- Award multiplayer Raid progress to eligible players in the Raid's vanilla participant area, idempotently keyed by dimension + Raid ID.
- Credit Illager final blows to Slayer's Duty and Guardian of the Village at most once per death. Illusioner is included through AbstractIllager; Witch and Ravager are excluded from Guardian.
- Capture the Sword UUID when Zombie Villager curing starts and credit the cure only after successful conversion, even if the initiating player logs out.
- Persist quest progress, Raid idempotency keys, and cure contexts in OathboundSavedData with backward-compatible codec defaults.
- Add server-authoritative Sword tooltip sync and five Advancement milestones. No item or XP rewards are added.
- Expose a server-side Stage 3 gate that validates all five counters against the same registered Sword UUID and current ownership. Stage 3 and Stage 4 are not implemented.

### Verification
- **Build #493:** passed on AV-Build (run `49774685931`), release profile, resource validation, packaged-JAR validation and upload passed.
- **GameTest #339:** **117/117 required tests passed** (run `49774685859`).
- **JAR:** `arcane-vault-2.7.0.jar`, 281,332 bytes; SHA-256 `cc5d23d6d2bd541178cac6ff324f784e1e2d99bcf94ee1555ff4f504e872be64`.
- **JAR inspection:** mod ID `arcanevault`, version `2.7.0`, Java 25 / Minecraft 26.3 / Fabric Loader 0.20.1 / Fabric API 0.167.0+26.3, release profile; all Stage 2 quest classes, mixins and five Advancement JSON files are present.
- **Source runtime commit:** `0d932578446290e01d084ecd8e6ea5804f0c3de6`; **mirror runtime commit:** `8f8e5511c174829f3b5f4534b747ed8e1ec1d220`.
- Manual multiplayer verification remains pending; CI does not replace a live two-player server test.



## 2.7.0 — Stage 2 combat update (17 December 2026)
- Remnant now uses Oathstrike V and switches between its sword and backup crossbow through an internal single-hand loadout; offhand remains empty.
- Parry sound event volume increased to 1.45 while retaining the existing sound asset.
- Stage 3 and Stage 4 remain out of scope.


## 2.7.0 — Oathvolley & Remnant final tuning
- Added Oathvolley I–III for crossbows, with server-authoritative Rapid Fire, predictive aiming, Skyfall Volley, Pinning Bolt, cooldown/charge HUD sync, and dedicated keybinds.
- Added directional ZZZ-style Oathstrike attack telegraph, short Glowing/FLASH feedback, and targeted high-pitch chime.
- Tuned The Oathbound Remnant to Oathstrike V + Oathvolley III, 1.5x boss ability scaling, phase-based boss bar, strafing/ranged retreat, melee strafe, and return-to-spawn behavior.
- Kept Stage 3 and Stage 4 out of scope.


## 2.7.0 — Oathbound Stage 2 combat overhaul (17 December 2026)
- Task 2: Rapid Fire velocity 3.15F, inaccuracy 0.25F, predictive aiming and Crossbow enchantment synergies; Skyfall and Pinning tuning.
- Task 3: target-only forced ZZZ telegraph particles, attacker Glowing and high-pitch anvil chime.
- Task 4: manual Remnant targeting foundation, vanilla goal-selector removal, 34-block aggro acquisition, 1,000-tick idle timer, two-layer 120-point territory ring and phase-two death XP reward.
- Task 5: regression GameTests for selector removal, Rapid Fire values, Quick Charge / Multishot timing and uncharged Crossbow handling.
- Stage 3 and Stage 4 remain out of scope. CI verification for this snapshot is pending.


## 2.7.0 — Stage 2 combat follow-up (17 December 2026)
- Source commit `7248af3921f38803b0d41e267d8126de9c7eec48` completes the follow-up for the three-tick telegraph, Remnant Sharpness V, HurtBy 2× retaliation, 85% low-health Lunge, and SavedData AI state persistence.
- Added regression GameTests for telegraph tick progression, SavedData state round-trip, the 1,000-tick return threshold, final phase-two +20 XP levels, Sharpness V and Lunge probability boundaries.
- The telegraph queue emits exactly one forced particle batch per server tick for three consecutive ticks.
- Stage 3 and Stage 4 remain untouched. Final CI verification is pending.

- Follow-up compile correction: imported `ServerPlayer` in the new Remnant XP GameTest fixture; no gameplay behavior changed.


### Final follow-up verification
- Latest source commit: `305f8ec8ceb1ce29391d0defbc22662ed5ee344d`.
- AV-Build Build #555: **SUCCESS** — run `50027263958`.
- AV-Build GameTest #401: **SUCCESS**, **141/141 required tests passed** — run `50027263967`.
- The release-profile artifact was built, inspected and uploaded by Build #555. Stage 3 and Stage 4 remain untouched.

- Extended Remnant AI persistence to include internal Lunge charge count, last-use tick and recharge deadline; added a regression test for restoring those cooldown values.


### Final persistence completion verification
- Latest source snapshot: `2cfe22aa904e3be37a98b76e87ee0477c7b1eb8d`.
- Remnant SavedData now preserves Lunge charge count, last-use tick and recharge deadline in addition to home position, return timer, phase, attack cooldowns, HurtBy target and aggro mode.
- AV-Build Build #557: **SUCCESS** (run `50028213407`).
- AV-Build GameTest #403: **SUCCESS**, **142/142 required tests passed** (run `50028213275`).

- HurtBy retaliation now forces the Remnant into sword pursuit instead of ranged retreat; a regression test verifies the 2× multiplier remains active only while the attacking mob is alive.


### Final HurtBy retaliation verification
- Latest source commit: `929702df848a8d29a687c481bc7f9108983ccc5a`; mob HurtBy targets now force sword pursuit, and the 2× multiplier ends when the attacker dies.
- Build #559: **SUCCESS** — run `50029092971`.
- GameTest #405: **SUCCESS**, **143/143 required tests passed** — run `50029092961`.

## 2.7.0 — Stage 3 Watchdog Freeze & Anvil Portal Hotfix (18 December 2026)

- Source commit: `01f19be45fc14a39d8badc2bd1144cdd0b3d67df`.
- Removed the live world-wide entity scan from `OathkeeperStage3Service.tick()`. Active boss lookup now uses the duel's boss UUID, and target selection uses the filtered active-player list.
- Capped dropped Trial Oathstrike item restoration scans at 4096 loaded entities per dimension.
- Fixed Shift + right-click Anvil delegation: all three vanilla Anvil states are supported; Alveus keeps priority only when it is actively repairing durability, otherwise the Stage 3 interaction is allowed to consume the click with `SUCCESS`.
- `/arcanevault arena confirm` now requires a Stage 3-ready held Oathbound sword and an Anvil within five blocks, so it can be used even if a mod intercepts the original click.
- Preserved the existing parry feedback path: sharp metal/shield impact sounds and CRIT, ENCHANTED_HIT, and SWEEP particles at the collision point. The client parry pose remains on the player's main arm only. Stage 2 parry values remain 0 damage, Blindness 30 ticks, and 1.5x vulnerability for 30 ticks.
- Retained the OP level 2+ `/arcanevault quest complete` command and its UUID-bound five-quest completion behavior.
- Added regression coverage for Anvil portal conditions, the five-block confirm fallback, and 200 bounded encounter-controller iterations with repeated projectile spawns.
- AV-Build mirror commit: `53a470f63c4285a80eace9f8a8c708b401589bea`.
- Build #627: **SUCCESS** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50235488553).
- GameTest #473: **SUCCESS**, **135/135 required tests passed** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50235488510).
- Verified JAR: `arcane-vault-2.7.0.jar`, 399,694 bytes, SHA-256 `2660ac52d9c1d42cf74c75789ea70e3c3662b49dbcf39c3a82ec11d8124e0789`.

**Verification boundary:** CI confirms compilation, packaging, structural checks, and the registered GameTest suite. A dedicated-server reproduction of the original watchdog freeze, a real multiplayer duel, Alveus/Punchy compatibility, and live client feedback still require in-game validation. No hardware-independent promise of a sub-1 ms tick duration is made; the unbounded entity iteration has been removed from the active tick path.


## 2.7.0 — Oathbound Forge Ownership & Contextual Fallen Oathkeeper AI (18 December 2026)

- Source implementation commit: `694e5dc255d15164f0287e758857eeb314c8a7f8`; final GameTest fixture commit: `23fed334dc3562996011feb7dc52c347ad53a1f1`.
- Added persisted `Player UUID + WeaponCategory -> Weapon UUID` ownership in `OathboundSavedData` for SWORD, AXE, SHIELD, HOE, and CROSSBOW. The current forging flow supports SWORD and blocks a player's second Sword forge with a clear chat message.
- Added OP2+ `/arcanevault oathbound reset [player]`. It clears that player's forge/category history and unmarks their registered Sword items in inventory/Ender Chest; reset is refused while the player has an active Stage 3 Trial.
- Stage 2 quest progress, Anvil portal entry, Trial Oathstrike V restoration, and Oathkeeper's Sigil reward now validate that the Sword UUID belongs to the current player. Stage 2 quest actions use the owned Sword in the main hand.
- Added boss/session cleanup before each new Fallen Oathkeeper spawn and an idle-arena cleanup sweep every 20 ticks. The bounded Void Arena query removes non-player living entities and projectiles in the arena region, including leftovers after a server restart.
- Upgraded The Fallen Oathkeeper using The Oathbound Remnant's target-validation/navigation approach. Weapon choice now uses range, line of sight, player shield/ranged behavior, recent weapon-use counters, and Adaptive Counter.
- Added five enchanted boss loadouts and contextual selection across all 15 skills. Skill pacing is 35–45 ticks in Phase 1 and 20–30 ticks in Phase 2; the 20-tick heavy-attack telegraph remains unchanged.
- Added active implementation notes in `docs/STAGE3_FALLEN_OATHKEEPER_AI.md`. Stage 1, Stage 2, and Trial Oathstrike V behavior remain preserved.
- AV-Build snapshot commit: `ea79eddb5227e80fb08c4d4ca003427af13b68fa`.
- Build #633: **SUCCESS** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50243472291).
- GameTest #479: **SUCCESS**, **138/138 required tests passed** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50243472398).
- Verified JAR: `arcane-vault-2.7.0.jar`, 411,001 bytes, SHA-256 `07e9f53195ddb24dcb48a10f647e27bb61e21383474427bc479ef1ad1c545b42`.

**Verification boundary:** CI verifies compilation, packaging, ownership/quest/AI regression tests, loadout enchantments, loaded Crossbow visual data, boss cleanup, and contextual weapon/skill decisions. Dedicated-server crash recovery, live multiplayer, Alveus/Punchy compatibility, and client-side visuals still need in-game validation.


### Final Adaptive Counter follow-up — 18 December 2026
- Final source code commit: `b851ffcf27daf594aeed277a0c7492487f69849d`; active AI document also clarifies that a main-hand Bow/Crossbow triggers an immediate Crossbow response at any distance.
- Fixed the Hoe-heavy-player counter path so Adaptive Counter can explicitly select Sword (the default contextual weapon) for 100 ticks instead of accidentally retaining a previous counter weapon.
- Final AV-Build snapshot: `11659e2bad210d948609bf2d1c58d541f26222c7`.
- Final Build #635: **SUCCESS** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50244306744).
- Final GameTest #481: **SUCCESS**, **138/138 required tests passed** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50244306800).
- Final JAR: 411,036 bytes, SHA-256 `97885ad9a587e409b6d2c83f06a0e6dcc824487f8b6eaf4cd3039bfea0072496`.


## 2.7.0 — Overworld Sanctuary Scattered Ruins (20 December 2026)

- Reuse the existing `oathkeeper_arena.nbt` unchanged and split its 98 × 98 XZ footprint into 400 deterministic 5 × 5 source fragments.
- Scatter fragments across a 21 × 21 grid with 7-block pitch (2-block minimum gaps), 32 spare cells, and a central 3 × 3 clearance for the Gate.
- Keep one uniform floor Y and preserve the visible local Y=120–134 template layers; buried layers below the authored floor remain in natural terrain. Automatic site height is sampled from terrain noise without loading the target chunk; manual placement requires the target chunk to be loaded.
- Preserve Soul Lanterns and block-entity NBT, omit ordinary lanterns/air, and never replace solid target blocks.
- Persist plans and per-fragment completion state. Place fragments incrementally as chunks naturally load, with a three-fragment-per-tick processing budget; do not force-load chunks.
- Enforce 500-block player clearance from the nearest scatter-field edge at plan selection, while retaining the existing 5,000-block world-spawn and inter-Sanctuary spacing.
- Update the central Gate with a Gold Block base, Crying Obsidian pedestal, persistent Netherite Sword display, and the existing five unlit emblems.
- No changes to Oathstrike, Fallen Oathkeeper, Void Arena, or the source NBT template.


**Final automated verification (20 December 2026):** Build #870 SUCCESS; GameTest #716 SUCCESS — **193/193 required tests passed**, including all six registered Sanctuary tests. [Build #870](https://github.com/Usuup/AV-Build/actions/runs/50588527589) · [GameTest #716](https://github.com/Usuup/AV-Build/actions/runs/50588527638). Artifact [ID 17350866800](https://github.com/Usuup/AV-Build/actions/runs/50588527589/artifacts/17350866800); ZIP SHA-256 `15cea1349186cb513fbb01c50337cea1525af6d69f653f2b6c19a716e0cac897`.


## 3.0.0 — Shared block-breaking durability guard

- Centralized main-hand tool durability handling for Timber and Veinminer in `BlockBreakingToolDurability`, with a public mode-agnostic API ready for future SMS selectors.
- Cancel the vanilla trigger break in Fabric BEFORE when an active block-breaking mode holds a damageable tool with one durability remaining; synchronize the inventory menu immediately.
- A `ServerPlayerGameMode.destroyBlock` tail hook starts the chain only after vanilla has applied trigger-block durability, avoiding an AFTER-event ordering race. Every chained step reads the current main-hand stack and stops at one durability. Normal `hurtAndBreak` remains the damage path; a pre-call backup restores a tool that would otherwise break at one durability.
- Preserve Penchant's native durability-progress hook on the restored backup when the original stack is consumed by a break. Unbreaking remains part of the normal Minecraft damage calculation.
- Harvester is deliberately excluded; Hoe durability remains unchanged.
- Added real `ServerPlayerGameMode.destroyBlock` GameTests for Axe/Timber and Pickaxe/Veinminer at one, two, and three durability, Unbreaking/Penchant progress, greater-than-one durability modifiers, and future-selector helper reuse.


## [3.0.0-A2] — Smart Mine Selector (23 December 2026)

- Added the permanent Utility-branch Smart Mine Selector advancement. It unlocks after the player obtains a Pickaxe or Shovel and is never consumed; the per-player toggle starts OFF on login.
- Added the V keybind in Controls (Minecraft's `InputConstants.KEY_V`, the mapped `GLFW.GLFW_KEY_V` code) and server-authoritative UUID toggle state with action-bar feedback.
- SMS activates only for Sneak + Break on an eligible tagged target while unlocked and ON. It scans exact same-Block-ID neighbors in all 26 directions, without force-loading chunks.
- The data-driven tag contains exactly seven local insertion-pocket blocks: Granite, Diorite, Andesite, Tuff, Calcite (Pickaxe); Gravel and Clay (Shovel). Terrain blocks, ores, logs, and processed building blocks are excluded.
- Connected work uses a per-player server-tick queue capped at 32 blocks per tick and 512 blocks per action, with a bounded scan/frontier. Player-placed target blocks remain eligible; placement-marker data does not gate SMS or Broadwork.
- Chain drops use vanilla `Block.getDrops(state, level, pos, blockEntity, player, tool.copy())`, preserving Silk Touch/Fortune and other enchantments; item entities are split to each stack's maximum size.
- Reuses `BlockBreakingToolDurability`: BEFORE cancels a trigger at one durability, each chain step stops at one, normal `hurtAndBreak` and its equipment-broken callback are retained, and inventory changes are broadcast. Penchant/Unbreaking remain on the normal pipeline.
- ToolTalentPreview is sent only when SMS is permanently unlocked and ON. Min3 remains deferred; no weapon/armor, arena NBT, Soul Lantern Wall, or stable/2.9.0 changes.
- AV-Build Build #1132 and GameTest #978 both passed for release and test-100; each GameTest profile passed 232/232 required tests.


## [3.0.0-A3] — Broadwork (23 December 2026)

- Replaced the planned Min3/Mine3 talent with Broadwork in the Utility branch. It permanently unlocks when a player obtains any Pickaxe, Axe, Shovel, or Hoe; its per-UUID toggle defaults OFF and uses Left Alt in Controls.
- Broadwork does not require Sneak. Sneak remains reserved for the existing SMS/Harvester/Timber interactions so their triggers do not overlap.
- Shared `BroadworkArea` geometry is used for server actions and Talent previews. Yaw is divided into Minecraft's four facing quadrants; pitch >=45° selects horizontal X-Z, otherwise the vertical plane is X-Y for North/South and Z-Y for East/West.
- Left-click breaks up to nine tool-compatible blocks using a server queue capped at four chain blocks per tick and nine total per action. The vanilla trigger block is counted as the center.
- Right-click applies the held tool's vanilla `ItemStack.useOn(UseOnContext)` interaction to up to nine blocks. Successful state changes preserve vanilla sounds/particles and consume durability through the shared durability helper.
- Both Broadwork actions intentionally include player-placed blocks and do not consult safeplace/placement-marker data. Timber's player-placed tree protection is unchanged.
- Chain drops use vanilla `Block.getDrops` with the block entity, player, and a complete enchanted tool copy; Silk Touch suppresses ore XP, Fortune remains effective, and stacks are split at their maximum size.
- SMS is also corrected to allow eligible player-placed blocks in its trigger, chain, and preview paths. Its seven-block tag and 26-direction exact-Block-ID matching remain unchanged.
- Added GameTests for UUID toggle isolation, tool requirements, four yaw quadrants, pitch plane selection, queued left-click breaking, Axe stripping on nine player-placed logs, Silk Touch/Fortune, and final-durability protection. SMS player-placed behavior is covered as well.
- AV-Build Build #1139 and GameTest #985 passed for both release and test-100; each GameTest profile passed 238/238 required tests.


## [3.0.0-A4] — Broadwork orientation override & visibility (24 December 2026)

- Added per-player AUTO / HORIZONTAL / VERTICAL plane mode, default AUTO at login. Ctrl + the currently bound Broadwork key cycles modes without toggling Broadwork; the normal key press still toggles ON/OFF. The key remains remappable in Controls (default Left Alt).
- AUTO now uses absolute camera pitch: abs(pitch) >= 45° selects horizontal X-Z for looking up or down. At shallow pitch, UP/DOWN hit faces select horizontal X-Z; side faces select the yaw-quadrant vertical plane.
- Added a shared five-point OUTLINE ray visibility check (face center + four inset corners) from the player's eye with Fluid.NONE. Fully occluded cells are skipped without drops, state changes, durability cost, or preview highlight; the primary aimed block remains allowed.
- Applied the same visibility rule to left-break queue, right-click tool interactions, server preview generation, and client Broadwork preview rendering.
- Added GameTests for mode cycling, pitch -65°, shallow UP/DOWN hit faces, forced plane overrides, fully blocked and single-corner-visible candidates, and right-click durability behavior.
- AV-Build Build #1149 and GameTest #995 passed for release and test-100; each GameTest profile passed 241/241 required tests.


## ArcaneVault 3.0.0-A6 — Universal Talent node info panel

- Replaced long floating tooltips on every `arcanevault:talent_tree/**` node with the same title + Left Shift / Left Ctrl hints.
- Added a fixed bottom-left information panel inside the Advancement frame. Shift shows the complete advancement display description; Ctrl lists every criterion and its individual 0/1 state from vanilla client advancement progress.
- Panel content is wrapped with `Font.split(..., viewportWidth)`, clipped to its viewport, scrollable with the mouse wheel, and displays a thin scrollbar only when content exceeds the viewport. Scroll resets when the hovered node or modifier mode changes.
- Corrected Broadwork's description to document the AUTO pitch threshold, UP/DOWN hit-face rule, shallow side-face yaw quadrants, and Ctrl + Broadwork keybind override.
- No talent unlock criteria, progression, rewards, tool requirements, or gameplay mechanics were changed.


## ArcaneVault 3.0.0-A7 — Ground Item Clumps client raycast and rendering

- Replaced the old vanilla crosshair-result name-tag hook with a strict client raycast from the player's eye to six blocks, clipping OUTLINE blocks first and testing inflated ItemEntity AABBs only before the block hit.
- Added explicit server-to-client clump-total synchronization on entity tracking start and every authoritative count update, with client cache cleanup on entity unload/discard and disconnect.
- Added a separate world-space billboard label through Fabric 26.3 `LevelRenderEvents.COLLECT_SUBMITS`, using the vanilla name-tag background. The item name is white and the ` x<Total>` suffix is gold.
- The label uses the synchronized total rather than the vanilla visible ItemStack count and never mutates ItemEntity.customName.
- Existing merge eligibility, non-stackable filtering, player pickup, Hopper transfer, and portal/dimension transfer logic are preserved.
- Added GameTests for blocked/visible raycasts, strict block-distance ties, color formatting/customName preservation, and client cache update/cleanup.
- AV-Build Build #1189 SUCCESS and GameTests #1035 SUCCESS for release and test-100; each GameTest profile passed 266/266 required tests.
- Release artifact ID `17761279257`; extracted JAR size 1,751,838 bytes; SHA-256 `ea75faa1c61bb842bace7d5325b10cdc0d32c362abac6add3063cef4125df123`.
- Automated verification does not replace manual client startup, visual placement/occlusion, or live multiplayer packet testing.


## ArcaneVault 3.0.0 — Named loot visibility and Hoardhold reserve eligibility

- Built-in drop labels now cover every nearby ItemEntity, including ordinary single-item and stack-sized drops. The label total comes from the Ground Item Clumps attachment when present and otherwise falls back to the vanilla ItemStack count.
- Replaced crosshair-facing selection with independent eye-to-item-center line-of-sight raycasts for every ItemEntity within 64 blocks. Each ray uses OUTLINE blocks and Fluid.NONE; a solid block before the item suppresses only that item's label. All visible candidates are rendered, not only the nearest one.
- The floating label uses opaque white item-name text, opaque gold ` x<Total>`, packed full-bright light `0x00F000F0`, and the vanilla translucent nametag background. It remains separate from ItemEntity.customName.
- Hoardhold keeps its existing seven-level click-to-upgrade progression, UUID-persistent state, two bounded component-identity drawers, automatic refill, death-drop rules, and Left Ctrl requirement panel. Drawer admission now rejects food/consumable stacks in addition to non-stackable items.
- Added GameTests for ordinary count-one/count-32 labels, all-visible-items behavior without facing the drops, 64-block ray range, wall occlusion, ARGB alpha/full-bright constants, customName preservation, and finished-food rejection by Hoardhold.
- Existing Ground Item Clumps merge, non-stackable filter, partial pickup, Hopper, and dimension-transfer behavior remains unchanged.


## ArcaneVault 3.0.0-A7 — Named loot 64-block visibility and bright text (24 December 2026)

- Increased built-in named-loot detection from 8 to 64 blocks while retaining per-ItemEntity eye-to-center line-of-sight raycasts with OUTLINE blocks and Fluid.NONE; player facing direction remains irrelevant.
- Kept the inclusive 64.0-block boundary and added a regression check for items just beyond the boundary.
- Verified vanilla ItemEntity client tracking remains six chunks (96 blocks), exceeding the 64-block label radius. The existing START_TRACKING initial payload, authoritative total updates, and client cache lifecycle remain in place.
- Replaced the normal name-tag text submission with explicit billboard text/background submissions using Font.DisplayMode.SEE_THROUGH and LightCoordsUtil.FULL_BRIGHT. This avoids dimming from block light and entity shadows while retaining opaque styled white/gold text and a translucent black backing.
- Added GameTest coverage for the exact 64.0-block boundary, rejection beyond 64, and the ItemEntity tracking-range prerequisite.

- Final CI: AV-Build Build #1199 SUCCESS and Fabric GameTests #1045 SUCCESS; both release and test-100 profiles passed 269/269 required tests.


## ArcaneVault 3.0.0 — Sanctuary template replacement

- Replaced the legacy Overworld Sanctuary fragment/scatter and synthesized Gate pedestal implementation with a separate `arcanevault:sanctuary` template pipeline.
- The new template contract is `src/main/resources/data/arcanevault/structure/sanctuary.nbt`. The marker is discovered by scanning template blocks for `minecraft:crying_obsidian`; its local X/Y/Z are derived from the marker nearest the template's geometric center, with no hard-coded Y coordinate.
- The anchor is at least 1,000 horizontal blocks from world spawn. Candidate footprints retain 500-block clearance from living players and must fit inside world/build bounds.
- Generation remains lazy and non-forcing: it starts within 512 blocks, waits for all footprint chunks to be naturally loaded, preflights every target before placing any part, and records chunk completion for restart-safe continuation.
- Preflight rejects the whole candidate if any target would overwrite a non-replaceable block, fluid, block entity, ore, or existing structure. No partial placement starts after a failed preflight.
- Removed Sanctuary-created Gate geometry, rune lamps, and sword display entities. Existing Stage 3 Oathkeeper UUID/quest/confirmation/teleport flow now activates only from the dynamically registered crying-obsidian marker.
- The original `oathkeeper_arena.nbt` is untouched and remains exclusively available to `VoidArenaService`; Sanctuary generation no longer references it.
- The new `sanctuary.nbt` binary was not present in the repository or the user's Library during implementation. Until that exact file is installed at the documented path, Sanctuary generation safely remains disabled while the rest of the mod builds normally.


## [3.0.0-A20] — Client KeyMapping category registration

### Fixed
- Centralized the four ArcaneVault client key-mapping categories in `ArcaneVaultKeyCategories`.
- Reused the shared Utility category from Glowcap and Riftvault instead of registering `arcanevault:utility` twice.
- Updated Broadwork, Oathstrike, and Smart Mine Selector input classes to use their shared category constants.
- Added an AV-Build source guard to prevent category registration from drifting back into individual input classes.


## [3.0.0-A20] — ArcaneVault UI/UX roadmap

- Added `ROADMAP.md` with a Work Breakdown Structure for the Riftvault inventory experience, a dedicated Talent interface, and integration/release verification.
- Prioritized the Riftvault visual/layout repair as Phase 1; Talent Interface redesign is Phase 2.
- Recorded UI acceptance criteria and preserved existing storage, advancement authority, and project safety constraints. Planning only; no gameplay or UI implementation changed in this documentation commit.


## [3.0.0-A20] — Riftvault UI Phase 1

- Added visible 18×18 slot cells for every Riftvault storage slot and player inventory slot, including empty slots.
- Separated the storage and player inventory sections with dedicated localized headings, capacity text, panel backgrounds, and a divider.
- Moved the inventory Riftvault button outside the inventory bounds to the left edge to avoid covering crafting controls and other inventory widgets.
- Kept the existing server-authoritative menu, storage attachment, capacity progression, and transfer behavior unchanged.
- Updated `ROADMAP.md`: audit and the first slot/section presentation tasks are implemented; visual playtest and responsive tab integration remain pending.


## [3.0.0-A20] — Riftvault vanilla GUI polish

- Removed the redundant Riftvault Storage and Player Inventory section headings; retained a compact unlocked-slot capacity indicator.
- Replaced hard-coded panel and slot fills with Minecraft's vanilla generic chest background and GUI slot sprite, including a vanilla slot sprite for the seventh storage row.
- Replaced the text-only inventory launcher with a vanilla-styled button displaying the Ender Chest item icon and a localized tooltip.
- Changed Escape from Riftvault to close the server-side storage menu and return to the player's ordinary Inventory screen.
- Added docs/GUI_STYLE_GUIDE.md as the shared vanilla-first, resource-pack-aware visual standard for future custom ArcaneVault GUIs.


**Verification:** corrected source commit af0b8496828887ab9edaf900348ecb2a9a891fc1 passed AV-Build Build #1264 and Fabric GameTests #1110 (268/268 required tests in both profiles). Manual in-client visual and resource-pack verification remains pending.

## [3.0.0-A20] — Talent Interface vanilla Button navigation

- Replaced the Talent canvas's manual node hit-testing, free panning, and zoom controls with a fixed-gap grid of native Minecraft `Button` widgets. Every Talent node is registered through `addRenderableWidget`; clicking a node selects it and refreshes the right-hand detail panel.
- Added standard vertical mouse-wheel scrolling for the node grid. Filtering and search update the visible widget positions without changing the underlying Advancement tree or progression state.
- The detail-panel `UNLOCK` control is a native `Button`, enabled only for available nodes that support the existing manual-unlock request path. It sends the existing Talent unlock action and waits for server-authoritative Advancement progress to refresh the node status.
- Removed the legacy Advancement-screen/tab client mixins and their obsolete panel/zoom helpers. The vanilla Advancements screen no longer depends on the old Talent GUI hooks.
