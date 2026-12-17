# The Oathbound Remnant & Damaged Heirloom — Design Record

**Status:** Pre-playtest tuning implemented; Build #522 passed and GameTest #368 passed all 131 required tests. Owner manual playtest remains pending.  
**Target branch:** `feature/oathbound-stage-2-five-oaths`  
**Implementation status:** Runtime implementation exists; see `THE_OATHBOUND_REMNANT_IMPLEMENTATION.md`  
**Scope:** The Oathbound Remnant mini-boss event, Damaged Heirloom, per-player Fallen Oathkeeper weapon ownership rule, and the approved Lunge Safe Fall adjustment.

This document records approved gameplay decisions and the implementation defaults selected for unresolved technical details. The implementation record and CI evidence are maintained in `THE_OATHBOUND_REMNANT_IMPLEMENTATION.md`.

---

## 1. The Oathbound Remnant

### 1.1 Identity and role

- Name: **The Oathbound Remnant**.
- Entity basis: **Husk**.
- This is a mini-boss/event enemy, not The Fallen Oathkeeper Stage 3 boss.
- Its special combat behavior is based on **Oathstrike III talents/abilities**, not the proposed signature skills of The Fallen Oathkeeper.
- It may fight using both an Iron Sword and a Crossbow.

### 1.2 Approved base attributes and equipment

| Part | Approved specification |
|---|---|
| Health | 150 HP |
| Armor | Full Iron Armor |
| Armor enchantments | Unbreaking V and Protection V |
| Melee weapon | Iron Sword with Oathstrike III |
| Ranged weapon | Crossbow |
| Crossbow enchantments | Flame I and Multishot I |
| Future enchantment/ability | A future Oath-related level II enchantment/ability is intended, but its name and mechanics are not defined yet. Do not invent or implement it. |

The Husk must be identifiable as the special mini-boss so its attributes, equipment, event tracking, and reward logic do not accidentally affect ordinary Husks.

### 1.3 Oathstrike II — Strike behavior

The existing Oathstrike II design document defines **Strike** as follows:

- Strike Critical chance: 75%.
- On a successful Strike Critical, add damage equal to 200% of the sword's base attack damage to the incoming melee hit.
- Vanilla Critical remains enabled; both effects may apply to the same hit.
- Strike Critical does not multiply enchantment damage, potion damage, or unrelated additional damage.
- For player-held Oathstrike II swords, a Strike Critical consumes 5 additional sword durability, bypassing Unbreaking; ordinary vanilla attack durability behavior remains unchanged.
- The mini-boss is an entity rather than a player. Its equivalent Strike Critical behavior needs an entity-side implementation and must preserve the damage boundaries above.

The player sword durability surcharge is not automatically applicable to the mini-boss's weapon. The boss weapon's durability handling remains an implementation detail to settle; do not add unrelated durability mechanics.

### 1.4 Spawn conditions and global chance

The spawn system is **global to the server**, not rolled independently for each player.

Approved conditions:

- Overworld only.
- Full Moon only.
- Surface/land biome; not ocean and not underground caves.
- Spawn near an eligible player in the Overworld.
- The spawn chance is shared by the entire server.

Approved chance progression:

1. Initial chance: **10%**.
2. Each Full Moon on which the spawn attempt fails: increase chance by **10 percentage points**.
3. Maximum chance: **100%**.
4. After The Oathbound Remnant successfully spawns, reset the chance to **10%**.

The server must persist the global chance progression and the Full Moon processing state so restarts do not reset or duplicate an attempt. A Full Moon must not cause repeated rolls throughout the same night.

The chance progression is independent of the Damaged Heirloom weekly drop cooldown.

### 1.5 Combat and weapon use

- The Remnant can use both its Iron Sword and Crossbow.
- The sword uses the Oathstrike II Strike behavior described above.
- Crossbow use must be real ranged combat behavior, not merely visual equipment.
- The intended behavior is for the Husk to be able to switch between melee and ranged combat.

Implementation defaults: switch to Crossbow beyond 7.5 blocks, return to Iron Sword at or inside 7.5 blocks, and fire a three-arrow volley every 40 game ticks while the target is visible.

**Flame behavior:** Flame is stored on the Crossbow as requested. Because vanilla Flame compatibility is bow-oriented, the server explicitly ignites the Remnant's fired arrows for five seconds.

---

## 2. Damaged Heirloom

### 2.1 Item identity

