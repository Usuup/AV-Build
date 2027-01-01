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

## Expanded Gameplay Design — 2027-01-01

This section records the later approved direction for Elsewhere gameplay. It extends the initial foundation above; it does not claim that these features have been implemented.

### Per-Ruin Areas and Boundaries

- Elsewhere remains one shared dimension for every Ruin. Each Overworld Ruin has its own distinct coordinate location and corresponding replica area in Elsewhere.
- Replicated terrain uses identical Overworld X/Y/Z and chunk coordinates; never relocate a Ruin's replica.
- Each Ruin must own its own Barrier boundary. Do not create one global boundary for all Elsewhere locations.
- The boundary must prevent players from leaving that Ruin's permitted area, while never overwriting replicated blocks.
- **Final owner decision (2027-01-01):** both the replication footprint and the per-Ruin protected/accessible region are **17 × 17 chunks**, centered on the Ruin chunk, with offsets -8 through +8 on X and Z. The earlier 16 × 16 / -8 through +7 boundary proposal is superseded. The Barrier must protect exactly this same 17 × 17 footprint and must not overwrite replicated terrain; implement its perimeter outside the replicated footprint or enforce the boundary without replacing replica blocks.
- Ruin spacing must prevent replica regions from colliding. Preserve the existing 32-chunk exclusion radius / 64-chunk center-to-center spacing unless a later design decision explicitly changes it.

### Player Block Interaction Rules

- Players are allowed to place blocks in Elsewhere.
- Players may break **only blocks they personally placed** in Elsewhere.
- Players must not be able to break pre-existing replicated Overworld blocks, the Ruin block, or system-owned Barrier boundary blocks.
- This replaces the earlier blanket prohibition on block placement and breaking.
- The system must persist reliable ownership metadata for player-placed blocks, so ownership checks remain correct after chunk unloads, server restarts, and player reconnects.
- The Stranger's Glass summoning structure follows the same rule: the player places a vertical 1 × 2 structure made of ordinary Glass, then faces it. The summon consumes/destroys those Glass blocks as part of the summon sequence.
- Ownership tracking and summon cleanup must not accidentally permit breaking nearby replicated blocks or another player's placed blocks.

### Replication, Block Entities, and World Generation

- Synchronization direction is strictly **Overworld → Elsewhere**. Never copy Elsewhere changes back into the Overworld.
- After initial replication, changes/additions to source Overworld blocks must be synchronized to the corresponding Elsewhere coordinates. Elsewhere player-built blocks must not mutate the Overworld.
- Preserve the per-Ruin ownership and boundary rules during every sync operation. Replication must never overwrite Barrier boundary blocks.
- Handle Block Entities deliberately. A replicated chest should be visible and usable, but its Overworld inventory/item contents must not be copied into Elsewhere. The intended chest starts empty; do not transfer loot tables or stored item stacks from the source.
- Investigate and prevent unintended Nether structures (including Nether Fortress-like generation) from appearing as independently generated structures in Elsewhere. First compare the suspicious Elsewhere coordinates with their Overworld source coordinates to distinguish replicated Overworld structures from structures generated by Elsewhere's own dimension configuration. Preserve legitimate Overworld structures when they are meant to be replicated.
- Chunk synchronization must be safe, idempotent, and must not cause recursive generation/copy loops. Correctly handle chunk load state, block states, heightmaps, lighting, and Block Entity initialization.

### Atmosphere and Environment

- Make Elsewhere darker and more ominous, with a basalt-delta visual identity.
- Retain the white ash/white ash-like particle atmosphere; darkening must not remove the ash identity.
- Tune dimension lighting, fog, and ambience together so the world feels consistently dark rather than merely changing one visual effect.
- Use the vanilla Basalt Deltas biome identity as the established foundation; do not accidentally switch Elsewhere to the Nether dimension type or Nether terrain generator.

### The Stranger — Main Elsewhere Boss

The Stranger is the principal boss encounter planned for Elsewhere.

#### Summoning

1. The player places two ordinary Glass blocks vertically as a 1 × 2 structure.
2. The player stands facing the Glass structure.
3. The Stranger appears immediately behind the Glass, as though emerging from its reflection.
4. The two Glass blocks are destroyed/consumed as part of the summoning sequence.
5. Summoning must validate the structure and spawn location before consuming the Glass, so a failed summon does not destroy the player's structure without producing the encounter.

#### Entity and Equipment

