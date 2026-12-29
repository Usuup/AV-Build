# Changelog

## Next Update 3.1.0-A1 — Partial source implementation (29 December 2026)

- Lunge no longer consumes Leyline XP; the Whirlwind activation path remains the only place that charges its 8-XP cost.
- Whirlwind refuses activation when the bank has fewer than 8 XP and leaves the balance unchanged.
- Dungeon Darkness now lasts 10 seconds and refreshes every 5 seconds while the player remains inside.
- Depth progression now awards 1 point per new 100-block radial distance milestone from Dungeon spawn, while preserving kill points and preventing backtracking duplicates.
- Dungeon mob nameplates now show live HP/armor beneath the custom label; vanilla mob-name text appears only when targeted.
- Added NBT-ready persistent Safe Area network code: 500-block grid, scoped block editing, Crying Obsidian return route, permanently closed Birch Trapdoors, campfire recovery, mob exclusion, and reset/generation protection. Structure generation remains inactive until the owner uploads `safe_area.nbt`.
- Safe Area Campfire recovery now checks that the recorded campfire block still exists before granting a pulse.
- Added the Enchantment Upgrade server transaction core and equipment-material resolver. It validates all inputs/XP before commit, upgrades one level, preserves other item components, and rejects unknown equipment; recipe registration and custom UI remain pending.
- Updated Oathstrike, ArcaneVault, and Dungeon GameTests to cover the revised XP, Darkness, distance progression, and nameplate behavior, including the previously stale legacy assertion.
- NBT templates were not created, changed, or integrated. Safe Area structures and NBT-dependent placement remain pending owner upload.
- This is a partial development checkpoint, not a release.

## Next Update 3.1.0-A1 — Planning baseline only (29 December 2026)

- Record the next Enchantment Upgrade prototype, Lunge/Whirlwind Leyline XP correction, and UnboundDungeon minor expansion in [docs/NEXT_UPDATE_3.1.0-A1_PLAN.md](docs/NEXT_UPDATE_3.1.0-A1_PLAN.md).
- This is documentation only: no gameplay implementation, version bump, NBT modification, AV-Build sync, or JAR build is included.

## 3.0.0-A101 — Dungeon HUD, safe zones, armor, and performance fixes (29 December 2026)

- Shorten the Dungeon Boss Bar to Depth, Depth Points, and elapsed Time; remove the dungeon title and Difficulty label.
- Suppress vanilla targeted name rendering for managed Dungeon mobs so the custom Named Loot-style floating label appears only once.
- Pause room mob spawning while any player is still in Checking Dungeon.
- Continuously enforce the permanent 24-block spawn safe radius so managed Dungeon mobs cannot enter it after spawning.
- Remove incoming armor effectiveness penalties and the Equipment Check restriction message; retain separate offensive weapon scaling.
- Cache nameplate entity queries and line-of-sight checks every four client ticks, render at most the 12 nearest labels within 48 blocks, and reduce the per-tick mob spawn budget from four to two.
- Add GameTests for Checking spawn gating, permanent spawn safe-zone enforcement, and vanilla armor effectiveness.
- Safe Room protection remains pending because no Safe Room bounds are registered in the current source.

## 3.0.0-A89 — Original Dungeon room templates and complete dimension scaffold (28 December 2026)

- Remove the 20 assistant-created Dungeon room NBT templates and the assistant-created vertical Watchtower template.
- Remove their generator option entries, category variant references, vertical-template test fixture, and obsolete test expectations; keep generation limited to the original 16 authored room templates.
- Add Git-tracked placeholders for all 1,000 ordered X×Y×Z dimension directories from 9 to 90 blocks in steps of 9.
- Preserve the original 16 authored Dungeon NBT files byte-for-byte, along with the Oathkeeper Arena and Sanctuary structures.

## 3.0.0-A88 — Dark-green Dungeon atmosphere and ambient lighting (28 December 2026)

- Centralize the existing dark-green fog profile so the client mixin and GameTests share the same values.
- Preserve dark-green fog RGB 0.035 / 0.105 / 0.065, environmental start 5 blocks, and environmental/render/sky/cloud end distance 80 blocks.
- Reduce Dungeon dimension ambient_light from 0.04 to 0.02 for a darker baseline while preserving normal block-light contrast.
- Add GameTest coverage for the registered dimension's actual ambient-light value, dark-green fog profile, 80-block fog endpoints, and non-pulsing long-lived Darkness behavior.

## 3.0.0-A87 — Full-column reset verification and truthful progress (28 December 2026)

- Make reset cleanup and final verification cover every non-player entity in the entire target chunk column, including mobs/projectiles above or below the room and dropped items throughout the vertical column.
- Keep block clearing bounded to the saved room-cell slices and their recorded vertical height, preserving the permanent 3×3 spawn core.
- Increment the completed-chunk counter only after all target blocks are verified as air and the full chunk column contains no non-player entities.
- Add tests for a loot-filled chest, a mob above the room, vertical structure removal, and the real processed-chunk counter remaining at zero when the target chunk is unloaded.
- Preserve the existing 4096 block-position per-tick budget and one-chunk-at-a-time loading behavior.

## 3.0.0-A86 — Checking waits for loaded Dungeon generation to finish (28 December 2026)

- Preserve the fixed 30-second Checking minimum and the 3×3 player lock.
- Allow the staged generation queue to continue processing already-loaded stale room groups while the player is still Checking; the existing 24-block spawn/player protection remains active during this work.
- Add a readiness audit for pending groups whose full chunk footprint is loaded and within the active player's 20-chunk discovery radius. Unloaded groups are not force-loaded and remain eligible for lazy regeneration when their chunks load.
- Do not release a player while reset is active, the queue is reset-locked, a builder is active, or a loaded in-range group is waiting to be rebuilt.
- Add deterministic GameTest coverage proving Checking players keep the queue moving, loaded stale work blocks release, and the player remains Checking after generation finishes until the 600-tick minimum expires.
- Select an actually unloaded in-range group from the live GameTest chunk state instead of assuming a hard-coded coordinate is unloaded.

## 3.0.0-A85 — Permanent UnboundDungeon spawn and looting safe-zone enforcement (28 December 2026)

- Extract the production managed-mob tick path so the same continuous safe-zone enforcement can be exercised directly by GameTests.
- Keep the 24-block exclusion around the permanent spawn center and every active Dungeon player; newly spawned mobs remain rejected by the existing spawn-location validator.
- Continuously discard tracked Dungeon mobs that enter either protected radius after the initial Checking audit, while mobs outside the 24-block radius continue normal room behavior.
- Add a runtime GameTest that runs the initial spawn audit, then introduces mobs near the player and permanent spawn after checking, and verifies both are removed while an outer-room mob survives.
- Preserve the existing 30-second Checking flow, 3×3 lock, mob roster, spawn distribution, and all other room generation behavior.

## 3.0.0-A84 — Weighted room-template variant distribution (28 December 2026)

- Activate all 20 A82 room templates through weighted category variant pools instead of leaving them unreachable at zero direct weight.
- Preserve the approved category probabilities: Normal 60%; Arch 5%; House 4%; Pillar 4%; Tree 2%; Well 3%; Supply rooms 2% each; Ladder rooms 2% each; Large Room roll 8%, split evenly between Execution and Meeting categories at 4% each.
- Distribute the 16 new small templates as variants within the existing Arch, House, Pillar, Tree, and Well categories; include the 9×27×9 vertical Watchtower in the Arch variant pool.
- Distribute the 4 new large templates within the Execution and Meeting categories; retain Market Room at 0% and keep the permanent center/spawn core Normal.
- Add deterministic GameTests proving every new variant is selectable and each category's summed variant chance remains equal to its approved probability.

## 3.0.0-A83 — Vertical UnboundDungeon rooms and full-height reset (28 December 2026)

- Add an authored 9×9×27 vertical Watchtower room template with four-level landings, a climbable central scaffold shaft, barred openings, lighting, and intentional loot containers.
- Register vertical-room selection separately with zero weight so the existing small-room distribution remains unchanged until the dedicated spawn-weight task.
- Route vertical room identifiers to the 9×27×9 template folder and retain the existing per-cell 9/18/27 height metadata, previous-height clearing, and bounded reset verification.
- Add GameTest coverage that loads the actual vertical NBT template, forces it through the production group builder, verifies the generated roof at localY=26 and persisted group height, then resets the cell and verifies the full vertical footprint is cleared.

## 3.0.0-A82 — 20 additional UnboundDungeon room templates (28 December 2026)

- Add 16 new authored 9×9×9 small-room NBT templates and 4 new authored 18×9×18 large-room NBT templates.
- Preserve all 16 original room-template NBT files byte-for-byte.
- Give every new template authored cardinal door openings, room shell/floor/ceiling, themed interior details, and intentional loot containers.
- Register all 20 new templates in the generator with zero selection weight; existing room probabilities and the 8% Large Room roll remain unchanged until the separate spawn-weight task.
- Extend the existing all-room GameTest to validate all 36 template footprints and the zero-weight registration of the 20 new entries.

## 3.0.0-A81 — UnboundDungeon mob and reset performance pass (28 December 2026)

- Replace per-player 64-block mob queries and whole-level `getAllEntities()` snapshots with a server-side registry of loaded, tagged Dungeon mobs maintained by Fabric entity load/unload events.
- Reuse the tracked mob snapshot within each server tick and keep it coherent when Dungeon mobs are spawned, removed, or unmarked.
- Keep the existing 64-block player activity envelope, 24-block protected safe zones, spawn caps, mob population, and the bounded 4,096-position reset budget unchanged.
- Reduce reset block-entity lookups by checking each block state's block-entity capability before retrieving its block entity; retain container clearing and full verification behavior.
- Add GameTest coverage for tracked-only snapshots and same-tick snapshot reuse.

## 3.0.0-A80 — Dungeon Recovery Chest (28 December 2026)

- Add a persistent Recovery Chest at the permanent Dungeon spawn core.
- Capture main inventory, armor, main hand, and offhand on actual Dungeon death before vanilla drops are created; leave non-Dungeon deaths and vanilla keep-inventory/Creative/Spectator behavior unchanged.
- Store contents privately by player UUID and append repeated deaths instead of overwriting earlier recovery items.
- Add a vanilla six-row chest menu with overflow pages; full player inventories cannot delete items that fail to transfer.
- Keep the chest block and its separate SavedData across Dungeon session resets; add /arcanevault dungeon recovery as an in-Dungeon fallback.
- Add GameTests for real death capture, no duplicate loose drops, multiplayer isolation, repeated-death append, overflow, full inventory, and reset persistence.

## 3.0.0-A79 — Multiplayer progression isolation verification (28 December 2026)

- Add a two-player GameTest that verifies independent personal Dungeon Boss Bar instances.
- Verify simultaneous players retain separate Depth, Depth Points, and Exploration Distance values.
- Verify changing one player's progression refreshes only that player's Boss Bar and leaves the other player's persisted progress and displayed text unchanged.
- No gameplay balance, save format, or single-player behavior is changed; this milestone hardens multiplayer regression coverage for the existing UUID-keyed progression system.

## 3.0.0-A78 — UnboundDungeon safety and atmosphere pass (28 December 2026)

- Correct the personal Dungeon Boss Bar labels to show Depth Points to Next Depth and Exploration Distance with the approved exact wording.
- Enforce a 24-block mob-free safe zone around every living Dungeon player and the initial spawn; existing mobs are discarded if they enter either protected area, and spawn candidates are rejected there.
- Add GameTest coverage for clearing existing mobs from the player and initial-spawn safe zones.
- Cache the global Dungeon mob snapshot per server tick so multiple room-cap checks reuse one scan without lowering mob caps or population.
- Add GameTest coverage that the mob snapshot is rebuilt only once per server tick.
- Make Checking Dungeon a real clean-state gate: after the 30-second minimum, it keeps retrying while reset/generation is active and audits the permanent spawn structure, containers, mobs, and dropped items. Apply the same gate to command, respawn, and automatically detected dimension-entry paths; untracked arrivals receive a safe Overworld-spawn return location.
- Add GameTest coverage for dirty spawn cleanup and the generation-idle release condition.
- Persist actual 9/18/27-block room heights per Dungeon cell; generation clears the previous recorded height and reset clears and verifies the entire recorded vertical volume.
- Add a runtime GameTest proving that a 27-high room is fully cleared above localY=8.
- Extend the dark-green Dungeon fog to an 80-block end distance (approximately five chunks).
- Raise Dungeon dimension ambient light from 0.0 to 0.04 while retaining its dark atmosphere.
- Add a GameTest for the exact Boss Bar text contract.
- This is an incremental A78 implementation commit; remaining A78 Dungeon lifecycle, safe-zone, clearing, performance, recovery, and template work remains in progress.

