## 2.6.0 Stable — Oathbound Stage 1 & Lunge finalization (2026-12-16)

### Included
- Finalize Oathbound Stage 1: marked Oathkeeper's Heirloom recipe, First Forging for 200 XP levels, UUID-backed Oathbound identity, Soulbound recovery, and Smithing Table identity transfer.
- Apply the seven-block safe-fall threshold to both ordinary and Targeted Lunge during the exclusive 40-tick Lunge window: falls at or below seven blocks deal no fall damage; falls above seven blocks receive the one-use 70% reduction on the first landing.
- Keep vanilla Feather Falling and Protection mitigation stackable after Lunge's 0.30 damage multiplier.
- Move ordinary Lunge dash particles to the forward path and add a light, rate-limited forward particle cue during Targeted Lunge.
- Expand the Samsara tooltip with its title, current stack, cooldown, live status, Karma sources, and XP Orb conversion information.

### Verification
- **Build #488:** passed on AV-Build (run ID `49771899144`), release profile, resource validation and packaged-JAR validation passed.
- **GameTest #334:** **108/108 required tests passed** (run ID `49771899182`).
- **Release JAR:** `arcane-vault-2.6.0.jar`, 257,257 bytes.
- **SHA-256:** `56cd0eb67a18b4bb22b648d62f1c7fac79e66c753de03dea568d02108a06583d`.
- **JAR inspection:** mod ID `arcanevault`, version `2.6.0`, Java 25 / Minecraft 26.3 / Fabric Loader 0.20.1 / Fabric API 0.167.0+26.3, release profile. Stage 1 classes and resources are present.
- **Source snapshot:** `42c4184d1087078b54306bd53b667c41cab789df`; **mirror workflow commit:** `1617c06e33a2c94bf474a1699c5822830c213f5d`.
- **Manual client verification:** owner checklist remains pending; CI does not replace in-game testing.

## Unreleased — Oathbound / Oathstrike hotfix

- First Forging keeps its fixed 200-level server-authoritative Anvil transaction and now replaces the misleading vanilla Too Expensive! client label only for the marked Heirloom preview.
- Targeted Lunge clamps horizontal movement to the remaining 2.75-block safe-stop gap, preserves vertical velocity, and resolves a single hit/miss result.
- Whirlwind now triggers after two successful Sweeping Attacks, has no internal cooldown, and can activate once on a Lunge miss or twice on a Lunge hit. Lunge-origin activations add future Sweep credit. The sweep visual rotates sequentially in a randomized direction.
- Samsara adds a 15-damage enemy-only area burst, routes all Karma gains through overflow-aware cooldown reduction (2 ticks per overflow point), preserves XP Orb remainder, and shows only synchronized Karma/100 in the tooltip.
- Six new GameTests cover Whirlwind trigger rules, Lunge velocity preservation, Karma overflow/cooldown clamping, and XP Orb remainder. Build/GameTest verification is pending.

## Oathbound Stage 1 — CI verified; client verification pending

- Added the Oathkeeper's Heirloom Echo Shard recipe with its ArcaneVault marker and approved three-line lore.
- Added the dedicated 200-level First Forging transaction in the vanilla Anvil, including the narrow 39-level-cap bypass and prior-work-penalty bypass.
- Added unique Oathbound Sword UUIDs, world-persistent identity records, gold name/glint/status tooltip, Soulbound death recovery, protected no-despawn item entities, and Smithing identity transfer.
- Added eight Stage 1 GameTest methods to the registered suite; final GameTest #325 passed all 93 required tests.
- Build #479 passed release-profile compilation and artifact verification. Test JAR metadata and packaged resources were inspected.
- Manual in-game verification by the owner remains pending. No Stage 2–4 runtime features are included.

## 2.5.0 Stable — Oathstrike Stage 0 (2026-12-15)

### Included
- Bound Targeted Lunge to a 7.0-block maximum surface gap and require clear server-side line of sight; distant targets use the ordinary forward dash.
- Apply the targeted Lunge hit once at the 2.75-block safe stop for 50% of base Sword attack damage, with slash feedback.
- Add one-use 70% fall-damage reduction for the next landing within 40 ticks after a successful Lunge.
- Preserve immediate Lunge → Whirlwind combo availability without a shared cooldown.
- Make Whirlwind inherit 50% of Sword Sharpness/Smite/Bane damage bonus, Fire Aspect duration, and Knockback strength; exclude Strike Critical and vanilla critical processing.
- Record the full ACC-approved Oathbound → Oathstrike Stage 1–4 design in both master design documents. Those stages are not implemented in 2.5.0.

### Verification
- Release-profile Build #461 (run 49517419851): **passed**.
- GameTest #307 (run 49517421403): **81/81 required tests passed**.
- Verified JAR: arcane-vault-2.5.0.jar, 228,037 bytes, SHA-256 831dfddad8c665bbb531623122485534a257ae7a0eb12461163b837d9d60031a.
- Client in-game verification: pending owner checklist; automated tests do not replace manual gameplay verification.

## 2.0.0 Stable — Alveus Active Repair (2026-12-12)