- The Stranger must be a new custom entity with its own powerful, purpose-built AI. Do not implement it as a reskinned/reused vanilla mob.
- On each encounter spawn, The Stranger takes a snapshot of the player's relevant equipment. The snapshot is fixed for that encounter and does not live-update if the player changes equipment mid-fight.
- Snapshot data should cover the player's armor, main-hand and off-hand equipment, relevant enchantments/attributes, and relevant item condition such as durability where needed for faithful behavior.
- The boss uses copied snapshot data; it must not steal, remove, duplicate as loot, or otherwise mutate the player's original items.
- The Stranger's learning persists between encounters and across server restarts. Each player has an independent profile; one player's behavior must not contaminate another player's profile.
- Learning is based only on behavior the boss could actually observe during encounters. It must not inspect hidden inventory, future input, or other unavailable/private player state.

#### Adaptive Combat and Fairness

- The Stranger observes and learns recurring combat habits, then adapts in later encounters.
- Candidate observable patterns include melee/ranged preference, shield use, Parry timing, combo repetition, jump attacks, distance management, defensive/healing item use, and dodge/reposition habits.
- Candidate counterplay includes changing attack timing against predictable Parry patterns, area pressure against repeated dodging, closing distance against repeated ranged attacks, shield pressure against passive blocking, and punishing highly repetitive attack strings.
- Adaptation must be bounded and readable enough to allow counterplay. It must not become an unavoidable hard counter, react to information it could not observe, or change equipment snapshots mid-encounter.
- Learning should distinguish a genuine repeated habit from a one-off action; do not overfit to a single event.
- The encounter may be structured into escalating phases: Phase I (baseline observation/Reflection), Phase II (adaptation to established habits), and Phase III (combining learned patterns and signature boss abilities). Exact phase thresholds and abilities remain to be designed and balanced.

#### Appearance and Future Boss

- The Stranger is intended to have a humanoid/player-like silhouette. A slightly altered version of the player's skin was discussed as a practical initial visual direction, with a custom skin supplied by the user remaining a possible later replacement. This visual choice is provisional, not a final asset specification.
- A second boss is planned for a future version: the boss originating from ArcaneVault Unbound. It is not part of the initial Stranger implementation unless separately requested.
- Keep the entity/rendering design extensible enough to support a custom skin/model/animation later without rewriting the boss's learning and combat systems.

### Verification and Release Gate

- Preserve the established **87/87 GameTests** baseline. Any change to Elsewhere must be built and tested through the approved AV-Build CI workflow before it is considered verified.
- CI success is not a substitute for in-game playtesting, especially for block ownership, per-Ruin boundaries, chunk synchronization, Block Entity behavior, lighting/fog, and The Stranger's combat fairness.
- Do not claim the Stranger, adaptive learning, block ownership, or the expanded replication behavior is implemented merely because this design has been documented.
- Keep the source-repository workflow policy unchanged: build/test automation belongs in AV-Build, not in ArcaneVault-Origin.


## 2027-01-01 — Approved next-update scope: The Stranger first

Owner decision: prioritize The Stranger boss implementation for the next update. Defer the broader Elsewhere questline, cross-dimensional Ruin puzzle network, Relic Collection, and regular mob encounters to later updates. Elsewhere remains free of natural vanilla mob spawning, and living entities must never be copied from the Overworld.

Implementation order for The Stranger:
1. Register a dedicated custom humanoid boss entity with its own AI; do not reuse/reskin a vanilla mob as the boss.
2. Implement the ordinary Glass 1×2 vertical summoning ritual in Elsewhere. Validate both Glass blocks, player-facing direction, safe spawn position, and duplicate encounter conditions before consuming the Glass. Spawn immediately behind the Glass from the summoner's point of view.
3. Snapshot the summoner's armor, main/offhand equipment, relevant enchantments/attributes, and item condition at encounter start. Copies must never mutate or remove the player's originals; the snapshot remains fixed for the encounter.
4. Observe only combat behavior visible during that encounter. Track repeated habits rather than one-off actions, and apply bounded counters with clear opportunities to adapt.
5. Persist an independent learning profile per player across encounters and server restarts. Learning must never inspect hidden inventory or future input.
6. Add GameTests for summon validation/consumption, entity registration and spawn dimension, equipment snapshot isolation, per-player learning isolation, and SavedData persistence.

The first playable boss milestone must include a working custom entity, summon flow, baseline combat AI, equipment snapshot, and persistent observation data. Advanced phase abilities and final visual polish may be staged after the first verified playable slice. CI success does not replace owner playtesting.


## 2027-01-01 — Elsewhere dimension protection implementation

This section distinguishes code that has now been added from work that remains open.