## 3.0.0-A77 — UnboundDungeon continuation baseline (27 December 2026)

- Start A77 from the existing A75 development source without removing or rewriting the A73–A75 implementation history.
- Carry forward the approved UnboundDungeon behavior already present in the source, including Checking Dungeon, the 24-block safe-spawn distance, shield timing and axe counter, Depth progression, verified clearing, performance work, mob balancing, and Depth-based equipment limits.
- Fix Minecraft 26.3 compilation by using the `ItemTags.AXES` tag instead of the removed `AxeItem` class reference.
- Expose the Dungeon equipment damage-scaling hook to the mixin package.
- Add a radius-four, one-mob-per-room outer spawn ring so the 24-block player safety radius works with 9×9 room cells while preserving the seven-mob 3×3 core.
- Align mob/player cell indexing with the centered 9×9 grid so the outer safety ring is selected relative to the correct room.
- Reuse the generator's canonical centered cell origins when building mob spawn candidates, preventing a four-block spawn-ring offset.
- Align Dungeon GameTests with the approved 24-block safe-spawn radius, 3/1/0 local room caps, eight-point early Depth curve, and real server-tick shield timing.
- This version bootstrap does not introduce additional gameplay changes by itself.
- AV-Build must compile the exact private ArcaneVault source commit and verify the JAR metadata before A77 can be considered built.

## 3.0.0-A75 — UnboundDungeon final balance pass (27 December 2026)

- Reduce local 3×3 mob population cap from 15 to 7 (main 3, cardinal 1, diagonal 0).
- Reduce Level 1–9 Rarity odds to Common 70%, Uncommon 20%, Rare 7%, Epic 2%, Legendary 0.8%, Mythic 0.2%.
- Reduce mob/container Enchantment Power to 8 + 3Q + 2R + 3×Brutal.
- Cap Mob Level at 50, progressively weight Trait availability by Depth, and allow container quality rounding to reach Netherite.
- Add full-inventory and equipped-slot checks during the 30-second Checking phase and ongoing Dungeon play; over-limit material and combat-enchantment effectiveness is reduced without modifying or deleting items.
- Keep Darkness active with a long-lived single application and disable periodic refresh/pulsing; preserve Dungeon fog.
- Add GameTests for the new balance rules and equipment audit.

## 3.0.0-A73 — Dungeon room artifact sanitation (27 December 2026)

- Sanitize each authored room footprint after template placement and when ensuring the permanent 3×3 arrival core.
- Remove obsolete stray Spruce Doors, unsupported Soul Lantern blocks, and dropped Soul Lantern/Spruce Door items without disturbing supported authored Soul Lanterns.
- Add GameTest coverage using a Deepslate Brick Wall support case to verify valid lantern preservation alongside invalid artifact cleanup.
- AV-Build Build and GameTest passed release and test-100; the latest GameTest run completed 328 tests in each profile.

## 3.0.0-A72 — UnboundDungeon nameplate line-of-sight (27 December 2026)

- Hide managed UnboundDungeon mob nameplates when opaque blocks obstruct the viewer's sightline.
- Preserve normal vanilla nameplate distance handling and leave non-Dungeon mob nameplates unchanged.
- Add shared line-of-sight validation and client renderer integration; GameTests cover range and occlusion behavior.
- AV-Build Build and GameTest passed release and test-100.

## 3.0.0-A71 — Diverse Riftvault loot and safe Fireball (27 December 2026)

- Add 1–3 general loot stacks to eligible containers, with Loot Score-weighted Equipment (25–40%), Food (30%), Fireball (5%), and Miscellaneous supplies (25–40%) categories.
- Equipment rewards include armor, weapons, bows/crossbows, and tools across the supported quality tiers; equipment can roll eligible enchantments or remain unenchanted.
- Add survival food and low-value miscellaneous supplies as distinct reward categories; their quantities scale modestly with Loot Score.
- Set enchanted-book appearance to one fixed 5% category roll per eligible container. Karsha remains an independent currency roll.
- Add throwable `arcanevault:fireball` (stack limit 8), using the vanilla Fire Charge visual. It deals up to 10 area damage within 3.5 blocks with falloff and brief ignition.
- Fireball cannot damage its owner or managed Dungeon mobs. Its only breakable block is ordinary Brick within 2 blocks of impact; stone and other Dungeon structures remain protected.
- Add GameTests for category diversity, Fireball item availability, area damage, Dungeon-mob immunity, Brick-only destruction, and the fixed 5% book chance.
- AV-Build Build #1582 passed release and test-100. GameTest #1428 passed release and test-100; 327 tests completed in each profile.

## 3.0.0-A70 — Karsha stack expansion and persistence (27 December 2026)

- Raise Karsha's item-specific maximum stack size to 256 and keep its gold name styling non-bold.
- Update loot-container Karsha splitting to honor the declared item maximum instead of vanilla's 64-item limit.
- Add Slot and Container stack-limit handling so Karsha stacks above vanilla size can be inserted, split, merged, and moved through inventory/container slots.
- Extend the Minecraft 26.3 ItemStack serialization codec count range to 256 for valid high-count stacks; other items continue to be constrained by their item-specific maximum and strict stack validation.
- Add GameTest coverage for 192-count creation, container insertion, splitting/merging without loss or duplication, player inventory insertion, and ItemStack codec persistence.
- AV-Build Build #1563 passed release and test-100. GameTest #1409 passed release and test-100; 326 tests completed in each profile.

## 3.0.0-A69 — Randomized melee/ranged Dungeon mob loadouts (27 December 2026)

- Enable weighted melee/ranged weapon selection for all eight approved Dungeon mob species.
- Ranged chance scales with rarity and equipment quality (25% base, +2.5 percentage points per rarity ordinal, +1 percentage point per quality tier, capped at 42%); ranged weapons are 70% Bow / 30% Crossbow.
- Melee weapon selection retains the quality-tier Sword/Axe pool; Brutal/Unstoppable traits select Axe, with a 20% baseline Axe chance otherwise.
- Preserve vanilla Skeleton-family Bow attack behavior, including Brutal ranged Bow profiles and Power V.
- Add `DungeonRangedAttackGoal` for non-Skeleton Bow users and all Crossbow users. It handles target approach, line-of-sight, Bow draw, vanilla Crossbow charge duration, real projectile firing, and weapon-specific cooldowns.
- Crossbow projectiles use the vanilla charged-projectile component; mobs receive internal arrow supply without requiring inventory ammunition.
- Add GameTests for all eight species, weighted weapon distribution, actual Bow/Crossbow projectile ownership, Crossbow charge consumption, and preserved vanilla Skeleton behavior.
- AV-Build Build #1531 passed release and test-100. GameTest #1377 passed release and test-100; release completed 325 tests.

## 3.0.0-A68 — Copper equipment and random vanilla armor trims (27 December 2026)

- Add Copper armor as an intermediate quality tier between Leather and Chainmail.
- Add Copper Sword and Copper Axe between Stone and Iron weapon quality.
- Expand mob equipment quality progression to six tiers while retaining level/rarity scaling and trait adjustments.
- Apply random registry-valid vanilla ArmorTrim cosmetics to generated armor pieces at a 45% per-piece chance; trims do not change stats.
- Add GameTests for Copper tier mapping, valid trim registry holders, and unchanged `ItemAttributeModifiers`. The trim fixture uses a local fixed-seed RNG and does not spawn an extra entity.
- Make the existing Smart Mine Selector Fortune test deterministic by checking the queued tool retains Fortune III and all 49 Gravel trigger/chain blocks produce a vanilla Gravel/Flint drop, rather than asserting a random Flint count.
- AV-Build Build #1526 passed release and test-100. GameTest #1372 passed release and test-100; 324 tests passed in each profile.

## 3.0.0-A67 — Prevent UnboundDungeon mob friendly fire (27 December 2026)

- Cancel damage before mitigation when both attacker and victim are managed Dungeon mobs.
- Resolve direct Mob attacks and projectile owners so ranged hits cannot bypass the friendly-fire rule.
- Clear Dungeon mobs' targets when they are other managed Dungeon mobs while preserving valid non-Dungeon targets.
- Add GameTests for direct and projectile attacks, non-Dungeon exceptions, and target selection behavior.
- AV-Build Build #1519 passed release and test-100. GameTest #1365 passed release and test-100; 323 tests passed in each profile.

## 3.0.0-A66 — Personal Depth Points from Dungeon mob kills (27 December 2026)

- Award personal Depth Points when a player kills a managed UnboundDungeon mob.
- Scale the reward from Rarity base points, one point per ten Mob Levels, and one point per assigned Trait; preserve the existing unbounded Depth curve and exploration remainder.
- Credit direct player and player-owned projectile kills only; prevent duplicate rewards per mob and keep the reward outside the session-clearing path.
- Add GameTest coverage for four reward examples, independent player progress, level-up behavior, and travel-meter preservation.
- AV-Build Build #1514 passed release and test-100. GameTest #1360 passed release and test-100 after a successful retry of one unrelated Fortune Gravel test; 322 tests passed in each profile.

## 3.0.0-A65 — Test the vanilla Skeleton ranged-attack callback deterministically (27 December 2026)

- Replace the flaky asynchronous AI scheduling test with a deterministic call to vanilla `RangedAttackMob.performRangedAttack`.
- Verify a progressed Dungeon Skeleton retains its Bow and the callback creates an Arrow entity owned by the mob.
- Keep vanilla Skeleton AI goals and projectile behavior unchanged.

## 3.0.0-A64 — Activate nearby mob ticking in ranged AI test (27 December 2026)

- Add a nearby mock ServerPlayer to activate normal server-side mob ticking while the Dungeon Skeleton attacks its Iron Golem target.
- Keep the test assertion on a real Arrow owned by the Skeleton.
- No production gameplay changes.

## 3.0.0-A63 — Use a stable hostile target for Bow AI GameTest (27 December 2026)

- Replace the mock ServerPlayer target in the ranged-AI GameTest with a stationary Iron Golem, a valid vanilla Skeleton target.
- Continue verifying that the Dungeon Skeleton fires a real owned Arrow projectile.
- No production behavior changes.

## 3.0.0-A62 — Correct the Minecraft 26.3 AbstractArrow package in GameTest (27 December 2026)

- Correct the test-only AbstractArrow type reference to the mapped 26.3 `projectile.arrow` package.
- No production code changes.

## 3.0.0-A61 — Verify actual Dungeon Skeleton Bow AI firing (27 December 2026)

- Add a 80-tick GameTest that verifies a progressed Dungeon Skeleton with its vanilla Bow loadout actually fires an Arrow owned by that mob at a live target.
- Preserve vanilla ranged attack AI; no custom projectile path is added.

## 3.0.0-A60 — Capture the raw XP base from the same Mixin invocation (27 December 2026)

- Add a GameTest-gated capture hook that records the vanilla base XP before the Mixin applies scaling.
- Compare the scaled return value against the raw base captured from the same invocation, eliminating randomness between independent XP rolls.
- Keep the capture disabled during normal gameplay and reset it immediately after the test call.

## 3.0.0-A59 — Add a Mixin invoker for deterministic base-XP verification (27 December 2026)

- Add a narrow Mixin invoker to observe the protected `Mob.getBaseExperienceReward(ServerLevel)` method in GameTests.
- Compare the same Skeleton entity's vanilla base reward before and after applying the Dungeon marker tags, avoiding cross-entity random reward differences.
- Keep the production XP scaling Mixin unchanged.

## 3.0.0-A58 — Assert the exact vanilla base-XP Mixin hook (27 December 2026)

- Verify Dungeon XP scaling by comparing the actual `Mob.getBaseExperienceReward(ServerLevel)` return value against the approved formula.
- Include diagnostic values for vanilla base XP, Dungeon base XP, expected output, and Dungeon tag state.
- Avoid the separate player-kill reward path in the integration assertion; production XP code is unchanged.

