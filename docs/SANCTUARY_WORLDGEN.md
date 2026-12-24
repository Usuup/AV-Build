# Sanctuary Worldgen — ArcaneVault 3.0.0-A11

Sanctuary is registered as a vanilla data-driven jigsaw structure:
- `arcanevault:sanctuary` template pool references the existing `data/arcanevault/structure/sanctuary.nbt` with rigid projection.
- The structure uses `WORLD_SURFACE_WG` with an absolute start-height offset of `-1`, plus `beard_thin` terrain adaptation.
- The Sanctuary structure set uses vanilla `minecraft:random_spread` and a vanilla `exclusion_zone` referencing `arcanevault:spawn_exclusion`.
- The marker structure set uses vanilla `minecraft:dimension_origin`. Its structure has a non-empty Overworld biome tag so the registry entry remains biome-eligible, but its `minecraft:empty` start pool places no blocks or entities.
- A narrowly scoped mixin intercepts the vanilla `AbstractSpreadingStructurePlacement.ExclusionZone.isPlacementForbidden` hook only when its `other_set` is `arcanevault:spawn_exclusion`. It checks the candidate chunk center against the live Overworld world spawn and rejects candidates within 1,160 blocks. The additional 160-block margin exceeds the Sanctuary structure's maximum horizontal footprint, guaranteeing at least 1,000 blocks between the spawn and any generated Sanctuary block.
- The live spawn position is refreshed when the Overworld loads and at the start of each server tick, so a later `/setworldspawn` also affects future Sanctuary placements.
- The GameTest invokes the actual vanilla `applyInteractionsWithOtherStructures` path for candidate chunks inside and outside the protected radius, in addition to checking the explicit distance calculation.
- `/locate structure arcanevault:sanctuary` uses the normal structure registry. `/arcanevault sanctuary locate` uses the same structure lookup and vanilla `SuggestCommand` coordinate click event.
- Vanilla `single_pool_element` loads and finalizes entities from the NBT template. The sword display remains solely in `sanctuary.nbt`; no code adds or overwrites it.
- On structure chunk load, support handling finds the lowest non-air block independently for each X/Z column, then places `minecraft:stone` only through air below it, stopping at the first non-air block.
- The center-most transformed `minecraft:crying_obsidian` block in the template is the Sanctuary anchor. Its Y coordinate is derived from the rotated template data, not a hard-coded height. Legacy saved anchors remain readable for existing worlds.

The Sanctuary biome tag covers suitable Overworld land biomes. The spawn-exclusion marker's biome tag is broader (`#minecraft:is_overworld`) only to keep the marker set eligible in vanilla worldgen registries; its empty pool ensures it never places blocks or entities.