### Implemented in the current Stranger update branch
- A per-player active-region record is stored in persistent world SavedData when the player enters through a Ruin. The record uses the Ruin's chunk coordinates and survives player reconnects/server restarts.
- A virtual, non-destructive boundary enforces the exact 17 × 17 chunk footprint (center chunk offsets -8 through +8). Players attempting to cross the edge are returned to the nearest point inside the region. No Barrier blocks are placed over replicated terrain.
- Successful ordinary `BlockItem` placements in Elsewhere are recorded with the placing player's UUID in persistent SavedData. Non-BlockItem placement paths (for example fluid buckets) still need dedicated ownership hooks.
- Player breaking is cancelled unless the block has an ownership record matching that player's UUID. After a successful break, only that player's ownership record is removed.
- Returning through the replicated Ruin clears the active region record.
- Elsewhere continues to use an empty FlatLevelSource with the vanilla Basalt Deltas biome. This generator has no Nether structure set configured, so it does not independently generate Nether Fortresses. A Fortress or similar structure present in Elsewhere because its exact source coordinates were replicated from the Overworld is preserved as source terrain; it is not generated by Elsewhere itself.

### Still required before the dimension update is complete
- Add regression tests for actual server-side placement/break event interception and reconnect/restart behavior, beyond the SavedData codec round-trip test. Extend ownership tracking beyond ordinary BlockItem placement.
- Implement safe Overworld-to-Elsewhere incremental block synchronization, while preserving player-owned blocks and never syncing in the reverse direction.
- Restore usable empty Block Entities for replicated blocks such as chests, without copying source inventories or loot data.
- A GameTest now asserts Elsewhere uses FlatLevelSource with empty structure overrides, preventing independently generated Nether Fortresses/other structures. Still add a runtime check preserving legitimate replicated source structures.
- Finish the darker fog/lighting/ambience pass while retaining Basalt Deltas white ash.
- Verify the virtual boundary in multiplayer and with players reconnecting at the edge. It is intentionally not a physical Barrier block wall; the server enforces the protected footprint without overwriting terrain.

Do not describe the dimension work as complete until the remaining checks above pass through AV-Build and owner playtesting.

## 2027-01-01 — Delta synchronization, empty Block Entities, and Ashen Reflection implementation slice

The next implementation slice introduces the following source-side behavior; it remains subject to AV-Build validation and runtime playtesting.

- Successful `LevelChunk.setBlockState` mutations in already-replicated Overworld chunks enqueue coalesced position deltas in persistent SavedData.
- Delta application is strictly Overworld → Elsewhere. It processes one already-loaded Elsewhere chunk per server tick and a bounded number of changed positions from that chunk. The corresponding Overworld source chunk is read only for that bounded sync job.
- Player-owned Elsewhere blocks and the replicated `arcanevault:ruin` block take precedence over source updates. Changes to Elsewhere never enqueue a reverse update.
- Initial terrain copying restores Block Entity instances from destination block states only. It never reads/copies source Block Entity NBT, item stacks, inventories, loot tables, furnace progress, or other stored state. New container Block Entities therefore start empty.
- Ordinary bucket fluid placement now records ownership through a dedicated server-side hook, in addition to ordinary BlockItem placement.
- A client-only fog adjustment gives Elsewhere a charcoal-green, shorter-distance fog while leaving the vanilla Basalt Deltas biome and its white ash particles intact. It does not apply Darkness or Blindness effects.

GameTests added for empty replicated container inventories, delta queue persistence/coalescing, successful one-way source updates, and preservation of player-owned Elsewhere blocks. This slice is not considered complete until the mirror build/GameTests and manual client/server checks pass.
## The Stranger — humanoid encounter implementation progress

- The boss is a dedicated `Monster` entity with a player-proportioned humanoid renderer, phase-aware idle/combat animation, copied encounter-start equipment, and captured combat attributes.
- Encounter phases are Reflection, Adaptation, and True Stranger. The boss bar changes color by phase; True Stranger gains a bounded reflection-step movement burst.
- Actual melee/ranged hits are observed only when they damage The Stranger. Shield use, jumps, successful Parry events, healing, retreat spacing, and lateral dodging are sampled separately and persisted per player.
- Summoner-to-boss ownership is stored in persistent SavedData. Unloading a boss chunk does not release the encounter slot; death, discard, or explicit removal does. The boss cleans itself up after five minutes without players nearby.
- Summon/despawn and phase transitions have dedicated particles and sound. The glass ritual consumes both ordinary-glass blocks only after successful entity insertion.
- Ranged snapshots are functional: the encounter chooses melee, bow, or crossbow goals from the copied main/offhand weapon. Bow shots use the Stranger's copied ammunition; crossbow charging state is synchronized for the custom humanoid pose. The player's original weapon and ammunition are never used or modified.
- If a player removes their own Elsewhere block, the position is queued for reconciliation against the latest Overworld state. Bucket pickup uses the same ownership rule and releases the ownership record on successful collection; unavailable chunks rotate through the delta queue rather than starving loaded work.