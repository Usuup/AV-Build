## 2.0.0 — Rebuilt enchantment foundation (2026-12-11)

- Add Wellspring I–III as unlockable Passive Resource Talent nodes in the built-in Advancement tree.
- Add the non-stackable Wellspring Vessel, its shaped crafting recipe, persistent XP progress, and inventory-only XP collection.
- Add Anvil-based Glass Bottle → vanilla Experience Bottle crafting for 7 raw XP points.
- Add server-validated right-click Advancement unlocking, XP consumption, persistent Talent effects, and protected Vessel inventory handling.
- Add GameTests for automatic XP-award collection, no-op Vessel right-click behavior, unlock costs, multipliers, and manual-drop prevention.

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

**Verification status:** Pending Wellspring follow-up validation on the public build/test mirror.
