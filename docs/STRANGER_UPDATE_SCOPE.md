# The Stranger — Elsewhere Update Scope

This document defines the approved scope for the next ArcaneVault-Origin update.

## World identity

- Elsewhere is focused on The Stranger, mystery, and the boss encounter.
- Do not add regular hostile-mob spawning to Elsewhere.
- Keep natural-spawn suppression and never copy living entities from the Overworld.
- OriginDungeon / Unbound combat roster and boss work are outside this update.
- Cross-dimensional Ruin quest/puzzle systems, relic collection, and a broad Elsewhere questline are deferred.

## Summoning

- The player builds a vertical 1×2 column from ordinary Glass.
- The Stranger emerges immediately behind the glass relative to the player facing it.
- The glass is consumed only after the entity has been successfully inserted into the world.
- Failed validation or a blocked spawn location must not consume the glass.
- Prevent overlapping active encounters.

## Boss entity and equipment snapshot

- The Stranger is a dedicated humanoid boss entity with its own combat AI.
- The encounter captures the player's armor, main hand, and offhand at spawn.
- Equipment is copied, never taken from or mutated on the player.
- The snapshot remains fixed for that encounter and has zero equipment drop chance.
- Boss health, damage, movement, and resistance require playtesting.

## Adaptive learning

- Observe only behavior that occurs during actual combat near The Stranger.
- Track melee/ranged preference, shield use, jumping, Parry, and healing/defensive behavior.
- Persist learning independently per player UUID in world SavedData.
- Learning must survive logout, server restart, and later encounters.
- Adaptation must be bounded, legible, and counterable; never create a hard lock or impossible counter.

## Required completion work

- Custom renderer and player-like visual treatment (current zombie renderer is temporary scaffolding, not final art).
- Spawn particles, sound, summon feedback, and encounter lifecycle handling.
- Explicit encounter ownership and safe cleanup on death, logout, dimension unload, or server shutdown.
- Complete equipment snapshot audit, including durability and enchantments.
- Behavioral responses for every approved observation category.
- GameTests for summoning validation, glass consumption, snapshot immutability, profile persistence, per-player isolation, adaptation bounds, and natural-spawn suppression.
- Build and GameTests through AV-Build only, with source provenance updated.
- Manual in-game playtest before calling the boss complete.

## Current implementation note

The first implementation pass adds a dedicated entity, 1×2 glass summon callback, equipment copy, per-player SavedData observations, and basic bounded adaptation. It is not release-complete until the remaining items above are implemented and verified.
