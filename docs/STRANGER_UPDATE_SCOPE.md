# The Stranger — Approved RNG Boss Update Scope

This document supersedes the earlier equipment-snapshot and adaptive-learning design. The Stranger is an independent, anomalous entity—not a copy, mirror build, or adaptive imitation of the summoning player.

## Core identity

- The Stranger is the principal boss encounter in Elsewhere.
- It has its own humanoid silhouette, custom model, base texture, emissive texture, animation, combat logic, and audio/visual identity.
- It does not copy player armor, weapons, items, enchantments, attributes, skin, inventory, or combat habits.
- It does not wear armor or wield ordinary weapons. Its attacks are anomalous manifestations.
- Do not add ordinary hostile-mob spawning to Elsewhere. Do not copy living entities from the Overworld.
- The broader Elsewhere Ruin quest/puzzle network remains deferred.

## Summoning and lifecycle

- Summon with two ordinary Glass blocks in a vertical 1×2 column.
- The player faces the glass; The Stranger appears immediately behind it, emerging as though from the reflection.
- Validate the structure, facing, safe spawn volume, and active-encounter guard before consuming either block.
- Consume the glass only after successful entity insertion.
- Preserve safe encounter ownership and cleanup on death, explicit removal, player departure, dimension unload, and server lifecycle transitions.
- Never leave an active encounter record orphaned or consume glass when spawning fails.

## RNG design principles

The Stranger uses weighted, bounded RNG. Randomness creates variety and uncertainty, not unreadable or unavoidable damage.

- Centralize all tunable RNG values in `StrangerRngController` and its default JSON configuration.
- Every randomizable numeric value has explicit minimum/maximum bounds.
- Weighted choices must have validated positive weights and a safe fallback.
- Randomize per encounter and per attack where appropriate; do not reroll every tick in a way that causes jitter or impossible behavior.
- Use server-authoritative rolls. Synchronize only the state required for client rendering.
- Keep a seed or encounter RNG stream so a failed roll/test can be reproduced.
- Clamp final outcomes after combining multipliers. Never allow invalid values, NaN, infinity, zero/negative attack intervals, or unbounded damage.
- Give every major attack and arena event a clear telegraph, recovery window, and counterplay.
- Random outcomes may occasionally be less favorable to The Stranger; it is not allowed to receive only beneficial RNG.

### Randomized boss properties

Include tunable RNG for:
- Body scale, width/height hitbox, eye height, health, movement speed, acceleration, jump impulse, gravity/friction, knockback resistance, and safe rotation/facing behavior.
- Detection, aggro, pursuit, disengage, preferred spacing, minimum/maximum attack distance, melee reach, projectile/line range, area radius, teleport range, and reposition distance.
- Incoming/outgoing damage multipliers, damage family, armor interaction, sub-hit count, burst budget, hit interval, windup, recovery, cooldown, attack sequence, attack shape, target-point offset, and miss/feint chance.
- Knockback direction/strength, pull/push/side/launch patterns, status-effect type/duration/amplifier, shield pressure, and temporary utility cooldown interference.
- Body tint, alpha, emissive intensity, orbiting cube count/size/radius/speed/phase, particles, sound event/pitch/volume/pan, boss-bar color/overlay/title variant, and reflection-distortion intensity.
- Phase transition timing/behavior, phase-specific attack pools, and limited encounter events.
- Guaranteed minimum boss material plus weighted bonus loot and quantity variation.

### Randomized attack distance and patterns

Attack distance is a first-class RNG category, not a fixed vanilla melee reach. Each attack defines a validated range and a separate hit volume. The controller must ensure that the selected attack's telegraph, reach, and collision geometry agree. A target outside the selected attack's valid range must not be hit by invisible damage.

Attack families may include short-range contact anomalies, medium-range slashes/arcs, long-range reflected lines, delayed target-point strikes, fans, rings, and controlled reposition attacks. Do not make every attack available at every distance.

