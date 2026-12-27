# UnboundDungeon — Master Design Specification

**Status:** ACC-approved design baseline; implementation follow-up required.  
**Project:** ArcaneVault 3.0.0  
**Target branch:** `develop/3.0.0`  
**Stable branch:** `stable/2.9.0` must remain untouched.  
**Scope:** This document is the canonical specification for UnboundDungeon. It records existing approved behavior and every new decision approved in the design discussion. It is not evidence that the newly specified behavior has already been implemented.

## 1. Existing room generation — preserve

The generator selects one 2×2 room group at a time. An 8% Large Room roll replaces the four small-room cells with one 18×9×18 Large Room. The remaining 92% uses the small-room weighted pool; the pool's weights are normalized internally so the resulting small-room chances retain the approved absolute percentages.

| Room | Chance |
|---|---:|
| Normal Room | 60% |
| Arch Room | 5% |
| House Room | 4% |
| Pillar Room | 4% |
| Tree Room | 2% |
| Well Room | 3% |
| Supply Room 1 | 2% |
| Supply Room 2 | 2% |
| Supply Room 3 | 2% |
| Ladder Room 1 | 2% |
| Ladder Room 2 | 2% |
| Ladder Room 3 | 2% |
| Ladder Room 4 | 2% |
| Execution Room | 4% |
| Meeting Room | 4% |
| **Total** | **100%** |

Execution and Meeting are the two selected Large Room templates, each receiving half of the 8% Large Room roll. The existing Market Room NBT remains in the resource set unchanged, but its selection weight is zero. All 16 NBT templates remain present and unchanged.

The permanent center/arrival room remains a Normal Room and is not populated with hostile mobs. Room openings come only from authored NBT templates; do not add automatic doorway carving or synthetic wall/floor sealing.

## 2. Room loading and generation range

- Expand player-radius room discovery from the previous **7-chunk radius to a 20-chunk radius**.
- The 20-chunk value is a room-discovery/generation search radius around the player. It does **not** mean force-loading every chunk in that radius.
- Keep generation staged and queue-based, nearest-ready-first, with loaded-footprint checks. Never force-load chunks just to generate or populate rooms.
- A room group may be processed only when its required footprint is already loaded and valid. Work must remain bounded across server ticks.
- Preserve the existing 9×9 room grid, 18×18 room-group footprint, 2×2 group selection, 8% Large Room chance, and all 16 authored templates.

## 3. Mob roster and natural-spawn rules

The Dungeon system may spawn only these seven vanilla hostile entity types:

- Zombie
- Husk
- Skeleton
- Stray
- Bogged
- Spider
- Cave Spider

**Creeper is removed** from the UnboundDungeon roster and must never be selected by its room-spawn system.

Vanilla hostile natural spawning is blocked inside the UnboundDungeon. Explicit Dungeon-system spawn requests are allowed and must be distinguishable from vanilla natural spawn attempts. Natural hostile spawning outside the Dungeon remains unchanged.

Spawned Dungeon mobs are persistent while the Dungeon session is active so ordinary distance despawning does not empty explored rooms. The existing 8% Elite name variant remains a presentation/nameplate variant; it does not independently grant unapproved special abilities.

## 4. Mob Cap and room population

### 4.1 Shared Dungeon Mob Cap

The Mob Cap is shared by all players in the same Dungeon instance. It is not a separate 50-mob allowance for every player's personal area.

Use this approved scaling formula:

\[
\text{Mob Cap} = 50 \times (1 + 0.5 \times (P - 1))
\]

where \(P\) is the number of players currently inside that Dungeon instance.

| Players in Dungeon | Shared Mob Cap |
|---:|---:|
| 1 | 50 |
| 2 | 75 |
| 3 | 100 |
| 4 | 125 |
| 5 | 150 |

The Mob Cap is a ceiling for all living Dungeon-system mobs in that Dungeon instance. When the cap is reached, stop creating new mobs until the population falls below the cap. Do not kill, replace, or forcibly upgrade existing mobs to make room.

### 4.2 Per-room population pattern