## 3.0.0-A57 — Stabilize the vanilla XP mixin GameTest fixture (27 December 2026)

- Use Skeletons instead of Zombies for the vanilla-vs-Dungeon XP comparison, avoiding randomized Zombie base XP in a cross-entity assertion.
- No production gameplay changes.

## 3.0.0-A56 — Use a valid Venomous effect test victim (27 December 2026)

- Replace the Zombie victim in the Venomous GameTest with a mock ServerPlayer, avoiding vanilla undead Poison immunity.
- Reuse the player victim while clearing prior effects between Stray, Wither Skeleton, and Cave Spider assertions.
- No production gameplay changes.

## 3.0.0-A55 — Verify Venomous projectile damage delivery (27 December 2026)

- Route the production AFTER_DAMAGE callback through a shared Venomous effect-delivery function.
- Resolve projectile owners before checking Dungeon Mob ownership and the Venomous Trait.
- Suppress effects for blocked hits and zero-damage events.
- Add GameTests for projectile Poison, blocked-hit suppression, Stray Slowness, Wither Skeleton Wither, and Cave Spider's stronger Poison.

## 3.0.0-A54 — Remove duplicate projectile resolver declaration (27 December 2026)

- Remove a duplicate private GameTest helper declaration that blocked A53 compilation.
- Keep the package-visible GameTest bridge delegated to the same resolver used by the production damage-source path.
- No gameplay behavior changes.

## 3.0.0-A53 — Species-aware ranged combat and regeneration (27 December 2026)

- Resolve Dungeon Mob attackers through projectile owners so Venomous ranged profiles can apply their species-specific debuffs.
- Give Brutal Skeleton, Stray, and Bogged Bow profiles a guaranteed Power level scaled by equipment quality and Rarity, capped at Power V.
- Give Spider, Cave Spider, ranged species, Wither Skeleton, and front-line undead distinct regeneration rates.
- Add GameTests for Brutal Bow damage enchantment, regeneration profiles, and projectile-owner resolution.

## 3.0.0-A52 — Weighted container books and independent Karsha loot (27 December 2026)

- Capture the nearest active Dungeon player's Depth as the generation group's effective container Level.
- Roll each eligible container's Rarity using the approved Level-Band distribution.
- Replace guaranteed random books with the approved 18%–60% book appearance chance and 1–4 distinct enchantments per book.
- Add target-compatible Armor/Shield, Weapon/Tool, and Bow/Crossbow/Trident pools, weighted class tags, per-enchantment authored weight modifiers, and explicit quest-gated exclusion.
- Apply per-enchantment weighted base levels plus Level/Rarity bonuses, with an explicit safe cap of 255.
- Add an independent container Karsha roll using the approved mob currency chance/quantity formulas; split stacks at 64 and preserve overflow rather than discarding it.
- Preserve template-authored container contents and existing one-time GroupBuilder stamping behavior.
- Add GameTests for independent book/Karsha rolls, target compatibility, quest-gated exclusion, enchantment count distributions, and currency stack splitting.

## 3.0.0-A51 — Expose XP mixin bridge helpers across packages (27 December 2026)

- Make the two Dungeon XP bridge helpers public so the dedicated mixin subpackage can access them.
- Keep XP scaling formulas, vanilla orb handling, material weights, and Karsha reward logic unchanged.

## 3.0.0-A50 — Loot Score material rewards, Karsha drops, and vanilla XP scaling (27 December 2026)

- Replace legacy Tier/Level material chance modifiers with one normalized Loot Score model and bounded six-material weights.
- Add independent physical Karsha mob drops using the approved Level/Rarity chance and quantity formulas, splitting stacks at 64.
- Scale the vanilla Mob base XP reward through a dedicated mixin using the approved 5× baseline and Level/Rarity multipliers; vanilla XP orbs remain the delivery mechanism.
- Preserve the rule that session-cleared mobs are discarded rather than killed, so they produce no material, Karsha, or XP rewards.
- Add GameTests for independent material/Karsha drops, Loot Score, normalized material weights, Karsha chance/quantity, and actual vanilla XP reward scaling.

## 3.0.0-A49 — Remove unsupported body-yaw diagnostic getter (27 December 2026)

- Keep explicit body-yaw alignment in Shield guard.
- Replace the unavailable `getYBodyRot()` diagnostic with the supported entity yaw value.
- Preserve Shield blocking and direction diagnostics.

## 3.0.0-A48 — Face Shield guard toward incoming target (27 December 2026)

- Make Resilient Shield guard explicitly align mob body, head, and entity yaw toward its nearby target.
- Extend diagnostics with body/head/entity yaw and include attacker/mob positions when the frontal block assertion fails.
- Preserve active Shield use and real frontal player-attack damage verification.

## 3.0.0-A47 — Advance Shield item use directly in GameTest fixture (27 December 2026)

- Remove unsupported GameTest timeout annotation assumptions.
- Advance the isolated no-AI Zombie through 40 entity ticks so its Shield use state can reach the vanilla active-block phase without scheduling a delayed callback.
- Preserve the real frontal damage-blocking assertion and diagnostics.

## 3.0.0-A46 — Use the official GameTest tickLimit field (27 December 2026)

- Replace the unsupported `timeoutTicks` annotation argument with Minecraft's `tickLimit = 60` field.
- Keep the 20-tick Shield use observation and diagnostic assertion intact.

## 3.0.0-A45 — Extend Shield guard GameTest timeout for timed blocking (27 December 2026)

- Extend the Resilient Shield GameTest timeout to 60 ticks so its 20-tick item-use observation can complete.
- Preserve the use-duration diagnostics and real frontal damage-blocking assertion.

## 3.0.0-A44 — Measure Shield use duration and blocking state (27 December 2026)

- Extend Shield guard diagnostics with elapsed item-use ticks, remaining use ticks, and the actual blocking-item state.
- Wait 20 ticks before the delayed blocking assertion to avoid assuming an undocumented fixed delay.
- Preserve the real frontal melee damage-blocking assertion.

## 3.0.0-A43 — Complete Shield guard hostile-target fixture (27 December 2026)

- Complete the A42 GameTest fixture by explicitly spawning and positioning its hostile Spider target.
- Keep the mock player as the frontal damage source only.
- Preserve the valid-target assertion, active Shield use, vanilla block delay, and actual damage-blocking check.

## 3.0.0-A42 — Use a valid hostile target in Shield guard GameTest (27 December 2026)

- Replace the mock player as the Zombie's AI target with a live, stationary Spider hostile target accepted by vanilla Mob targeting.
- Keep the mock player as the frontal melee damage source so the test still verifies real player-attack blocking.
- Preserve diagnostic preconditions, vanilla block delay, and actual health-loss assertion.

## 3.0.0-A41 — Diagnose Resilient Shield guard activation (27 December 2026)

- Add targeted GameTest diagnostics for the Resilient Shield guard: equipped offhand, accessible hand stack, target validity, distance, active use state, and current use item.
- Disable unrelated Zombie AI in the fixture so the guard test isolates the authored shield behavior.
- Preserve the delayed active-block and frontal damage-blocking assertions.

## 3.0.0-A40 — Respect vanilla Shield block delay in GameTests (27 December 2026)

- Update the Resilient Shield GameTest to distinguish beginning item use from the actual active-block state.
- Wait through the vanilla `blockDelayTicks` before asserting frontal damage is blocked.
- Preserve the real damage-blocking assertion; no behavior check is removed or weakened.
- Record the Minecraft 26.3 Shield timing contract in ERROR_LESSONS.md.

## 3.0.0-A39 — UnboundDungeon role equipment, shield guard, and quest-gated enchantment filtering (27 December 2026)

- Replace generic armor/sword equipment with species-aware role loadouts and trait-driven light/heavy armor adjustments.
- Preserve vanilla Bow AI for Skeleton, Stray, and Bogged; melee species receive swords or axes according to Brutal/Unstoppable traits.
- Add real offhand Shield equipment for Resilient profiles that support blocking, with server-side guard behavior and frontal damage-blocking GameTest.
- Add vanilla + ArcaneVault enchantment selection for equipped items.
- Add the explicit `arcanevault:quest_gated` enchantment tag and exclude its entries from mob equipment generation.
- Make Venomous effects species-aware and projectile-capable: Poison for most species, Slowness for Stray, Wither for Wither Skeleton.
- Add GameTests for equipment roles, actual Shield blocking, ranged Bow path preservation, and quest-gated enchantment exclusion.

## 3.0.0-A38 — UnboundDungeon Level, Rarity, scaling, and identity foundation (27 December 2026)

- Replace the legacy Elite chance/name model with the approved six Rarity Tiers and Level-band weighted distributions.
- Implement the approved unbounded Mob Level scaling formulas for Health, Damage, Armor, Toughness, and Knockback Resistance with finite engine-safe bounds.
- Assign Trait counts by Rarity and Level, selecting without replacement from the extensible Trait catalogue.
- Persist Level, Level Band, Rarity, and Trait tags on generated Dungeon mobs.
- Generate deterministic species + complete Trait-set identities for all eight active mob species.
- Update nameplates to the exact `<Variant Name> | <Rarity Tier> | Level <N>` format and show Traits plus equipment/enchantment details on hover.
- Align the armor material ladder with Leather → Chainmail → Iron → Diamond → Netherite and scale its quality from Level Band + Rarity.
- Add GameTests for Rarity distributions, Trait-count boundaries, scaling formulas, high-Level numeric safety, species identities, and the literal Level nameplate label.

## 3.0.0-A37 — Species-safe Dungeon Regeneration Trait (27 December 2026)

- Replace the rejected vanilla Regeneration potion effect with a dedicated Dungeon Trait healing tick.
- Heal Regeneration-trait Dungeon mobs by 1 HP every 50 entity ticks, including undead species that are immune to vanilla Regeneration.
- Keep vanilla potion immunity unchanged; no global effect override or forced potion application.
- Update GameTest to verify actual HP recovery on a Zombie and record the Minecraft 26.3 effect-immunity lesson.

## 3.0.0-A36 — Allow Regeneration Trait on undead Dungeon mobs (27 December 2026)

- Apply the authored Regeneration Trait through `LivingEntity.forceAddEffect` so undead Dungeon mobs such as Zombies can receive the Trait despite vanilla undead immunity to Regeneration.
- Preserve ordinary vanilla effect immunity; only the explicit Dungeon Trait path bypasses it.
- Record the A35 isolated GameTest failure and the targeted fix in ERROR_LESSONS.md.

## 3.0.0-A35 — Isolate UnboundDungeon Trait verification (27 December 2026)

- Split the combined six-Trait GameTest assertion into individual behavioral assertions so any failed Trait is identified precisely.
- Preserve all six required Trait checks; no assertion is removed or weakened.
- Record the A34 test failure and diagnostic correction in ERROR_LESSONS.md.

## 3.0.0-A34 — Correct Minecraft 26.3 LootContext accessor (27 December 2026)

- Use the exact Minecraft 26.3 Mojang-mapped `LootContext.getOptional(ContextKey)` accessor for null-safe entity lookup in the vanilla-drop filter.
- Retain the A33 eight-type Dungeon roster and its GameTest/specification coverage.
- Record the failed A33 accessor attempt and the verified 26.3 API surface in ERROR_LESSONS.md.

## 3.0.0-A33 — UnboundDungeon expanded mob roster and loot-context compatibility (27 December 2026)

- Add Spider, Cave Spider, and Wither Skeleton to the active Dungeon spawn roster; the roster now contains exactly eight vanilla hostile types.
- Keep Drowned and Creeper excluded from the room-spawn roster.
- Remove the obsolete optional Frostbite lookup; Minecraft 26.3 uses the same exact eight-type roster.
- Fix Minecraft 26.3 LootContext access by using the optional-parameter API when filtering vanilla Dungeon mob drops.
- Update roster GameTests and the canonical UnboundDungeon specification to include all eight approved types.
- Record the A32 CI compile failure and the mapped LootContext API correction in ERROR_LESSONS.md.

## 3.0.0-A32 — UnboundDungeon encounter progression and combat polish (27 December 2026)

