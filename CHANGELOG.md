## ArcaneVault 2.8.0 — Stable Release Verification (20 December 2026)

- Source of truth: `Usuup/ArcaneVault`, branch `feature/oathbound-stage-4-final-forging`, source commit `297d0fdf3496984233581dcfab4898baef46d65e`.
- This mirror's version metadata is `mod_version=2.8.0`; the verified JAR is `arcane-vault-2.8.0.jar`.
- Build **#893 — SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50641791254.
- GameTest **#739 — SUCCESS, 195/195 required tests passed**: https://github.com/Usuup/AV-Build/actions/runs/50641791158.
- Artifact: `AV-release-ArcaneVault-2.8.0`, ID `17372058482`, ZIP size 1,438,085 bytes: https://api.github.com/repos/Usuup/AV-Build/actions/artifacts/17372058482/zip.
- Artifact ZIP SHA-256: `3b9de43c853ce4ee2de7e2f0130a6d8c8648736d975a0a510dbb129bce2d50e1`. Expires 19 January 2027.
- The initial #892/#738 attempt stopped in the upstream-source shell gate because the newly inserted allowlist separator was escaped incorrectly. It failed before compilation or GameTests; the workflow was corrected in mirror commit `2a70b116f834280781206c2bb6fc4e7a48c4a1dd`, after which #893/#739 passed.
- Verification covers the release build, resource/JAR contents and metadata checks, and the registered 195-test GameTest suite. It does not claim separate manual client, live-world multiplayer, or dedicated-server soak verification.
- Mirror boundaries remain intact: `CustomAnvilTransaction.java` stays source-only, and workflow files remain exclusive to AV-Build.

## ArcaneVault 2.8.0 — Stable Build/Test Mirror Sync (20 December 2026)

- Synced the release metadata to source commit `297d0fdf3496984233581dcfab4898baef46d65e` from `feature/oathbound-stage-4-final-forging`.
- Advanced mirrored `mod_version` to `2.8.0`; the build workflow now expects `arcane-vault-2.8.0.jar` and Fabric metadata version `2.8.0`.
- Updated both workflow source allowlists and renamed the uploaded release artifact to `AV-release-ArcaneVault-2.8.0`.
- The previous code snapshot passed Build #891 and GameTest #737 (195/195); the post-version-bump CI run is triggered by this sync and must pass before the 2.8.0 artifact is treated as the distributable release.
- The mirror continues to exclude source-only `CustomAnvilTransaction.java`; workflow files remain exclusive to this repository.

## Stage 4.9 — Oathstrike, Remnant, Loot & Arena Performance Corrections (20 December 2026)