The room population limit is local and must be enforced in addition to the global Mob Cap. Relative to the active/main encounter room, use this 3×3 distribution:

```
* - *
- + -
* - *
```

| Symbol | Room position | Allowed mob count |
|---|---|---:|
| `+` | Main/target room | 2–3 |
| `-` | Direct cardinal neighbor: left, right, front, or back | 1–2 |
| `*` | Diagonal neighbor | 0–1 |

The permanent center/arrival room is excluded from hostile population even if it is inside the discovery area.

When a main room cannot hold the full intended group, distribute the excess into the nearest eligible neighboring room that still has capacity, respecting that room's own symbol limit. If no eligible room has capacity, cancel the excess spawn. Never exceed a room limit or the shared Mob Cap.

Spawn positions must have valid solid support and two clear blocks of entity space. Room templates and room boundaries must remain intact.

### 4.3 Spawn-group planning and safe placement

Adopt the NatSP+-style Safe Location Finder behavior:

1. Plan one spawn group and determine its intended mob count from the room rules and remaining Mob Cap.
2. Search for one safe anchor location for that group, using the configured minimum-distance preset from the player and a maximum search distance of **128 blocks**.
3. If the initially created mob is too close to a player, move that original mob to the safe anchor.
4. Place the remaining group members at distinct valid positions around the same anchor. Prefer one location search per spawn group rather than a separate full search for every mob.
5. Validate every destination for safe footing, collision-free entity space, room boundaries, loaded chunks, and player separation.
6. If there are not enough safe positions, reduce the group size. If no safe anchor exists, cancel that spawn group; never fall back to spawning mobs beside the player.

The exact minimum-distance values must follow the NatSP+ distance preset implementation when the code is audited; do not invent a new numeric minimum in this specification.

## 5. Depth — personal, unbounded progression

**Depth** is the name of the Dungeon progression level.

- Every player has an independent Depth level and independent progression.
- A player's Depth starts at **Level 1**.
- There is **no maximum Depth level**; progression is unbounded by design.
- Display each player's Depth level and progress through that player's own Boss Bar. One player's progress must not change another player's Boss Bar or Depth.
- Depth progression mechanics are to be designed and implemented together with the Marketplace system. This document does not invent a separate progression currency or a standalone level-up trigger.
- Mob Level is determined by Depth when that mob is spawned. Existing mobs keep the Level, Tier, and gear assigned at spawn; they are not retroactively rescaled when players enter or leave.

### 5.1 Shared room with players at different Depth levels

When a new spawn group is created in a room containing multiple players, calculate the arithmetic mean of the Depth levels of the players currently inside that room, then round down to the nearest whole number. Use that result as the new mobs' Level, with a minimum of Level 1.

This shared-room rule affects only newly spawned mobs. Each player's personal Depth and Boss Bar remain independent.

### 5.2 Mob Tier progression

Mob Tier is derived from Mob Level. Tier has no maximum.

| Mob Level | Tier |
|---:|---|
| 1–9 | Tier I |
| 10–19 | Tier II |
| 20–29 | Tier III |
| 30–39 | Tier IV |
| 40–49 | Tier V |
| 50–59 | Tier VI |
| 60–69 | Tier VII |
| 70–79 | Tier VIII |
| Every next 10-level band | Continue to the next Tier |

The Tier is a power/gear/loot band, not a cap on Mob Level or player Depth.

## 6. Mob attributes and equipment

Mob strength, equipment quality, and loot quality are based on the Mob Level and derived Tier.

- Lower Tiers primarily use basic vanilla equipment.
- Middle Tiers use stronger vanilla equipment and progressively better vanilla enchantments.
- Higher Tiers use high-quality vanilla equipment and may introduce ArcaneVault-exclusive Dungeon equipment as the dedicated gear pool is authored.
- Equipment and enchantment quality must rise gradually with Tier/Level; do not give every mob maximum equipment immediately.
- The exact custom Dungeon equipment catalogue is a future content definition. Do not invent item IDs or treat uncreated equipment as already implemented.
- Existing Common/Uncommon/Rare/Epic/Legendary/Mythic nameplate rarity remains a separate presentation classification; Mob Tier controls power progression, gear, and loot.