- Working name: **Damaged Heirloom**.
- Base item: Echo Shard.
- It must have a distinct custom identity/marker from the normal Oathkeeper's Heirloom.
- It is not interchangeable with an ordinary Echo Shard.
- It is not the normal Oathkeeper's Heirloom.

Existing normal Heirloom identity:

- Base item: Echo Shard.
- Existing marker: `arcanevault:oathkeeper_heirloom`.

The Damaged Heirloom must use a separate identity/marker. Its exact marker name is not yet approved.

### 2.2 Acquisition and weekly drop rule

The Damaged Heirloom is the special reward associated with The Oathbound Remnant.

Approved reward rules:

- **Only one Damaged Heirloom may drop globally per server every 7 in-game days (604,800,000 milliseconds).**
- This is a server-wide cooldown, **not** a per-player cooldown.
- When eligible, the boss drops exactly one item into the world as a normal ground item.
- There is no automatic distribution to participants, no final-blow ownership, and no personal reward assignment.
- **Any player may pick up the dropped item.**
- The server records the next eligible wall-clock timestamp in persistent SavedData so the cooldown persists through restarts.
- If the boss is defeated while the global 168,000-tick cooldown is still active, it drops no Damaged Heirloom. The boss may still spawn and be defeated.

The weekly reward cooldown is independent of the global Full Moon spawn-chance progression.

### 2.3 Crafting relationship with the normal Heirloom

The existing Oathkeeper's Heirloom recipe is to be changed as follows:

- Keep the middle ingredient slot; do not remove it.
- Replace the central plain Echo Shard ingredient with the special **Damaged Heirloom** identity.
- Keep the recipe result as the normal **Oathkeeper's Heirloom**.
- A plain Echo Shard must not satisfy the Damaged Heirloom ingredient requirement.

Current recipe path:

`src/main/resources/data/arcanevault/recipe/oathkeepers_heirloom.json`

Technical implementation must verify how Minecraft/Fabric 26.3 can validate the custom item identity in a recipe ingredient. If a normal JSON item ingredient cannot validate the custom marker, use an appropriate custom ingredient/item identity solution rather than allowing ordinary Echo Shards.

### 2.4 Preserve normal Heirloom behavior

Do not change the normal Oathkeeper's Heirloom identity or First Forging requirements as part of this design record.

- Normal Heirloom marker remains `arcanevault:oathkeeper_heirloom`.
- First Forging must continue to require the normal Heirloom, not the Damaged Heirloom.
- Existing First Forging XP requirement remains **200 XP levels** unless separately authorized.
- Damaged Heirloom is a crafting ingredient only; it must not accidentally pass checks intended for the normal Heirloom.

---

## 3. Fallen Oathkeeper weapon ownership limit

This is a server-recorded ownership rule for the five signature weapon types planned for The Fallen Oathkeeper.

Approved rule:

- The limit is **per player**, not global.
- Each player may own at most **one of each weapon type**.
- The five types are:
  1. Netherite Sword
  2. Netherite Axe
  3. Netherite Hoe
  4. Shield
  5. Crossbow
- Different players may each own their own copy of the same weapon type.
- The server records ownership per player so the limit is not bypassed by death, disconnect, restart, changing dimensions, or moving the item into a chest.

This section records the ownership policy only. It does **not** authorize implementation of Stage 3 forging, boss rewards, the Void Arena, or Stage 4 Final Forging. The exact ownership registration and transfer rules must be integrated with the existing Oathbound UUID architecture when that stage is approved.

---

## 4. Lunge — Safe Fall distance adjustment

Approved change for the active Stage 2 development branch:

- Replace the previous fixed Safe Fall threshold with **3.5 blocks measured from the tracked vertical apex**.
- Start tracking when Lunge is activated.
- While vertical velocity is positive, keep updating the highest Y and do not count ascent as fall distance.
- The apex is captured when vertical velocity reaches or crosses zero.
- From the apex, a descent of 3.5 blocks or less is fully suppressed; a greater descent receives the existing 70% mitigation.

Keep all other existing Lunge behavior unchanged:

- Active Lunge window remains 40 ticks and expires exclusively at the existing boundary.
- A fall below the threshold receives zero fall damage.
- Once the threshold is crossed, apply the existing Lunge fall-damage mitigation multiplier of 0.30F (70% reduction) on the first landing, consumed once.
- Preserve the existing interaction/stacking behavior with vanilla Feather Falling and Protection.
- Do not change unrelated dash movement, charge, particle, or cooldown behavior.

This adjustment belongs on `feature/oathbound-stage-2-five-oaths`; do not modify the Stage 1 stable baseline `v2.6.0`.

---