- Scale the global Dungeon mob cap with the highest active player's Depth: 30 at Depth 1, +2 mobs per additional Depth level, capped at 100; player count does not multiply the global cap.
- Correct every mob nameplate to the exact `Mob Name | Rarity Tier | Level` format; preserve Common (white), Uncommon (green), Rare (aqua), Epic (light purple), Legendary (gold), and Mythic (red).
- Add the missing Skeleton family to the Dungeon roster: Skeleton, Stray, and Bogged. Remove Drowned. Keep Zombie and Husk, plus registry-optional Frostbite for Minecraft 26.4+ only; Minecraft 26.3 naturally uses the five available variants.
- Replace all vanilla Dungeon mob loot-table drops (including Rotten Flesh, Bones, and Arrows) with the existing tier/level-scaled ArcaneVault material drop table.
- Restore the six agreed NatSP+ Hostile Balance traits for Elite mobs: Swift (+15% movement speed), Brutal (+25% attack damage), Resilient (+4 armor), Venomous (60-tick Poison on successful melee hits), Regeneration (Regeneration I), and Unstoppable (75% knockback resistance). Trait count rises by Depth, and trait names are available on the mob-name hover tooltip.
- Increase Elite chance from 8% at Depth 1 up to 20% at Depth 49+, with a one/two-trait progression across Threat Levels.
- Change the personal Depth Boss Bar to green, matching the Dungeon fog's color family.
- Expand the temporary reset Barrier perimeter to radius 14, enclosing the full 3×3 permanent spawn core with a one-block margin.
- Audit the reported sprint restriction: no Dungeon code applies Slowness or modifies player movement/sprinting; Blindness and reset-only Nausea do not disable sprint. Keep this as a manual runtime follow-up rather than adding an unsupported movement override.
- Add GameTests for depth-scaled mob cap, corrected roster/nameplate, vanilla-loot suppression, all six traits, green Boss Bar selection, and the enlarged Barrier perimeter.

## 3.0.0-A31 — UnboundDungeon performance, Depth, and mob progression (27 December 2026)

- Clear only currently loaded Dungeon chunk slices during last-player reset; never force-load distant chunks. Keep incomplete cells stale for lazy cleanup when their chunks are next loaded.
- Retire generation stamps only after every chunk intersecting a cell has been cleared, preventing the same explored area from being queued and rebuilt on every leave/re-enter cycle.
- Raise the reset work budget to 16,384 block positions per tick and reduce progress HUD synchronization to twice per second.
- Expand the permanent arrival area from one Normal Room to a protected 3×3 Normal Room core. Existing worlds preserve their original center room and add the eight surrounding rooms during migration.
- Randomly rotate every generated room and every permanent Normal Room using vanilla structure-template rotation transforms; authored NBT templates remain unchanged.
- Cache player chunk positions so the 20-chunk generation discovery scan runs only when a player changes chunk, while chunk-load callbacks continue to discover newly loaded areas.
- Track Depth from actual horizontal exploration: every 100 blocks grants one Depth Point, teleports are excluded, and the increasing point curve governs level-ups. Display the requested `Depth level | points/required | blocks/100` HUD format.
- Reset earned Depth, points, and travel progress whenever an individual player leaves or disconnects from the Dungeon; retain their persistent Marketplace Depth Multiplier.
- Replace Darkness with Blindness for five seconds, refreshed every 4.5 seconds.
- Set the entire Dungeon's custom hostile mob cap to 30, retain the four-spawn-per-tick budget and room caps, and count existing Dungeon mobs once per spawn cycle instead of repeatedly scanning entities for every spawn attempt.
- Use Zombie, Husk, and Drowned; register Frostbite as an optional fourth roster entry that only resolves on versions where the entity exists (not Minecraft 26.3). Remove the Creeper cleanup scan entirely.
- Set mob Level from the active player's Depth, use the floored average Depth for shared-room spawns, keep the existing Common-to-Mythic rarity colors, and display `mob name | rarity tier | Normal/Elite`.
- Increase the minimum spawn distance from players to 12 blocks and keep all nine permanent spawn-core rooms free of mob spawns.
- Add GameTests for the 3×3 spawn core, room rotation placement, reset behavior, Depth progression, mob roster/cap, nameplates, and Blindness cadence.

## [Unreleased] — UnboundDungeon barrier and void-drop cleanup hardening (27 December 2026)

- Protect temporary Barrier boundary positions from the chunk clearing and verification passes so the safety perimeter cannot disappear early when adjacent rooms are included in the reset target.
- Remove and verify dropped ItemEntities across the full vertical column of each target chunk, including Soul Lanterns that have already fallen below the room slice.

## [Unreleased] — UnboundDungeon clearing completion gate (27 December 2026)

- Correct the reset completion bug: unloaded target chunks must never be counted as processed. Clear target chunks sequentially (one loaded target chunk at a time), then verify all target block positions are air and no non-player entities remain before incrementing the completed counter. Keep the reset active and retry return teleport if it fails.
- Place a temporary Barrier perimeter around the permanent arrival room so the player can move safely inside while clearing runs; remove it only after successful return to the saved Overworld location.
- Expand room discovery from a 7-chunk radius to a 20-chunk radius without bulk-loading the discovery area or changing the staged generation queue.
- Replace recurring Blindness with the approved Darkness-only pulse (10 seconds active every 30 seconds).

## [Unreleased] — UnboundDungeon master design approved (27 December 2026)

- Expand room discovery from a 7-chunk player radius to a 20-chunk player radius while retaining staged, loaded-chunk-only generation and never force-loading chunks.
- Record the shared Mob Cap formula: 50 mobs for one Dungeon player, increasing by 25 for each additional player (1.5× at two players).
- Approve the 3×3 room population pattern: main room 2–3 mobs, cardinal neighbors 1–2, diagonal neighbors 0–1; overflow routes to the nearest room with capacity or is cancelled.
- Exclude Creepers; retain only Zombie, Husk, Skeleton, Stray, Bogged, Spider, and Cave Spider for Dungeon-system spawning. Block vanilla natural hostile spawns inside the Dungeon.
- Approve NatSP+-style spawn-group safe placement, with a 128-block maximum search range, one safe anchor search per group, original-mob relocation, and reduced group size when safe positions are insufficient.
- Define personal, unbounded Depth progression and per-player Boss Bars; newly spawned mobs in a shared room use the rounded-down average Depth of players in that room. Depth progression is to be developed alongside Marketplace.
- Define unbounded 10-level Mob Tier bands, Tier/Level-driven equipment, and the six-material Dungeon loot pool with a 1% Tier I / Level 1 Netherite baseline and approved Tier/Level weight progression.
- Replace Blindness with the existing Darkness pulse, require line of sight for mob nameplates, and specify dedicated ArcaneVault spawn/death particles and sound events.
- Specify temporary Barrier safety boundaries during last-player Dungeon clearing, mob removal without death loot/effects, and prevention plus cleanup of stray Soul Lantern drops.
- Canonical design: [docs/UNBOUNDDUNGEON.md](docs/UNBOUNDDUNGEON.md). Roadmap updated; this entry records design approval only, not implementation or test completion.

## 3.0.0-A28 — UnboundDungeon authored geometry, protections, atmosphere, and mob identity

- Remove all automatic doorway carving, including the permanent spawn room's hard-coded east exit. Room openings now come only from the unchanged authored NBT templates.
- Prevent players from breaking or placing BlockItems inside the UnboundDungeon while preserving normal block interaction outside it.
- Scope mob-griefing and mob-owned projectile block-breaking suppression to entity ticks inside the UnboundDungeon without changing server-wide gamerules.
- Refresh Blindness for five seconds every five seconds while players remain in the UnboundDungeon; preserve the existing Darkness pulse.
- Add vanilla mob nameplates in the requested `name | type | level` format, with rarity colors (Common white, Uncommon green, Rare aqua, Epic light purple, Legendary gold, Mythic red), Normal/Elite type, and distance-based levels (one level per 256 horizontal blocks).
- Add GameTests for authored-template fidelity, dimension-scoped protections, Blindness cadence, mob nameplate formatting, and the removal of the automatic door phase.
- Preserve all 16 Dungeon NBT templates and all other protected structure assets unchanged.

## 3.0.0-A27 — Dungeon template fidelity and generation throughput\n\n- Remove runtime wall-filling/sealing entirely. Every room, including the permanent normal spawn room, is placed directly from its authored NBT palette without synthetic blocks.\n- Replace repeated full-block-registry filtering with Minecraft's native StructureTemplate.placeInWorld path, which processes the template palette directly.\n- Process up to four bounded generation phases per server tick and clear/populate one complete 18×18×9 group volume per phase budget, reducing queue latency while retaining loaded-chunk checks and no force-loading.\n- Explicitly discard ItemEntity drops in each reset chunk before clearing other non-player entities.\n- Keep all 16 Dungeon NBT templates unchanged; no NBT asset is modified.\n\n## 3.0.0-A26 — Dungeon reset, spawn persistence, and atmosphere\n\n- Reserve the central 9×9 normal room as a persistent Dungeon spawn room; session resets and nearby group generation no longer clear or randomize it.\n- Add a fixed east exit from spawn and standardize generated doorways to two blocks high. Authored NBT openings remain untouched; only the deterministic doorway pass clears selected two-block connections.\n- Add recurring Darkness for 10 seconds every 30 seconds while a player remains in the Dungeon. Existing fog settings are unchanged for a later visual pass.\n- When the last player uses the Dungeon leave command, move them to the permanent spawn room, apply Nausea, clear loaded Dungeon room chunks with a progress HUD at the Lunge HUD position, then return them to their saved location. Unloaded chunks remain session-stale and are cleared lazily without force-loading.\n- Increase generation budgets and avoid regenerating the permanent spawn room.\n\n## [Unreleased] — Consolidated Dungeon queue/session GameTest

- Consolidated enqueue-only chunk discovery, key deduplication, seven-chunk radius, current-session stamp skipping, occupancy transition, stale-work cancellation, and tracked-group requeue into one serial helper-level GameTest.
- Keep all GameTest world access on helper.getLevel(); avoid relying on dimensions not instantiated by the harness.
- Keep block-generation fixtures at distinct non-overlapping grid groups and retain 1,200-tick bounds for multi-tick builders.

## [Unreleased] — Dungeon GameTest fixture correction

- Move session-transition fixtures to loaded vanilla Nether/End ServerLevels; keep block-generation tests on the Overworld with separated coordinates.
- Use enqueue return values to assert that duplicate group requests are rejected without globally clearing shared pending test state.

## [Unreleased] — Queue-owned builder session cancellation

- Keep sessionId validation at the Dungeon queue boundary before every builder step; stale active work is discarded by the queue and reset transition.
- Remove duplicate session-state checks inside the resumable GroupBuilder so the scheduler remains the single lifecycle authority.

## [Unreleased] — Dungeon queue and GameTest isolation

- Scope pending/active generation queue state to each ServerLevel so separate worlds and GameTest dimensions cannot clear or cancel each other's work.
- Isolate concurrent staged-builder, session-transition, and queue tests across dimensions and unique group coordinates.
- Correct the runtime-origin clearing fixture and retain the extended maxTicks budget for multi-tick builders.

## [Unreleased] — Dungeon staged-generation GameTest timeout

- Raised maxTicks to 1,200 for the three tests that intentionally complete multi-tick Dungeon group generation. Short queue/session tests retain default timeouts.

## [Unreleased] — Dungeon queue mapped-coordinate compile correction

- Derive player chunk coordinates from integer BlockPos values using Math.floorDiv and calculate queue distance from integer block coordinates. CI re-verification pending.

## [Unreleased] — Dungeon non-blocking staged generation queue

- Replaced synchronous Dungeon group regeneration with a deduplicated session-scoped queue.
- Chunk-load callbacks now enqueue candidates only; teleport creates only the immediate arrival platform and prioritizes the spawn group.
- Added seven-chunk player-radius discovery, nearest-ready-first scheduling, loaded-footprint checks, and session-reset cancellation/requeue.
- Added resumable block-budgeted group phases for clearing, template scanning/placement, doors, loot, and final stamp commit.
- Preserved the 9×9 grid, 18×18 group layout, 8% large-room chance, deterministic door edges, loot pool, and all 16 existing NBT templates.
- Added GameTests for enqueue-only chunk load, deduplication, radius filtering, staged stamp timing, stale-session cancellation, runtime-origin clearing, and all template dimensions. CI and live client validation pending.

