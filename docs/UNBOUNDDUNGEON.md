# UnboundDungeon — Master Design Specification

**Status:** ACC-approved design baseline; implementation follow-up required.  
**Project:** ArcaneVault 3.0.0  
**Target branch:** `develop/3.0.0`  
**Stable branch:** `stable/2.9.0` must remain untouched.  
**Scope:** This document is the canonical specification for UnboundDungeon. Section 52 records the current 3.1.0-A3 implementation decisions and supersedes older conflicting room-pool, Darkness, and NBT naming notes.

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

The Dungeon system may spawn only these eight vanilla hostile entity types:

- Zombie
- Husk
- Skeleton
- Stray
- Bogged
- Spider
- Cave Spider
- Wither Skeleton

**Creeper is removed** from the UnboundDungeon roster and must never be selected by its room-spawn system.

Vanilla hostile natural spawning is blocked inside the UnboundDungeon. Explicit Dungeon-system spawn requests are allowed and must be distinguishable from vanilla natural spawn attempts. Natural hostile spawning outside the Dungeon remains unchanged.

Spawned Dungeon mobs are persistent while the Dungeon session is active so ordinary distance despawning does not empty explored rooms. The existing 8% Elite name variant remains a presentation/nameplate variant; it does not independently grant unapproved special abilities.

## 4. Mob Cap and room population

### 4.1 Shared Dungeon Mob Cap

The Mob Cap is shared by all players in the same Dungeon instance. It is not a separate allowance for each player's personal area. The current implementation scales the shared cap from the highest personal Depth among players inside the Dungeon.

Use this formula:

\[
\text{Mob Cap} = \min(100, 30 + 2(D - 1))
\]

where \(D\) is the highest current Depth among active Dungeon players.

| Highest active Depth | Shared Mob Cap |
|---:|---:|
| 1 | 30 |
| 5 | 38 |
| 10 | 48 |
| 20 | 68 |
| 30 | 88 |
| 36+ | 100 |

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
| `+` | Main/target room | 3 |
| `-` | Direct cardinal neighbor: left, right, front, or back | 1 |
| `*` | Diagonal neighbor | 0 |

The permanent center/arrival room is excluded from hostile population even if it is inside the discovery area.

