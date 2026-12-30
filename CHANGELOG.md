# Changelog

## 3.1.0-A4 — Dungeon generation throughput and drop-proof clearing

- Reduced the player pre-generation radius from 20 chunks to 6, cutting the candidate discovery area while keeping nearby exploration buffered.
- Replaced per-tick sorting of the pending generation queue with a single-pass priority/distance selection.
- Cached immutable NBT candidate lists by category and footprint so repeated group selection does not rebuild and sort the same lists.
- Increased bounded GroupBuilder scheduling from one to two phases per server tick; the expensive clear, placement and loot phases remain individually bounded.
- Added a post-block-clear ItemEntity sweep to generation so drops created after the initial entity pass cannot leak into the next room selection.
- Reset now snapshots entity UUIDs already inside Safe Areas. Existing Safe Area entities remain protected, while newly created drops are removed even if they later enter a Safe Area.
- Kept the existing 20 land NBT templates as the temporary land pool without changing their authored payloads; owner-authored replacements can be integrated later.

## 3.1.0-A3 — Land variety, data-driven spawn rules and Safe Area interaction polish

- Added 17 new 9×9×9 land NBTs, bringing the regular land pool to 20 templates: four each for deepslate, grass, dirt, coarse dirt and rooted dirt.
- Kept land as the most common connector between NBTs; small-room category weights are now 50/30/20 (land/building/decoration), with the separate Large Room roll remaining 2%.
- Added sparse land dressing: some fields remain open, while others use short/tall grass, flowers, exposed roots, stones, low wall details and soul lanterns.
- Added deterministic edge blending between adjacent land materials so a deepslate-to-dirt or grass-to-rooted-dirt boundary receives a natural transition band.
- Moved the existing tree template into the decoration category and renamed it to 9x9x9_decoration_tree1.nbt.
- Added per-template JSON spawn rules for all 32 regular generator NBTs with individual weights, minimum depths, group-spawn behavior, cooldowns and terrain requirements; selected loot buildings also enforce one-cell building spacing. Runtime candidates are discovered from JSON, so new templates can join an existing category without Java changes.
- Prevented selected loot buildings from spawning within one NBT cell of another building; blocked slots fall back to land or decoration.
- Changed Crying Obsidian return interaction to require a chat confirmation command within 15 seconds; right-click no longer exits immediately.
- Added visible Campfire recovery feedback with actionbar text and particles. The existing 10-second pulse still restores up to 2 HP, 2 hunger and 2 saturation within 6 blocks inside Safe Area.
- Waxed Copper Chest item delivery is still not implemented. The current update only preserves deposit/recovery chest recognition and tracking; transfer ownership, fee timing and item valuation remain to be finalized.
- Preserved the reserved 90×45×90 forest NBT for the future The Stranger boss encounter; The Stranger is a boss system, not an NBT category. The special template is not part of the regular room pool.

# Changelog

## 3.1.0-A1 — UnboundDungeon NBT refresh and lifecycle fixes

- Replaced the permanent spawn core with the owner-authored 27×9×27 building_spawn template.
- Integrated the owner-authored 27×9×27 Safe Area template into the existing 500-block X/Z network.
- Replaced room-name selection with land/building/decoration and area/building categories; removed legacy ladder-room selection.
- Added a 10-second death/respawn grace period and background cleanup for abandoned Dungeon sessions.
- Increased bow/crossbow projectile spread to reduce excessive ranged accuracy.
- Changed Safe Area deposit-chest recognition to waxed orange Copper Chest and Recovery Chest access to waxed oxidized green Copper Chest.
- Kept the 90×45×90 forest template pending a dedicated multi-cell generation/reset design.

## 3.1.0-A2 — Open UnboundDungeon and Spawn/Safe Area corrections

- Added a one-time Spawn template migration so existing A1 worlds replace the previously initialized Spawn with the current 27×9×27 owner-authored template.
- Rebalanced room selection for a more open layout: land and tree rooms appear more often, building rooms remain common, and the Large Room roll is reduced to 2%.
- Promoted tree to its own room category and standardized every UnboundDungeon NBT filename to numxnumxnum_type_nameNumber without changing NBT payloads.
- Kept 27x9x27_building_pilar1.nbt and 90x45x90_land_forest1.nbt for The Stranger; neither enters the regular room pool.
- Queued the eight adjacent 2×2 room groups around each 27×9×27 Safe Area so its 3×3 grid footprint no longer sits beside an ungenerated void ring; Safe Areas remain persistent through resets.
- Corrected waxed oxidized Copper Chest tracking, suppressed the vanilla crosshair duplicate for Dungeon mobs, and raised the custom HP/armor nameplate.
- Kept the approved Darkness pulse (10 seconds, refreshed every 5 seconds); no Blindness effect is used.

- Corrected Safe Area placement to keep exact 500-block logical anchors while snapping each 27×9×27 footprint to the nearest 9-block cell boundary; existing A1 area records keep their saved origin.