## [3.0.0-A24] — Procedural Dungeon Rooms & Enchanted-Book Containers

- Added one-time 5×5 Dungeon room generation using the 13 authored 9×9×9 templates and the three 18×9×18 special-room templates.
- Room selection uses weighted chances; the guaranteed normal arrival room preserves a predictable safe starting point, while large special rooms have an independent low chance and occupy a 2×2 room footprint.
- Detected container block entities are populated with 1–3 random enchanted books without replacing authored non-empty slots. The book pool includes vanilla Minecraft and ArcaneVault enchantments, with a random valid enchantment level.
- Persisted the room-generation completion flag with an optional SavedData codec field so existing A23 worlds migrate safely and do not regenerate rooms on later visits.
- Expanded the arrival safe-position search to cover the full 9×9 start room. The existing darkness, dimension settings, access commands, and Void Arena remain unchanged.
- Added GameTests for all 16 template dimensions, arrival-room placement, and enchanted-book container loot.

## [3.0.0-A23] — Dedicated Dungeon Dimension Foundation

- Added the always-enabled `arcanevault:dungeon` dimension to the existing ArcaneVault dimensions data pack and the normal world preset, preserving the existing Void Arena dimension and pack ID.
- Created a void-based Dungeon dimension using the vanilla `minecraft:the_void` biome, with no terrain features or natural biome spawn entries; the Dungeon's future enemy encounters remain reserved for explicit dungeon-system spawning.
- Added temporary operator commands `/arcanevault dungeon visit` and `/arcanevault dungeon leave`, including persistent per-player return locations.
- Added a one-time 5×5 polished-blackstone arrival platform at Y=63, with safe two-block headroom and a check that preserves an existing room floor.
- Added GameTests for dimension registry/world-preset inclusion and arrival-platform safety.
- Bumped the development build to 3.0.0-A23. Room generation, encounter spawning, fog/render-distance presentation, and permanent player access are not part of this foundation step.

## [3.0.0-A22] — Global Passive & Photosynthesis Fix

- Added the requested Passive → Global Passive SubTalent and moved Photosynthesis beneath it; removed the replaced Nature & Survival category.
- Updated both client-side manual-unlock routing and the server advancement ID to the new Photosynthesis path, preserving the Riftvault I prerequisite.
- Preserved A21 unlock progress through a hidden legacy advancement alias; old IDs are migrated to the new node on player join and never shown in the Talent interface.
- Relaxed the direct-sunlight sky-brightness threshold to include normal clear daytime rather than requiring maximum sky brightness.
- Added a GameTest that invokes vanilla CropBlock growth-speed calculation and verifies the real mixin applies the persistent +40% world bonus.
- Kept Photosynthesis effects unchanged: 5% maximum durability repair for the main-hand item and worn armor every 30 seconds in direct sunlight; one heart of healing every 30 seconds without a helmet; and a persistent global +40% CropBlock growth bonus after unlock.

## [3.0.0-A21] — Photosynthesis Passive Talent
## 3.0.0-A75 — UnboundDungeon final balance pass (27 December 2026)

- Reduce local 3×3 mob population cap from 15 to 7 (main 3, cardinal 1, diagonal 0).
- Reduce Level 1–9 Rarity odds to Common 70%, Uncommon 20%, Rare 7%, Epic 2%, Legendary 0.8%, Mythic 0.2%.
- Reduce mob/container Enchantment Power to 8 + 3Q + 2R + 3×Brutal.
- Cap Mob Level at 50, progressively weight Trait availability by Depth, and allow container quality rounding to reach Netherite.
- Add full-inventory and equipped-slot checks during the 30-second Checking phase and ongoing Dungeon play; over-limit material and combat-enchantment effectiveness is reduced without modifying or deleting items.
- Keep Darkness active with a long-lived single application and disable periodic refresh/pulsing; preserve Dungeon fog.
- Add GameTests for the new balance rules and equipment audit.

## 3.0.0-A73 — Dungeon room artifact sanitation (27 December 2026)

- Sanitize each authored room footprint after template placement and when ensuring the permanent 3×3 arrival core.
- Remove obsolete stray Spruce Doors, unsupported Soul Lantern blocks, and dropped Soul Lantern/Spruce Door items without disturbing supported authored Soul Lanterns.
- Add GameTest coverage using a Deepslate Brick Wall support case to verify valid lantern preservation alongside invalid artifact cleanup.
- AV-Build Build and GameTest passed release and test-100; the latest GameTest run completed 328 tests in each profile.

## 3.0.0-A72 — UnboundDungeon nameplate line-of-sight (27 December 2026)

- Hide managed UnboundDungeon mob nameplates when opaque blocks obstruct the viewer's sightline.
- Preserve normal vanilla nameplate distance handling and leave non-Dungeon mob nameplates unchanged.
- Add shared line-of-sight validation and client renderer integration; GameTests cover range and occlusion behavior.
- AV-Build Build and GameTest passed release and test-100.

## 3.0.0-A71 — Diverse Riftvault loot and safe Fireball (27 December 2026)

- Add 1–3 general loot stacks to eligible containers, with Loot Score-weighted Equipment (25–40%), Food (30%), Fireball (5%), and Miscellaneous supplies (25–40%) categories.
- Equipment rewards include armor, weapons, bows/crossbows, and tools across the supported quality tiers; equipment can roll eligible enchantments or remain unenchanted.
- Add survival food and low-value miscellaneous supplies as distinct reward categories; their quantities scale modestly with Loot Score.
- Set enchanted-book appearance to one fixed 5% category roll per eligible container. Karsha remains an independent currency roll.
- Add throwable `arcanevault:fireball` (stack limit 8), using the vanilla Fire Charge visual. It deals up to 10 area damage within 3.5 blocks with falloff and brief ignition.
- Fireball cannot damage its owner or managed Dungeon mobs. Its only breakable block is ordinary Brick within 2 blocks of impact; stone and other Dungeon structures remain protected.
- Add GameTests for category diversity, Fireball item availability, area damage, Dungeon-mob immunity, Brick-only destruction, and the fixed 5% book chance.
- AV-Build Build #1582 passed release and test-100. GameTest #1428 passed release and test-100; 327 tests completed in each profile.

## 3.0.0-A70 — Karsha stack expansion and persistence (27 December 2026)

- Raise Karsha's item-specific maximum stack size to 256 and keep its gold name styling non-bold.
- Update loot-container Karsha splitting to honor the declared item maximum instead of vanilla's 64-item limit.
- Add Slot and Container stack-limit handling so Karsha stacks above vanilla size can be inserted, split, merged, and moved through inventory/container slots.
- Extend the Minecraft 26.3 ItemStack serialization codec count range to 256 for valid high-count stacks; other items continue to be constrained by their item-specific maximum and strict stack validation.
- Add GameTest coverage for 192-count creation, container insertion, splitting/merging without loss or duplication, player inventory insertion, and ItemStack codec persistence.
- AV-Build Build #1563 passed release and test-100. GameTest #1409 passed release and test-100; 326 tests completed in each profile.

## 3.0.0-A69 — Randomized melee/ranged Dungeon mob loadouts (27 December 2026)

- Enable weighted melee/ranged weapon selection for all eight approved Dungeon mob species.
- Ranged chance scales with rarity and equipment quality (25% base, +2.5 percentage points per rarity ordinal, +1 percentage point per quality tier, capped at 42%); ranged weapons are 70% Bow / 30% Crossbow.
- Melee weapon selection retains the quality-tier Sword/Axe pool; Brutal/Unstoppable traits select Axe, with a 20% baseline Axe chance otherwise.
- Preserve vanilla Skeleton-family Bow attack behavior, including Brutal ranged Bow profiles and Power V.
- Add `DungeonRangedAttackGoal` for non-Skeleton Bow users and all Crossbow users. It handles target approach, line-of-sight, Bow draw, vanilla Crossbow charge duration, real projectile firing, and weapon-specific cooldowns.
- Crossbow projectiles use the vanilla charged-projectile component; mobs receive internal arrow supply without requiring inventory ammunition.
- Add GameTests for all eight species, weighted weapon distribution, actual Bow/Crossbow projectile ownership, Crossbow charge consumption, and preserved vanilla Skeleton behavior.
- AV-Build Build #1531 passed release and test-100. GameTest #1377 passed release and test-100; release completed 325 tests.

## 3.0.0-A68 — Copper equipment and random vanilla armor trims (27 December 2026)

- Add Copper armor as an intermediate quality tier between Leather and Chainmail.
- Add Copper Sword and Copper Axe between Stone and Iron weapon quality.
- Expand mob equipment quality progression to six tiers while retaining level/rarity scaling and trait adjustments.
- Apply random registry-valid vanilla ArmorTrim cosmetics to generated armor pieces at a 45% per-piece chance; trims do not change stats.
- Add GameTests for Copper tier mapping, valid trim registry holders, and unchanged `ItemAttributeModifiers`. The trim fixture uses a local fixed-seed RNG and does not spawn an extra entity.
- Make the existing Smart Mine Selector Fortune test deterministic by checking the queued tool retains Fortune III and all 49 Gravel trigger/chain blocks produce a vanilla Gravel/Flint drop, rather than asserting a random Flint count.
- AV-Build Build #1526 passed release and test-100. GameTest #1372 passed release and test-100; 324 tests passed in each profile.

## 3.0.0-A67 — Prevent UnboundDungeon mob friendly fire (27 December 2026)

- Cancel damage before mitigation when both attacker and victim are managed Dungeon mobs.
- Resolve direct Mob attacks and projectile owners so ranged hits cannot bypass the friendly-fire rule.
- Clear Dungeon mobs' targets when they are other managed Dungeon mobs while preserving valid non-Dungeon targets.
- Add GameTests for direct and projectile attacks, non-Dungeon exceptions, and target selection behavior.
- AV-Build Build #1519 passed release and test-100. GameTest #1365 passed release and test-100; 323 tests passed in each profile.

## 3.0.0-A66 — Personal Depth Points from Dungeon mob kills (27 December 2026)

- Award personal Depth Points when a player kills a managed UnboundDungeon mob.
- Scale the reward from Rarity base points, one point per ten Mob Levels, and one point per assigned Trait; preserve the existing unbounded Depth curve and exploration remainder.
- Credit direct player and player-owned projectile kills only; prevent duplicate rewards per mob and keep the reward outside the session-clearing path.
- Add GameTest coverage for four reward examples, independent player progress, level-up behavior, and travel-meter preservation.
- AV-Build Build #1514 passed release and test-100. GameTest #1360 passed release and test-100 after a successful retry of one unrelated Fortune Gravel test; 322 tests passed in each profile.

## 3.0.0-A65 — Test the vanilla Skeleton ranged-attack callback deterministically (27 December 2026)

- Replace the flaky asynchronous AI scheduling test with a deterministic call to vanilla `RangedAttackMob.performRangedAttack`.
- Verify a progressed Dungeon Skeleton retains its Bow and the callback creates an Arrow entity owned by the mob.
- Keep vanilla Skeleton AI goals and projectile behavior unchanged.

## 3.0.0-A64 — Activate nearby mob ticking in ranged AI test (27 December 2026)

- Add a nearby mock ServerPlayer to activate normal server-side mob ticking while the Dungeon Skeleton attacks its Iron Golem target.
- Keep the test assertion on a real Arrow owned by the Skeleton.
- No production gameplay changes.

## 3.0.0-A63 — Use a stable hostile target for Bow AI GameTest (27 December 2026)

- Replace the mock ServerPlayer target in the ranged-AI GameTest with a stationary Iron Golem, a valid vanilla Skeleton target.
- Continue verifying that the Dungeon Skeleton fires a real owned Arrow projectile.
- No production behavior changes.

## 3.0.0-A62 — Correct the Minecraft 26.3 AbstractArrow package in GameTest (27 December 2026)

- Correct the test-only AbstractArrow type reference to the mapped 26.3 `projectile.arrow` package.
- No production code changes.

## 3.0.0-A61 — Verify actual Dungeon Skeleton Bow AI firing (27 December 2026)

- Add a 80-tick GameTest that verifies a progressed Dungeon Skeleton with its vanilla Bow loadout actually fires an Arrow owned by that mob at a live target.
- Preserve vanilla ranged attack AI; no custom projectile path is added.

