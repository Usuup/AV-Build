## 2.0.0 — Rebuilt enchantment foundation (2026-12-11)

- Rebuild the development line from the `oathbound` gameplay foundation.
- Remove the legacy Gacha Repair runtime and its compatibility/configuration code.
- Remove custom Talent GUI screens, inventory buttons, demo data, and related GUI GameTests.
- Retain and integrate Quarry, Thermal Glide, and Tailwind, and carry forward the complete Preservation and Leyline systems.
- Preserve Leyline XP accounting, bank capacity, Active Repair, supported-item tag, networking, and GameTests.
- Preserve Preservation's Shield-only Level I–III effects and GameTests.
- Restore Tailwind and Thermal Glide loot additions to 5% release odds.
- Set the Wandering Trader Tailwind offer to 7%, 24 emeralds, and one stock.
- Add all five enchantments to the vanilla `minecraft:tradeable` tag; do not register a manual Librarian trade.
- Add separate, explicitly labeled `release` and `test-100` build artifacts. Only the release profile is used for GameTests.
- Add structural resource validation and release-profile GameTests for enchantment trade tags and newly spawned Wandering Traders.

**Verification status at this entry:** source-resource validation passed in the public build mirror; release JAR assembly and packaged-resource verification passed. The test-100 build was blocked by Maven Central HTTP 429 rate limiting. GameTest compilation identified a missing static `EntityType.WANDERING_TRADER` field in the new trader test; this is being corrected. Full GameTest success and manual in-world verification are not yet confirmed.
