# The Stranger — measured reflection dash implementation

This update replaces the former multi-pattern RNG combat concept. The Stranger is an independent, cold and disciplined entity inspired by Stranger from Shadow Fight 3. It is not a player clone and does not copy equipment, inventory, enchantments, attributes, skin or combat habits.

## Combat identity

The server-authoritative cycle has four states:

1. IDLE — maintain a measured distance, pursue without resetting navigation every tick, reposition around the target, use a short-range melee strike when close, and charge three orbit indicators.
2. WINDUP — stop, lock origin and direction toward the target's current position, cap the dash line at 12 blocks, and telegraph for 24 ticks. Emit the line every four ticks.
3. DASH — dash along the locked line over 4–6 ticks, check the swept boss AABB against players, and return toward the original position. Each target can be hit at most once during the dash.
4. RESOLVE — resolve one delayed anomaly along the saved dash path for 10 ticks, then reset charge and return to IDLE. The close-range melee strike uses the built-in mobAttack source with a 20-tick cooldown; no new combat states or extra animation system are introduced.

The anomaly is rolled once after the third charge and remains fixed for the whole cycle:
- Physical: cyan #38E8FF, mobAttack damage source.
- Fire: ember orange #FF7A2F, onFire damage source.
- Magic: deep violet #B04CFF, magic damage source.

No random attack-pattern rerolls occur during a cycle. The attack direction and origin are locked during WINDUP. A blocked candidate movement is rejected before the boss is moved; the boss stops advancing and attempts to return to its origin. The delayed anomaly reads the stored path rather than the target's latest position.

## Networking and rendering

Only three integer values are synchronized: stateId (0–3), chargeCount (0–3), and anomalyColor (RGB). Combat timers, RNG, path data, target hit sets, movement and damage remain server-side. The base texture is 64×64 RGBA using ink blue-black #0B1018 and one-pixel steel-blue borders #162235. The emissive texture is white RGBA on the two-pixel head seam and all six UV faces of each orbit cube. Head glow follows the active anomaly color; each orbit cube has its own charge tint.

## Model

Humanoid geometry uses the approved head/body/arm/leg dimensions, pivots and UV offsets. Three 2×2×2 cubes use UV origins (0,32), (8,32), (16,32), orbit the Y axis with 120-degree phase offsets, and bob gently. Locomotion uses the standard alternating arm/leg swing.

## Safety

- All state changes, random rolls, movement, collision checks, particles and hurtServer calls are server-only.
- Candidate AABBs are checked with level.noCollision before every dash movement.
- Dash travel is capped at 12 blocks and cannot step below the dimension minimum build height.
- Dash hit UUIDs are deduplicated. Resolve hit UUIDs are separately deduplicated.
- Damage uses built-in mobAttack, onFire and magic sources; no out-of-world or generic-kill source is created.
- The old equipment-copy/adaptive-learning path is not part of this boss.
- The Glass summoning ritual and encounter ownership/cleanup are preserved.

## Validation still required

GameTests cover the exact four state IDs, updated charge/windup timing, configured distance bounds, anomaly palette, no-equipment invariant, and encounter cleanup. Entity display localization is registered as `entity.arcanevault.the_stranger` in English and Indonesian. A successful CI run is not a substitute for manual playtesting of path collision, return movement, telegraph readability, resolve coverage, and balance. The boss is not complete until AV-Build Build and GameTests workflows pass and an in-game playtest is performed.