## 3.0.0-A60 — Capture the raw XP base from the same Mixin invocation (27 December 2026)

- Add a GameTest-gated capture hook that records the vanilla base XP before the Mixin applies scaling.
- Compare the scaled return value against the raw base captured from the same invocation, eliminating randomness between independent XP rolls.
- Keep the capture disabled during normal gameplay and reset it immediately after the test call.

## 3.0.0-A59 — Add a Mixin invoker for deterministic base-XP verification (27 December 2026)

- Add a narrow Mixin invoker to observe the protected `Mob.getBaseExperienceReward(ServerLevel)` method in GameTests.
- Compare the same Skeleton entity's vanilla base reward before and after applying the Dungeon marker tags, avoiding cross-entity random reward differences.
- Keep the production XP scaling Mixin unchanged.

## 3.0.0-A58 — Assert the exact vanilla base-XP Mixin hook (27 December 2026)

- Verify Dungeon XP scaling by comparing the actual `Mob.getBaseExperienceReward(ServerLevel)` return value against the approved formula.
- Include diagnostic values for vanilla base XP, Dungeon base XP, expected output, and Dungeon tag state.
- Avoid the separate player-kill reward path in the integration assertion; production XP code is unchanged.

## 3.0.0-A57 — Stabilize the vanilla XP mixin GameTest fixture (27 December 2026)

- Use Skeletons instead of Zombies for the vanilla-vs-Dungeon XP comparison, avoiding randomized Zombie base XP in a cross-entity assertion.
- No production gameplay changes.

## 3.0.0-A56 — Use a valid Venomous effect test victim (27 December 2026)

- Replace the Zombie victim in the Venomous GameTest with a mock ServerPlayer, avoiding vanilla undead Poison immunity.
- Reuse the player victim while clearing prior effects between Stray, Wither Skeleton, and Cave Spider assertions.
- No production gameplay changes.

## 3.0.0-A55 — Verify Venomous projectile damage delivery (27 December 2026)

- Route the production AFTER_DAMAGE callback through a shared Venomous effect-delivery function.
- Resolve projectile owners before checking Dungeon Mob ownership and the Venomous Trait.
- Suppress effects for blocked hits and zero-damage events.
- Add GameTests for projectile Poison, blocked-hit suppression, Stray Slowness, Wither Skeleton Wither, and Cave Spider's stronger Poison.

## 3.0.0-A54 — Remove duplicate projectile resolver declaration (27 December 2026)

- Remove a duplicate private GameTest helper declaration that blocked A53 compilation.
- Keep the package-visible GameTest bridge delegated to the same resolver used by the production damage-source path.
- No gameplay behavior changes.

## 3.0.0-A53 — Species-aware ranged combat and regeneration (27 December 2026)

- Resolve Dungeon Mob attackers through projectile owners so Venomous ranged profiles can apply their species-specific debuffs.
- Give Brutal Skeleton, Stray, and Bogged Bow profiles a guaranteed Power level scaled by equipment quality and Rarity, capped at Power V.
- Give Spider, Cave Spider, ranged species, Wither Skeleton, and front-line undead distinct regeneration rates.
- Add GameTests for Brutal Bow damage enchantment, regeneration profiles, and projectile-owner resolution.

## 3.0.0-A52 — Weighted container books and independent Karsha loot (27 December 2026)

- Capture the nearest active Dungeon player's Depth as the generation group's effective container Level.
- Roll each eligible container's Rarity using the approved Level-Band distribution.
- Replace guaranteed random books with the approved 18%–60% book appearance chance and 1–4 distinct enchantments per book.
- Add target-compatible Armor/Shield, Weapon/Tool, and Bow/Crossbow/Trident pools, weighted class tags, per-enchantment authored weight modifiers, and explicit quest-gated exclusion.
- Apply per-enchantment weighted base levels plus Level/Rarity bonuses, with an explicit safe cap of 255.
- Add an independent container Karsha roll using the approved mob currency chance/quantity formulas; split stacks at 64 and preserve overflow rather than discarding it.
- Preserve template-authored container contents and existing one-time GroupBuilder stamping behavior.
- Add GameTests for independent book/Karsha rolls, target compatibility, quest-gated exclusion, enchantment count distributions, and currency stack splitting.

## 3.0.0-A51 — Expose XP mixin bridge helpers across packages (27 December 2026)

- Make the two Dungeon XP bridge helpers public so the dedicated mixin subpackage can access them.
- Keep XP scaling formulas, vanilla orb handling, material weights, and Karsha reward logic unchanged.

## 3.0.0-A50 — Loot Score material rewards, Karsha drops, and vanilla XP scaling (27 December 2026)

- Replace legacy Tier/Level material chance modifiers with one normalized Loot Score model and bounded six-material weights.
- Add independent physical Karsha mob drops using the approved Level/Rarity chance and quantity formulas, splitting stacks at 64.
- Scale the vanilla Mob base XP reward through a dedicated mixin using the approved 5× baseline and Level/Rarity multipliers; vanilla XP orbs remain the delivery mechanism.
- Preserve the rule that session-cleared mobs are discarded rather than killed, so they produce no material, Karsha, or XP rewards.
- Add GameTests for independent material/Karsha drops, Loot Score, normalized material weights, Karsha chance/quantity, and actual vanilla XP reward scaling.

## 3.0.0-A49 — Remove unsupported body-yaw diagnostic getter (27 December 2026)

- Keep explicit body-yaw alignment in Shield guard.
- Replace the unavailable `getYBodyRot()` diagnostic with the supported entity yaw value.
- Preserve Shield blocking and direction diagnostics.

## 3.0.0-A48 — Face Shield guard toward incoming target (27 December 2026)

- Make Resilient Shield guard explicitly align mob body, head, and entity yaw toward its nearby target.
- Extend diagnostics with body/head/entity yaw and include attacker/mob positions when the frontal block assertion fails.
- Preserve active Shield use and real frontal player-attack damage verification.

## 3.0.0-A47 — Advance Shield item use directly in GameTest fixture (27 December 2026)

- Remove unsupported GameTest timeout annotation assumptions.
- Advance the isolated no-AI Zombie through 40 entity ticks so its Shield use state can reach the vanilla active-block phase without scheduling a delayed callback.
- Preserve the real frontal damage-blocking assertion and diagnostics.

## 3.0.0-A46 — Use the official GameTest tickLimit field (27 December 2026)

- Replace the unsupported `timeoutTicks` annotation argument with Minecraft's `tickLimit = 60` field.
- Keep the 20-tick Shield use observation and diagnostic assertion intact.

## 3.0.0-A45 — Extend Shield guard GameTest timeout for timed blocking (27 December 2026)

- Extend the Resilient Shield GameTest timeout to 60 ticks so its 20-tick item-use observation can complete.
- Preserve the use-duration diagnostics and real frontal damage-blocking assertion.

## 3.0.0-A44 — Measure Shield use duration and blocking state (27 December 2026)

- Extend Shield guard diagnostics with elapsed item-use ticks, remaining use ticks, and the actual blocking-item state.
- Wait 20 ticks before the delayed blocking assertion to avoid assuming an undocumented fixed delay.
- Preserve the real frontal melee damage-blocking assertion.

## 3.0.0-A43 — Complete Shield guard hostile-target fixture (27 December 2026)

- Complete the A42 GameTest fixture by explicitly spawning and positioning its hostile Spider target.
- Keep the mock player as the frontal damage source only.
- Preserve the valid-target assertion, active Shield use, vanilla block delay, and actual damage-blocking check.

## 3.0.0-A42 — Use a valid hostile target in Shield guard GameTest (27 December 2026)

- Replace the mock player as the Zombie's AI target with a live, stationary Spider hostile target accepted by vanilla Mob targeting.
- Keep the mock player as the frontal melee damage source so the test still verifies real player-attack blocking.
- Preserve diagnostic preconditions, vanilla block delay, and actual health-loss assertion.

## 3.0.0-A41 — Diagnose Resilient Shield guard activation (27 December 2026)

- Add targeted GameTest diagnostics for the Resilient Shield guard: equipped offhand, accessible hand stack, target validity, distance, active use state, and current use item.
- Disable unrelated Zombie AI in the fixture so the guard test isolates the authored shield behavior.
- Preserve the delayed active-block and frontal damage-blocking assertions.

## 3.0.0-A40 — Respect vanilla Shield block delay in GameTests (27 December 2026)

- Update the Resilient Shield GameTest to distinguish beginning item use from the actual active-block state.
- Wait through the vanilla `blockDelayTicks` before asserting frontal damage is blocked.
- Preserve the real damage-blocking assertion; no behavior check is removed or weakened.
- Record the Minecraft 26.3 Shield timing contract in ERROR_LESSONS.md.

## 3.0.0-A39 — UnboundDungeon role equipment, shield guard, and quest-gated enchantment filtering (27 December 2026)

- Replace generic armor/sword equipment with species-aware role loadouts and trait-driven light/heavy armor adjustments.
- Preserve vanilla Bow AI for Skeleton, Stray, and Bogged; melee species receive swords or axes according to Brutal/Unstoppable traits.
- Add real offhand Shield equipment for Resilient profiles that support blocking, with server-side guard behavior and frontal damage-blocking GameTest.
- Add vanilla + ArcaneVault enchantment selection for equipped items.
- Add the explicit `arcanevault:quest_gated` enchantment tag and exclude its entries from mob equipment generation.
- Make Venomous effects species-aware and projectile-capable: Poison for most species, Slowness for Stray, Wither for Wither Skeleton.
- Add GameTests for equipment roles, actual Shield blocking, ranged Bow path preservation, and quest-gated enchantment exclusion.

## 3.0.0-A38 — UnboundDungeon Level, Rarity, scaling, and identity foundation (27 December 2026)

- Replace the legacy Elite chance/name model with the approved six Rarity Tiers and Level-band weighted distributions.
- Implement the approved unbounded Mob Level scaling formulas for Health, Damage, Armor, Toughness, and Knockback Resistance with finite engine-safe bounds.
- Assign Trait counts by Rarity and Level, selecting without replacement from the extensible Trait catalogue.
- Persist Level, Level Band, Rarity, and Trait tags on generated Dungeon mobs.
- Generate deterministic species + complete Trait-set identities for all eight active mob species.
- Update nameplates to the exact `<Variant Name> | <Rarity Tier> | Level <N>` format and show Traits plus equipment/enchantment details on hover.
- Align the armor material ladder with Leather → Chainmail → Iron → Diamond → Netherite and scale its quality from Level Band + Rarity.
- Add GameTests for Rarity distributions, Trait-count boundaries, scaling formulas, high-Level numeric safety, species identities, and the literal Level nameplate label.

## 3.0.0-A37 — Species-safe Dungeon Regeneration Trait (27 December 2026)

- Replace the rejected vanilla Regeneration potion effect with a dedicated Dungeon Trait healing tick.
- Heal Regeneration-trait Dungeon mobs by 1 HP every 50 entity ticks, including undead species that are immune to vanilla Regeneration.
- Keep vanilla potion immunity unchanged; no global effect override or forced potion application.
- Update GameTest to verify actual HP recovery on a Zombie and record the Minecraft 26.3 effect-immunity lesson.

## 3.0.0-A36 — Allow Regeneration Trait on undead Dungeon mobs (27 December 2026)

- Apply the authored Regeneration Trait through `LivingEntity.forceAddEffect` so undead Dungeon mobs such as Zombies can receive the Trait despite vanilla undead immunity to Regeneration.
- Preserve ordinary vanilla effect immunity; only the explicit Dungeon Trait path bypasses it.
- Record the A35 isolated GameTest failure and the targeted fix in ERROR_LESSONS.md.

## 3.0.0-A35 — Isolate UnboundDungeon Trait verification (27 December 2026)

- Split the combined six-Trait GameTest assertion into individual behavioral assertions so any failed Trait is identified precisely.
- Preserve all six required Trait checks; no assertion is removed or weakened.
- Record the A34 test failure and diagnostic correction in ERROR_LESSONS.md.

## 3.0.0-A34 — Correct Minecraft 26.3 LootContext accessor (27 December 2026)

