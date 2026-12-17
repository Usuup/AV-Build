# The Oathbound Remnant — Implementation Notes

**Status:** Pre-playtest tuning implementation; Build and all 130 required GameTests passed. Manual playtest has not been performed by the owner.  
**Branch:** `feature/oathbound-stage-2-five-oaths`
**Validated source SHA:** `d4e781a13ac9969fe9d235c9fd261092d9125e3e`
**Validated mirror commit:** `4216f7be7b81fcbd9e6f4c6822a8104f040ed890`
**Build #519:** [successful](https://github.com/Usuup/AV-Build/actions/runs/49957939764)
**GameTest #365:** [130/130 passed](https://github.com/Usuup/AV-Build/actions/runs/49957939781)
**Artifact:** `AV-test-Oathbound-Stage2-Five-Oaths` (ID `17072886481`, 274,048 bytes; expires 16 January 2027)
**JAR:** `build/libs/arcane-vault-2.7.0.jar` · ZIP SHA-256: `0697070de479830cbf21f89d6c61ec1f308dd17622b9b2804654c56f9f14968d`  
**Minecraft:** 26.3 · Fabric Loader 0.20.1 · Fabric API 0.167.0+26.3 · Java 25

## Identity and equipment
- Vanilla Husk with persistent scoreboard identity `arcanevault:oathbound_remnant` and visible name **The Oathbound Remnant**.
- 150 HP, full Iron Armor with Protection V + Unbreaking V.
- Iron Sword with Oathstrike III.
- Crossbow with Flame I + Multishot I; server-fired arrows are ignited for five seconds.
- Husk base movement speed is 0.8× its vanilla base value.
- Fire Resistance is applied as a Liquid Walker safety measure.

## Oathstrike III combat
- Parry uses the shared server-side player/boss parry resolution: three-tick window, 40-tick stun, knockback, particles, and sound. Boss parry windows are randomized by its AI.
- Boss Strike Critical chance: 50%. Bonus damage: 50% of the normal player Strike Critical bonus. Player Oathstrike behavior remains unchanged.
- Boss Lunge: three charges, 20-tick use delay, 60-tick recharge. AI attempts are randomized and use the shared dash velocity/damage helpers. Boss charges are internal; no Leyline XP bank is required.
- Crossbow is selected beyond 7.5 blocks; Iron Sword is selected at or inside 7.5 blocks. Three-arrow volleys fire every 40 ticks with line of sight.

## Territory
- Spawn origin is persisted in OathboundRemnantSavedData alongside the active boss UUID; the entity retains its Remnant scoreboard marker.
- Without a living player target, the boss is confined to a 20-block horizontal radius. Boundary particles form a 64-point ring every 20 ticks.
- With a living player target, territorial clamping is removed.

## Liquid Walker
- Runs once per END_SERVER_TICK in the Overworld. The boss also receives Fire Resistance so it remains protected between fluid conversion updates.
- Replaces Water/Lava within a 5×5 horizontal footprint across the feet and support layers with Basalt.
- SavedData records each original fluid type and LiquidBlock level. Blocks are restored when outside the boss's current footprint or after death.
- Restore only occurs if the block remains Basalt; player modifications are not overwritten. Unloaded chunks retain pending restore records.

## Global spawn
- Overworld Full Moon only; one global attempt per Full Moon cycle.
- Initial chance 10%; failed attempt adds 10 percentage points, capped at 100%; successful spawn resets to 10%.
- Candidate surface position is 12–24 blocks from a randomly selected living Overworld player; up to 32 positions are checked.
- Natural and admin summons share spawn initialization, coordinate broadcast, and global Wither-spawn sound.
- OP level 2 manual command:
  - `/arcanevault summon remnant`
  - `/arcanevault summon remnant <x> <y> <z>`
- Manual command is Overworld-only and does not alter Full Moon pity.

## Damaged Heirloom
- Distinct non-stackable item `arcanevault:damaged_heirloom`; plain Echo Shard is not interchangeable.
- Oathkeeper's Heirloom recipe requires the custom Damaged Heirloom; First Forging and its 200-level XP requirement are unchanged.
- One global ground-item drop may occur when the boss dies and the seven-real-life-day cooldown is ready.
- Cooldown duration: **604,800,000 milliseconds**, stored using `System.currentTimeMillis()` in Overworld SavedData.
- Existing worlds with the previous tick-based cooldown field migrate conservatively to a fresh real-time cooldown once.

## Lunge Safe Fall
- Track vertical position from Lunge activation and capture the apex when vertical velocity becomes non-positive.
- Ascent does not accumulate fall distance.
- Descent of 3.5 blocks or less from the apex is suppressed; a greater descent consumes the existing one-use 70% damage reduction.
- Ordinary and targeted Lunge use the same apex-tracking state.

## Verification boundaries
- Build/GameTest evidence must be recorded against the exact source SHA and mirror pin.
- Automated GameTests do not establish manual survival or multiplayer behavior.
- The owner has not yet performed manual playtesting on the prior 2.7.0 candidate or this pre-playtest tuning snapshot.
- Stage 1 stable `v2.6.0` is not modified. Stage 3 and Stage 4 remain out of scope.
