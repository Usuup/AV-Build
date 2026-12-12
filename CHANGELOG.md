## [Unreleased] — Wellspring III Manual Gameplay Verification (2026-12-12)

### Verified in Minecraft
- **Player XP multiplier ×4:** user-confirmed successful test using Furnace smelting (Cobblestone → Stone). Exact before/after XP values were not recorded.
- **Leyline Orb accounting ×7:** separately confirmed successful by the user in-game. Exact test procedure and numeric before/after values were not recorded.
- These manual results cover Wellspring III only; Wellspring I/II effect multipliers remain unverified manually.

### Follow-ups
- Unlock is intended to be **right-click only**. The user's test activated unlock with left-click instead; left-click must remain available for future Talent interactions. This input issue is not marked fixed.
- Paginated Advancements 2.9.0+26.3 was suspected of interfering with Advancement interactions, but the root cause and compatibility status remain unconfirmed.
- Detailed evidence and repeatable steps are recorded in `WELLSPRING_TESTING.md`.

---

## 2.0.0 — Rebuilt enchantment foundation (2026-12-11)

- Add Wellspring I–III as unlockable Passive Resource Talent nodes in the built-in Advancement tree.
- Add the non-stackable Wellspring Vessel, its shaped crafting recipe, persistent XP progress, and inventory-only XP collection.
- Add Anvil-based Glass Bottle → vanilla Experience Bottle crafting for 7 raw XP points.
- Add server-validated right-click Advancement unlocking, XP consumption, persistent Talent effects, and protected Vessel inventory handling.
- Add GameTests for automatic XP-award collection, non-throwable Vessel behavior, unlock costs, multipliers, and manual-drop data preservation.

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


## 2.0.0 — Wellspring input compatibility follow-up (2026-12-12)

- Pin the Minecraft 26.3 `AdvancementsScreen.mouseClicked(MouseButtonEvent, boolean)` descriptor.
- Keep left-click as vanilla navigation; unlock only on right-click over Wellspring I–III.
- Use the Advancement screen's own page origin and `AdvancementTab.tick` for vanilla 26x26 widget hit-testing with tab scroll offsets.
- Move the optional Paginated Advancements helper outside the Mixin package.
- Use `minecraft:block/chiseled_bookshelf_empty` for the Talent background in vanilla and Paginated Advancements.