## 7. Dungeon mob loot — upgrade materials only

Dungeon mob item drops replace ordinary hostile-mob junk drops. Do not drop Rotten Flesh, Bones, String, Gunpowder, Spider Eyes, or similar ordinary mob-drop trash from Dungeon mobs.

The initial upgrade-material pool is limited to these vanilla items:

- Coal
- Copper Ingot
- Iron Ingot
- Gold Ingot
- Diamond
- Netherite Ingot

Each valid Dungeon mob death performs one weighted material roll and drops **one item** from the pool. Tier and exact Mob Level both influence the weights. The Tier I, Level 1 baseline is:

| Material | Baseline chance |
|---|---:|
| Coal | 45% |
| Copper Ingot | 30% |
| Iron Ingot | 15% |
| Gold Ingot | 7% |
| Diamond | 2% |
| Netherite Ingot | **1%** |
| **Total** | **100%** |

The following Tier baseline weights are the approved progression:

| Tier baseline | Coal | Copper | Iron | Gold | Diamond | Netherite |
|---|---:|---:|---:|---:|---:|---:|
| Tier I | 45% | 30% | 15% | 7% | 2% | **1%** |
| Tier II | 38% | 27% | 18% | 10% | 5% | 2% |
| Tier III | 32% | 23% | 19% | 13% | 8% | 5% |
| Tier IV | 26% | 20% | 19% | 15% | 12% | 8% |
| Tier V | 20% | 17% | 18% | 17% | 16% | 12% |
| Tier VI | 15% | 14% | 17% | 18% | 19% | 17% |

For Tier VII and beyond, each additional Tier transfers **2 percentage points** from common materials to Netherite, taking the points from Coal first, then Copper, then Iron. Stop transferring once Netherite reaches 50%; at that point the material weights remain capped even though Mob Tier and Depth continue without a maximum.

Mob Level also modifies the Tier baseline. For every level above the first level of its current Tier band:
- Add **0.10 percentage points** to Diamond chance.
- Add **0.05 percentage points** to Netherite chance.
- Subtract the same 0.10 percentage points from Coal and 0.05 percentage points from Copper.

Apply the level modifier only within the current Tier band. Normalize only for floating-point precision; the six material chances must total 100%. Netherite starts at exactly 1% for a Tier I, Level 1 mob.

Mobs removed during Dungeon chunk clearing are not considered killed and must not trigger death loot or death effects. Keep ordinary vanilla XP orb behavior unchanged unless a later approved design explicitly changes it.

## 8. Dungeon atmosphere, nameplates, and mob effects

### 8.1 Darkness

Replace the recurring Blindness effect with Darkness. Do not refresh or apply Blindness to Dungeon players. Preserve the existing Darkness pulse: **10 seconds active every 30 seconds** while the player remains in the Dungeon. Do not change the existing fog settings as part of this specification.

### 8.2 Mob nameplate visibility

- Keep the nameplate format: `Mob Name | Mob Type | Level N`.
- Keep the existing rarity colors: Common white, Uncommon green, Rare aqua, Epic light purple, Legendary gold, Mythic red.
- Keep the Normal/Elite type label and the existing 8% Elite presentation chance.
- Replace distance-based Mob Level assignment (one level per 256 horizontal blocks) with Depth-based Mob Level assignment described in Section 5.
- A Dungeon mob nameplate is visible only when the viewer has an unobstructed line of sight to the mob. Blocks/walls between the viewer and mob hide the nameplate, following the visibility behavior of vanilla dropped-item name tags. Do not render mob nameplates through walls.

### 8.3 Custom ArcaneVault spawn and death effects

Create dedicated ArcaneVault visual and audio effects; do not substitute generic vanilla poof effects.

**Spawn effect**
- A compact arcane arrival: violet and teal motes spiral toward the spawn point, followed by a brief vertical particle flare and a small central flash.
- Play a positional custom sound at the spawn location: a short low resonant pulse layered with an airy reverse-whoosh/chime.
- Use the sound event ID `arcanevault:unbound_dungeon_mob_spawn`.

