# The Oathbound Remnant — Implementation Notes

**Status:** Implementation complete; Build passed and all 124 required GameTests passed.\n**Validated mirror commit:** `af081c7155292abe9755220bbbfa930be467ac1e`\n**Build:** [#49830816269](https://github.com/Usuup/AV-Build/actions/runs/49830816269)\n**GameTest:** [#49830815962 — 124/124](https://github.com/Usuup/AV-Build/actions/runs/49830815962)  
**Branch:** `feature/oathbound-stage-2-five-oaths`

## Identity and equipment
- A vanilla Husk receives the persistent scoreboard tag `arcanevault:oathbound_remnant` and visible custom name **The Oathbound Remnant**. No custom EntityType or renderer is added.
- Max health: 150.0.
- Full Iron Armor; each piece has Protection V and Unbreaking V.
- Iron Sword with Oathstrike II.
- Crossbow with Multishot I and Flame I.
- Entity persistence is enabled and item pickup is disabled.

## Combat
- Vanilla Husk melee AI remains active.
- Server-side weapon selection uses the sword at 7.5 blocks or closer and crossbow beyond 7.5 blocks.
- While target is beyond 7.5 blocks and visible, fire a three-arrow volley every 40 game ticks.
- Each projectile is ignited for 5 seconds (100 ticks) to provide vanilla Flame arrow behavior. Flame is stored on the Crossbow as requested even though vanilla normally restricts Flame compatibility to bows.
- Oathstrike II Strike Critical applies to direct Remnant melee hits: 75% chance to add 200% of Iron Sword base damage (six points = 12 extra damage). No mob weapon durability surcharge is applied.

## Global spawn and pity
- Overworld only; Full Moon phase uses `floorMod(dayTime / 24000, 8) == 0`.
- One global attempt per Full Moon day.
- Initial chance 10%; each failed roll or failed safe-position/entity spawn adds 10 percentage points; cap 100%; successful spawn resets to 10%.
- No online Overworld player means no attempt is consumed.
- Random living Overworld player is spawn anchor; candidate surface positions are 12–24 blocks away.
- Ocean biomes, wet/blocked spaces and cave positions are rejected. Surface height uses `MOTION_BLOCKING_NO_LEAVES`.
- Persisted active-boss UUID prevents duplicate bosses across players/restarts. An active boss marks that Full Moon processed without increasing pity.

## Damaged Heirloom
- `arcanevault:damaged_heirloom` is a distinct non-stackable registry item using the vanilla Echo Shard model as visual fallback.
- Oathkeeper's Heirloom recipe now requires this item in the center slot; plain Echo Shard no longer matches.
- Recipe output remains the existing marked Oathkeeper's Heirloom. First Forging validation and 200-level cost are unchanged.
- On Remnant death, exactly one item drops to the ground if the global cooldown is ready; any player may pick it up.
- Cooldown: 168,000 Overworld game ticks (seven in-game days), stored globally in Overworld SavedData, not per-player or wall-clock based.
- A death during cooldown produces no item and does not extend the cooldown.

## SavedData
Separate key `arcanevault:oathbound_remnant_event` keeps existing Stage 1/2 Oathbound SavedData schema untouched. Optional fields persist last Full Moon day, global chance, next global drop tick, and active boss UUID. The crossbow shot timer is held in a server-runtime UUID map and safely resets when the server restarts.

## Scope
No Void Arena, Fallen Oathkeeper, Sigil, Stage 3 forging or Stage 4 Final Forging is implemented. Stage 1 stable and existing Stage 2 quest requirements remain untouched.
