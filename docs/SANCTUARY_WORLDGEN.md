# Sanctuary Worldgen — ArcaneVault 3.0.0-A11

Sanctuary is registered as a vanilla data-driven jigsaw structure:
- `arcanevault:sanctuary` template pool references the existing `data/arcanevault/structure/sanctuary.nbt` with rigid projection.
- The structure uses `WORLD_SURFACE_WG` with an absolute start-height offset of `-1`, plus `beard_thin` terrain adaptation.
- The Sanctuary structure set uses vanilla `minecraft:random_spread` and a vanilla `exclusion_zone` referencing a concentric-ring marker structure set.
- The marker structure uses `minecraft:empty` as its start pool, so it places no blocks or entities. Its biome tag is deliberately non-empty (`#minecraft:is_overworld`) so Minecraft includes the set in `ChunkGeneratorStructureState` and computes its actual ring positions.
- The concentric-ring marker placement uses distance 4, spread 16, and 290 anchors. With the vanilla 16-chunk exclusion zone, the actual seed-specific anchors cover a 2,000-block envelope around worldgen origin. This conservatively protects the default Overworld spawn by at least 1,000 blocks when it lies within 1,000 blocks of origin. The GameTest server relocates its respawn point to the distant test batch, so GameTests verify that origin-centered envelope rather than the test harness's temporary spawn. A custom `/setworldspawn` outside the envelope is not dynamically tracked by vanilla structure placement.
- `/locate structure arcanevault:sanctuary` uses the normal structure registry. `/arcanevault sanctuary locate` uses the same structure lookup and vanilla `SuggestCommand` coordinate click event.
- Vanilla `single_pool_element` loads and finalizes entities from the NBT template. The sword display remains solely in `sanctuary.nbt`; no code adds or overwrites it.
- On structure chunk load, support handling finds the lowest non-air block independently for each X/Z column, then places `minecraft:stone` only through air below it, stopping at the first non-air block.
- The center-most transformed `minecraft:crying_obsidian` block in the template is the Sanctuary anchor. Its Y coordinate is derived from the rotated template data, not a hard-coded height. Legacy saved anchors remain readable for existing worlds.

The Sanctuary biome tag is limited to Overworld land biomes; the spawn-exclusion marker uses the Overworld biome tag only to remain eligible for vanilla concentric-ring placement calculations.
