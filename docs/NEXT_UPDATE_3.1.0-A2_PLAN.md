# ArcaneVault 3.1.0-A2 — Open UnboundDungeon and template corrections

**Status:** Implementation target for the A2 source commit.  
**Source branch:** develop/3.0.0  
**Build repository:** Usuup/AV-Build only.  
**Baseline:** 3.1.0-A1 source commit 669f1f1278c08865b547707d4bd62195be78ec02.  
**Stable:** stable/2.9.0 remains untouched.

## Approved scope

1. **Open room distribution**
   - Promote tree to a first-class small-room category.
   - Use small-category weights land 40, building 58, tree 5, normalized across the 98% small-room share.
   - Reduce the combined Large Room chance to 2% (area 1%, building 1%). This increases land/tree appearance and keeps building as the dominant small-room category.
   - Do not add synthetic walls, automatic carving, or modify authored room payloads.

2. **NBT naming**
   - Normalize all UnboundDungeon NBT names to numxnumxnum_type_nameNumber.nbt.
   - Keep the dimensions prefix equal to the actual X×Y×Z dimensions.
   - Rename paths only; preserve the binary payload and NBT data.
   - Retain 27x9x27_building_pilar1.nbt and 90x45x90_land_forest1.nbt for the special encounter The Stranger. Keep both out of the normal room pool.

3. **Spawn migration**
   - Use 27x9x27_building_spawn1.nbt as the permanent 3×3 spawn core.
   - Add a persisted Spawn template version. A world with the old A1 spawn_core_initialized flag but no A2 template version must replace the old 27×9×27 footprint once, then persist version 2.
   - Do not mark the migration complete if the template or required chunks are unavailable.

4. **Safe Area grid and surrounding generation**
   - Validate the regular Safe Area as 27×9×27, aligned to the 9-block grid at the room floor Y; keep logical anchors exactly 500 blocks apart and snap new footprints to cell boundaries. Existing saved A1 origins are preserved.
   - Prioritize the eight surrounding 2×2 room groups when an existing/new Safe Area is near the player. The Safe Area cells themselves remain protected.
   - Preserve Safe Area records and player builds across Dungeon resets. Correctly track both waxed Copper Chest variants.

5. **Mob labels and atmosphere**
   - Suppress the vanilla custom-name label for managed Dungeon mobs even when crosshair-targeted; leave Overworld behavior unchanged.
   - Raise the custom HP/armor nameplate slightly above the mob head.
   - Keep Darkness at 10 seconds with a 5-second refresh while inside. Do not use Blindness.

## Verification requirements

- GameTests verify the A1-to-A2 Spawn migration, template dimensions and filename convention, room category weights, tree selection, Safe Area grid alignment, surrounding-ring queueing, persistent Safe Area protection, and single custom nameplate behavior.
- Run AV-Build Build and GameTests for both Release and Test-100 profiles. Test-100 is QA-only.
- Wait for all workflow jobs to pass before publishing JARs. Never run local Gradle for this project.
- Sync every source commit to AV-Build and update UPSTREAM_SOURCE_COMMIT plus both workflow provenance allowlists.
- Do not modify oathkeeper_arena.nbt, Soul Lantern Wall layouts, or unrelated progression systems.