The player safety radius is **24 blocks**. Because a standard room cell is 9×9 blocks, the 3×3 core alone cannot contain valid spawn positions outside that radius. The scheduler therefore also checks the **radius-four outer ring** of a 9×9 cell neighborhood: each of its 16 rooms may hold at most one mob. Rings at radius two and three remain closed to spawning, as do the 3×3 diagonals. This preserves the approved seven-mob 3×3 core while ensuring new mobs remain at least 24 blocks from players.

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
- Depth Points are personal progression points. Existing horizontal exploration awards one point per 100 valid traveled blocks (adjusted by the player's persistent Depth Multiplier); credited kills of managed Dungeon mobs also award points using the mob's Rarity, Mob Level, and Trait count. Both sources feed the same unbounded Depth curve; there is no separate kill currency.
- Mob Level is determined by Depth when that mob is spawned. Existing mobs keep the Level, Tier, and gear assigned at spawn; they are not retroactively rescaled when players enter or leave.

### 5.1 Shared room with players at different Depth levels

When a new spawn group is created, use the Depth of the nearest living, non-spectator player to the center of that room group. Convert that Depth to Mob Level with a minimum of Level 1 and a maximum of Level 50.

This shared-room rule affects only newly spawned mobs. Each player's personal Depth and Boss Bar remain independent.

### 5.2 Mob Level ceiling by Depth

Mob Level follows the room's effective player Depth, with a maximum of Level 50. The following table describes the highest possible Mob Level in each Depth band; at Depths below the band ceiling, Mob Level remains equal to Depth.

| Player Depth | Maximum Mob Level |
|---:|---:|
| 1–4 | 9 |
| 5–9 | 19 |
| 10–19 | 29 |
| 20–29 | 39 |
| 30–39 | 49 |
| 40+ | 50 |

### 5.3 Trait availability by Depth

Trait count continues to follow Rarity. Depth changes the weighted selection of which Traits appear, not the allowed Trait count. Swift, Brutal, and Resilient remain common throughout progression. Venomous and Regeneration become more likely from Depth 5, while Unstoppable becomes more likely from Depth 10; all six Traits have equal selection weight from Depth 20 onward.

| Trait group | Depth 1–4 | Depth 5–9 | Depth 10–19 | Depth 20+ |
|---|---:|---:|---:|---:|
| Swift, Brutal, Resilient | 100 | 100 | 100 | 100 |
| Venomous, Regeneration | 10 | 60 | 100 | 100 |
| Unstoppable | 2 | 10 | 60 | 100 |

These are relative selection weights, not percentages. Traits are selected without repetition within one mob.

### 5.4 Player equipment check and Depth limits

During the first 30 seconds of entry Checking, the server scans the player's entire carried inventory and all equipment slots. The scan continues while the player remains in the Dungeon, so moving an item between inventory, hands, and armor slots cannot bypass the limit.

| Player Depth | Maximum gear material | Maximum combat enchantment level |
|---|---|---:|
| 1–4 | Iron and below | II |
| 5–9 | Diamond and below | III |
| 10–19 | Netherite and below | IV |
| 20+ | Netherite and below | V |

Equipment is never deleted, damaged, or permanently modified. Material limits reduce the damage contribution of over-tier weapons and increase damage received while over-tier armor is worn. Combat enchantments above the Depth limit similarly reduce their effective damage/defense contribution. Inventory items are included in the audit; the limit is applied whenever an over-limit item is equipped or used.

The check reports how many gear items and combat-enchantment levels exceed the current Depth limit. A player's Depth is personal and starts at 1 for each Dungeon run.

## 6. Mob attributes and equipment

Mob strength, equipment quality, and loot quality are based on Mob Level and Rarity. Level Bands determine Rarity probabilities; they are not a separate Mob Tier.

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

Apply Darkness for 10 seconds and refresh it every 5 seconds while the player remains inside the Dungeon. Stop refreshing when the player leaves or disconnects; let the active pulse expire naturally. Do not use Blindness. Preserve the existing green Dungeon fog.

### 8.2 Mob nameplate visibility

- Keep the nameplate format: `Variant Name | Rarity | Level N`.
- Keep the rarity colors: Common white, Uncommon green, Rare aqua, Epic light purple, Legendary gold, Mythic red.
- Do not add a separate Normal/Elite type label; the variant name is derived from the mob species and its selected Traits.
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

### 9.2 Recovery Chest

- Recovery applies only when a player dies inside the UnboundDungeon and vanilla is actually dropping that player's inventory. Deaths outside the Dungeon are unchanged.
- Capture the player's complete inventory, including main inventory, equipped armor, main hand, and offhand, before vanilla creates death drops. Captured stacks are removed from the death-drop path so the chest cannot duplicate them.
- Keep vanilla keepInventory, Creative, and Spectator behavior unchanged.
- A vanilla Recovery Chest access block is placed in the permanent 3×3 spawn-room core after the first recovery stash is created. It is not placed over an authored non-air block and is repaired at the next Dungeon entry if missing.
- The access block opens a private stash keyed by the player's UUID. Two players using the same physical access block must see different contents.
- Repeated deaths append to the existing stash; they never overwrite an unrecovered death.
- The menu uses a vanilla six-row chest. The first 54 stacks are visible; any additional stacks remain in persistent overflow and become visible after the current page is emptied and the chest is reopened. A full player inventory must leave untransferred stacks in the chest.
- Recovery contents are stored in separate Dungeon SavedData and survive Dungeon session reset. The access block is inside the permanent spawn core, which reset must preserve.
- /arcanevault dungeon recovery provides a fallback way to open the player's stash while inside the Dungeon.

## 10. Verification and acceptance criteria

The implementation is not complete until automated tests and appropriate client/multiplayer playtesting verify the following:

- The 20-chunk room discovery radius works without force-loading chunks; generation remains staged and bounded.
- The exact existing room distribution, Large Room behavior, authored template fidelity, and permanent arrival-room protection remain unchanged.
- Creepers never spawn through the Dungeon system; the eight approved mob types can spawn; vanilla natural hostile spawning is blocked only inside the Dungeon.
- Mob Cap values match the formula for 1–5 players and continue by the same formula for larger parties.
- The 3×3 room population limits, overflow routing, safe anchor search, 128-block maximum search distance, and spawn-group reduction all work without spawning mobs too close to players.
- Depth and Boss Bar are isolated per player; the shared-room average is used only for newly spawned mobs; Level and Tier have no maximum.
- Gear and loot weights follow Tier and Level. Tier I, Level 1 Netherite chance is exactly 1%; all six weights total 100%; no ordinary mob junk drops appear.
- Darkness replaces Blindness; nameplates obey line of sight; spawn/death particles and sounds play at the correct locations.
- Clearing permits movement inside the Barrier safety area, prevents Void falls, removes mobs without loot/death effects, cleans Soul Lantern drops, and removes the Barrier only after a successful return teleport, and never returns early when any target chunk is unloaded or uncleared.
- Dedicated-server behavior, multiplayer isolation, chunk/session transitions, and performance are tested separately from successful compilation.

A passing build or GameTest suite alone does not prove visual/audio quality or manual multiplayer behavior. Report those verification states separately.


## 11. Mob identity, Tier, Level, Traits, and equipment — newly ACC-approved

This section records the owner-approved identity and encounter-variation design. It extends the earlier encounter and loot foundations. Where older wording in Sections 4–8 conflicts with this section's Tier/nameplate/trait model, this newer approved model is authoritative for the next implementation pass. Existing source behavior is not implied to have changed.

### 11.1 Nameplate and identity

Use the compact nameplate format:

`<Variant Name> | <Tier> | Level <N>`

Example: `Riftstalker | Epic | Level 24`.

- The displayed variant name identifies the mob species plus its complete Trait combination.
- The displayed Tier is the mob's rarity/power classification and determines the name color.
- The literal word `Level` must appear before the numeric Level.
- Keep the nameplate compact. On hover, expose the complete Trait list and the mob's equipment/enchantment loadout.
- Do not use the older Normal/Elite label in place of Tier.
- Do not generate baby mob variants.

### 11.2 Tier names and colors

The six displayed Tiers and their approved colors are:

| Tier | Name color |
|---|---|
| Common | White |
| Uncommon | Green |
| Rare | Aqua |
| Epic | Light purple |
| Legendary | Gold |
| Mythic | Red |

Tier is not merely decorative. It influences:
- Loot quantity and the chance/quality of better loot.
- Equipment and enchantment quality.
- The number of Traits assigned to a mob.

The approved starting Trait-count progression is:

| Tier | Trait count |
|---|---:|
| Common | 0–1 |
| Uncommon | 1 |
| Rare | 1–2 |
| Epic | 2–3 |
| Legendary | 3–4 |
| Mythic | 4 or more |

There is no hard maximum Trait count. The implementation must support additional Traits and combinations without a fixed six-Trait ceiling.

### 11.3 Level scaling and loot contribution

Level controls the mob's individual combat power and contributes to:
- Maximum health and defensive stats.
- Armor and equipment strength.
- Weapon/tool damage and enchantment levels.
- Loot calculation.

Level contributes **40% of the loot score**; Tier contributes the remaining **60%**. Normalize the Level contribution against the active Level progression before combining the two weights. This is a weighted loot-quality/roll calculation, not a flat 40% drop chance. Tier still determines its own quantity and quality bands.

Every relevant stat and equipment upgrade contributes to the mob's overall Power. Level and Tier must both continue beyond their initial ranges without an arbitrary system-wide ceiling, while the resulting values remain bounded by safe game/runtime numeric limits.

### 11.4 Approved Trait catalogue

The six core Traits are:

- **Swift**
- **Brutal**
- **Resilient**
- **Venomous**
- **Regeneration**
- **Unstoppable**

A Trait is a behavior family, not one universal effect shared by every species. The same Trait may produce different AI, combat behavior, effects, gear, and tactical role depending on the mob species. Each species + Trait combination must have its own identity, equipment loadout, and behavior definition. A mob with multiple Traits must combine the relevant behaviors and receive a distinct identity for the full combination.

### 11.5 Approved mob variant names

The following names are the approved initial identity vocabulary. They are examples/seed identities for their corresponding species + Trait combinations, not a limit on future combinations.

**Zombie**

| Trait | Variant name | Identity / loadout direction |
|---|---|---|
| Swift | Riftstalker | Fast pursuit; light armor and a sharp melee weapon. |
| Brutal | Oathbreaker | Heavy axe fighter; slower, high-impact attacks. |
| Resilient | Vaultwarden | Armored defender with an offhand shield and blocking behavior. |
| Venomous | Blightbound | Corrupted close-range attacker whose successful melee hits inflict Poison. |
| Regeneration | Hollowbound | Self-restoring undead with a durable melee loadout. |
| Unstoppable | Unbound Juggernaut | Heavy, difficult-to-interrupt fighter with strong knockback resistance. |

**Skeleton**

| Trait | Variant name | Identity / loadout direction |
|---|---|---|
| Swift | Riftshot | Mobile ranged attacker that repositions to maintain distance. |
| Brutal | Oathpiercer | High-impact bow/crossbow attacker. |
| Resilient | Vault Sentinel | Armored ranged defender with an offhand shield and blocking behavior. |
| Venomous | Blight Archer | Ranged attacker using poison-inflicting projectiles. |
| Regeneration | Graveweaver | Self-restoring ranged attacker. |
| Unstoppable | Unbound Marksman | Ranged attacker that is difficult to interrupt while aiming/firing. |

**Other approved species identity seeds**

| Mob species | Base identity |
|---|---|
| Husk | Dune Revenant |
| Stray | Frostbound Archer |
| Bogged | Mireborn |
| Wither Skeleton | Ashen Knight |
| Drowned, if reintroduced by a later approved roster decision | Abyssal Warden |

Additional species + Trait names, behaviors, and loadouts are to be authored consistently with the same Dungeon / Unbound / Oathbound naming language. Do not infer that the optional/conditional species above has been added to the active spawn roster.

### 11.6 Equipment and enchantment rules

Dungeon mobs may use the following equipment families:

- Sword
- Axe
- Shovel
- Pickaxe
- Hoe
- Bow
- Crossbow
- Trident
- Shield (offhand only)
- Snowball (as a ranged projectile / special attack)

Rules:
- Species are not restricted to their vanilla weapon class. For example, a Zombie or Wither Skeleton may use a Bow when its variant/loadout calls for it.
- A mob may use a main-hand weapon and an offhand Shield simultaneously.
- A Shield must be equipped in the offhand and must actually perform defensive blocking behavior; merely assigning the item is insufficient.
- Snowballs may serve as a ranged attack or as a substitute delivery method for a Frostbite-themed effect.
- Vanilla and ArcaneVault enchantments are both eligible for mob equipment.
- Enchantment levels are not constrained by vanilla maximum levels. The system must support levels above vanilla caps.
- Normally incompatible enchantments may coexist when both can meaningfully function on the same item. Examples include Protection with Projectile Protection, Multishot on a Bow, and Infinity on a Crossbow. Compatibility relaxation must not create inert or nonsensical enchantments.
- Enchantments must still suit the item and its actual combat behavior. Verify that the mob's AI and item-use path can activate the assigned enchantments; do not treat NBT/component assignment alone as proof of functionality.

### 11.7 Unlimited combination identity

The identity resolver must consider the **complete set of Traits**, not only the first or highest-priority Trait. For example, a Zombie with Swift + Brutal + Venomous must receive a distinct generated identity from a Zombie with Swift alone.

The number of possible identities is intentionally open-ended. Use deterministic naming so the same species + complete Trait set resolves consistently. The implementation may use authored combination names where defined and a compositional fallback for unlisted combinations; do not impose a hard cap on the number of supported combinations.

### 11.8 Implementation and balance constraints

- Trait behavior and equipment are defined per species + Trait combination; avoid copy-pasting one universal effect onto every mob species.
- Multiple Traits must compose without overwriting or disabling each other's behavior.
- Higher Tier may add more than one Trait; there is no fixed maximum.
- Combat power, equipment, enchantment level, loot quantity, and loot quality must scale coherently with Tier and Level.
- Keep the active spawn roster as a separate decision from the species identity catalogue.
- Validate actual AI use, shield blocking, ranged projectiles, crossbow/bow enchantments, and ArcaneVault enchantment activation in runtime tests.
- This design approval does not claim these identities, loadouts, AI behaviors, or loot weights are implemented or runtime-verified.


## 12. Approved power, rarity, loot, Karsha, and XP generation

This section records the newly owner-approved generation rules for Dungeon mobs and containers. It supersedes older conflicting assumptions in Sections 5–8 about Tier terminology, mob loot, container books, and vanilla XP drops. This is a design specification only; it does not claim implementation or runtime validation.

### 12.1 Terminology: Level Bands versus Rarity Tier

To avoid confusing the unbounded numeric progression with the six colored rarity names:

- **Mob Level** is the unbounded integer power level assigned at spawn. It has no gameplay maximum.
- **Rarity Tier** is one of Common, Uncommon, Rare, Epic, Legendary, or Mythic. It controls name color, trait count, loot quality, and gear quality.
- The old numeric Tier I, Tier II, etc. terminology in the Level progression table is replaced by **Level Band**. Level Bands are only probability/scaling intervals; they are not a second rarity label.
- Nameplate remains: `<Variant Name> | <Rarity Tier> | Level <N>`.

Level Bands are 1–9, 10–19, 20–29, 30–39, 40–49, and 50+. Mob Level continues increasing beyond Level 50; the 50+ band is a probability plateau, not a Level cap.

### 12.2 Rarity Tier probability by Mob Level

Roll one Rarity Tier when a mob is generated. Use the following weighted distribution:

| Mob Level Band | Common | Uncommon | Rare | Epic | Legendary | Mythic |
|---|---:|---:|---:|---:|---:|---:|
| 1–9 | 70% | 20% | 7% | 2% | 0.8% | 0.2% |
| 10–19 | 52% | 25% | 12% | 6% | 3% | 2% |
| 20–29 | 44% | 25% | 14% | 8% | 5% | 4% |
| 30–39 | 36% | 24% | 16% | 10% | 7% | 7% |
| 40–49 | 30% | 22% | 17% | 12% | 9% | 10% |
| 50+ | 25% | 20% | 18% | 13% | 11% | 13% |
| **Total** | **100%** |  |  |  |  |  |

The chance distribution becomes more dangerous/rewarding as Level rises, while all six Rarity Tiers remain possible at every Level. Mythic is the highest rarity label, not a Mob Level ceiling.

### 12.3 Mob Power formula

Use the mob species' vanilla base attributes as the starting point. Let:

- (L = \max(1, \text{Mob Level}))
- (r = (L-1)^{0.85})
- (q = (L-1)^{0.70})

The Level growth is deliberately sublinear: it keeps Level progression meaningful without making high-Level mobs grow exponentially.

| Attribute | Level scaling before Rarity modifier |
|---|---|
| Maximum Health | Base Health × (1 + 0.10r) |
| Attack Damage | Base Damage × (1 + 0.045r) |
| Armor | Base Armor + (0.45q) |
| Armor Toughness | Base Toughness + (0.12q) |
| Knockback Resistance | Base Resistance + (0.015q) |

Apply the Rarity modifiers below after Level scaling:

| Rarity Tier | Health × | Damage × | Added Armor | Added Toughness | Added Knockback Resistance |
|---|---:|---:|---:|---:|---:|
| Common | 1.00 | 1.00 | 0 | 0 | 0.00 |
| Uncommon | 1.10 | 1.06 | 1 | 0 | 0.05 |
| Rare | 1.23 | 1.13 | 2 | 0.5 | 0.10 |
| Epic | 1.40 | 1.22 | 4 | 1 | 0.20 |
| Legendary | 1.62 | 1.34 | 6 | 1.5 | 0.30 |
| Mythic | 1.90 | 1.48 | 8 | 2 | 0.40 |

Rarity Health/Damage multipliers apply to the already Level-scaled values. Armor, Toughness, and Knockback Resistance bonuses are additive. Final values must remain finite and within the numeric range supported by Minecraft attributes and the active entity implementation. This is an engine-safety constraint, not a gameplay Level cap.

Movement speed is not automatically increased by Level. Swift and species-specific AI determine mobility; this avoids making every high-Level enemy unnaturally fast. Other species-specific attributes may be added only when they have a clear combat purpose.

### 12.4 Trait count by Rarity Tier

Use the approved initial distribution:

| Rarity Tier | Trait assignment |
|---|---|
| Common | 50% chance of 0 Traits; 50% chance of 1 |
| Uncommon | Exactly 1 |
| Rare | 1 Trait (60%) or 2 Traits (40%) |
| Epic | 2 Traits (50%) or 3 Traits (50%) |
| Legendary | 3 Traits (50%) or 4 Traits (50%) |
| Mythic | (4 + \lfloor(L-1)/50\rfloor) Traits, limited only by the available authored Trait catalogue |

A mob must not receive the same Trait twice. The Trait framework has no hard-coded six-Trait ceiling: new authored Trait families can expand the pool, and the resolver must support every available combination. If the requested count exceeds the currently authored pool, assign every available eligible Trait rather than duplicating one.

Trait selection must be deterministic from the mob's stored Trait set after spawn. It must not reroll on chunk reload, save/load, or nameplate refresh.

### 12.5 Loot Score — 60% Rarity, 40% Level

Use one normalized score for loot-quality decisions:

- Rarity Score: Common 0.0, Uncommon 0.2, Rare 0.4, Epic 0.6, Legendary 0.8, Mythic 1.0.
- Level Score: (1 - e^{-(L-1)/25}), normalized from 0.0 toward 1.0 as Level increases.
- **Loot Score:** (0.60 \times \text{Rarity Score} + 0.40 \times \text{Level Score}).

This is a weighted quality score, not a 40% drop chance. It influences the quality distribution of generated rewards. Tier-specific quantity rules remain separate so high rarity can award more items even at a low Level.

### 12.6 Mob material drops and Karsha

Preserve the existing six-material upgrade pool and its Tier baseline weights as the material-roll foundation:

- Coal
- Copper Ingot
- Iron Ingot
- Gold Ingot
- Diamond
- Netherite Ingot

A valid Dungeon mob death performs one material roll. The Level contribution adjusts quality through the Loot Score; the material weights must always total 100%. Existing Level-within-band modifiers may be retained only if they are incorporated into this single Loot Score model rather than double-counting Level.

Add **Karsha** as a separate, additional currency drop. Its registered item ID is `arcanevault:karsha`. Karsha is not part of the six-material replacement roll and must not replace the material reward.

Karsha drop chance:

[
P_K = \min(0.60,\ 0.05 + 0.0035(L-1)^{0.75} + B_R)
]

where Rarity bonus (B_R) is:

| Rarity Tier | Karsha chance bonus |
|---|---:|
| Common | 0% |
| Uncommon | 3% |
| Rare | 6% |
| Epic | 10% |
| Legendary | 14% |
| Mythic | 18% |

On a successful Karsha roll, drop:

[
Q_K = 1 + \lfloor(L-1)/30\rfloor + B_Q
]

where quantity bonus (B_Q) is Common 0, Uncommon 0, Rare 1, Epic 1, Legendary 2, Mythic 3. Split quantities into legal ItemStacks if the result exceeds the item stack limit.

Karsha is also eligible for Dungeon container loot as a separate currency entry. Container Karsha quantity is rolled independently from mob Karsha quantity and uses the container's effective Level/Rarity reward profile. The currency drop must not be granted for mobs removed during session clearing; clearing is not a kill.

### 12.7 Experience Orb scaling

Dungeon mobs award **5× their normal vanilla XP reward at the Level 1 / Common baseline**, then scale further with Mob Level and Rarity Tier.

Use:

[
XP_{drop} = XP_{vanilla} \times 5 \times (1 + 0.035(L-1)^{0.80}) \times M_R
]

Rarity XP multiplier (M_R):

| Rarity Tier | XP multiplier |
|---|---:|
| Common | 1.00 |
| Uncommon | 1.15 |
| Rare | 1.35 |
| Epic | 1.65 |
| Legendary | 2.00 |
| Mythic | 2.50 |

Round the final XP amount to the nearest whole XP point, with a minimum of 1 XP whenever the vanilla entity would award XP. Preserve the normal XP-orb collection behavior; do not replace XP with direct player XP grants. Mobs removed during session clearing award no XP.

### 12.8 Dungeon container loot — weighted enchanted books

Dungeon containers retain enchanted books as a core reward, but book generation is redesigned. Do not simply select a random book from a flat vanilla/mod list.

**Book appearance chance**

For each eligible loot container, perform exactly one enchanted-book category roll:

[
P_B = 0.05
]

The enchanted-book category has a fixed **5% chance per eligible container**. This is one category roll, not a per-enchantment or per-book roll. A container may also receive separate general-loot and Karsha rolls; neither consumes or replaces the book roll.

**Number of enchantments on one book**

If a book is generated, roll how many distinct enchantments it contains. Let (S) be Loot Score:

| Enchantments on one book | Probability |
|---|---:|
| 1 | (78\% - 33\%S) |
| 2 | (18\% + 17\%S) |
| 3 | (3.5\% + 12.5\%S) |
| 4 or more | (0.5\% + 3.5\%S) |

All outcomes total 100%. Higher-quality containers are more likely to produce multi-enchantment books. Select distinct enchantments for a single book; do not duplicate an enchantment ID on the same book.

**Per-enchantment selection weights**

Every eligible enchantment has its own selection weight. Use these starting weight classes, then author a specific weight per enchantment:

| Enchantment pool class | Relative weight |
|---|---:|
| Common | 100 |
| Uncommon | 45 |
| Rare | 18 |
| Very Rare | 6 |
| Relic | 1 |

The class is a baseline, not a shared chance: the final selection weight is the class weight multiplied by that enchantment's authored individual weight modifier. Enchantments must be selected from a target-compatible pool so multi-enchantment books are practical to apply (for example, armor enchantments together, weapon enchantments together, or bow/crossbow enchantments together).

**Enchantment level on books**

- Roll a valid base level from the enchantment's ordinary level range, weighted toward lower levels.
- Add (\lfloor(L-1)/20\rfloor) levels from Mob/Container Level.
- Add a Rarity bonus: Common +0, Uncommon +0, Rare +1, Epic +2, Legendary +3, Mythic +4.
- Enchantment levels may exceed vanilla maximum levels. They must remain within the safe numeric representation and actual effect implementation limits; never silently wrap or overflow.
- A multi-enchantment book may contain enchantments at different levels.

**Quest-gated enchantment exclusion**

The Dungeon book pool must exclude:
- `arcanevault:oathstrike`
- `arcanevault:oathvolley`
- Every enchantment whose acquisition, completion, activation, or intended progression requires completing a quest, advancement questline, boss quest, or other explicit quest gate.

Use an explicit quest-gated exclusion registry/tag/metadata as the source of truth rather than maintaining only a fragile two-ID blacklist. If an enchantment later becomes quest-gated, it must automatically become ineligible for Dungeon container books and random Dungeon mob equipment. This exclusion does not remove those enchantments from normal gameplay or their intended quest rewards.

**Container contents**

- Preserve the existing container/room placement and container discovery logic.
- Each eligible container receives **1–3 general reward stacks** selected from equipment, food, and miscellaneous supplies. Loot Score controls equipment quality, category weights, and stack quantities.
- General reward category weights: Equipment 25–40% (increases with Loot Score), Food 30%, special Fireball 5%, and Miscellaneous supplies 25–40% (decreases with Loot Score).
- Equipment includes armor, melee weapons, bows/crossbows, and tools. Quality follows the six available tiers; individual pieces may be enchanted or unenchanted using the quest-gated-safe Dungeon enchantment pool.
- Food includes practical survival supplies such as Bread, Baked Potato, Cooked Beef, Cooked Porkchop, Golden Carrot, Apple, Cooked Chicken, and Carrot. Miscellaneous supplies include low-value materials such as Paper, Leather, Stick, String, Bone, Rotten Flesh, Spider Eye, Arrow, Feather, Flint, Coal, and Gunpowder.
- Fireball is a throwable special item. On impact it deals area damage to nearby non-owner living entities, never damages managed Dungeon mobs, and can destroy only explicitly whitelisted Brick blocks. It must not damage or destroy other Dungeon structure blocks.
- Enchanted books (fixed 5% chance) and Karsha are generated as independent reward channels; neither replaces the general loot roll.
- The same container must not be rerolled on every chunk load or player re-entry. Persist or use the existing one-time container initialization mechanism so its contents remain stable.
- Do not modify any authored Dungeon NBT template as part of this loot redesign.

### 12.9 Equipment generation and enchantment compatibility

Generate mob equipment from a species-and-role loadout profile, then scale material quality and enchantments using both Mob Level and Rarity Tier.

Allowed main-hand / ranged equipment:
- Sword, Axe, Shovel, Pickaxe, Hoe
- Bow, Crossbow, Trident
- Snowball as a special ranged projectile

A Shield is offhand-only. A mob may use a main-hand weapon and offhand Shield at the same time. Shield-bearing profiles must execute real block behavior with timing/guard logic; merely placing a Shield in the offhand is not sufficient.

Armor material progression uses the available vanilla ladder (Leather → Copper → Chainmail → Iron → Diamond → Netherite). Lower Level/Common profiles favor Leather/Chainmail; middle progression introduces Iron; higher Level/Rarity profiles increasingly use Diamond and Netherite. Do not assign top-tier equipment to every mob at once. Tool/weapon classes may be nonstandard for the species when the authored combat role supports them.

Enchantments:
- Both vanilla and ArcaneVault enchantments are eligible when their behavior can actually function on the chosen equipment and AI path.
- Enchantment Power uses the reduced initial formula `E = 8 + 3Q + 2R + 3 × I(Brutal)`, where `Q` is equipment quality index, `R` is the Rarity ordinal (Common = 0 through Mythic = 5), and `I(Brutal)` is 1 only for Brutal mobs. Container equipment uses the same formula without the Brutal bonus.
- Vanilla maximum-level restrictions are not a generation ceiling. Levels above vanilla caps are allowed when the enchantment implementation safely supports them.
- Normally incompatible enchantments may coexist if both can meaningfully function on that item. Examples: Protection + Projectile Protection on armor; Multishot on a Bow; Infinity on a Crossbow.
- Do not add inert enchantments, enchantments incompatible with the actual item-use behavior, or quest-gated enchantments.
- Bow/Crossbow users must use the corresponding projectile and reload/shoot path so applicable enchantments are genuinely triggered. Snowball profiles use an explicit projectile-effect mapping; do not assume bow/crossbow enchantments apply to snowballs.
- Equipment and enchantment generation must be deterministic after the mob's loadout is assigned and must persist through chunk unload/reload.

### 12.10 Species-specific Trait and equipment catalogue

The six core Traits remain Swift, Brutal, Resilient, Venomous, Regeneration, and Unstoppable. The same Trait has a species-specific implementation and tactical identity; never apply one generic effect blindly to all species.

Initial species + Trait identities and behavior direction:

| Species | Swift | Brutal | Resilient | Venomous | Regeneration | Unstoppable |
|---|---|---|---|---|---|---|
| Zombie | Riftstalker — rapid pursuit, light armor, sword | Oathbreaker — heavy axe, slower heavy hits | Vaultwarden — armor + offhand Shield, active blocking | Blightbound — poisoned melee weapon / Poison on hit | Hollowbound — regenerative frontliner | Unbound Juggernaut — heavy armor/axe, high knockback resistance |
| Husk | Dune Stalker — quick flank, light gear | Dune Reaver — heavy axe burst | Dune Bastion — shield-bearing defender | Sandblight — poison-like debuff via a distinct authored effect, not a copy of Zombie's exact proc | Sandwrought — regeneration with a desert-undead visual identity | Dune Colossus — heavy, difficult to interrupt |
| Skeleton | Riftshot — mobile bow user | Oathpiercer — high-impact bow/crossbow | Vault Sentinel — shield + ranged/melee guard behavior | Blight Archer — poison-inflicting arrows | Graveweaver — self-restoring ranged attacker | Unbound Marksman — maintains aim/fire under pressure |
| Stray | Froststep — evasive ranged repositioning | Hailbreaker — heavy frost projectile impact | Permafrost Guard — shield and frost-resistant defense | Rimepiercer — snowball/arrow delivery of a Frostbite-style debuff | Glacial Reclaimer — regeneration with cold-themed defense | Whiteout Stalker — relentless pursuit/aim pressure |
| Bogged | Mirestalker — fast movement through encounter space | Fenbreaker — heavy axe/melee impact | Bog Bastion — shield and armor | Mireblight — distinct toxic projectile/area pressure | Mirecaller — regeneration with area-denial support | Mire Colossus — heavy rooted/knockback-resistant fighter |
| Spider | Silkstalker — fast pounce and repositioning | Broodcrusher — heavy leap/melee burst | Carapace Warden — high armor and guarded approach | Venomspitter — ranged venom spit or venomous melee | Broodweaver — regeneration and web-zone control | Unbound Weaver — persistent pursuit and strong knockback resistance |
| Cave Spider | Deepstalker — very fast short-range ambush | Gloomfang — high-impact ambush strike | Chitin Bastion — hardened defense and guarded approach | Toximancer — stronger/longer poison delivery balanced by lower durability | Deep Broodmother — regeneration and short-range brood pressure | Unbound Skitter — difficult to interrupt, relentless close pursuit |

Wither Skeleton is an active member of the approved Dungeon spawn roster. Its six initial identities are Ashen Runner (Swift), Cinder Reaver (Brutal), Ashen Guard (Resilient), Witherbound (Venomous), Ember Reclaimer (Regeneration), and Unbound Executioner (Unstoppable). Its ranged Bow/Crossbow loadouts are allowed when explicitly authored.

Species-specific effects above are behavior directions, not a mandate to give every species identical status effects. For example, Venomous may mean Poison for a Zombie, a poison arrow for a Skeleton, a Frostbite-style projectile for a Stray, and venom spit for a Spider. Each profile must define its own damage delivery, cooldown, duration, counterplay, equipment, and AI behavior.

### 12.11 Multi-Trait composition and generated identity

- A mob with multiple Traits combines all selected Trait behaviors. No Trait may silently overwrite another Trait.
- Resolve identity from species + the complete unordered Trait set. The same set always yields the same generated name.
- Use authored names for known combinations where available; otherwise compose a deterministic name from species/trait naming fragments. Never name a multi-Trait mob using only its first Trait.
- Gear must support the full combination. If two Traits request conflicting roles (for example, a mobile archer and a shield tank), use a deterministic role-composition rule: preserve the species' primary attack mode, equip a Shield only when the profile explicitly supports blocking, and express the secondary Trait through behavior/effects rather than replacing the primary weapon.
- Do not generate baby variants.
- The Trait catalogue is extensible; do not hard-code a six-Trait maximum into data structures, serializers, name resolution, or UI.

### 12.12 Validation requirements

Before implementation is declared complete, automated and runtime tests must verify:
- Attribute formulas at Level 1, boundary Levels 9/10, 49/50/51, and very high Levels; no NaN, infinity, overflow, or invalid attribute values.
- Rarity distributions total 100% and match the configured Level Band.
- Trait counts and complete Trait combinations persist across save/load and chunk unload/reload.
- Every species + Trait profile uses the correct unique identity, equipment, behavior, and damage delivery.
- Multiple Traits compose without behavior loss or duplicated application.
- Offhand Shields actually block; ranged AI uses its correct projectile path; Snowball profiles deliver only their authored effects.
- Vanilla and ArcaneVault enchantments function on mobs, including over-vanilla levels where supported; incompatible but intentionally coexisting enchantments are tested on real items.
- Quest-gated enchantments never appear in mob gear or Dungeon container books.
- Container book appearance odds, per-enchantment weights, multi-enchantment count distribution, distinct enchantments, and level generation match the Loot Score model.
- Karsha mob/container rolls are independent of material and book rolls, use the registered `arcanevault:karsha` item, and do not occur during session clearing.
- XP follows the 5× baseline plus Level/Rarity multipliers; cleared mobs award no XP.
- Container contents are initialized once and remain stable through chunk reload/re-entry.
- No authored NBT templates, the Oathkeeper Arena, or Soul Lantern Wall layout are modified.

---

**Implementation status note:** This document is the design source of truth. Sections 1–3 and the room-generation/population foundations record existing approved behavior. Sections 4–12 record approved target behavior and design revisions. Do not claim newly specified behavior is implemented until the source, GameTests, CI, and required in-client checks confirm it.


## 13. Implementation notes — A50 reward and equipment pass

### 13.1 Material quality roll
- Material quality is driven by the single Loot Score (S), not a second independent Level/Rarity modifier.
- Container equipment quality index uses `round(5 × S)` clamped to 0–5, allowing the Netherite quality index to be reached at high Loot Scores.
- Netherite chance basis is `round(5 + 95 × S)` out of 10,000, clamped to 5–100 (0.05%–1.00%).
- Remaining material roll weights are Diamond `round(100 + 2100S)`, Gold `round(500 + 2500S)`, Iron `round(1800 + 1020S)`, Copper `round(2330 - 850S)`; Coal receives the remaining weight.
- Existing material stack quantity behavior is retained separately from material quality.

### 13.2 Physical Karsha rewards
- Karsha is an independent additional item roll after the material roll.
- Chance and quantity use the formulas in Section 12.6 and Section 12.7, respectively.
- Physical Karsha stacks are split into legal stacks of at most 64.
- The existing Karsha balance and Oathkeeper victory reward systems are not replaced.

### 13.3 Vanilla XP-orb scaling
- Dungeon mob base XP is scaled through `Mob.getBaseExperienceReward` using the dedicated `MobExperienceRewardMixin`.
- The approved 5× Level 1 Common baseline, Level exponent, and Rarity XP multiplier are applied to the vanilla base reward.
- Vanilla XP-orb spawning, splitting, pickup, and player collection remain in the normal Minecraft path; no direct XP grant is used.
- Session clearing discards mobs instead of killing them, so the death-reward path is not invoked.

### 13.4 Verified equipment behavior
- Armor material quality uses the Level Band/Rarity quality index described in Section 12.9.
- Resilient profiles equip a real offhand Shield only on supported species. Guard aligns entity, head, and body yaw toward a nearby target and must pass a real frontal damage-blocking test after the vanilla Shield use delay.
- Skeleton, Stray, and Bogged retain vanilla Bow AI. Crossbow and Trident remain unassigned until a complete firing/reload behavior exists.
- Quest-gated enchantments are excluded through `arcanevault:quest_gated`, rather than a hard-coded list of only currently known quest enchantments.

### 13.5 Validation boundary
- These implementation notes describe the A50 source changes. Build and GameTest success must be confirmed by AV-Build CI before this implementation is treated as verified.


## 14. Implementation notes — A52 container loot generation

### 14.1 Effective Level and Rarity
- Each 18×18 generation group captures the current Depth of the nearest alive, non-spectating Dungeon player when its builder is created; if no player is present, the fallback is Level 1.
- Each eligible container rolls its own Rarity using the same approved Level-Band rarity distribution used for Dungeon mobs.
- The group seed, captured effective Level, per-container rarity roll, and stored block-entity contents make the generated loot stable after the group is stamped and chunks are reloaded.

### 14.2 Enchanted-book appearance and contents
- Each eligible container independently rolls one book with `P_B = 0.18 + 0.42 × Loot Score`.
- A generated book contains 1–4 distinct enchantments using the approved four-part count distribution. The 4+ outcome currently resolves to four enchantments.
- The generator selects one target-compatible pool per book: Armor/Shield, Weapon/Tool, or Bow/Crossbow/Trident. Every selected enchantment must support at least one item in that same target pool.
- Weighted selection is without replacement. Pool class weights are Common 100, Uncommon 45, Rare 18, Very Rare 6, and Relic 1; the individual modifier is the enchantment's authored `definition().weight()`.
- The `arcanevault:quest_gated` tag is filtered before selection. The authored pool-class tags are `dungeon_loot_common`, `dungeon_loot_uncommon`, `dungeon_loot_rare`, `dungeon_loot_very_rare`, and `dungeon_loot_relic`.
- Each enchantment receives its own weighted base-level roll, then `floor((L - 1) / 20)` and the approved Rarity bonus. Levels are explicitly clamped to 255 to avoid integer overflow while remaining above ordinary vanilla caps.

### 14.3 Independent Karsha currency
- Every eligible container independently rolls the same Karsha chance and quantity formulas used by Dungeon mob drops.
- Book and Karsha rolls are separate; either, both, or neither can succeed.
- Karsha uses legal stacks of at most 64. If a container has insufficient empty slots, remaining stacks are spawned at the container position rather than silently discarded.
- Existing template-authored container items are preserved; generated entries use empty slots only. The static spawn core remains excluded from ordinary group loot generation.

### 14.4 Persistence
- The existing GroupBuilder LOOT phase writes container contents and calls `setChanged()`; the existing group stamp prevents ordinary re-entry from generating a second loot roll.
- Chunk unload/reload uses the saved block-entity contents. Session clearing/re-generation remains governed by the existing stamped-group lifecycle.


## 15. Implementation notes — A53 species-aware combat behavior

### 15.1 Brutal ranged damage
- Skeleton, Stray, and Bogged use vanilla Bow AI. Their melee Attack Damage attribute does not control arrow damage.
- A Brutal ranged profile therefore receives a guaranteed Power enchantment on its Bow, scaled by equipment quality and Rarity and capped at vanilla Power V.
- This preserves the vanilla projectile path and avoids inventing a second projectile implementation.

### 15.2 Venomous projectile ownership
- Damage-source resolution checks the causing Mob, direct Mob, and projectile owner.
- This ensures a projectile fired by a Dungeon Mob can be attributed to its Dungeon shooter before the species-specific Venomous effect is applied.
- The existing effect mapping remains species-aware: Stray slow, Wither Skeleton Wither, Cave Spider longer Poison, Spider Poison, and the remaining melee/ranged species their authored Poison effect.

### 15.3 Regeneration balance
- Zombie/Husk frontliners: 1 HP every 50 ticks.
- Spider: 0.75 HP every 45 ticks.
- Cave Spider: 0.75 HP every 60 ticks.
- Skeleton/Stray/Bogged ranged species: 0.75 HP every 60 ticks.
- Wither Skeleton: 1 HP every 60 ticks.
- Regeneration remains a server-side trait effect and does not rely on vanilla Regeneration potion behavior.

### 15.4 Validation boundary
- A53 adds GameTests for Brutal Bow Power V, species-specific regeneration profiles, and projectile-owner attribution.
- These tests do not replace in-world manual validation of actual Skeleton-family arrow combat or all eight species' AI.


## 16. Implementation notes — A54 compile correction

- A53 initially declared the same GameTest resolver twice (once as a private helper beside the production resolver and once as the package-visible GameTest bridge).
- A54 removes the duplicate private declaration. The GameTest bridge now calls the same shared resolver used by the production damage-source path.
- No gameplay formula or behavior changes from A53.


## 17. Implementation notes — A55 Venomous damage validation

- The registered AFTER_DAMAGE callback and GameTest path now share one effect-delivery function.
- The shared path resolves a Mob attacker from the causing entity, direct entity, or projectile owner.
- It rejects blocked hits and zero-damage events before checking Dungeon ownership and the Venomous Trait.
- GameTests exercise projectile-owner Poison, blocked/zero-damage suppression, Stray Slowness, Wither Skeleton Wither, and Cave Spider's longer Poison profile.


## 18. Implementation notes — A56 Venomous GameTest fixture correction

- The first A55 test victim was a Zombie, which is immune to Poison; the effect-delivery code was being tested against an invalid target.
- A56 uses a mock ServerPlayer as the shared victim and clears each prior effect between species assertions.
- This changes only the test fixture and does not alter the production combat behavior.


## 19. Implementation notes — A57 deterministic XP GameTest fixture

- The actual XP mixin comparison now uses two vanilla Skeletons instead of Zombies.
- Zombie base XP is randomized in the tested kill-reward path, so comparing two independent Zombie instances could produce a false failure even when the mixin correctly multiplies the Dungeon mob's own base XP.
- Skeleton provides a deterministic same-species comparison for the 5× Level 1 Common check. Production XP behavior is unchanged.


## 20. Implementation notes — A58 direct base-XP hook assertion

- The XP integration GameTest now compares `getBaseExperienceReward(ServerLevel)` directly, which is the exact method intercepted by the Mixin.
- The prior `getExperienceReward(level, killer)` comparison included player-kill reward behavior and could be affected by independent reward randomness.
- The assertion reports vanilla base XP, Dungeon base XP, expected formula output, and Dungeon tag state on failure.
- Production XP code is unchanged.


## 21. Implementation notes — A59 protected base-XP observation

- A59 adds `MobExperienceRewardAccessor`, a Mixin Invoker for the protected base-XP method.
- The integration test now observes one Skeleton's base reward before and after applying the Dungeon tags, avoiding comparisons between separate random XP rolls.
- The Invoker is used only by GameTests; production XP scaling still runs through `MobExperienceRewardMixin`.


## 22. Implementation notes — A60 same-call XP base capture

- The XP Mixin now captures the raw vanilla base reward only while a GameTest explicitly enables the capture flag.
- The test invokes the protected base method once through the Invoker, then compares the returned scaled value against the raw base captured from that exact invocation.
- This removes cross-call randomness from the assertion. The capture flag is reset immediately after the call and has no gameplay effect.


## 23. Implementation notes — A61 vanilla ranged AI integration test

- Add an asynchronous GameTest that gives a progressed Dungeon Skeleton its normal Bow loadout, assigns a live target, clears the firing lane, and allows 80 server ticks for vanilla ranged AI.
- The test requires an actual Arrow projectile whose owner is the Dungeon Skeleton. Merely equipping a Bow is no longer considered sufficient ranged-AI verification.
- Skeleton-family ranged roles continue to use vanilla Bow AI; no custom projectile or reload path is introduced.


## 24. Implementation notes — A62 Minecraft 26.3 AbstractArrow package correction

- The ranged-AI GameTest now references `net.minecraft.world.entity.projectile.arrow.AbstractArrow`, matching the actual 26.3 mapped package used by the existing ArcaneVault arrow accessor.
- No production code or behavior changes.


## 25. Implementation notes — A63 stable ranged-AI target fixture

- The ranged-AI GameTest now uses a stationary Iron Golem as the Skeleton's target rather than a mock player.
- This avoids target-validity differences in the mock player fixture while exercising the same vanilla Skeleton Bow attack goal.
- The test still requires a real Arrow projectile owned by the Dungeon Skeleton.


## 26. Implementation notes — A64 activate mob AI in ranged GameTest

- Add a nearby mock ServerPlayer as a ticking activator while retaining the Iron Golem as the Skeleton's actual target.
- This ensures the server's normal nearby-player entity activation rules do not leave the Skeleton AI dormant during the asynchronous firing test.
- The assertion still requires a real owned Arrow after the vanilla ranged attack window.


## 27. Implementation notes — A65 deterministic vanilla ranged attack path test

- The ranged GameTest now invokes the same vanilla `RangedAttackMob.performRangedAttack` callback used by Skeleton-family Bow AI.
- It asserts the mob retains its Bow and the vanilla callback creates a real Arrow owned by that Dungeon Skeleton.
- The test no longer relies on asynchronous mob target scheduling or simulation-distance activation, which proved nondeterministic in the isolated GameTest environment.
- This validates the actual projectile creation/ownership path; vanilla Skeleton AI goals remain unchanged.


## 28. Implementation notes — A66 personal kill-earned Depth Points

- A credited player kill of a managed UnboundDungeon mob awards personal Depth Points in addition to the existing horizontal-exploration source.
- Reward formula: Rarity base (Common 1, Uncommon 2, Rare 3, Epic 5, Legendary 8, Mythic 12) + one point per ten Mob Levels (integer division) + one point per assigned Trait.
- Examples: Common Level 10 with no Traits = 2; Rare Level 20 with two Traits = 7; Epic Level 30 with three Traits = 11; Mythic Level 50 with four Traits = 21.
- The award is applied to the killer's own persisted Depth progress and the existing Depth curve. Other players' progress and travel remainder remain unchanged.
- Only a managed Dungeon mob death with a player or player-owned projectile as the direct credited killer can award points. Mob removal during session clearing does not run the death reward path; a per-mob claim tag prevents duplicate awards.
- GameTest verifies the four formula examples, independent player progress, Depth 1 → Depth 2 at five points, and preservation of traveled-block remainder.
- Build #1514 passed release and test-100; GameTest #1360 passed release and test-100 after retrying one unrelated nondeterministic Fortune Gravel assertion. Each profile completed 322 GameTests. CI: https://github.com/Usuup/AV-Build/actions/runs/52091076700 and https://github.com/Usuup/AV-Build/actions/runs/52091076771.


## 29. Implementation notes — A67 Dungeon mob friendly-fire protection

- Damage is denied before armor and other mitigation when both the victim and resolved attacker are managed UnboundDungeon mobs.
- Attacker resolution covers direct Mob attacks, direct entities, and projectile owners; this also covers ranged projectile hits whose owner is a Dungeon mob.
- Managed Dungeon mobs clear another managed Dungeon mob from their target each server tick. Valid non-Dungeon targets remain available.
- The protection is deliberately scoped to managed Dungeon mobs; it does not make Dungeon mobs immune to player or non-Dungeon damage, and it does not prevent them from damaging valid non-Dungeon targets.
- GameTest covers direct mob-to-mob damage classification, projectile-owner classification, non-Dungeon attacker/victim exceptions, and target clearing while preserving a valid target.
- Build #1519 passed release and test-100. GameTest #1365 passed release and test-100 with 323 tests per profile.


## 30. Implementation notes — A68 Copper gear tier and random armor trims

- Copper armor is included as a real intermediate quality tier between Leather and Chainmail; the six armor tiers are Leather, Copper, Chainmail, Iron, Diamond, and Netherite.
- Copper Sword and Copper Axe are included between Stone and Iron weapon quality.
- Equipment quality can reach the sixth tier using the existing Mob Level band and Rarity contributions; trait adjustments still apply within the six-tier range.
- Each generated armor piece has a 45% chance to receive a random ArmorTrim using a material and pattern selected from the active vanilla trim registries. Invalid/empty registries safely skip the cosmetic trim.
- Armor trims are cosmetic only and do not modify mob attributes or combat stats.
- GameTest verifies Copper armor/tool mapping, valid registry-backed trim components, and unchanged `ItemAttributeModifiers` after trimming. The fixture uses a local fixed-seed RNG and does not spawn an extra entity or consume shared world RNG.
- Smart Mine Selector's Fortune test now verifies the queued job preserves the exact Fortune III tool and that the vanilla Gravel/Flint loot table produces a valid drop for the trigger and all 48 connected blocks. It no longer assumes a random minimum Flint count.
- The trim GameTest uses a local fixed-seed RandomSource so it cannot perturb shared ServerLevel RNG used by room-generation tests.
- Build #1526 passed release and test-100. GameTest #1372 passed release and test-100 with 324 tests per profile.


## 31. Implementation notes — A69 randomized melee/ranged loadouts and combat AI

- All eight approved Dungeon species can receive melee or ranged weapons: Zombie, Husk, Skeleton, Stray, Bogged, Spider, Cave Spider, and Wither Skeleton.
- Ranged loadout chance is weighted by rarity and equipment quality: base 25%, +2.5 percentage points per rarity ordinal, +1 percentage point per quality tier, capped at 42%. Within ranged loadouts, Bow is selected 70% and Crossbow 30%.
- Melee loadouts use the current quality-tier Sword/Axe pool; Axe has a 20% baseline chance, while Brutal/Unstoppable traits select Axe.
- Skeleton-family Bow users retain the vanilla `RangedAttackMob`/Bow attack path. Brutal Skeleton-family ranged profiles remain Bow-based and keep their authored Power V behavior.
- Non-Skeleton Bow users and every Crossbow user receive `DungeonRangedAttackGoal`. The goal approaches targets beyond 15 blocks, maintains a ranged band, charges Bow for 20 ticks or uses vanilla Crossbow charge duration, and applies 20-tick Bow / 40-tick Crossbow post-shot cooldowns.
- Bow arrows and Crossbow projectiles are created through vanilla projectile helpers/items. Crossbow uses the vanilla charged-projectile component and consumes its charge on firing. Mobs do not require player inventory ammunition.
- Friendly-fire protection from A67 applies to all owned projectiles.
- GameTest verifies all eight species accept Bow/Crossbow loadouts, weighted selection produces Bow/Crossbow/melee options, real projectiles are owned by non-Skeleton mobs, Crossbow charge is consumed, and Skeleton-family Bow behavior remains vanilla.
- Build #1531 passed release and test-100. GameTest #1377 passed release and test-100; release completed 325 tests.


## 32. Implementation notes — A70 Karsha stack expansion and persistence

- Karsha declares a maximum stack size of 256; its display name remains gold and is not bold.
- Loot-container Karsha stack splitting uses the declared 256 maximum instead of a hard-coded vanilla 64.
- Slot insertion and generic Container stack-size queries recognize Karsha's item-specific maximum, allowing transfers and merges above the vanilla slot cap.
- Minecraft 26.3's ItemStack disk codec normally restricts the serialized count field to 1–99. A targeted ItemStack codec mixin widens that field to the Karsha maximum (256); other items remain constrained by their own item stack size and strict validation.
- Persistence is verified through the real ItemStack codec round trip and player-inventory save path, not only by inspecting the in-memory count.
- GameTest verifies a 192-count Karsha stack, insertion into a container, splitting and merging without count loss, player inventory insertion, and codec serialization/deserialization.
- Build #1563 passed release and test-100. GameTest #1409 passed release and test-100; 326 tests completed in each profile.


## 33. Implementation notes — A71 diverse Riftvault loot and safe Fireball

- Eligible containers now receive 1–3 additional general reward stacks, independent of enchanted-book and Karsha rolls.
- General loot categories use Loot Score-weighted chances: Equipment 25–40%, Food 30%, Fireball 5%, Miscellaneous supplies 25–40%. Equipment share rises with Loot Score; miscellaneous share falls.
- Equipment pools include armor, swords, axes, bows, crossbows, pickaxes, shovels, and hoes. Armor uses Leather, Copper, Chainmail, Iron, Diamond, and Netherite; tools use the supported vanilla/Copper quality mapping. Equipment may remain unenchanted or receive a random eligible enchantment; quest-gated enchantments are excluded.
- Food and miscellaneous stack quantities scale modestly with Loot Score. Fireball uses a vanilla Fire Charge visual and has a stack limit of 8.
- Enchanted Book appearance is a single fixed 5% category chance per eligible container, not a per-book/per-enchantment chance. Karsha remains an independent roll.
- Fireball deals up to 10 damage in a 3.5-block radius with falloff and 2 seconds of ignition. It never damages managed Dungeon mobs or its owner. Its block whitelist is deliberately limited to ordinary Brick blocks within a 2-block impact radius; stone and other structures remain intact.
- GameTest verifies diverse category coverage, Fireball availability, hostile area damage, Dungeon-mob immunity, Brick-only block destruction, and the fixed 5% book channel.
- Build #1582 passed release and test-100. GameTest #1428 passed release and test-100; 327 tests completed in each profile.

## 34. Implementation notes — A75 Dungeon balance and equipment limits

- Reduce the Level 1–9 Rarity distribution to Common 70%, Uncommon 20%, Rare 7%, Epic 2%, Legendary 0.8%, Mythic 0.2%; later Level Bands remain unchanged.
- Reduce local 3×3 room population cap from 15 to 7: main room 3, each cardinal room 1, diagonal rooms 0. The shared Mob Cap follows the implementation formula `min(100, 30 + 2 × (highest active Depth − 1))`; this section and Section 4.1 supersede the obsolete player-count formula.
- Reduce mob/container equipment Enchantment Power from `8 + 5Q + 4R + 5 × I(Brutal)` to `8 + 3Q + 2R + 3 × I(Brutal)`.
- Cap generated Mob Level at 50. Trait selection uses progressive relative weights by Depth while preserving the Rarity-based number of Traits.
- Fix container quality rounding so high Loot Scores can reach quality index 5 and generate Netherite equipment.
- Add a full carried-inventory and equipped-slot audit during the 30-second entry Checking phase and throughout the Dungeon run. Apply Depth-based material/enchantment effectiveness limits without deleting, damaging, or permanently rewriting player items.
- Keep the 10-second Darkness pulse and 5-second refresh interval; do not replace it with Blindness. Keep green fog unchanged.
- Verification: both AV-Build Build profiles and both release/test-100 GameTest profiles must pass before treating A75 as stable.


## 35. Implementation notes — A80 Recovery Chest

- A80 adds a vanilla six-row chest menu backed by a dedicated DungeonRecoverySavedData store; the physical access block lives only inside the permanent spawn core.
- Player.dropEquipment(ServerLevel) is intercepted at the committed death-drop stage, after vanilla's totem protection decision. Only survival players dying in the Dungeon are captured; keepInventory, Creative, and Spectator semantics remain vanilla.
- Recovery storage is keyed by player UUID, appends repeated deaths, and retains overflow beyond the 54 visible slots. A full inventory cannot consume or delete a stack that did not fit.
- GameTests cover a real Dungeon death, equipment/offhand capture, no loose death drops, personal isolation, overflow, full-inventory transfer, and reset persistence.

## 36. Implementation notes — A82: 20 additional room templates

- Added 16 new 9×9×9 small-room templates: Crypt, Forge, Library, Archive, Alchemy, Armory, Greenhouse, Mushroom, Crystal, Fountain, Prison, Watch, Mine, Redstone, Shrine, and Workshop.
- Added 4 new 18×9×18 large-room templates: Grand Hall, Barracks, Library Hall, and Ritual Chamber.
- All 20 templates use authored three-wide, three-high cardinal openings. Large rooms provide two aligned openings per side to connect to the surrounding 9×9 grid.
- Each template includes its own room shell, floor/ceiling palette, themed interior features, and intentionally placed chest/barrel loot containers. The generator continues to populate those containers through its existing loot pass.
- All 16 original templates remain byte-for-byte unchanged. The new templates are registered in the weighted pools at weight zero so the existing room distribution remains unchanged in A82. The dedicated spawn-weight task will assign their approved selection weights.
- The existing GameTest `dungeonRoomTemplatesArePresentWithTheirAuthoredDimensions` now checks all 36 resources load with exact footprints; it also verifies the 20 new pool entries remain at zero weight.
- A82 does not change the 9×9 grid, 18×18 group footprint, 8% Large Room chance, room population limits, spawn caps, or mob roster. The later vertical-room task remains responsible for 27-block room support.

## 38. Implementation notes — A86 Checking and loaded-room generation audit

- Checking remains a 600-tick minimum and continues to hold the player in the 3×3 spawn area.
- The generation queue now includes players who are still Checking. This lets stale room groups in already-loaded chunks be cleared and rebuilt before entry is released.
- The 24-block safe-zone rule remains active while generation runs, so mobs cannot enter the initial spawn area or approach the checking player.
- The final readiness check blocks on an active reset, reset lock, active builder, or any pending group that is both in the player's 20-chunk radius and has its complete footprint already loaded.
- Unloaded groups are deliberately not force-loaded and do not hold entry indefinitely; their stale stamps trigger normal lazy rebuild when the relevant chunks load.
- Room generation remains staged and tick-budgeted. Checking only waits for work that can make progress without forcing chunks.

## 39. Implementation notes — A87 reset clearing verification

- The reset counter is a completed-target-chunk counter, not a work-started counter.
- A target chunk is counted only after every saved room slice in that chunk has been cleared and incrementally verified as air, then all non-player entities in the full vertical chunk column are absent.
- Entity cleanup includes mobs, dropped items, projectiles, XP entities, and other non-player entities above or below the authored room height.
- Container contents are cleared before their block entities are removed; the permanent spawn core is still excluded from room-block clearing.
- Unloaded target chunks are requested one at a time and never increment progress or retire their cell stamps until the chunk is loaded and its verification pass completes.
- The 4096-position per-tick budget remains unchanged to avoid reset-time frame spikes.

## 40. Implementation notes — A88 Dungeon fog and ambient light

- Dungeon fog remains dark green (RGB 0.035, 0.105, 0.065) and is exclusive to arcanevault:dungeon.
- Environmental fog begins at 5 blocks; environmental, render-distance, sky, and cloud fog end at 80 blocks.
- Dimension ambient_light is set to 0.02 to deepen the base darkness without replacing normal block-light contrast.
- Darkness uses a 10-second pulse refreshed every 5 seconds while inside the Dungeon; no Blindness effect is applied.
- GameTests inspect the actual registered Dungeon DimensionType ambient light and the shared fog constants so the dimension resource and client rendering profile remain aligned.


## 41. Next update backlog — UnboundDungeon (approved tasks, not yet implemented)

**Baseline:** A88 on `develop/3.0.0`. This section records the user's approved next-update requests. It is a task list, not evidence that any item below has already been implemented. Keep the work on `develop/3.0.0`; do not modify `stable/2.9.0`.

### 41.1 Entry Checking — fixed 30-second release (implemented A90)

- Keep the entry Checking countdown at exactly 600 ticks (30 seconds).
- The player may move freely inside the protected 3×3 arrival area during the countdown.
- At the end of 30 seconds, remove the temporary barrier and release the player unconditionally. Do not extend the timer because a room check, generation job, or background validation is still running.
- Continue eligible validation and room-generation work in the background after release. Never re-lock the player.
- The previous Dungeon session is already cleared during the last-player leave/exit lifecycle. Do not run a second destructive reset at entry, and do not clear or replace rooms that have already been spawned. Background work must not erase existing room structures, containers/loot, explored areas, or live Dungeon mobs.


- **Implementation status (A90):** release occurs on the exact 600th tick without waiting for room readiness; player movement is bounded to the 3×3 arrival footprint; background generation continues; the entry path no longer performs a destructive spawn-area/container audit.

### 41.2 Restore the user's Dungeon room NBT set

- Use the user's original/authored 16 Dungeon room NBT templates as the only room-template set for the next update. Preserve these files byte-for-byte:
  - Small rooms: `normal_room.nbt`, `arch_room.nbt`, `house_room.nbt`, `pillar_room.nbt`, `tree_room.nbt`, `well_room.nbt`, `supply_room1.nbt`, `supply_room2.nbt`, `supply_room3.nbt`, `ladder_room1.nbt`, `ladder_room2.nbt`, `ladder_room3.nbt`, and `ladder_room4.nbt`.
  - Large rooms: `execution_room.nbt`, `meeting_room.nbt`, and `market_room.nbt`.
- Remove the 20 assistant-created room templates introduced in A82: `crypt_room`, `forge_room`, `library_room`, `archive_room`, `alchemy_room`, `armory_room`, `greenhouse_room`, `mushroom_room`, `crystal_room`, `fountain_room`, `prison_room`, `watch_room`, `mine_room`, `redstone_room`, `shrine_room`, `workshop_room`, `grand_hall_room`, `barracks_room`, `library_hall_room`, and `ritual_chamber_room`.
- Also remove the assistant-created `vertical_watchtower.nbt` room template and its registration/reference.
- Remove every associated pool entry, registry/resource reference, generated-template fixture, and test expectation for removed templates. Rebuild the room pools and tests around the user's original 16 templates only.
- Do not touch `oathkeeper_arena.nbt`, `sanctuary.nbt`, or the Soul Lantern layout. In particular, `oathkeeper_arena.nbt` is unrelated to Dungeon room templates and must remain unchanged.

### 41.3 Safe Spawn mob handling (implemented A91)

- Every mob created by the Dungeon spawn system must receive the managed-Dungeon tracking tag, regardless of its final position.
- If a newly spawned Dungeon mob appears inside the protected Safe Spawn area, teleport it to a valid spawn position outside that area and retain its tracking tag.
- Mobs already spawned outside the Safe Spawn boundary must also be tagged/tracked as Dungeon mobs; tagging must not depend on whether teleportation was needed.
- Do not discard a Dungeon mob merely because a player approaches or enters the Safe Spawn area. Safe Spawn protection is position-based mob relocation, not proximity-based mob deletion.
- Preserve normal room boundaries, safe footing, collision checks, loaded-chunk rules, and player separation when choosing the relocation destination.

- **Implementation status (A91):** managed mobs inside the spawn/player safety radius are relocated into valid loaded rooms; their tracking tag and entity identity are retained. The safety audit no longer deletes items or clears containers.

### 41.4 Dungeon mob distance cleanup (implemented A92)

- Remove managed hostile Dungeon mobs when they are more than 100 blocks from every living, active player in the same Dungeon instance.
- In multiplayer, measure against all active Dungeon players: a mob remains while at least one active player is within 100 blocks.
- Apply this only to managed Dungeon mobs. Do not change vanilla despawn behavior for unrelated entities or mobs outside the Dungeon.

- **Implementation status (A92):** managed hostile Dungeon mobs are removed only when they are strictly more than 100 blocks from every living active player in the same Dungeon instance; the nearest player is evaluated across the full active-player list.

### 41.5 Mob multiplexing (implemented A93)

- When a Dungeon mob is generated, independently roll 0–2 additional copies of that mob.
- Each copy must receive independently generated combat stats/loadout data rather than being a byte-for-byte stat clone. Keep the same valid species/managed-Dungeon identity and generate its own Level, Tier/Rarity, Traits, attributes, and equipment using the approved Dungeon scaling rules.
- Count every copy against the shared Dungeon Mob Cap, local room population cap, and per-tick spawn budget. If capacity or valid safe positions are unavailable, create fewer copies or skip them; never exceed a cap.
- Copies must not recursively create further copies. A copy's death/reward must follow the normal managed-mob rules and must not duplicate a single mob's reward claim.

- **Implementation status (A93):** every base spawn independently rolls zero to two additional same-species copies. Each copy receives its own progression/equipment generation and reward-claim tag; all copies consume the same global, local-room, and per-tick budgets.

### 41.6 Faster exit cleanup (implemented A94)

- Reduce the time players wait for Dungeon exit/session cleanup by optimizing the existing staged cleanup path.
- Retain bounded per-tick work, loaded-chunk-only processing, complete entity/container cleanup, and final verification. Do not obtain a faster exit by skipping cleanup checks, force-loading large areas, or returning the player before the safe transition is complete.
- Preserve the permanent arrival room and the existing leave/return safety boundary.

- **Implementation status (A94):** cleanup uses an 8,192-block-position and 128-entity per-tick budget, processes naturally loaded chunks only, defers unloaded cells without force-loading, verifies cleared blocks/entities, and preserves stale stamps for lazy regeneration.

### 41.7 Boss Bar and Dungeon HUD (implemented A95)

**Final user-approved layout decision (supersedes any earlier Boss Bar/HUD layout suggestion):**

- Use a **Minimalist** visual design for the UnboundDungeon HUD.
- Remove the UnboundDungeon progression Boss Bar entirely. Do not retain a compact/secondary Dungeon Boss Bar.
- Move **all information previously shown by the Dungeon Boss Bar**, together with the relevant Dungeon status/progression information, into one dedicated HUD.
- Anchor the HUD at the **top-left** of the screen.
- Keep the layout compact and minimalist: clear labels, readable values, restrained visual decoration, and no unnecessary duplicate information.
- Keep each player's personal Depth and progression authoritative and independent in multiplayer. The HUD must display the viewing player's own values, not another player's or a shared substitute.
- This is an approved next-update design task only; it does not claim that the HUD or Boss Bar removal has already been implemented.

- **Implementation status (A95):** the progression Boss Bar has been removed. One minimalist top-left HUD displays each player's own Depth, Depth Points, Exploration Distance, and Checking/Cleanup/Exploring status.

### 41.8 Quick Dungeon Depth command (implemented A96)

- Add an administrative/testing command that can quickly increase a player's personal Dungeon Depth for progression and balance testing.
- The command must use the same server-side Depth/progression update path as normal progression, validate permission, and refresh the affected player's displayed progress.
- Keep the command scoped to the Dungeon system; do not change another player's Depth or the shared Mob Cap directly.

- **Implementation status (A96):** operators can add a bounded positive amount to a selected online player's personal Depth with `/arcanevault dungeon depth add <player> <amount>`. The target must be alive and currently inside UnboundDungeon; the normal server-side progression path refreshes that player's HUD.

### 41.9 Recovery Chest placement and label (partially implemented A97)

- Reposition/orient the Recovery Chest in the permanent spawn area so its usable front faces the open player-access area, **not a wall**.
- Keep the chest reachable and directly interactable: leave enough clear standing/interacting space in front of it, and do not obstruct its lid or access with nearby blocks, barriers, or decorative elements.
- Add a clearly readable in-world label reading exactly **"Recovery Chest"** directly above the chest. The label must be visible from the approach side and must not block chest interaction.
- Keep the existing private-per-player recovery storage, access behavior, and persistence unchanged. This is a presentation/placement improvement, not a replacement of the Recovery Chest system.
- Apply the placement and label safely without overwriting authored spawn-room NBT blocks or disturbing the protected permanent spawn core.
- Add an **Ender Chest** in the same permanent spawn-area utility section, using a separate authored NBT supplied by the user. Place/orient it so its usable front faces a different direction from the Recovery Chest, with clear access and no obstruction. Do not invent or generate a substitute Ender Chest NBT; wait for the user-authored template and preserve it byte-for-byte.

- **Implementation status (A97, partial):** the Recovery Chest faces a clear side toward the open spawn area, has standing/head clearance, and displays one non-blocking floating label above it. Ender Chest NBT remains pending until the user supplies their authored structure; no substitute NBT is generated.

### 41.10 Complete room-dimension directory matrix

- Prepare the complete room-size directory matrix for all ordered dimension combinations where width (X), height (Y), and depth (Z) are independently selected from **9, 18, 27, 36, 45, 54, 63, 72, 81, or 90 blocks**.
- Use the existing dimension naming convention `<X>x<Y>x<Z>` under `src/main/resources/data/arcanevault/structure/dungeon/`.
- This produces **1,000 distinct dimension directories** (10 choices for each of the three axes). Do not collapse the matrix to cubic dimensions or omit permutations such as `9x18x27` versus `27x18x9`.
- Keep the existing 16 authored room NBT templates in their verified matching dimensions. The directory matrix is a capacity/layout scaffold; do not resize, duplicate, synthesize, or move authored NBT files merely to populate every size.
- New size directories may contain a harmless placeholder (for example `.gitkeep`) so Git tracks them. Do not add fake/empty `.nbt` files or register a size as a usable room template until a valid authored structure exists.
- Validate that the generated directory set contains exactly 1,000 unique names, every axis is a multiple of 9 in the inclusive range 9–90, and all ordered combinations are present exactly once.

### Acceptance and verification

- Add/update GameTests for the exact 600-tick unconditional release, continued background work without re-locking, and protection of already-generated room contents.
- Verify the original 16 NBT resources remain byte-for-byte unchanged and no removed assistant-created template is registered, loaded, or referenced.
- Test Safe Spawn relocation/tagging for both inside-zone and already-outside-zone spawns, including the case where a player approaches the zone.
- Test the 100-block multiplayer rule against nearest/all active players.
- Test 0–2 independent mob copies while asserting global/local/per-tick caps and single reward credit.
- Measure exit cleanup duration before and after optimization while retaining all cleanup invariants.
- Verify concise Boss Bar/HUD layout at supported GUI scales and verify the Depth command's permission and personal progression behavior.
- Verify the Recovery Chest faces the open access area, remains unobstructed/interactable, and displays the exact `Recovery Chest` label above it without replacing authored spawn-room blocks.
- Verify the user-authored Ender Chest NBT is preserved byte-for-byte, placed in the same utility area, faces a different direction from the Recovery Chest, and remains unobstructed/interactable.
- Verify the room-dimension scaffold contains exactly 1,000 ordered X×Y×Z combinations from 9 to 90 in steps of 9, without placeholder NBT templates or changes to authored room files.
- Run the repository's required AV-Build release and test-100 Build/GameTest workflows. Report automated results separately from manual in-game visual and multiplayer verification.


## 42. Implementation notes — A90 fixed Checking release

- Checking now has a single 600-tick deadline. Room readiness, active builders, pending generation, and background validation cannot extend the countdown.
- During the countdown, the player may move anywhere inside the protected 3×3 arrival footprint; only movement outside that footprint is returned to the center.
- The 600th tick releases the player unconditionally, starts personal exploration/equipment reporting, and queues normal room work. The generation queue continues independently and never re-locks the player.
- Removed the entry-time spawn audit from the release path. Checking no longer discards mobs/items or clears existing containers/loot, and it does not perform a second destructive reset.
- GameTests cover the exact 599/600-tick boundary, active background builder independence, spawn-container preservation, and movement inside/outside the 3×3 area.


## 43. Implementation notes — A91 Safe Spawn mob relocation

- Managed mobs inside the permanent spawn radius or a living Dungeon player's 24-block safety radius are moved to a valid loaded room position. Relocation respects the existing radius-four eligible-room pattern, current session stamps, local room capacity, safe footing, collision space, and player separation.
- The managed-Dungeon tag, persistence, and tracking registry remain attached to the original entity. If no eligible loaded destination exists, the mob is retained and the next server tick retries; it is never discarded solely because a player approaches.
- The initial spawn audit no longer discards mobs or dropped items and no longer clears containers/loot. It only relocates managed mobs and reports whether the spawn-safe radius is clear.
- GameTests cover player/spawn-zone relocation, preserved tracking identity, and container/loot preservation.


## 44. Implementation notes — A92 100-block Dungeon mob cleanup

- Every tracked managed Dungeon mob is checked against all living active players in the same Dungeon instance before the 64-block AI-maintenance relevance filter.
- A mob remains if any active player is at most 100 blocks away. It is discarded and removed from the tracking registry only when it is strictly more than 100 blocks from every active player; an empty active-player list is treated as no remaining audience and permits cleanup.
- The distance comparison uses squared distance and does not require loading additional chunks or scanning unrelated vanilla entities.
- GameTest covers nearest-player selection, the 100-block boundary, discard, and untracking.


## 45. Implementation notes — A93 Dungeon mob multiplexing

- Each base mob spawn independently rolls 0–2 additional copies of the same species. Every copy runs the normal progression generation path separately, producing its own Level, rarity/tier, traits, attributes, and equipment.
- Copies use the same eligible loaded-room candidate list and are placed only where the existing per-room cap has capacity. Each copy consumes one slot from the existing per-tick spawn budget and global dynamic mob cap.
- Every copy receives its own managed-Dungeon tag and unique entity UUID. The depth reward claim is entity-local and idempotent, so claiming one copy's reward cannot claim another copy's reward.
- GameTest forces a two-copy case to verify three unique managed entities, independent progression metadata, room/tick/global caps, and per-entity reward isolation.


## 46. Implementation notes — A94 bounded loaded-chunk exit cleanup

- Raised the bounded block-position budget to 8,192 per tick and added a separate 128-entity discard budget per tick. Entity removal is incremental; the chunk cannot advance until the full column contains no non-player entities.
- Removed chunk forcing. Reset processes only chunks already naturally loaded; unloaded chunk tasks are deferred, their cells retain stale session stamps, and they are cleared/rebuilt lazily on a future natural chunk load.
- For every loaded task, cleanup clears container contents, clears blocks, re-scans every target position, removes all non-player entities in the full chunk column, and performs a final entity-presence check before counting the chunk complete.
- A cell stamp is removed only after every chunk task covering that cell has completed. Partially/unloaded cells remain stale and cannot be mistaken for current-session rooms.
- The permanent 3×3 arrival core and barrier/return transition remain protected. The player is returned only after all loaded cleanup tasks finish their final verification.


## 47. Implementation notes — A95 unified minimalist Dungeon HUD

- Removed the progression Boss Bar entirely; no secondary Dungeon Boss Bar remains.
- One server-authoritative per-player HUD payload drives a compact top-left client HUD for Checking countdown, Exploring progression, and exit Cleanup progress.
- The HUD preserves Depth, Depth Points to Next Depth, and Exploration Distance while adding Dungeon status. Values remain UUID-backed and isolated in multiplayer.
- Leaving the Dungeon hides the HUD; disconnect clears its client state. Checking and reset update the same HUD rather than a separate overlay.
- GameTests verify labels, no Boss Bar creation, and independent player HUD values.


## 48. Implementation notes — A96 administrative Depth command

- Added `/arcanevault dungeon depth add <player> <amount>`, restricted to Game Master/operator permission level.
- The amount is bounded to 1–1,000,000. The target must be alive and currently in UnboundDungeon; off-Dungeon targets are rejected.
- The command calls the existing per-player additive Depth progression method, which persists the value and refreshes only the target player's HUD. It does not alter another player's data or the shared Mob Cap.
- GameTest validates the command tree, argument path, maximum input, and persisted additive progression.


## 49. Implementation notes — A97 Recovery Chest presentation

- Recovery Chest placement calculates a cardinal facing toward the center/open player-access area, checks front standing/head space, and applies the same facing on initial placement and repair.
- A single tagged vanilla Text Display entity shows “Recovery Chest” above the block. It is non-blocking, centered, invulnerable, and deduplicated when the chest is re-ensured.
- The label does not occupy the block above the chest, so lid clearance remains open. Existing per-player recovery storage and saved chest position are unchanged.
- Ender Chest integration is deliberately not generated or substituted; its authored NBT is still awaited from the user.
- GameTest verifies facing, front/head clearance, single label presence, and retained recovery-chest identity.


## 50. A100 — Endless time scaling, repeatable Traits, and Dungeon mob nameplates

- Each player's run begins after Checking completes. Difficulty Stage 1 lasts the first ten minutes; every completed ten-minute interval advances one stage and adds two encounter levels to newly spawned mobs. The bonus is added to that player's current Depth and is isolated per player.
- Existing kill-based Depth progression remains intact. Time progression does not award Depth Points and does not reintroduce distance-based progression.
- Mob level is no longer clamped at 50. Numeric storage remains a signed integer and Minecraft attributes remain bounded to avoid non-finite/invalid game attributes. Rarity probabilities use the final endgame weight row after the last authored rarity band.
- Mythic Trait count increases by one per 50 mob levels. Trait selection is with replacement; duplicate instances are persisted as counts rather than duplicate scoreboard tags. Repeated stacks scale stats/effects with diminishing returns where appropriate, and are included in kill rewards and the visible variant name/tooltip.
- Mob nameplates are drawn by a client-side renderer in the same style as the Named Loot / Ground Item Clumps labels: camera-facing, full-bright, translucent background, 64-block range, and OUTLINE raycast. A wall between the viewer's eyes and mob center hides the label; clear line of sight shows it. Vanilla custom-name rendering is disabled to avoid duplicate labels.


## 51. 3.1.0-A2 — Open room field, template migration, and NBT conventions

This section is authoritative for A2 and supersedes the older room-weight table in Section 1 and any earlier filename/atmosphere notes that conflict with it.

### 51.1 Open room distribution

- UnboundDungeon is no longer designed as a continuously enclosed corridor dungeon. Use a more open field of land, building, and tree structures.
- Small-room category weights are land 40, building 58, and tree 5; they are normalized across the 98% small-room share. Expected overall category shares are approximately land 38%, building 55%, and tree 5%.
- Large 18×9×18 groups remain available at a reduced 2% combined chance (area 1%, building 1%).
- Tree is a first-class category, not decoration. Keep building common while allowing land and tree structures to appear more frequently than before.

### 51.2 NBT filename convention and The Stranger assets

- Every UnboundDungeon NBT filename follows numxnumxnum_type_nameNumber.nbt; the three dimensions must match the template's actual X×Y×Z dimensions.
- Filename normalization is path-only: do not rewrite the binary NBT payloads as part of this naming change.
- 27x9x27_building_pilar1.nbt and 90x45x90_land_forest1.nbt remain reserved for The Stranger. They are not regular room-pool entries and must not be deleted.

### 51.3 Spawn migration and Safe Area grid

- The permanent Spawn uses the owner-authored 27x9x27_building_spawn1.nbt template. Persist a template version so A1 worlds that already set spawn_core_initialized receive the new Spawn exactly once.
- A regular Safe Area is exactly 27×9×27: three 9×9×9 cells along X, one cell high, and three cells along Z. Keep logical anchors exactly 500 blocks apart; snap each new footprint origin to the nearest 9-block cell boundary at the Dungeon room floor Y. Existing A1 Safe Area records retain their persisted origin.
- When a Safe Area is first created or revisited, prioritize its eight surrounding 2×2 room groups. Generate the adjacent 9×9 cells so the Safe Area does not sit beside an empty void ring.
- Safe Area records and player-built content remain persistent; Dungeon reset must skip the Safe Area footprint.

### 51.4 Nameplates and atmosphere

- The custom Dungeon nameplate is the only nameplate for managed Dungeon mobs. Suppress the vanilla entity-name label even while the crosshair targets the mob; do not change vanilla name labels in the Overworld.
- Raise the custom nameplate slightly so the HP/armor row clears the mob's head.
- Keep Darkness: 10-second duration, refreshed every 5 seconds while inside the Dungeon. Never switch this behavior to Blindness.


## 52. 3.1.0-A3 — Land system, spawn rules and Safe Area interaction

### 52.1 Active categories and selection weights

The regular generator uses four categories:

- `land`: open terrain that connects neighboring NBTs; highest frequency.
- `building`: structures where loot containers can appear.
- `decoration`: trees and environmental details; the former tree category is folded into this category.
- `area`: larger area-style structures selected through the separate Large Room roll.

Small-room category weights are 50/30/20 for land/building/decoration. The Large Room roll remains 2%; its selected templates continue to use the area/building categories.

### 52.2 Land template set

The regular land pool contains 20 NBTs, all 9×9×9:

| Material theme | Templates |
|---|---:|
| Deepslate | 4 |
| Grass | 4 |
| Dirt | 4 |
| Coarse dirt | 4 |
| Rooted dirt | 4 |
| **Total** | **20** |

The original three deepslate templates remain unchanged; the fourth deepslate design and four designs for each other material are new. Land is not required to be empty: some variants are deliberately sparse, while others contain short/tall grass, flowers, roots, stone details, small wall segments or deepslate brick wall posts topped with soul lanterns. Every variant keeps its center floor clear of decoration so its material identity remains detectable.

### 52.3 Material transitions

When two adjacent generated cells are both `land` and use different material themes, the generator blends their shared edge with deterministic transition patches. Deepslate-to-soil transitions use gravel as an intermediate, while soil-family transitions use coarse/rooted dirt where appropriate. Only matching floor blocks in the two edge rows are eligible; decorative blocks and non-land structures are left untouched. The deterministic pattern prevents the edge from flickering or changing after reload.

### 52.4 Per-template JSON spawn rules

`data/arcanevault/dungeon_spawn_rules.json` contains an independent rule object for each of the 32 regular generator templates. A new NBT can join an existing category by adding its NBT file and one rule object here. Runtime candidates are discovered from the JSON by category and X/Z footprint, so adding a template to an existing category does not require a Java change. Adding a brand-new category or a new selection policy still requires Java code.

Supported rule fields:

- `weight`: relative selection weight within its category.
- `min_depth` / `max_depth`: depth window; max depth 0 means unlimited.
- `terrain_requirement`: open footprint, adjacent land, or a specific neighboring land material.
- `space_requirement`: exact X/Y/Z template dimensions.
- `nearby_restriction`: category and NBT-cell distance that must remain clear.
- `group_spawn`: whether the same template may appear adjacent to itself.
- `cooldown_ticks`: minimum in-game tick interval before the same template is eligible again.
- `special_conditions`: named conditional checks. Currently supported values are `requires_land_neighbor` and `requires_no_adjacent_building`; unknown values reject the candidate.

Selected loot buildings (arch, house, supply variants, tower, execution and market) reject another building within one NBT cell. If a selected building has no valid candidate, the cell falls back to land or decoration. Small pillar and well structures are not given this restriction.

The regular rule file currently covers 20 land templates, 8 small building templates, 1 decoration template and 3 large templates. The JSON-driven candidate list also means future templates can be added to one of these existing categories without editing the Java picker.

The current rules intentionally vary per template rather than sharing one flat default:
- Land weights differ by design; common variants receive higher relative weights while the fourth design in each material family is rarer and has a cooldown.
- Material progression is staggered: deepslate and grass start at Depth 1, dirt at Depth 2, coarse dirt at Depth 3, and rooted dirt at Depth 5.
- `9x9x9_land_rooted_dirt4` additionally requires an adjacent land cell, cannot group with an identical copy, and has a 600-tick cooldown.
- Building variants have individual minimum depths and cooldowns. Selected loot buildings retain the one-cell building restriction; the market, for example, starts at Depth 4 and has a 900-tick cooldown.
- `max_depth: 0` means no maximum depth. All current templates require an open footprint; individual variants can use stricter terrain requirements as needed. Spawn, Safe Area and reserved special encounter NBTs remain outside this regular pool.

### 52.5 Crying Obsidian return confirmation

Right-clicking the exit Crying Obsidian now creates a 15-second pending confirmation. The player must type `/arcanevault dungeon confirm` to return, or `/arcanevault dungeon cancel` to cancel. Confirmation is rejected if the request expired, the player left the Safe Area, the exit block changed, the player moved too far away, or a Dungeon check/reset is in progress.

### 52.6 Campfire recovery feedback

Campfires in Safe Area continue to pulse every 10 seconds within 6 blocks, restoring up to 2 HP, 2 hunger and 2 saturation. Each pulse now shows an actionbar message and particles, including a clear message when the player's health and hunger are already full. The recovery is a direct restore, not a potion status effect.

### 52.7 Waxed Copper Chest delivery status

Waxed Copper Chest positions are recognized and tracked, but the item-delivery transaction is **not implemented** in A3. The orange waxed Copper Chest remains the planned deposit point and the green waxed oxidized Copper Chest remains the Recovery Chest. Before delivery can be implemented safely, the design still needs to settle per-player ownership in multiplayer, when Leyline XP is charged, and the exact stack/container valuation rules. No items are silently moved or consumed by the current tracking code.

### 52.8 The Stranger

The Stranger is a future boss encounter, not a structure category. The `90x45x90_land_forest1.nbt` remains reserved for that encounter and is not in the regular generator pool. The `27x9x27_building_pilar1.nbt` is also preserved outside the regular pool until its intended role is finalized. Neither special NBT is altered by A3.
