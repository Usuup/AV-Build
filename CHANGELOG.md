## 2.0.0 — Rebuilt enchantment foundation (2026-12-11)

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

**Verification status:** Public build mirror `Usuup/AV-Build`, synchronized from private source commit `12b5bd128b2969ab27496e76548ae04420524da3`.

- Build workflow run **#29**: `release` and `test-100` both passed; resource validation, JAR content/profile checks, and artifact upload succeeded.
- GameTest workflow run **#8**: **35/35 required GameTests passed** on Minecraft 26.3. This includes all five enchantment mechanics, Penchant acquisition categories, 400-seed chest loot simulations for Tailwind and Thermal Glide, and fresh Wandering Trader offer generation.
- Release JAR SHA-256: `0a7e077debcc81f3ae21696d88fbfa9396a924314364be5e633faf040ba29ad1`.
- Test-only JAR SHA-256: `b73f1f9797fe1b30cea3d638245804a5d98f54c2f7ca03f472fbf9ba2bcc1717`.
- JAR inspection confirmed no Gacha Repair classes, no custom Talent GUI/demo classes, and no missing icon declaration. Release metadata embeds `profile=release` and a 7% Tailwind trader chance; test-only metadata embeds `profile=test-100` and 100%.
- Manual Prism Launcher gameplay, dedicated-server startup, and multiplayer verification remain outstanding; CI success is not a substitute for those checks.