**Death effect**
- The mob dissolves into violet/teal arcane fragments that briefly collapse inward and then disperse/fade.
- Play a positional custom sound at the death location: a short resonant descending tone with a soft crystalline/shimmering tail.
- Use the sound event ID `arcanevault:unbound_dungeon_mob_death`.

Both effects must be brief, readable in crowded rooms, and local/position-based rather than global broadcasts. The sound assets and particle implementation are part of the feature work; the IDs and creative direction above are the approved design.

## 9. Dungeon protections and session clearing

Preserve the existing Dungeon-scoped protections:

- Players cannot break or place BlockItems inside the UnboundDungeon.
- Mob griefing and mob-owned projectile block-breaking are suppressed only while the relevant entity behavior occurs inside the Dungeon. Do not change server-wide gamerules.
- All 16 authored Dungeon NBT templates remain unchanged. Do not modify the Oathkeeper Arena or Soul Lantern wall layout.

### 9.1 Clearing lifecycle

When the **last player** leaves the Dungeon and session clearing begins:

1. Save the first Dungeon entry position as the player's clearing safety anchor.
2. Build a temporary Barrier-block safety boundary around that anchor. The player may still move inside the bounded safe area; they are not frozen in place.
3. The barrier boundary and safe floor must prevent the player from falling into the Void while Dungeon chunks are being cleared.
4. Continue the existing staged, bounded, loaded-chunk-only clearing process. Do not force-load chunks to clear them.
5. Remove Dungeon mob entities as part of chunk clearing. They disappear with the cleared area/fall into the Void; this is not a mob death, so it produces no death effect and no loot.
6. Prevent Soul Lanterns from being left as dropped items during clearing, and remove any stray Soul Lantern ItemEntities already present.
7. After chunk clearing is fully complete, return the player to the Overworld. Remove the temporary Barrier boundary as part of that same return transition; do not remove it before the player has been returned safely.

If other players remain in the Dungeon, do not clear the shared Dungeon session underneath them.

The existing permanent 9×9 arrival room remains protected from session reset and room randomization.

## 10. Verification and acceptance criteria

The implementation is not complete until automated tests and appropriate client/multiplayer playtesting verify the following:

- The 20-chunk room discovery radius works without force-loading chunks; generation remains staged and bounded.
- The exact existing room distribution, Large Room behavior, authored template fidelity, and permanent arrival-room protection remain unchanged.
- Creepers never spawn through the Dungeon system; the seven approved mob types can spawn; vanilla natural hostile spawning is blocked only inside the Dungeon.
- Mob Cap values match the formula for 1–5 players and continue by the same formula for larger parties.
- The 3×3 room population limits, overflow routing, safe anchor search, 128-block maximum search distance, and spawn-group reduction all work without spawning mobs too close to players.
- Depth and Boss Bar are isolated per player; the shared-room average is used only for newly spawned mobs; Level and Tier have no maximum.
- Gear and loot weights follow Tier and Level. Tier I, Level 1 Netherite chance is exactly 1%; all six weights total 100%; no ordinary mob junk drops appear.
- Darkness replaces Blindness; nameplates obey line of sight; spawn/death particles and sounds play at the correct locations.
- Clearing permits movement inside the Barrier safety area, prevents Void falls, removes mobs without loot/death effects, cleans Soul Lantern drops, and removes the Barrier only after a successful return teleport, and never returns early when any target chunk is unloaded or uncleared.
- Dedicated-server behavior, multiplayer isolation, chunk/session transitions, and performance are tested separately from successful compilation.

A passing build or GameTest suite alone does not prove visual/audio quality or manual multiplayer behavior. Report those verification states separately.

---

**Implementation status note:** Sections 1–3 and the earlier room-generation/population foundation describe existing approved behavior. Sections 4–10 record the newly ACC-approved target behavior. Do not claim those new behaviors are implemented until the source, GameTests, CI, and required in-client checks confirm them.
