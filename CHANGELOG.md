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
