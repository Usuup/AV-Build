## [3.0.0-A23] — Dedicated Dungeon Dimension Foundation

- Added the always-enabled `arcanevault:dungeon` dimension to the existing ArcaneVault dimensions data pack and the normal world preset, preserving the existing Void Arena dimension and pack ID.
- Created a void-based Dungeon dimension using the vanilla `minecraft:the_void` biome, with no terrain features or natural biome spawn entries; the Dungeon's future enemy encounters remain reserved for explicit dungeon-system spawning.
- Added temporary operator commands `/arcanevault dungeon visit` and `/arcanevault dungeon leave`, including persistent per-player return locations.
- Added a one-time 5×5 polished-blackstone arrival platform at Y=63, with safe two-block headroom and a check that preserves an existing room floor.
- Added GameTests for dimension registry/world-preset inclusion and arrival-platform safety.
- Bumped the development build to 3.0.0-A23. Room generation, encounter spawning, fog/render-distance presentation, and permanent player access are not part of this foundation step.

## [3.0.0-A22] — Global Passive & Photosynthesis Fix

- Added the requested Passive → Global Passive SubTalent and moved Photosynthesis beneath it; removed the replaced Nature & Survival category.
- Updated both client-side manual-unlock routing and the server advancement ID to the new Photosynthesis path, preserving the Riftvault I prerequisite.
- Preserved A21 unlock progress through a hidden legacy advancement alias; old IDs are migrated to the new node on player join and never shown in the Talent interface.
- Relaxed the direct-sunlight sky-brightness threshold to include normal clear daytime rather than requiring maximum sky brightness.
- Added a GameTest that invokes vanilla CropBlock growth-speed calculation and verifies the real mixin applies the persistent +40% world bonus.
- Kept Photosynthesis effects unchanged: 5% maximum durability repair for the main-hand item and worn armor every 30 seconds in direct sunlight; one heart of healing every 30 seconds without a helmet; and a persistent global +40% CropBlock growth bonus after unlock.

## [3.0.0-A21] — Photosynthesis Passive Talent