## 5. Explicitly out of scope

This document does not authorize or implement:

- The Fallen Oathkeeper Stage 3 boss encounter or its five signature weapon skills.
- Void Arena dimension registration, arena structure, teleport/return flow, or boss AI.
- Oathkeeper's Sigil consumption or Stage 4 Final Forging.
- The future Oath-related Crossbow level II enchantment/ability whose name and behavior are not yet defined.
- Any unapproved spawn radius, biome whitelist, weapon-switch threshold, or additional boss skill.
- Changes to Stage 1 stable branch `v2.6.0`.
- Changes to Stage 2 quest requirements, UUID identity, or existing quest progression.

Stage 3 remains paused. Stage 4 remains unstarted.

---

## 6. Implementation decisions selected for this candidate

The following details are deliberately left open:

1. Spawn search radius: 12–24 blocks around a randomly selected living Overworld player; 32 candidate positions are checked using surface height and collision/fluid checks.
2. A missing eligible player does not consume the Full Moon attempt. A failed random roll, invalid spawn location, or failed entity insertion counts as a failed attempt and increases pity by 10 percentage points.
3. Weapon switching threshold: 7.5 blocks; the Crossbow fires three arrows every 40 game ticks when the target is visible.
4. Flame I is stored on the Crossbow and fired arrows are explicitly ignited for five seconds.
5. The Remnant's Iron Sword has no custom durability surcharge.
6. Damaged Heirloom is a distinct non-stackable registered item with identifier `arcanevault:damaged_heirloom`; its item model uses the vanilla Echo Shard model as fallback.
7. Cooldown uses 604,800,000 milliseconds, not wall-clock time.

These are implementation-level defaults selected within the scope explicitly authorized for this candidate. They do not authorize Stage 3, Stage 4, or changes to the Stage 1 stable baseline.

---

## 7. Implementation and validation checklist

When implementation is explicitly authorized, validate at minimum:

- Global Full Moon roll happens once per Full Moon, not once per player or every tick.
- Chance starts at 10%, rises by 10 percentage points after each defined failed attempt, caps at 100%, and resets only after a successful boss spawn.
- Spawn state and weekly drop timestamp survive server restart.
- The Remnant spawns only in the Overworld on valid surface land locations, never in ocean or underground caves.
- Boss identity, 150 HP, armor, enchantments, sword, and crossbow are correct.
- Strike Critical follows the Oathstrike II 75% chance and 200%-of-base-sword-damage bonus without multiplying unrelated damage.
- The Remnant can actually use both melee and ranged attacks.
- A Damaged Heirloom drop is exactly one ground item and occurs no more than once globally per 604,800,000 milliseconds.
- Any player can pick up the item; pickup does not change the server cooldown.
- During cooldown, defeating the boss yields no Damaged Heirloom.
- Ordinary Echo Shards cannot satisfy the Damaged Heirloom recipe ingredient.
- Damaged Heirloom cannot satisfy checks for the normal Heirloom or First Forging.
- Per-player ownership cap is persisted independently for each of the five weapon types.
- Lunge Safe Fall threshold is derived as dash distance + 0.5 (currently 3.0 blocks), with all other Lunge behavior preserved.

**Documentation status:** This file records the approved design and selected technical defaults. Runtime implementation details and exact Build/GameTest evidence are documented in `THE_OATHBOUND_REMNANT_IMPLEMENTATION.md`.


## 8. Pre-playtest tuning update — 17 December 2026

This section supersedes earlier Remnant and Lunge tuning defaults wherever they conflict.

### Remnant territory and movement
- Husk base movement speed is multiplied by 0.8 (20% slower than a vanilla Husk).
- Spawn position is persisted in OathboundRemnantSavedData alongside the active boss UUID; the entity keeps its Remnant scoreboard marker.
- With no living player target, the Remnant is confined to a 20-block horizontal radius around its spawn point. At the boundary it navigates inward and is clamped to the radius; a 64-point Soul Fire Flame ring marks the boundary every 20 ticks.
- While a living player is its target, territorial clamping is disabled and it can pursue freely.

### Oathstrike III boss combat
- Iron Sword carries Oathstrike III.
- Parry reuses the player server-side parry resolution: a three-tick window, 40-tick maximum Slowness stun, knockback, particles, and sound. The boss opens randomized parry windows through its combat AI.
- Boss Strike Critical chance is 50%. Its added critical bonus is 50% of the normal player Strike Critical bonus (the player remains at 75% chance and 200% of sword base damage).
- Boss Lunge has three charges, a 20-tick reuse delay, and a 60-tick recharge interval. It uses the shared Lunge dash helpers and server-side damage path. The AI makes randomized tactical decisions rather than lunging on every eligible tick.
- The boss has no Leyline XP bank; its internal three-charge state is its Lunge resource.
- Crossbow behavior remains Flame I + Multishot I, switching at 7.5 blocks and firing three arrows every 40 ticks when line of sight is clear.