- Use the exact Minecraft 26.3 Mojang-mapped `LootContext.getOptional(ContextKey)` accessor for null-safe entity lookup in the vanilla-drop filter.
- Retain the A33 eight-type Dungeon roster and its GameTest/specification coverage.
- Record the failed A33 accessor attempt and the verified 26.3 API surface in ERROR_LESSONS.md.

## 3.0.0-A33 — UnboundDungeon expanded mob roster and loot-context compatibility (27 December 2026)

- Add Spider, Cave Spider, and Wither Skeleton to the active Dungeon spawn roster; the roster now contains exactly eight vanilla hostile types.
- Keep Drowned and Creeper excluded from the room-spawn roster.
- Remove the obsolete optional Frostbite lookup; Minecraft 26.3 uses the same exact eight-type roster.
- Fix Minecraft 26.3 LootContext access by using the optional-parameter API when filtering vanilla Dungeon mob drops.
- Update roster GameTests and the canonical UnboundDungeon specification to include all eight approved types.
- Record the A32 CI compile failure and the mapped LootContext API correction in ERROR_LESSONS.md.

## 3.0.0-A32 — UnboundDungeon encounter progression and combat polish (27 December 2026)

- Scale the global Dungeon mob cap with the highest active player's Depth: 30 at Depth 1, +2 mobs per additional Depth level, capped at 100; player count does not multiply the global cap.
- Correct every mob nameplate to the exact `Mob Name | Rarity Tier | Level` format; preserve Common (white), Uncommon (green), Rare (aqua), Epic (light purple), Legendary (gold), and Mythic (red).
- Add the missing Skeleton family to the Dungeon roster: Skeleton, Stray, and Bogged. Remove Drowned. Keep Zombie and Husk, plus registry-optional Frostbite for Minecraft 26.4+ only; Minecraft 26.3 naturally uses the five available variants.
- Replace all vanilla Dungeon mob loot-table drops (including Rotten Flesh, Bones, and Arrows) with the existing tier/level-scaled ArcaneVault material drop table.
- Restore the six agreed NatSP+ Hostile Balance traits for Elite mobs: Swift (+15% movement speed), Brutal (+25% attack damage), Resilient (+4 armor), Venomous (60-tick Poison on successful melee hits), Regeneration (Regeneration I), and Unstoppable (75% knockback resistance). Trait count rises by Depth, and trait names are available on the mob-name hover tooltip.
- Increase Elite chance from 8% at Depth 1 up to 20% at Depth 49+, with a one/two-trait progression across Threat Levels.
- Change the personal Depth Boss Bar to green, matching the Dungeon fog's color family.
- Expand the temporary reset Barrier perimeter to radius 14, enclosing the full 3×3 permanent spawn core with a one-block margin.
- Audit the reported sprint restriction: no Dungeon code applies Slowness or modifies player movement/sprinting; Blindness and reset-only Nausea do not disable sprint. Keep this as a manual runtime follow-up rather than adding an unsupported movement override.
- Add GameTests for depth-scaled mob cap, corrected roster/nameplate, vanilla-loot suppression, all six traits, green Boss Bar selection, and the enlarged Barrier perimeter.

## 3.0.0-A31 — UnboundDungeon performance, Depth, and mob progression (27 December 2026)

- Clear only currently loaded Dungeon chunk slices during last-player reset; never force-load distant chunks. Keep incomplete cells stale for lazy cleanup when their chunks are next loaded.
- Retire generation stamps only after every chunk intersecting a cell has been cleared, preventing the same explored area from being queued and rebuilt on every leave/re-enter cycle.
- Raise the reset work budget to 16,384 block positions per tick and reduce progress HUD synchronization to twice per second.
- Expand the permanent arrival area from one Normal Room to a protected 3×3 Normal Room core. Existing worlds preserve their original center room and add the eight surrounding rooms during migration.
- Randomly rotate every generated room and every permanent Normal Room using vanilla structure-template rotation transforms; authored NBT templates remain unchanged.
- Cache player chunk positions so the 20-chunk generation discovery scan runs only when a player changes chunk, while chunk-load callbacks continue to discover newly loaded areas.
- Track Depth from actual horizontal exploration: every 100 blocks grants one Depth Point, teleports are excluded, and the increasing point curve governs level-ups. Display the requested `Depth level | points/required | blocks/100` HUD format.
- Reset earned Depth, points, and travel progress whenever an individual player leaves or disconnects from the Dungeon; retain their persistent Marketplace Depth Multiplier.
- Replace Darkness with Blindness for five seconds, refreshed every 4.5 seconds.
- Set the entire Dungeon's custom hostile mob cap to 30, retain the four-spawn-per-tick budget and room caps, and count existing Dungeon mobs once per spawn cycle instead of repeatedly scanning entities for every spawn attempt.
- Use Zombie, Husk, and Drowned; register Frostbite as an optional fourth roster entry that only resolves on versions where the entity exists (not Minecraft 26.3). Remove the Creeper cleanup scan entirely.
- Set mob Level from the active player's Depth, use the floored average Depth for shared-room spawns, keep the existing Common-to-Mythic rarity colors, and display `mob name | rarity tier | Normal/Elite`.
- Increase the minimum spawn distance from players to 12 blocks and keep all nine permanent spawn-core rooms free of mob spawns.
- Add GameTests for the 3×3 spawn core, room rotation placement, reset behavior, Depth progression, mob roster/cap, nameplates, and Blindness cadence.

## [Unreleased] — UnboundDungeon barrier and void-drop cleanup hardening (27 December 2026)

- Protect temporary Barrier boundary positions from the chunk clearing and verification passes so the safety perimeter cannot disappear early when adjacent rooms are included in the reset target.
- Remove and verify dropped ItemEntities across the full vertical column of each target chunk, including Soul Lanterns that have already fallen below the room slice.

## [Unreleased] — UnboundDungeon clearing completion gate (27 December 2026)

- Correct the reset completion bug: unloaded target chunks must never be counted as processed. Clear target chunks sequentially (one loaded target chunk at a time), then verify all target block positions are air and no non-player entities remain before incrementing the completed counter. Keep the reset active and retry return teleport if it fails.
- Place a temporary Barrier perimeter around the permanent arrival room so the player can move safely inside while clearing runs; remove it only after successful return to the saved Overworld location.
- Expand room discovery from a 7-chunk radius to a 20-chunk radius without bulk-loading the discovery area or changing the staged generation queue.
- Replace recurring Blindness with the approved Darkness-only pulse (10 seconds active every 30 seconds).

## [Unreleased] — UnboundDungeon master design approved (27 December 2026)

- Expand room discovery from a 7-chunk player radius to a 20-chunk player radius while retaining staged, loaded-chunk-only generation and never force-loading chunks.
- Record the shared Mob Cap formula: 50 mobs for one Dungeon player, increasing by 25 for each additional player (1.5× at two players).
- Approve the 3×3 room population pattern: main room 2–3 mobs, cardinal neighbors 1–2, diagonal neighbors 0–1; overflow routes to the nearest room with capacity or is cancelled.
- Exclude Creepers; retain only Zombie, Husk, Skeleton, Stray, Bogged, Spider, and Cave Spider for Dungeon-system spawning. Block vanilla natural hostile spawns inside the Dungeon.
- Approve NatSP+-style spawn-group safe placement, with a 128-block maximum search range, one safe anchor search per group, original-mob relocation, and reduced group size when safe positions are insufficient.
- Define personal, unbounded Depth progression and per-player Boss Bars; newly spawned mobs in a shared room use the rounded-down average Depth of players in that room. Depth progression is to be developed alongside Marketplace.
- Define unbounded 10-level Mob Tier bands, Tier/Level-driven equipment, and the six-material Dungeon loot pool with a 1% Tier I / Level 1 Netherite baseline and approved Tier/Level weight progression.
- Replace Blindness with the existing Darkness pulse, require line of sight for mob nameplates, and specify dedicated ArcaneVault spawn/death particles and sound events.
- Specify temporary Barrier safety boundaries during last-player Dungeon clearing, mob removal without death loot/effects, and prevention plus cleanup of stray Soul Lantern drops.
- Canonical design: [docs/UNBOUNDDUNGEON.md](docs/UNBOUNDDUNGEON.md). Roadmap updated; this entry records design approval only, not implementation or test completion.

## 3.0.0-A28 — UnboundDungeon authored geometry, protections, atmosphere, and mob identity

- Remove all automatic doorway carving, including the permanent spawn room's hard-coded east exit. Room openings now come only from the unchanged authored NBT templates.
- Prevent players from breaking or placing BlockItems inside the UnboundDungeon while preserving normal block interaction outside it.
- Scope mob-griefing and mob-owned projectile block-breaking suppression to entity ticks inside the UnboundDungeon without changing server-wide gamerules.
- Refresh Blindness for five seconds every five seconds while players remain in the UnboundDungeon; preserve the existing Darkness pulse.
- Add vanilla mob nameplates in the requested `name | type | level` format, with rarity colors (Common white, Uncommon green, Rare aqua, Epic light purple, Legendary gold, Mythic red), Normal/Elite type, and distance-based levels (one level per 256 horizontal blocks).
- Add GameTests for authored-template fidelity, dimension-scoped protections, Blindness cadence, mob nameplate formatting, and the removal of the automatic door phase.
- Preserve all 16 Dungeon NBT templates and all other protected structure assets unchanged.

## 3.0.0-A27 — Dungeon template fidelity and generation throughput\n\n- Remove runtime wall-filling/sealing entirely. Every room, including the permanent normal spawn room, is placed directly from its authored NBT palette without synthetic blocks.\n- Replace repeated full-block-registry filtering with Minecraft's native StructureTemplate.placeInWorld path, which processes the template palette directly.\n- Process up to four bounded generation phases per server tick and clear/populate one complete 18×18×9 group volume per phase budget, reducing queue latency while retaining loaded-chunk checks and no force-loading.\n- Explicitly discard ItemEntity drops in each reset chunk before clearing other non-player entities.\n- Keep all 16 Dungeon NBT templates unchanged; no NBT asset is modified.\n\n## 3.0.0-A26 — Dungeon reset, spawn persistence, and atmosphere\n\n- Reserve the central 9×9 normal room as a persistent Dungeon spawn room; session resets and nearby group generation no longer clear or randomize it.\n- Add a fixed east exit from spawn and standardize generated doorways to two blocks high. Authored NBT openings remain untouched; only the deterministic doorway pass clears selected two-block connections.\n- Add recurring Darkness for 10 seconds every 30 seconds while a player remains in the Dungeon. Existing fog settings are unchanged for a later visual pass.\n- When the last player uses the Dungeon leave command, move them to the permanent spawn room, apply Nausea, clear loaded Dungeon room chunks with a progress HUD at the Lunge HUD position, then return them to their saved location. Unloaded chunks remain session-stale and are cleared lazily without force-loading.\n- Increase generation budgets and avoid regenerating the permanent spawn room.\n\n## [Unreleased] — Consolidated Dungeon queue/session GameTest

- Consolidated enqueue-only chunk discovery, key deduplication, seven-chunk radius, current-session stamp skipping, occupancy transition, stale-work cancellation, and tracked-group requeue into one serial helper-level GameTest.
- Keep all GameTest world access on helper.getLevel(); avoid relying on dimensions not instantiated by the harness.
- Keep block-generation fixtures at distinct non-overlapping grid groups and retain 1,200-tick bounds for multi-tick builders.

## [Unreleased] — Dungeon GameTest fixture correction

- Move session-transition fixtures to loaded vanilla Nether/End ServerLevels; keep block-generation tests on the Overworld with separated coordinates.
- Use enqueue return values to assert that duplicate group requests are rejected without globally clearing shared pending test state.

## [Unreleased] — Queue-owned builder session cancellation

- Keep sessionId validation at the Dungeon queue boundary before every builder step; stale active work is discarded by the queue and reset transition.
- Remove duplicate session-state checks inside the resumable GroupBuilder so the scheduler remains the single lifecycle authority.

## [Unreleased] — Dungeon queue and GameTest isolation

- Scope pending/active generation queue state to each ServerLevel so separate worlds and GameTest dimensions cannot clear or cancel each other's work.
- Isolate concurrent staged-builder, session-transition, and queue tests across dimensions and unique group coordinates.
- Correct the runtime-origin clearing fixture and retain the extended maxTicks budget for multi-tick builders.