## Elsewhere arena RNG

Arena randomness is encounter-local. It must not globally rewrite Elsewhere's dimension, affect unrelated Ruin regions, or permanently alter replicated terrain.

Possible weighted encounter events:
- Local sky/fog/light palette, local ambience, temporary weather-like particles, and visual time tint.
- Bounded local gravity/air-resistance variation and projectile-wind deflection, with safe limits and clear feedback.
- Temporary hazard zones, marked floor/impact regions, and short-lived spatial distortions.
- Arena template selection from explicitly approved templates, position/rotation selection, and validated safe player/boss placement.
- Reflection anomalies such as a short-lived 1-HP shadow echo that mirrors only The Stranger's movement/pose and bursts harmlessly when struck.

Do not change world time, global weather, dimension gravity, or unrelated players' visuals. No arena event may trap a player in solid blocks, overwrite player-built/replicated blocks, or create an unavoidable damage loop.

## RNG phases and fairness

- Phase I: establish the encounter's baseline anomaly identity and introduce readable attack patterns.
- Phase II: broaden the weighted attack and arena-event pool.
- Phase III: increase combinations and pressure without removing telegraphs or recovery windows.
- Phase thresholds, multipliers, cooldowns, and event frequency are configurable and must be playtested.
- Avoid repeated use of the same high-pressure attack; use recent-history exclusion or diminishing selection weight.
- Include minimum recovery/counterplay guarantees even when random rolls select high-pressure options.
- Damage bursts must respect a per-attack and per-window damage budget. Multi-hit attacks must not bypass invulnerability frames unless a specifically bounded boss-only burst rule is implemented and tested.

## Visual requirements

- Replace the generic reverse-portal/Nether-like effect with a distinct glass-reflection distortion motif.
- Use a custom 64×64 RGBA base texture and a separate 64×64 emissive texture.
- Use the approved humanoid part dimensions/pivots/UV layout and three orbiting 2×2×2 cubes.
- Preserve transparent pixels outside the authored UV islands. Base palette is charcoal (#1A1D21) with subtle RGB noise; emissive features are white.
- Animate normal humanoid locomotion, orbit rotation with phase offsets, and restrained vertical bob.
- No Steve texture, player skin, armor layer, or equipment render layer.

## Controller and configuration

- One `StrangerRngController` owns ranges, weights, intervals, exclusions, clamps, and seeded roll helpers.
- A matching JSON resource is the documented default tuning profile. Code must validate it before use; invalid/missing values fall back safely.
- Add tests for range boundaries, weighted-selection validity, impossible/invalid configuration, attack-distance bounds, damage caps, and deterministic seeded rolls.

## Implementation order

1. Audit and remove the obsolete player snapshot/adaptive-learning combat path without disturbing the Glass ritual or encounter lifecycle.
2. Add and test the central RNG controller/configuration.
3. Implement the Stranger's own server-authoritative attack state machine, telegraphs, hit volumes, distance selection, phase pools, and safe damage budget.
4. Implement the custom model, base/emissive textures, renderer, animation, and glass-distortion effects.
5. Add encounter-local Elsewhere arena events and safe cleanup.
6. Implement guaranteed and weighted boss loot.
7. Add GameTests for controller invariants, attacks, summon/lifecycle, arena isolation, and loot.
8. Mirror source changes to AV-Build, update `UPSTREAM_SOURCE_COMMIT` and the GameTest provenance allowlist, then wait for the approved Build/GameTests workflows.
9. Conduct manual in-game playtesting. CI success alone does not complete the boss.

## Build and repository rules

- Source branch: `feature/elsewhere-stranger`.
- Build and GameTests run only through `Usuup/AV-Build` GitHub Actions.
- Do not create workflows in ArcaneVault-Origin.
- Do not run local Gradle or trigger wrapper downloads.
- Never claim build, GameTest, or playtest success without the corresponding verified result.