### Liquid Walker
- At END_SERVER_TICK in the Overworld, inspect a 5×5 horizontal footprint in two layers: the block beneath the boss's feet and the feet-level block. Fire Resistance protects the boss between updates.
- Exact Water/Lava block states are temporarily replaced by Basalt. Original fluid kind and LiquidBlock level are persisted in OathboundRemnantSavedData.
- Blocks that leave the moving footprint are restored. On boss death, all loaded tracked blocks are restored; unloaded positions remain tracked until their chunks load.
- A tracked position is restored only if it is still Basalt, so player edits are never overwritten. Fire Resistance is an additional safety measure against lava damage during conversion.

### Spawn announcement and admin testing
- Natural and command summons broadcast the exact spawn coordinates to every player and play the Wither spawn sound to each player.
- OP level 2 command: `/arcanevault summon remnant` at the executing player's position, or `/arcanevault summon remnant <x> <y> <z>` at coordinates.
- Manual summon is Overworld-only, matching the global event and SavedData ownership model. It does not consume or reset Full Moon pity.

### Drop cooldown and migration
- Damaged Heirloom drop cooldown is exactly 604,800,000 milliseconds (7 real-life days), persisted as a wall-clock timestamp.
- Legacy worlds containing the previous in-game-tick cooldown field migrate conservatively to a fresh seven-day real-time cooldown once, preventing an immediate reward after upgrading.


### Automated validation evidence — 17 December 2026

- Source commit: `00681c99e1af4b7f1ea912509de2512c5634be94`
- Build #519: https://github.com/Usuup/AV-Build/actions/runs/49958592333
- GameTest #365: 131/131 passed — https://github.com/Usuup/AV-Build/actions/runs/49958592351
- Artifact: `AV-test-Oathbound-Stage2-Five-Oaths`, ID `17072117923`.
- This is automated CI evidence only. The owner has not yet performed manual in-game playtesting.


### Active-boss persistence guard

The active boss UUID remains reserved while the entity is not currently loaded (for example, because its chunk is unloaded). This prevents the global Full Moon event or an admin summon from creating a duplicate boss. The lock is released when the entity is loaded and confirmed dead/removed through the normal lifecycle.


## 9. Universal Parry and tactical combat polish — 17 December 2026

### Universal Parry
- Nine-tick (0.45-second) input window.
- Blocks all positive incoming damage sources except sources tagged as bypassing invulnerability and starvation.
- Includes melee, projectiles, explosions, magic and area damage. Parried projectiles are discarded; living attackers/owners are stunned and knocked back.
- Successful Parry cooldown is four ticks; a whiff uses the normal attack-speed-based cooldown (seven ticks at attack speed 1.6).
- Boss Parry uses the same server-side interception/resolution and can arm reactively after damage or at close range.

### Universal Attack Telegraph
- Oathstrike holders receive telegraphs only.
- Hostile Mob targeting the player within 3.8 blocks: five-tick Glowing attacker cue, target-only End Rod particles and Amethyst Block Chime.
- Incoming projectile: detected within 6.5 blocks when trajectory predicts intersection within 1.25 blocks and seven ticks; target-only particles and chime.
- Eight-tick per-player/per-threat rate limit. Melee is a target-and-proximity wind-up heuristic; projectile cues are trajectory-based.

### Lunge landing and boss behavior
- Lunge captures immutable originY at activation and tracks apex while vertical velocity is positive.
- Landing at/above originY − 3.5 blocks is completely safe regardless of ascent height. Below the boundary, effective fall distance is only originY − landingY, with the existing 0.30 multiplier applied once.
- Boss gap-close Lunge: 4.5–14 blocks, line of sight, randomized 55% decision chance.
- Boss evasion Lunge: low health (≤40%) or repeated close hits; 70% decision chance at 1.5–7.5 blocks, moves backward/sideways, then favors Crossbow for 60 ticks.
- Boss retains three charges, 20-tick use delay and 60-tick recharge.

### Presentation
- Damaged Heirloom has a red non-italic name and three non-italic lore lines in gray, gray and gold.
- Spawn announcement uses dark red message text and aqua bold coordinates.