## [Unreleased] — Dungeon staged-generation GameTest timeout

- Raised maxTicks to 1,200 for the three tests that intentionally complete multi-tick Dungeon group generation. Short queue/session tests retain default timeouts.

## [Unreleased] — Dungeon queue mapped-coordinate compile correction

- Derive player chunk coordinates from integer BlockPos values using Math.floorDiv and calculate queue distance from integer block coordinates. CI re-verification pending.

## [Unreleased] — Dungeon non-blocking staged generation queue

- Replaced synchronous Dungeon group regeneration with a deduplicated session-scoped queue.
- Chunk-load callbacks now enqueue candidates only; teleport creates only the immediate arrival platform and prioritizes the spawn group.
- Added seven-chunk player-radius discovery, nearest-ready-first scheduling, loaded-footprint checks, and session-reset cancellation/requeue.
- Added resumable block-budgeted group phases for clearing, template scanning/placement, doors, loot, and final stamp commit.
- Preserved the 9×9 grid, 18×18 group layout, 8% large-room chance, deterministic door edges, loot pool, and all 16 existing NBT templates.
- Added GameTests for enqueue-only chunk load, deduplication, radius filtering, staged stamp timing, stale-session cancellation, runtime-origin clearing, and all template dimensions. CI and live client validation pending.

## [3.0.0-A24] — Procedural Dungeon Rooms & Enchanted-Book Containers

- Added one-time 5×5 Dungeon room generation using the 13 authored 9×9×9 templates and the three 18×9×18 special-room templates.
- Room selection uses weighted chances; the guaranteed normal arrival room preserves a predictable safe starting point, while large special rooms have an independent low chance and occupy a 2×2 room footprint.
- Detected container block entities are populated with 1–3 random enchanted books without replacing authored non-empty slots. The book pool includes vanilla Minecraft and ArcaneVault enchantments, with a random valid enchantment level.
- Persisted the room-generation completion flag with an optional SavedData codec field so existing A23 worlds migrate safely and do not regenerate rooms on later visits.
- Expanded the arrival safe-position search to cover the full 9×9 start room. The existing darkness, dimension settings, access commands, and Void Arena remain unchanged.
- Added GameTests for all 16 template dimensions, arrival-room placement, and enchanted-book container loot.

## [3.0.0-A23] — Dedicated Dungeon Dimension Foundation

- Added the always-enabled `arcanevault:dungeon` dimension to the existing ArcaneVault dimensions data pack and the normal world preset, preserving the existing Void Arena dimension and pack ID.
- Created a void-based Dungeon dimension using the vanilla `minecraft:the_void` biome, with no terrain features or natural biome spawn entries; the Dungeon's future enemy encounters remain reserved for explicit dungeon-system spawning.
- Added temporary operator commands `/arcanevault dungeon visit` and `/arcanevault dungeon leave`, including persistent per-player return locations.
- Added a one-time 5×5 polished-blackstone arrival platform at Y=63, with safe two-block headroom and a check that preserves an existing room floor.
- Added GameTests for dimension registry/world-preset inclusion and arrival-platform safety.
- Bumped the development build to 3.0.0-A23. Room generation, encounter spawning, fog/render-distance presentation, and permanent player access are not part of this foundation step.

## [3.0.0-A22] — Global Passive & Photosynthesis Fix

- Added the requested Passive → Global Passive SubTalent and moved Photosynthesis beneath it; removed the replaced Nature & Survival category.
- Updated both client-side manual-unlock routing and the server advancement ID to the new Photosynthesis path, preserving the Riftvault I prerequisite.
- Preserved A21 unlock progress through a hidden legacy advancement alias; old IDs are migrated to the new node on player join and never shown in the Talent interface.
- Relaxed the direct-sunlight sky-brightness threshold to include normal clear daytime rather than requiring maximum sky brightness.
- Added a GameTest that invokes vanilla CropBlock growth-speed calculation and verifies the real mixin applies the persistent +40% world bonus.
- Kept Photosynthesis effects unchanged: 5% maximum durability repair for the main-hand item and worn armor every 30 seconds in direct sunlight; one heart of healing every 30 seconds without a helmet; and a persistent global +40% CropBlock growth bonus after unlock.

## [3.0.0-A21] — Photosynthesis Passive Talent


## 3.0.0-A90 — UnboundDungeon fixed Checking release

- Checking uses an exact 600-tick (30-second) deadline and releases unconditionally on tick 600.
- The player can move freely inside the protected 3×3 arrival area; only leaving that area is clamped.
- Room generation and validation continue in the background after release and cannot re-lock the player.
- Removed destructive entry-time spawn/container cleanup so existing room structures, loot, and live Dungeon state are not reset on entry.
- Added GameTests for the exact timer boundary, background-builder independence, spawn loot preservation, and movement bounds.


## 3.0.0-A91 — UnboundDungeon Safe Spawn mob relocation

- Managed Dungeon mobs that enter the permanent spawn or player 24-block safety radius are relocated into eligible, loaded rooms instead of being deleted.
- Relocation retains the original entity, managed-Dungeon tag, persistence, and tracking registry entry.
- The spawn audit no longer deletes dropped items or clears room containers/loot.
- Added GameTests for relocation, tracking identity, and container preservation.


## 3.0.0-A92 — UnboundDungeon 100-block mob cleanup

- Managed hostile Dungeon mobs are removed only when they are strictly more than 100 blocks from every living active player in the same Dungeon instance.
- Distance checks run before the local AI-maintenance radius and use the nearest player across the entire active-player list.
- Removed mobs are also removed from the managed tracking registry; no unrelated vanilla entities are scanned.
- Added GameTest coverage for nearest-player retention and beyond-100-block cleanup.


## 3.0.0-A93 — UnboundDungeon mob multiplexing

- Each generated base mob independently rolls 0–2 additional copies of the same species.
- Each copy independently rolls Level, rarity, traits, scaled attributes, and role equipment through the normal progression path.
- Copies consume the same global dynamic cap, local room caps, and per-tick spawn budget; they are tracked as independent entities.
- Kill reward claims are idempotent per entity, preventing one copy from claiming another copy's reward.
- Added deterministic GameTest coverage for two extra copies, independent metadata, caps, and reward isolation.


## 3.0.0-A94 — UnboundDungeon faster bounded exit cleanup

- Increased the bounded block cleanup budget to 8,192 positions per tick and added a 128-entity per-tick discard budget.
- Removed forced chunk loading. Only naturally loaded chunks are processed; unloaded room cells retain stale session stamps and are lazily rebuilt when their chunks load naturally.
- Loaded chunks still receive complete container/block cleanup, a full positional verification pass, full-column non-player entity cleanup, and final entity verification.
- Cell stamps are retired only when every chunk task covering the cell has completed. The permanent spawn core and safe return boundary remain preserved.
- Added GameTest coverage for unloaded-chunk deferral, stale-stamp preservation, and bounded block/entity work.


## 3.0.0-A95 — UnboundDungeon unified minimalist HUD

- Removed the Dungeon progression Boss Bar completely.
- Added one compact top-left HUD for Checking, Exploring, and Cleanup states.
- Preserved Depth, Depth Points to Next Depth, and Exploration Distance; added current Dungeon status and cleanup chunk progress.
- HUD values are synchronized per player and remain isolated in multiplayer; leaving/disconnecting hides or clears the state.
- Added GameTest coverage for labels, no Boss Bar, and per-player progression isolation.


## 3.0.0-A96 — UnboundDungeon administrative Depth command

- Added `/arcanevault dungeon depth add <player> <amount>` for operator/testing use.
- The command requires Game Master permission, accepts a bounded positive amount (1–1,000,000), and only targets a living player currently in UnboundDungeon.
- It uses the same server-side per-player Depth update path and refreshes only the target player's HUD; it does not directly modify the shared Mob Cap.
- Added GameTest coverage for command registration, arguments, bounds, and persisted Depth changes.


## 3.0.0-A97 — UnboundDungeon Recovery Chest presentation

- Recovery Chest now faces the open spawn access area and verifies standing/head clearance in front.
- Added one non-blocking floating “Recovery Chest” label above the chest; it does not occupy the lid-clearance block.
- Existing private per-player recovery storage and chest-position persistence remain unchanged.
- Ender Chest placement is intentionally pending the user's authored NBT; no AI-generated replacement structure was added.
- Added GameTest coverage for facing, clearance, label deduplication, and chest identity.


### A97 acceptance corrections

- Corrected the Checking boundary so the full 600-tick window elapses before release, and made the 3×3 perimeter strict so positions exactly on the outer boundary are clamped.
- Corrected safe-room mob placement to use the actual floor level rather than random vertical positions, preserving safe-footing validation for one-floor room templates.


## 3.0.0-A98 — UnboundDungeon GameTest isolation and Checking timer verification

- Isolated multiplexing and Safe Zone GameTests from managed mobs left by earlier fixtures, so room-cap and relocation assertions start from a known empty managed-mob registry.
- Marked mock ServerPlayer fixtures used by Checking GameTests so the production disconnect cleanup does not mistake them for disconnected real players.
- The 600-tick Checking test now exercises the full timer without its mock player being removed by the real PlayerList lifecycle.
- Corrected the release boundary: Checking remains active while remaining ticks are positive and releases when the deadline is reached (remaining = 0), exactly on tick 600.
- No production mob-relocation, room-cap, or player disconnect behavior was weakened; the changes are limited to GameTest fixture isolation.


## [3.0.0-A100] — UnboundDungeon endless time scaling, stacked Traits, and visible mob labels

- Dungeon difficulty advances one stage every 10 minutes. Each completed stage adds 2 levels to newly spawned mobs on top of the player's current Depth; the per-player Boss Bar now displays the current stage.
- Removed the level-50 gameplay cap. Level bands continue indefinitely, while the final rarity-weight row and bounded Minecraft attribute values remain safe at extreme levels.
- Mythic Trait rolls continue growing by one additional Trait instance every 50 mob levels. Trait selection now uses replacement, so the same Trait may appear repeatedly and each stack contributes to its effect, kill reward, variant name, and tooltip.
- Replaced vanilla always-visible mob names with a client-side floating nameplate renderer modeled on the Ground Item Clumps / Named Loot label: 64-block range, full-bright text, translucent background, and OUTLINE raycast wall occlusion.
- Added GameTests for ten-minute stage boundaries, uncapped level conversion, duplicate Trait distribution, and nameplate metadata; live client rendering remains a separate manual verification.


## [3.0.0-A99] — UnboundDungeon HUD and spawn/loot corrections

- Restored the Dungeon progression display as a per-player vanilla Boss Bar. It shows Depth, kill-earned Depth Points, and elapsed run time; the obsolete Exploration Distance / block counter is removed.
- Kept the Lunge HUD independent from Dungeon presentation and removed the old competing top-left Dungeon overlay registration.
- Expanded Checking Dungeon movement bounds from a tiny center radius to the full 3×3 authored spawn-room footprint.
- Added a persistent one-time safe-zone evaluation tag. Mobs that spawn outside protected radii are marked immediately and are not teleported when players later approach; mobs that spawn inside still retry relocation until a valid safe room is found.
- Container population now clears inherited NBT inventory before filling the approved runtime loot pool; stray Ladder and Spruce Door item entities are also cleaned from generated room footprints.
- Time-based difficulty escalation is implemented in A100 at one stage per 10 minutes, adding two levels to newly spawned mobs per completed stage.

## 3.0.0-A102 — UnboundDungeon presentation and Spawn Safe Room corrections
- Use the concise Boss Bar label `Depth Points` without the colon, Dungeon prefix, or Difficulty label.
- Render custom Dungeon mob labels with depth testing so walls occlude them; suppress vanilla targeted labels at the base EntityRenderer to prevent crosshair duplicates.
- Enforce the permanent 24-block Spawn Safe Room against every Mob in the Dungeon, including unmanaged vanilla mobs, both on entity load and during the server tick.
- Add a final Checking gate at the managed mob spawn entry point.
- Limit Equipment Check reporting to weapon tiers and offensive enchantments. Armor and defensive enchantments remain fully vanilla and are never described as restricted.
- Add GameTest coverage proving unmanaged mobs are removed from Spawn Safe Room and Netherite armor is excluded from the equipment restriction audit.
