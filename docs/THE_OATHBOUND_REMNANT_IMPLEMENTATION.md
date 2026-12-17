# The Oathbound Remnant — Implementation Notes

**Status:** Stage 2 combat polish candidate; Build and all 134 required GameTests passed on the runtime snapshot. The user has not supplied manual playtest observations for this update.  
**Branch:** `feature/oathbound-stage-2-five-oaths`
**Validated source SHA:** `00681c99e1af4b7f1ea912509de2512c5634be94`
**Validated mirror commit:** `72a60a2923754e315cf22271ec97a1f1ec0fcdbe`
**Build #522:** [successful](https://github.com/Usuup/AV-Build/actions/runs/49958592333)
**GameTest #368:** [131/131 passed](https://github.com/Usuup/AV-Build/actions/runs/49958592351)
**Artifact:** `AV-test-Oathbound-Stage2-Five-Oaths` (ID `17072117923`, 274,228 bytes; expires 16 January 2027)
**JAR:** `build/libs/arcane-vault-2.7.0.jar` · ZIP SHA-256: `80468951d731eb38b52cf5df277a52af296371b4f66ff6fcceef2e604827e135`  
**Minecraft:** 26.3 · Fabric Loader 0.20.1 · Fabric API 0.167.0+26.3 · Java 25

## Identity and equipment
- Vanilla Husk with persistent scoreboard identity `arcanevault:oathbound_remnant` and visible name **The Oathbound Remnant**.
- 150 HP, full Iron Armor with Protection V + Unbreaking V.
- Iron Sword with Oathstrike III.
- Crossbow with Flame I + Multishot I; server-fired arrows are ignited for five seconds.
- Husk base movement speed is 0.8× its vanilla base value.
- Fire Resistance is applied as a Liquid Walker safety measure.

## Oathstrike III combat
- Parry uses the shared server-side player/boss parry resolution: nine-tick window, 40-tick stun, knockback, particles, and sound. Boss parry windows are randomized by its AI.
- Boss Strike Critical chance: 50%. Bonus damage: 50% of the normal player Strike Critical bonus. Player Oathstrike behavior remains unchanged.
- Boss Lunge: three charges, 20-tick use delay, 60-tick recharge. Gap-close decisions use 4.5–14.0 blocks; low-health (≤40%) or repeated close hits can trigger a backward/sideways evasive Lunge and temporary Crossbow preference. Boss charges are internal; no Leyline XP bank is required.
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
- Landing at or above originY − 3.5 blocks is fully safe regardless of apex height. Below that boundary, effective fall distance is measured only from originY to landingY, then the one-use 70% damage reduction is applied.
- Ordinary and targeted Lunge use the same apex-tracking state.

## Verification boundaries
- Build/GameTest evidence must be recorded against the exact source SHA and mirror pin.
- Automated GameTests do not establish manual survival or multiplayer behavior.
- Automated GameTests do not establish manual survival or multiplayer behavior; the user has not provided specific in-game observations for this update.
- Stage 1 stable `v2.6.0` is not modified. Stage 3 and Stage 4 remain out of scope.


## Post-playtest update — Universal Parry, telegraph and tactical AI

### Player and boss Parry
- Player input window: 9 ticks (0.45 seconds).
- Eligible damage: every non-bypass-invulnerability source except starvation, including melee, projectiles, explosions, magic and area damage.
- Successful projectile Parry discards the projectile. Living attacker/owner receives the existing 40-tick high-amplifier Slowness stun and knockback.
- Success cooldown: 4 ticks. Whiff cooldown remains attack-speed-based; at 1.6 attack speed it is 7 ticks.
- Boss uses the same server-side damage interception and resolution. It can arm Parry after taking a hit and when its target is within 4.5 blocks.

### Threat telegraph
- Oathstrike holder only.
- Melee: hostile Mob targeting the player within 3.8 blocks; attacker receives 5 ticks of Glowing, while only the threatened player receives End Rod particles and Amethyst Block Chime.
- Projectiles: current range 6.5 blocks; predicted collision within 1.25 blocks and seven ticks; particles and chime are target-only.
- Threat cue rate limit: eight ticks per player/threat. Melee detection is proximity/target based; projectile detection uses a forward trajectory projection.

### Tactical boss Lunge
- Gap closer: target surface gap 4.5–14.0 blocks with line of sight; 55% decision chance at randomized 20–60 tick decision intervals.
- Evasion: at or below 40% health, or after at least two hits within 40 ticks while a player is close; at a surface gap above 1.5 and up to 7.5 blocks, a 70% decision chance triggers a backward/sideways dash.
- Evasion dash lasts eight ticks and biases Crossbow use for 60 ticks.
- Boss Lunge still has three charges, 20-tick use delay, and 60-tick recharge. Crossbow remains Flame I + Multishot I beyond 7.5 blocks.

### Item and broadcast polish
- Damaged Heirloom custom name is red and non-italic.
- Lore contains the three requested non-italic lines (gray, gray, gold).
- Spawn broadcast uses dark red text with aqua bold coordinates.
