# Elsewhere — Initial Design

**Status:** Approved foundation; gameplay implementation in progress  
**Project:** ArcaneVault-Origin  
**Branch:** `origin/parry-leyline-polish`

## Core Concept

Elsewhere is one shared, separate Minecraft dimension accessed through Ruins discovered in the Overworld. It is not a conventional dungeon and should retain an intentionally unexplained, mysterious identity.

The dimension uses the vanilla Nether biome **`minecraft:basalt_deltas`** for its biome identity, ambience, particles, fog, and music. It does not use the Nether dimension type or Nether terrain generator. The dimension type is copied from the Overworld and its generator is an empty flat generator used only as a destination for replicated terrain.

Elsewhere is inserted into each world's saved `WorldDimensions` map during world loading. This is intentional: adding a dimension JSON to a datapack alone does not append a new `LevelStem` to dimensions already persisted in an existing world's `level.dat`. The dimension mixin reuses the registered vanilla Basalt Deltas biome holder from the Nether dimension's biome source, so no custom biome definition or world-preset selection is required.

## Ruin Block

- Add a dedicated ArcaneVault-Origin Ruin block; do not use Reinforced Deepslate itself as the registered block.
- Use the Reinforced Deepslate texture as the temporary visual.
- Give the Ruin ambient/interaction particles.
- Right-clicking the Overworld Ruin enters Elsewhere.
- The replicated Ruin in Elsewhere is also interactive; right-clicking it returns the player to the originating Overworld Ruin.
- The Ruin is the two-way entrance and exit. No separate exit portal, item, or block is required.

## Entry and Return Flow

1. A player discovers and interacts with a Ruin in the Overworld.
2. The system identifies the Ruin's exact block position and source chunk.
3. It prepares the persistent 17 × 17 chunk replica centered on the Ruin's chunk.
4. The player is teleported to the identical X/Y/Z block position in Elsewhere.
5. The Ruin block is included in the replica.
6. Interacting with that replica returns the player to the exact originating Ruin in the Overworld.

## Shared Dimension and Exact Coordinate Mapping

- All Ruins lead to the same Elsewhere dimension; there are not separate dimension instances per Ruin.
- Each Ruin corresponds to its own location/region inside that shared dimension.
- Source and destination block coordinates are identical: an Overworld block at (X, Y, Z) is replicated at (X, Y, Z).
- Chunk coordinates are identical too; there is no offset, relocation, or scaling.
- The 17 × 17 chunk footprint is centered on the Ruin's chunk: 8 chunks toward negative X/Z and 8 chunks toward positive X/Z, including the Ruin's chunk.
- The replica is persistent and must not be regenerated/replaced on each visit.

## Ruin Spacing and Region Ownership

- Ruin placement/generation enforces spacing; Elsewhere does not move replicas to resolve collisions.
- Each Ruin has a 32-chunk exclusion radius in the Overworld.
- Two Ruins must be at least 64 chunks apart center-to-center.
- This prevents the corresponding 17 × 17 Elsewhere replica regions from overlapping.

## Initial Replication Scope

Initially replicate terrain and blocks in the selected 17 × 17 chunk footprint.

Not included in this first scope:
- Block entities and their data (chests, furnaces, signs, etc.).
- Entities (players, mobs, dropped items, etc.).
- Special handling for player-built structures.

These are initial scope limits, not permanent exclusions.

## Persistence and Safety

- Each Ruin's replica persists between visits and server restarts.
- Copying must never modify the source Overworld chunks.
- Returning through a replica Ruin must resolve to its exact originating Overworld Ruin.
- Multiple players using the same Ruin share the same replica region.
- Ruin spacing is validated at Ruin placement/generation time.

## Implementation Boundary

The first implementation milestone is limited to:
- Elsewhere dimension registration and dimension resources.
- Dedicated Ruin block registration, temporary Reinforced Deepslate appearance, and particle feedback.
- Two-way interaction and return-location tracking.
- Centered 17 × 17 chunk terrain/block replication with persistence and safeguards.

Do not add mobs, loot, dungeon rooms, bosses, or other encounter systems in this milestone.

## Technical Caution

Chunk replication must use server-side chunk data safely and avoid recursive generation/copy loops. The source chunk must be loaded/read without allowing Elsewhere generation to overwrite or mutate it. Copying must be idempotent and persist a per-Ruin completion/ownership record before players are admitted into the replica. Validate the implementation against the exact Minecraft 26.3 and Fabric API 0.167.0+26.3 APIs used by this repository.