- Mirrors ArcaneVault source snapshot 59a5d086db256e7285da954e4cc02f1a78007c51.
- Oathstrike: Strike Critical 90%; Samsara cooldown 6,000 ticks (300 seconds); Thorns reflection excluded from Parry.
- Lunge: 0–15 Leyline XP spend, fixed 30-tick recharge, movement-only/no dash damage, 20-tick Speed II + Absorption I, and 3-block targeted safe-stop. Target contact remains the Whirlwind trigger.
- Remnant preserves vanilla Husk navigation goals and movement-speed attribute.
- Tailwind: 50% Wandering Trader offer and 50% Trial Chambers reward/reward_unique/reward_ominous chest loot. Thermal Glide: 45% Nether Bridge chest loot.
- Void Arena ordinary-Lantern cleanup filters the StructureTemplate block list; Soul Lanterns are preserved. Sanctuary generation and oathkeeper_arena.nbt are unchanged.
- Corrected stale GameTests for Samsara's 300-second cooldown, movement-only Lunge, template-relative lantern cleanup, and deterministic Rain Arrow line of sight.
- CI: [Build #890 — SUCCESS](https://github.com/Usuup/AV-Build/actions/runs/50631978907); [GameTest #736 — 195/195 SUCCESS](https://github.com/Usuup/AV-Build/actions/runs/50631978916).
- Release artifact: [AV-test-Oathbound-Stage2-Combat-Revision](https://api.github.com/repos/Usuup/AV-Build/actions/artifacts/17368407274/zip) (SHA-256: ce045eb54fd924df17d0bf29e348a89886a95a4e1fa6bb34a5e083d6324f84f1).

## Stage 1 — Combat, Fallen Oathkeeper & Night Remnant Regression (19 December 2026)

- Mirrored ArcaneVault source/test snapshot `00dcfbc21d891da19aee223d4e4d2e68616f6dec`.
- Whirlwind now verifies the two-trigger OR contract: two consecutive successful Sweeping Attacks (targets may differ; a non-sweep breaks the sequence) or one successful Targeted Lunge hit; each activation spends 8 Leyline XP without a cooldown.
- Lunge remains 0–15 Leyline XP, fixed 30-tick recharge, +0.4 armor-piercing damage per XP up to +6.0, Speed II and Absorption I for 20 ticks.
- Parry Counter remains 25 ticks, left/right-click with snap-step, exact parried melee damage + 3 HP healing, or projectile reflection + 2 HP healing.
- Fallen Oathkeeper retains three-tick Rapid Fire, mandatory Crossbow Line of Sight, 24-direction Scatter Bolt and the 30-tick-telegraphed Rain Arrow from +22 blocks (radius 5.0, spacing 0.5).
- Added focused night-spawn, exact loot/idempotency, and full-inventory queue tests to the registered core GameTest suite; unrelated Remnant roaming/pillar tests remain outside this Stage 1 run.
- Verified reward contracts remain unchanged: Remnant 10 Diamonds / 5 Gold Blocks / 2 Totems / +50 Karsha; Fallen Oathkeeper 30 Diamonds / 30 Gold Blocks / 10 Totems / +100 XP levels / +500 Karsha, in addition to the Sigil.
- Four Version B regressions remain preserved: weapon-slot handling, Trial Oathstrike V rollback, Preservation/Penchant direct enchanting without a book, and shield disable only on an active shield hit.
- Source code/test snapshot: `00dcfbc21d891da19aee223d4e4d2e68616f6dec`; AV-Build `UPSTREAM_SOURCE_COMMIT` points to the same snapshot.
- AV-Build Build **#852 — SUCCESS** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50497432736)); GameTest **#698 — SUCCESS, 185/185 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50497432738)).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar` ([artifact](https://github.com/Usuup/AV-Build/actions/runs/50497432736/artifacts/17313910552)).
- Mirror boundary preserved: no edits to `oathkeeper_arena.nbt`, Soul Lantern layout, or source-only `CustomAnvilTransaction.java`; workflow files remain exclusively in AV-Build.

## Stage 4.8 — Oathstrike Combo GameTest Alignment & CI Verification (19 December 2026)

- Mirrored source code/test snapshot `f807c1011f2164b73d65e8a13d11cabd6614d0f5`; mirror implementation commit `73c27d06eb6d1b005bd2b968581ef4f32ef03c87`.
- Updated legacy Whirlwind coverage to the actual two-basic-hits + same-target Targeted Lunge-hit combo. It verifies counter reset and immediate activation on the next combo without a timer cooldown.
- Parry Counter tests cover exact parried melee damage + 3 HP healing within 10 ticks, projectile reflection to the original shooter + 2 HP healing, and the boss's 160-tick internal cooldown.
- Lunge tests cover dynamic Leyline spend from 0 to 15 XP, four recharge ticks removed per XP with a four-tick minimum, and Speed II + Absorption I for 20 ticks when XP is spent.
- Preservation regression now expects Penchant Common and `minecraft:in_enchanting_table`, and explicitly rejects Penchant Uncommon/disabled classification. The obsolete Librarian/book-only expectation is removed.
- Also aligned the Samsara target-count assertion and established an unobstructed high-altitude sensing fixture for the Fallen Oathkeeper Piercing Volley test.
- Build **#831 — SUCCESS** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50459419658)); GameTest **#677 — SUCCESS, 177/177 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50459419637)).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar` ([artifact](https://github.com/Usuup/AV-Build/actions/runs/50459419658/artifacts/17298690292)).
- `UPSTREAM_SOURCE_COMMIT` pins the tested code snapshot; documentation-only follow-up commits do not change the source code pin. `CustomAnvilTransaction.java` remains excluded; only AV-Build retains the two workflow files; the existing Base64 arena restore remains intact; `oathkeeper_arena.nbt` and the Soul Lantern wall layout were not modified.

## Stage 4.7 — Server Safety, Oathkeeper Combat Limits & Soulbound Recovery (19 December 2026)

- Mirror commit `9be658182ee25054773fbc0b6d9d3c75d71969ae`; tested ArcaneVault source snapshot `a2672226656bb4888cc5c56d8b25418fb3196d1c`.
- Client-safe Samsara death handling and null-safe Stage 3/Oathstrike SavedData accessors are mirrored. The death mixin exits on client; the service only handles ServerLevel entities.
- Fallen Oathkeeper Crossbow: Basic Ranged Attack and Pinning Bolt **6–36 blocks + LOS**; Rapid Fire **8–32 + LOS**, rechecked during the active volley; Skyfall **8–40 blocks**, intentionally ignores LOS. Blocked/out-of-range targets cause navigation toward the player; delayed combo/dash attacks revalidate sight.
- Hoe undead spawn on safe floor **2–4 blocks around the boss**. Boss-to-own-summon and summon-to-boss damage is cancelled for direct, AoE, and owner-attributed projectile damage.
- Soulbound owner lookup and pickup authorization ensure the original owner can always recover the sword. JOIN/AFTER_RESPAWN reconciliation restores missing UUID-bound inventory items and removes duplicate world drops.
- Stage 4 Final Forging remains at **500 XP levels** using the First Forge Anvil transaction pattern; `CustomAnvilTransaction.java` remains excluded from this mirror.
- Preservation: `oathkeeper_arena.nbt` was not changed; the existing restore-from-Base64 workflow step remains intact; `VoidArenaService.java` and the Soul Lantern wall layout were not changed. AV-Build retains only `build.yml` and `gametest.yml` under `.github/workflows`.
- Build **#822 — SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50447618563. GameTest **#668 — SUCCESS, 171/171 required tests passed**: https://github.com/Usuup/AV-Build/actions/runs/50447618575.
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar`: https://github.com/Usuup/AV-Build/actions/runs/50447618563/artifacts/17293645926.
- `UPSTREAM_SOURCE_COMMIT` is advanced to the source changelog commit after this documentation sync; the next CI pass verifies the same code snapshot with the updated repository documentation.

## Stage 4 — Final Forging Anvil Transaction (19 December 2026)

- Synced source snapshot `c5ad4e78c8483dc5d326d8b4484ff7c1939d3d1a`; this mirror commit includes the inherited `ItemCombinerMenu.player` accessor fix and the 500-level Final Forging integration.
- Final Forging uses the same active Anvil result-slot route as First Forge: explicit cost slot, server-authoritative pickup validation, numeric client cost label, and vanilla result extraction for XP debit/input consumption.
- Cost is **500 XP levels**. GameTest covers Survival rejection at 499, acceptance at 500, matching Sword/Sigil UUID + owner, and Stage 4 ascension.
- Build **#812 — SUCCESS** ([run](https://github.com/Usuup/AV-Build/actions/runs/50439644720)); GameTest **#658 — SUCCESS, 167/167 required tests passed** ([run](https://github.com/Usuup/AV-Build/actions/runs/50439644747)).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar` ([artifact](https://github.com/Usuup/AV-Build/actions/runs/50439644720/artifacts/17289134530)).
- `UPSTREAM_SOURCE_COMMIT` pins the tested source snapshot. The mirror keeps `.github/workflows/build.yml` and `.github/workflows/gametest.yml` only; `CustomAnvilTransaction.java` remains excluded. The custom arena NBT is restored from the existing Base64 payload and was not changed.

## Stage 4.6 — Oathkeeper Phase Supplies & Karsha Currency (19 December 2026)

- Pinned ArcaneVault source snapshot: 2d26cbda7dcd196606d912b2d19f5cc1e5debb85; mirror implementation commit: 47a66ee030cec52f4388107052e93a354f371e76.
- Build #809 — SUCCESS: https://github.com/Usuup/AV-Build/actions/runs/50437981509.
- GameTest #655 — SUCCESS, 167/167 required tests passed: https://github.com/Usuup/AV-Build/actions/runs/50437981566.
- Artifact AV-test-Oathbound-Stage2-Combat-Revision contains arcane-vault-2.7.0.jar: https://github.com/Usuup/AV-Build/actions/runs/50437981509/artifacts/17288029362.
- Added 20 E'Gapple at each of the three Oathkeeper duel phase entries, Soulbound fallback for inventory overflow, +100 XP levels and +500 Karsha on final Phase 3 victory, persistent UUID-keyed Karsha balance, the ancient coin placeholder item, and player/admin balance commands.
- Karsha gameplay income is exclusive to final The Fallen Oathkeeper victories; OP level 2+ add/set commands are administrative only.
- The mirror keeps both workflow files and the Base64 arena restoration payload. oathkeeper_arena.nbt was not changed or uploaded; CustomAnvilTransaction.java remains excluded.

## Stage 4.5 — Universal Leyline, Void Arena Safety & Samsara Oathkeeper (19 December 2026)

- Pinned ArcaneVault source: `f7d12c495a1f95e33145d70a68b2bfd3d6c016b4`; AV-Build mirror commit: `ffe78aead9dcb4013bba00e780313d4d386fb5d7`.
- Build **#803 — SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50435816025.
- GameTest **#649 — SUCCESS, 164/164 required tests passed**: https://github.com/Usuup/AV-Build/actions/runs/50435816033.
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar`: https://github.com/Usuup/AV-Build/actions/runs/50435816025/artifacts/17288745413.
- Mirror synced universal Leyline durability eligibility, persisted Void Arena death inventory restoration, interactive portal confirmation, spawn/fortress Soul Lantern updates, 3-phase 1,000-HP Samsara, five dual-wield combos, boss Parry/health-aware AI, FOLLOW_RANGE 128 and dynamic 21-arrow Multishot X.
- The NBT restoration-from-Base64 workflow remains intact; `oathkeeper_arena.nbt` was not changed or uploaded. `.github/workflows` remains exclusively in AV-Build, and `CustomAnvilTransaction.java` plus its source-only GameTest references remain excluded from the public mirror.

## Stage 4.4 — Void Arena Floor Lighting & Oathkeeper Ranged Fix (18 December 2026)

- Mirror commit: `5e2e5f0fc98da817379e30eb07f427071fd8b6d8`; pinned ArcaneVault source snapshot: `a22d9250462f491936602f3b737b6e5d19e458bc`.
- Build **#797 — SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50344862973.
- GameTest **#643 — SUCCESS, 159/159 required tests passed**: https://github.com/Usuup/AV-Build/actions/runs/50344862949.
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` contains `arcane-vault-2.7.0.jar`: https://github.com/Usuup/AV-Build/actions/runs/50344862973/artifacts/17248941476.
- Mirror includes template post-processing for ordinary Lantern cleanup and the seven-block Redstone Block / lit Redstone Lamp / Black Stained Glass floor grid, with altar exclusion and Creative permission. Fallen Oathkeeper basic Crossbow shots use direct Smart Ballistic arrows; overhead Skyfall remains the `SCATTER_BOLT` skill path.
- Workflow files remain only in AV-Build; the custom arena NBT restoration from stored Base64 payload is preserved. `oathkeeper_arena.nbt` was not changed or re-uploaded, and `CustomAnvilTransaction.java` remains excluded.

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

## Stage 4.2 — ArcaneVault Arena, Anvil Forging & Boss Balance Mirror (18 December 2026)

- Mirror ArcaneVault source commit a1708a15d06c1d96054cc4872be54dce14cc4654 and its Stage 4.2 changelog.
- Include the Void Arena anti-grief hooks, Stage 3 ritual/commands and respawn restoration, Anvil Final Forging preview/commit, boss balance changes, Parry impact particles and E'Gapple recipe.
- Keep .github/workflows exclusively in AV-Build. Keep CustomAnvilTransaction.java and private-only transaction implementation out of this public mirror.
- Verify Build #707: SUCCESS and GameTest #553: SUCCESS — 153/153 required tests passed. Build: https://github.com/Usuup/AV-Build/actions/runs/50307234528. GameTest: https://github.com/Usuup/AV-Build/actions/runs/50307234450.
- A 4,101-entity GameTest confirms Trial Oathstrike restoration scans beyond the former 4,096 cutoff. The custom oathkeeper_arena.nbt file is not yet in the ArcaneVault source branch; the runtime loader is prepared and Circular Sanctum fallback remains active until the file is committed.

## Stage 4.1 — Universal LivingEntity Combat, Boss Victory Flow & Parry FX (18 December 2026)

- Mirror the approved ArcaneVault Stage 4.1 snapshot: universal Oathstrike/Samsara, Preservation Shield, and Oathvolley handlers for server-side `LivingEntity`, while retaining ServerPlayer quest/progress validation.
- The Fallen Oathkeeper now keeps an enchanted offhand Shield in all five loadouts (Unbreaking V, Thorns V, Preservation V), actively blocks, and uses the same Lunge/Whirlwind/Rapid Fire/Skyfall/Pinning Bolt executors as players.
- Add the 100-tick victory transition with title, sound, particles, UUID-bound Sigil magnet pickup, Soulbound inventory fallback, and delayed return teleport; full-dimension Void Arena cleanup prevents duplicate non-player mobs.
- Parry (G) now has a dense CRIT/ENCHANTED_HIT/SOUL_FIRE_FLAME/SWEEP_ATTACK burst and layered metal impact audio.
- Migrate Heirloom/Sigil to `arcanevault:` items with rarity/lore/localization; retain marked legacy item compatibility. Remove per-category weapon limits and preserve weapon UUIDs through Diamond-to-Netherite Smithing for Stage 4.
- Public AV-Build test source remains policy-adapted: private `CustomAnvilTransaction` implementation and its private-only tests are excluded.
- AV-Build Build #690: **SUCCESS**. GameTest #536: **SUCCESS — 149/149 required tests passed**. Resource validation and release artifact verification passed.
- Upstream source snapshot: `2f16de41601e2ae636eb60829bcf82f4fc34ae11`. AV-Build snapshot commit: `21165c64492e262c3132c07d0840d790df3c63f4`.
- Release JAR SHA-256: `7b155b9a434b8fca707d8fd1c32d81f11a0910ff887149a5f6a0290176fcc365`.
- Automated CI does not replace dedicated-server, multiplayer, and client-side visual playtesting.

## Stage 4 — Final Forging & Oathkeeper's Sigil Protection (18 December 2026)

- Mirror the private ArcaneVault Stage 4 snapshot from `feature/oathbound-stage-4-final-forging`.
- Final Forging is performed by Shift + Right Click on an Anvil with the registered Oathbound Sword in MAIN_HAND and its owner-bound Oathkeeper's Sigil in inventory. The transaction validates the sword UUID, owner UUID, Sigil binding, Stage 3 claim, and Oathstrike IV before consuming one Sigil and permanently applying Oathstrike V.
- Persist the Stage 4 ascended state in `OathboundSavedData` and sword custom data; add ascended lore and anvil/thunder/gold/soul-flame feedback. Prevent repeat forging and Stage 3 duel re-entry.
- Protect the Nether-Star-based Sigil from Beacon payment, vanilla crafting-result extraction/ingredient consumption, furnace ingredient/fuel slots, and small non-Oathbound transaction inputs.
- Add three Stage 4 GameTests for Beacon/crafting/furnace protection, successful forging/consumption/permanent Oathstrike V/repeat rejection, and sword/owner UUID mismatch rejection.
- Verified ArcaneVault source commit: `242b5aa64b198c5cf90c8645331d6d23c61dc3b8`; AV-Build code snapshot commit: `b000d449f70b2e2e7a2e09e51cbb19144a1d4b34`.
- AV-Build Build #673: **SUCCESS**. GameTest #519: **SUCCESS — 141/141 required tests passed**.
- Artifact `arcane-vault-2.7.0.jar`, SHA-256 `9a06bc5cea2035964fa909d4579c8e789aa3127a3be03f5df96552aa787ce746`.
- CI does not replace manual dedicated-server, in-game, and multiplayer validation.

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

## [Unreleased] — Stage 3 Void Arena GameTests

- Add GameTests for custom dimension availability, Circular Sanctum fallback geometry (altar, concentric floor ring, hidden lighting, all eight pillars, perimeter wall and obsidian supports), and one-time SavedData generation.
- Respect the optional `oathkeeper_arena.nbt` priority: fallback-specific assertions are skipped when a supplied template is present.
- Source branch final commit: `1f24bb60a48dcd50b576340ba4b81f2958438e5f`.
- Follow-up test harness fix: implement Fabric's `CustomTestMethodInvoker.invokeTestMethod` contract explicitly.
- Diagnostic follow-up: report LevelStem registry keys and loaded server levels separately to isolate registry registration from ServerLevel creation.
- Dimension-loading correction: duplicate the dimension definitions in an `ALWAYS_ENABLED` built-in data pack, so the LevelStem and DimensionType registries receive them before world creation.
- Diagnostic follow-up: include the selected data-pack IDs in the GameTest failure output to confirm whether the always-enabled pack is active.
- Diagnostic follow-up: include the loaded DimensionType registry keys alongside active data packs to distinguish a pack-selection issue from dimension-stem integration.
- World preset integration: include `arcanevault:void_arena` in the default `minecraft:normal` preset so new normal worlds and the GameTest world include the custom LevelStem, while retaining the standalone dimension and dimension-type definitions.
- Diagnostic follow-up: report the dimension keys inside the selected vanilla normal WorldPreset to verify whether the override is active in the GameTest server's registry context.
- GameTestServer uses a synthetic test dimension rather than instantiating every datapack dimension. The suite now verifies the custom DimensionType and the default normal WorldPreset's LevelStem, then runs the exact same fallback generator and SavedData code in its sandbox level.
- Geometry test correction: sample crying obsidian inside the altar's actual radius-4 boundary.
- Build #609: **SUCCESS** ([run 50203122979](https://github.com/Usuup/AV-Build/actions/runs/50203122979)).
- GameTest #455: **SUCCESS** — **125/125 required tests passed** ([run 50203122953](https://github.com/Usuup/AV-Build/actions/runs/50203122953)).
- GameTestServer uses a synthetic test dimension; the suite verifies the Void Arena DimensionType and its LevelStem in the default normal WorldPreset, then tests the same generator and SavedData logic in the sandbox level. A dedicated-server/in-game teleport check remains separate.

## [Unreleased] — Stage 3 Circular Sanctum arena foundation

- Add one-time arena generation in the `arcanevault:void_arena` dimension, persisted by dimension-local `SavedData`.
- Prefer `data/arcanevault/structure/oathkeeper_arena.nbt` when present; otherwise build the symmetric Circular Sanctum fallback with concentric floor rings, hidden lighting, eight guardian pillars, and a reinforced perimeter.
- Add operator-only `/arcanevault arena visit` and `/arcanevault arena leave` commands with UUID-keyed persistent return locations.
- Source commit: `02efc8d2fbc7941aa3dd430c33c32cbdbf1b74f0`.
- Follow-up compile correction: use the 26.3 `ColorCollection` API for black stained glass and a cap-supported hanging soul lantern (the legacy `Blocks.CHAIN` constant is not exposed in this version).
- Build #599: **SUCCESS** ([run 50199289812](https://github.com/Usuup/AV-Build/actions/runs/50199289812)).
- GameTest #445: **SUCCESS** ([run 50199289822](https://github.com/Usuup/AV-Build/actions/runs/50199289822)).
- No Anvil portal, Trial Oathstrike V, or Fallen Oathkeeper entity is included.

## [Unreleased] — Stage 3 Void Arena dimension foundation

- Register the data-driven `arcanevault:void_arena` dimension with an air-only flat generator and the vanilla `minecraft:the_void` biome.
- Add the dedicated dimension type and the `VoidArenaDimensions.VOID_ARENA` resource key.
- Source commit: `28e1d26401b3af2b492723fadae1f8fd5fe18a0d`.
- Build #597: **SUCCESS** ([run 50198517981](https://github.com/Usuup/AV-Build/actions/runs/50198517981)).
- GameTest #443: **SUCCESS** ([run 50198517910](https://github.com/Usuup/AV-Build/actions/runs/50198517910)).
- No Stage 3 portal, Trial Oathstrike V, or boss code is included.

## 2.7.0 Stable — Stage 2 Final Parry Counter (18 December 2026)

- Successful player Hold Parry applies 30 ticks of Blindness and a 30-tick Parry Vulnerable state to the attacker; positive incoming damage is multiplied by 1.5× during that state.
- Counter buff is player-Hold-Parry-only; boss/non-player parry resolution does not grant it to the attacker.
- No Slowness or MOVEMENT_SPEED modifier is applied. Existing knockback, projectile deflection, cooldown and attribution behavior remain intact.
- Verified source SHA: `352056fbf004d87c88f99f2624777d996e6f7629`; public mirror runtime snapshot: `7ebcc34d0e96e0eac2cdaa439421bc668041613e`.
- Build #595 SUCCESS (run `50189478700`); GameTest #441 SUCCESS (**122/122 required tests passed**, run `50189478743`).
- Artifact `AV-test-Oathbound-Stage2-Combat-Revision` (309,187 bytes); SHA-256 `acd9d700d95550e503851b086a68f0c207b3180787f57eff8d967f12768c8927`.
- Manual in-game/multiplayer playtesting remains separate; no Stage 3 boss code is included.

## [Unreleased] — Stage 2 Remnant Simplification & Parry Finalization

### Changed
- Archive the former two-phase aggressive Remnant AI in private source documentation for future Stage 3 design; no active Stage 3 code is introduced.
- Reduce The Oathbound Remnant to a single 90 HP phase with Iron Sword (Oathstrike II + Sharpness II) and Crossbow (Oathvolley I + Flame I + Quick Charge II).
- Replace health-aware evasion and multi-charge Lunge decisions with lightweight target-distance AI, 18–22 tick melee cadence, one talent decision every 60 ticks, and a single Lunge cooldown.
- Add three-arrow Rapid Fire at five-tick intervals, charged-arrow crossbow hand visual, permanent Glowing reapplication, idle roaming, and a vertical Soul Fire Flame ring around the spawn territory.
- Make Parry explicitly accept Thorns reflection damage, remove Parry movement-speed modifiers and the Weak Point damage mixin hook, and retain Parry quest kill attribution.
- Set the global Damaged Heirloom drop cooldown to 24 hours.

### Regression coverage
- Replace legacy phase/Weak Point/health-aware-AI assertions with tests for 90 HP, mid-tier loadout, 24-hour cooldown, target validation, charged crossbow visual, glow, roaming/ring geometry, single-phase XP reward, and v2 lightweight SavedData state.
- Keep player Oathstrike and Samsara progression tests intact.

### Verification
- Upstream private source snapshot: `b60c982d96e11a71c1dfcc5330eaf46428837e4b` on `feature/oathbound-stage-2-parry-weakpoints`.
- AV-Build Build and GameTest verification: pending after API correction and snapshot resync.

## [Unreleased] — Better Advancements selected-node interaction

### Changed
- Keep Better Advancements 0.6.0.81 as an optional client presentation layer; ArcaneVault continues to own Talent definitions, progression, prerequisites, and server-side unlock authority.
- Restore the approved Wellspring interaction: **left-click a Wellspring I/II/III node to select it, then right-click the Wellspring Vessel in the player's Inventory screen to request that selected node's unlock**.
- The unlock payload carries the exact Advancement node ID. The server validates the ID, next sequential Wellspring level, Vessel presence, and required stored XP before consuming XP or awarding the Advancement.
- Alveus retains its separately approved direct right-click-on-node activation and 3,000 XP Vessel validation.
- The same Wellspring selection/Vessel flow works with the vanilla Advancement fallback. Selected Wellspring state clears on disconnect.
- Better Advancements remains separate from the ArcaneVault JAR; compatibility mixins are applied only when its mod ID is present.

### Verification
- Superseded draft source snapshot `5b0f4f78f674c3faa48cff353ea9c2c82d5a0866` passed Build #350 and GameTest #196 (54/54), but used direct right-click-on-node Wellspring activation. Do not use its JAR for the approved selected-node flow.
- Current source snapshot: `4da9167020da422169a56487e6bc7bf269f4e103` on `Usuup/ArcaneVault:feature/oathstrike-levels-1-5`.
- AV-Build Build workflow [#352](https://github.com/Usuup/AV-Build/actions/runs/49273130689) passed compilation, packaged JAR class/resource/profile checks, and artifact upload.
- AV-Build GameTest workflow [#198](https://github.com/Usuup/AV-Build/actions/runs/49273130731) passed **54/54 required tests**.
- Artifact `AV-test-Oathstrike-1-5-2.0.0`, ID `16743920838`; ZIP SHA-256 `11b86495ddb8aea1502b4cf887207e23e5606f27304a8c60b21618f17358a403`; extracted JAR SHA-256 `2193e59417aa5e9f26d3b8f4f3203da34238c318716f785ede2e1dd6424bc9b2`.
- JAR inspection confirmed selected-node state, inventory Vessel click handler, and Better Advancements mixins are packaged; Better Advancements itself is not bundled.
- Manual client checks remain pending: Talent screen opens; left-click selection; right-click Vessel inventory unlock; Alveus direct activation; hover/zoom/resize hit testing; End Gateway background; startup/fallback without Better Advancements.
- Manual client checks: Talent screen opens; left-click selection; right-click Vessel inventory unlock; Alveus direct activation; hover/zoom/resize hit testing; End Gateway background; startup/fallback without Better Advancements.


## [Unreleased] — Talent Tree Reveal All visibility

### Changed
- Override vanilla advancement visibility evaluation only for the root `arcanevault:talent_tree/root`, traversing its complete subtree and exposing every node whose display is not marked hidden.
- Preserve vanilla visibility evaluation for every other advancement tree.
- Keep visibility separate from advancement completion: Talent nodes remain locked until their existing criteria/unlock flow grants them.
- Register the new server-side visibility Mixin in the existing mixin configuration.

### Verification
- Minecraft 26.3 API signatures were checked against the target Javadocs: `AdvancementVisibilityEvaluator.evaluateVisibility(AdvancementNode, Predicate<AdvancementNode>, Output)`, `AdvancementVisibilityEvaluator.Output.accept(AdvancementNode, boolean)`, `AdvancementNode.root/holder/advancement/children`, and `DisplayInfo.hidden()`.
- Build, packaged JAR inspection, and in-game visibility verification are pending.

## [Unreleased] — Talent Tree layout stabilization

### Changed
- Restore the vanilla End Gateway shader background for the ArcaneVault Talent Tree tab, using the End sky and portal textures; other Advancement tabs retain their original background rendering.
- Apply deterministic child ordering only while Minecraft lays out the ArcaneVault Talent Tree: main branches Ability, Passive, Skill; categories Offensive, Defensive, Mobility, Support, Utility, Exploration, Resource.
- Keep the underlying AdvancementNode child collection unchanged and preserve vanilla iteration for every non-ArcaneVault advancement tree.
- Confirm the Talent Tree advancement definitions already use `display.hidden: false`, so all registered nodes are configured to be visible from the start; their impossible unlock criteria remain separate from visibility.
- Register the layout and background mixins in the existing mixin configuration. Paginated Advancements compatibility remains deferred.

### Verification
- Public build mirror `Usuup/AV-Build`, workflow run [#229](https://github.com/Usuup/AV-Build/actions/runs/48973554621): release build, resource validation, JAR content/profile verification, and artifact upload succeeded.
- In-game visual/layout review and manual unlock testing remain pending; build success is not a substitute for those checks.

## [Unreleased] — Talent Tree direction

### Changed
- Consolidate the approved Talent Tree decisions into the existing README Talent section instead of maintaining a separate decision document.
- Record the older End Gateway background, latest descriptions/unlock behavior, stable node placement, Reveal All without auto-unlock, droppable Vessel behavior, deferred Paginated Advancements compatibility, and the older unlock idea as future QoL only.
- Keep Alveus work on hold until the Talent Tree changes are implemented, built successfully, and reviewed.

## [Unreleased] — Approved Talent Tree decisions

### Added
- Add `docs/TALENT_TREE_DECISIONS.md` to record the user's approved choices from the old-vs-new JAR comparison.
- Record latest-version descriptions, Wellspring unlock, Alveus/Leyline and Penchant direction; retain old-version droppable Wellspring Vessel behavior.
- Record the old End Gateway background choice, deterministic/stable Talent node placement, and Reveal All without automatic unlocking.
- Keep the latest unlock interaction as primary; preserve the older interaction concept only as a future QoL idea. Paginated Advancements compatibility is deferred.
- Clarify that these are design approvals, not claims of implementation, build, or in-game test success.

---

## [Unreleased] — Wellspring Vessel drop behavior

### Changed
- Restore manual dropping of the non-stackable Wellspring Vessel, as requested; its stored XP and Wellspring progress remain attached to the dropped ItemStack.
- Remove the drop-blocking Mixin and its registration so Q/manual inventory drops are no longer cancelled. The Vessel remains a plain Item and is not throwable like a vanilla Experience Bottle.
- Replace the old GameTest that expected manual drops to be blocked with a regression test that checks the dropped item and its stored XP.
- Update the user-facing Wellspring documentation to match the approved behavior.

## [Unreleased] — Alveus and Leyline responsibility split

- Document Alveus as a single-level Talent and the sole Active Repair implementation.
- Clarify that Leyline only accounts for XP and stores the per-player Leyline XP Bank; Active Repair costs are deducted from that bank.
- Record the removal of the old Alveus enchantment/Alveus XP concepts from the intended design.
- Record the approved repair requirements: Main Hand + damaged + Leyline target, no Unbreaking requirement, Wellspring I+, at least one Leyline item in inventory, and Shift + Right Click near a vanilla Anvil.
- Record single-tap and channeling costs, repair-efficiency formula, and validation behavior in `docs/ALVEUS_LEYLINE_DESIGN.md`.
- Record optional Penchant integration: +5 progress per absorbed XP Orb regardless of orb XP value; one random Penchant enchantment per eligible item across Main Hand, Off Hand, and four armor slots.
- This commit updates design documentation only; no gameplay source implementation or build/test is claimed.

## 2.0.0 — Rebuilt enchantment foundation (2026-12-11)

- Add Wellspring I–III as unlockable Passive Resource Talent nodes in the built-in Advancement tree.
- Add the non-stackable Wellspring Vessel, its shaped crafting recipe, persistent XP progress, and inventory-only XP collection.
- Add Anvil-based Glass Bottle → vanilla Experience Bottle crafting for 7 raw XP points.
- Add server-validated right-click Advancement unlocking, XP consumption, persistent Talent effects, and protected Vessel inventory handling.
- Add GameTests for automatic XP-award collection, non-throwable Vessel behavior, unlock costs, multipliers, and manual-drop prevention.

- Rebuild the development line from the `oathbound` gameplay foundation.
- Remove the legacy Gacha Repair runtime and its compatibility/configuration code.
- Remove custom Talent GUI screens, inventory buttons, demo data, and related GUI GameTests.
- Retain and integrate Quarry, Thermal Glide, and Tailwind, and carry forward the complete Preservation and Leyline systems.
- Preserve Leyline XP accounting, bank capacity, Active Repair, supported-item tag, networking, and GameTests.
- Preserve Preservation's Shield-only Level I–III effects and GameTests.
- Restore Tailwind and Thermal Glide loot additions to 5% release odds.
- Set the Wandering Trader Tailwind offer to 7%, 24 emeralds, and one stock.
- Classify Quarry as Penchant Common, Preservation as Penchant Uncommon (natural Librarian pool), and Thermal Glide, Tailwind, and Leyline as Penchant Unique. Do not register manual Librarian offers.
- Add separate, explicitly labeled `release` and `test-100` build artifacts. Only the release profile is used for GameTests.
- Add in-world chest loot simulation over 400 deterministic seeds for Trial Chambers and Nether Bridge, checking the 5% release rates.
- Add structural resource validation and release-profile GameTests for enchantment trade tags and newly spawned Wandering Traders.

**Wellspring verification — public build/test mirror `Usuup/AV-Build`:**

- Source commit: `0d4f5e74f2444d514352cfe9878cb82582497954`.
- Build workflow run [#50](https://github.com/Usuup/AV-Build/actions/runs/48818427743): `release` and `test-100` both succeeded, including resource validation, packaged JAR/profile checks, and artifact upload.
- GameTest workflow run [#29](https://github.com/Usuup/AV-Build/actions/runs/48818427716): **43/43 required GameTests passed** on Minecraft 26.3.
- Release JAR SHA-256: `dc65d590f576845603998b1ff5408fc58062faf1dc21430d66466d91858e6a34`.
- Test-only JAR SHA-256: `b3be09c0ae6f24564bd46fe296848dd1b8d2a643d7705a368a3924863ff4f954`.
- The release JAR was downloaded and inspected. It contains the Wellspring Vessel item, service, unlock payload, drop/Advancement mixins, crafting recipe, tooltip translations, and all three Talent Advancement JSON files. Its embedded profile is `release`.
- Manual in-world gameplay, dedicated-server startup, and multiplayer transfer behavior remain unverified and require a separate player-side test.

## 2.7.0 — Stage 3 Watchdog Freeze & Anvil Portal Hotfix (18 December 2026)

- Upstream source commit: `01f19be45fc14a39d8badc2bd1144cdd0b3d67df`.
- Mirror snapshot commit: `53a470f63c4285a80eace9f8a8c708b401589bea`.
- Replaced the live entity scan in `OathkeeperStage3Service.tick()` with active-duel UUID lookup and bounded active-player target selection. Dropped Trial-item restoration is capped at 4096 loaded entities per dimension.
- Fixed Anvil callback priority across ANVIL, CHIPPED_ANVIL, and DAMAGED_ANVIL. Alveus retains priority only when it actually repairs durability; otherwise the Stage 3 portal receives the interaction. Confirm fallback requires a ready Oathbound UUID and an Anvil within five blocks.
- Preserved main-arm-only parry pose, existing sound/particle impact feedback, and Stage 2 parry values (0 damage, 30-tick Blindness, 1.5x vulnerability for 30 ticks).
- Kept the OP2+ UUID-bound quest completion command and added regression coverage for portal conditions, confirm range, and 200 bounded encounter-controller iterations with projectile spawns.
- Build #627: **SUCCESS** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50235488553).
- GameTest #473: **SUCCESS**, **135/135 required tests passed** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50235488510).
- Verified JAR SHA-256: `2660ac52d9c1d42cf74c75789ea70e3c3662b49dbcf39c3a82ec11d8124e0789` (399,694 bytes).

**Manual validation still pending:** reproduce the watchdog scenario on a dedicated server and verify live multiplayer, Alveus/Punchy interaction, and client-side feedback. CI does not prove a fixed sub-1 ms duration on every server.


## 2.7.0 — Oathbound Forge Ownership & Contextual Fallen Oathkeeper AI (18 December 2026)

- Upstream source implementation: `694e5dc255d15164f0287e758857eeb314c8a7f8`; final source test-fixture commit: `23fed334dc3562996011feb7dc52c347ad53a1f1`.
- Mirror snapshot: `ea79eddb5227e80fb08c4d4ca003427af13b68fa`. The public mirror retains the CI-sanitized GameTest source and continues to exclude private implementation files.
- Added persisted per-player WeaponCategory ownership, one Sword forge per player, OP2+ `/arcanevault oathbound reset [player]`, and owner checks for Stage 2 quest progress, Stage 3 portal, Trial Oathstrike V, and Sigil rewards.
- Added bounded Void Arena cleanup before boss spawn and during idle periods. Reworked the Fallen Oathkeeper to select five enchanted weapons contextually and choose among 15 skills using range, line of sight, player weapon usage, and Adaptive Counter.
- Kept the 20-tick heavy telegraph and shortened skill cadence to 35–45 ticks in Phase 1 / 20–30 ticks in Phase 2.
- Build #633: **SUCCESS** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50243472291).
- GameTest #479: **SUCCESS**, **138/138 required tests passed** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50243472398).
- Verified JAR SHA-256: `07e9f53195ddb24dcb48a10f647e27bb61e21383474427bc479ef1ad1c545b42` (411,001 bytes).

**Manual validation still pending:** dedicated-server restart recovery, live multiplayer duel, Alveus/Punchy compatibility, and client-side visual feedback. The public mirror excludes private source files and uses the sanitized GameTest fixture variant required by its CI policy.


### Final Adaptive Counter follow-up — 18 December 2026
- Final upstream source commit: `b851ffcf27daf594aeed277a0c7492487f69849d`; final mirror snapshot: `11659e2bad210d948609bf2d1c58d541f26222c7`.
- Corrected Adaptive Counter so a player whose most-used category is Hoe can trigger the Sword counter even though Sword is also the default contextual weapon.
- Final Build #635: **SUCCESS** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50244306744).
- Final GameTest #481: **SUCCESS**, **138/138 required tests passed** — [workflow](https://github.com/Usuup/AV-Build/actions/runs/50244306800).
- Final JAR SHA-256: `97885ad9a587e409b6d2c83f06a0e6dcc824487f8b6eaf4cd3039bfea0072496` (411,036 bytes).