### Confirmed
- Alveus is accepted as the stable implementation after the user confirmed successful in-game behavior following the input-state correction.
- Release build, packaged JAR/profile verification, and 45/45 required release-profile GameTests passed (AV-Build workflows #251 and #104).
- Final artifact: `AV-test-Alveus-Channel-Hold-2.0.0`; SHA-256: `1eca4005c35e55f17d050de81f424484bc53fbf7d5368612a0b54072ccb580bc`.
- Optional Penchant synergy is implemented and packaged; separate in-game runtime verification with Penchant installed remains unconfirmed.
- UI follow-up: the Alveus Advancement tooltip is very tall and overlaps a large part of the screen. For a future UI update, investigate moving the tooltip toward the upper-left and/or constraining its layout. Do not change the current stable behavior as part of this note.

## [Unreleased] — Future UI polish and follow-up

### Fixed in source (2026-12-12)
- Reaffirm Alveus activation requirements: Wellspring I+, at least one Leyline-enchanted item in inventory, a damaged Leyline-enchanted Main Hand target, and Shift + Right Click within reach of a vanilla Anvil. Unbreaking is not required.
- Keep the approved repair efficiency unchanged: each Bank XP repairs `2 × (15 + N)` durability, where Leyline item count N is capped at five (32/34/36/38/40 durability for N=1..5).
- Correct the input behavior requirement after an in-game report: a short click/release must perform exactly one repair pulse and must never continue channeling. Channeling may begin only after Right Click + Shift has remained physically held continuously for 0.5 seconds.
- Channeling must stop immediately on physical Right Click release, Shift release, target completion, empty bank, invalid target/requirements, leaving Anvil reach, disconnect, death, or dimension change. A new press must not inherit stale channel state/timers.
- Implement explicit client hold-state tracking: require continuous Shift + Right Click for 10 client ticks before sending Channeling confirmation, then send two-tick heartbeats while held.
- Make the server treat the initial interaction as exactly one repair pulse; keep any follow-up session dormant until hold confirmation. Channeling requires server-side Shift/target/range validation and is stopped by release, disconnect, invalidation, or a four-tick heartbeat timeout. Dormant sessions expire if no hold confirmation arrives.
- Replace the old GameTest that allowed Shift to be released with a regression test covering one-tap behavior, hold confirmation, Shift invalidation, and release cleanup.
- AV-Build workflow [#104](https://github.com/Usuup/AV-Build/actions/runs/48983096376) passed all **45 required GameTests** on the release profile; build workflow [#251](https://github.com/Usuup/AV-Build/actions/runs/48983096345) passed release assembly, resource/JAR/profile checks, and artifact upload.
- Corrected the embedded test display name to `AV-test-Alveus-Channel-Hold`; independent inspection confirmed metadata, release profile, Alveus input classes, and Penchant integration are packaged. JAR SHA-256: `1eca4005c35e55f17d050de81f424484bc53fbf7d5368612a0b54072ccb580bc`.
- Automated tests do not replace manual mouse hold/release testing in Minecraft or optional Penchant runtime compatibility verification.
- Explicitly retain optional Penchant synergy: when Penchant is available, each absorbed XP Orb grants +5 progress to every levelable Penchant enchantment on each of Main Hand, Off Hand, Head, Chest, Legs, and Feet. This is once per orb regardless of orb XP value, is not multiplied by Wellspring bonuses, and must safely skip if Penchant is absent or its optional API cannot be invoked.

## 2.0.0 Stable Baseline — Talent Tree Reveal All visibility (2026-12-12)

### Changed
- Override vanilla advancement visibility evaluation only for the root `arcanevault:talent_tree/root`, traversing its complete subtree and exposing every node whose display is not marked hidden.
- Preserve vanilla visibility evaluation for every other advancement tree.
- Keep visibility separate from advancement completion: Talent nodes remain locked until their existing criteria/unlock flow grants them.
- Register the new server-side visibility Mixin in the existing mixin configuration.

### Verification
- Minecraft 26.3 API signatures were checked against the target Javadocs: `AdvancementVisibilityEvaluator.evaluateVisibility(AdvancementNode, Predicate<AdvancementNode>, Output)`, `AdvancementVisibilityEvaluator.Output.accept(AdvancementNode, boolean)`, `AdvancementNode.root/holder/advancement/children`, and `DisplayInfo.hidden()`.
- Release-profile build and packaged JAR/resource/profile verification passed in [AV-Build workflow #232](https://github.com/Usuup/AV-Build/actions/runs/48978110232), artifact `AV-test-TalentTree-Visibility-2.0.0`.
- User manually confirmed in Minecraft that the full Talent Tree, including locked Wellspring and Alveus nodes, is visible from the start (screenshot confirmation, 2026-12-12).
- Scope of manual confirmation: Talent node visibility only. Unlock interaction, vanilla Advancement tab regression, dedicated-server startup, and multiplayer remain unverified.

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
- Record optional Penchant integration: +5 progress per absorbed XP Orb regardless of orb XP value, awarded to every levelable Penchant enchantment across Main Hand, Off Hand, and four armor slots; not random and not multiplied by Wellspring bonuses.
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
