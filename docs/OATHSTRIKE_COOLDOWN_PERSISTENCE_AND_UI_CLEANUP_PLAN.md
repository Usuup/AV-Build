# Oathstrike Cooldown Persistence & Final UI Cleanup Plan

Status: **DESIGN RECORDED — NOT IMPLEMENTED**
Target branch: `feature/oathbound-stage-4-final-forging`
Baseline reviewed: `856f4435adb90ce71c712231b261e4d862b885d8`

This document records the approved follow-up work. It does not authorize changing unrelated combat behavior or progression requirements.

## 1. Current implementation (baseline)

### Parry
- Parry request/heartbeat state is held in process-memory maps.
- The Parry cooldown deadline is held in `OathstrikeService.COOLDOWNS`, keyed by player UUID.
- A failed/expired Parry request sets the deadline to the player's current dimension game time plus the attack-speed-derived cooldown.
- A successful Parry sets the deadline to the player's current dimension game time plus the existing 4-tick success cooldown.
- The server checks this map before accepting a Parry. The client is not the cooldown authority.
- `onDisconnect` removes the player's cooldown entry, so it is lost on disconnect/reconnect. All map state is also lost on server restart.

### Lunge
- Charge state is held in process-memory `LUNGE_CHARGES`, keyed by player UUID.
- Existing defaults: 3 charges, 10-tick minimum use delay, and 30-tick recharge per charge.
- The state tracks current charges, last-use tick, recharge duration, and next recharge deadline. Kills can grant a charge.
- The server updates the state and sends charge/refill/cooldown values to the client through `OathstrikeHudSyncPayload`. `OathstrikeHudState` is display-only.
- Because the state is a map, disconnect/reconnect and server restart reset it. A player may effectively receive fresh charges after reconnecting.

## 2. Approved architecture

Use **server-side persistent SavedData keyed by player UUID**. Cooldowns remain independent per player; using server storage does not make them shared.

- Store each player's Parry deadline and Lunge state in that player's `OathstrikeSavedData.PlayerProgress`.
- The server remains authoritative: validate every Parry/Lunge request against that UUID's saved record, update it on accepted/failed actions, and mark SavedData dirty.
- Client receives synchronized remaining-time/charge values only for HUD presentation. Client values must never authorize an ability.
- Preserve existing durations, charge count, recharge behavior, XP costs, combat effects, and progression rules. Do not rebalance mechanics as part of this persistence change.
- Use a consistent server clock for persisted deadlines (prefer the Overworld/server game-time reference), rather than mixing per-dimension game clocks. Define and test offline/restart behavior explicitly; deadlines should continue to age with server world time, not be reset on login.
- On disconnect, clear transient request/heartbeat/animation state only. Do **not** erase persisted Parry cooldown or Lunge charges/recharge state.
- On login, rebuild transient runtime state from the player's UUID-saved record and send the current HUD state.

Suggested persisted fields (names may be adjusted to match code style):
- Parry: `parryCooldownUntil`.
- Lunge: `lungeCharges`, `lungeLastUseTick`, `lungeNextRechargeTick`, `lungeCurrentRechargeTicks`.
- Include safe defaults for old worlds that do not contain these fields. Clamp loaded values to valid ranges (0..3 charges, positive recharge duration, valid deadlines).

## 3. Other approved fixes in the same follow-up

1. **Fallen Oathkeeper Glowing:** apply Glowing server-side for the boss's entire lifetime. It must remain active through both phases and be restored/reapplied if the effect is removed or expires. Do not apply it to summons or unrelated skeletons.
2. **Five Oaths quest UI:** after the Fallen Oathkeeper is defeated, hide/remove the completed Five Oaths quest list from the player's visible UI. Preserve Stage 3 completion/progression data required by Final Forge. Persist the hidden/completed state across relog, dimension changes, and server restart; do not delete progression records.
3. **Sword Oathstrike tooltip cleanup:** show the Sword Oathstrike name only once; remove duplicate name/extra enchantment lines and retain one vanilla-style enchantment entry (Oathstrike I).
4. **Advancement presentation:** make the relevant Oathstrike advancement title, description, status, progress, font treatment, and colors consistent with the existing Wellspring/Alveus presentation. Do not change advancement requirements.

## 4. Implementation order

1. Add backward-compatible SavedData fields and unit/GameTests for serialization, defaults, per-UUID isolation, and cooldown persistence.
2. Migrate Parry and Lunge server validation from transient maps to the persistent per-player record; retain transient maps only for genuinely temporary request/heartbeat/dash state.
3. Add boss-only persistent Glowing behavior and tests covering spawn plus phase transition/tick maintenance.
4. Implement persistent Five Oaths UI completion/hide state without deleting Stage 3 data.
5. Clean Sword Oathstrike tooltip output and align advancement presentation.
6. Review the diff for scope; build and run the full required GameTest suite through `Usuup/AV-Build`. Fix failures and rerun. Do not report a release/JAR as ready until both required workflows finish successfully.

## 5. Explicit non-goals / safeguards

- No shared/global cooldown: every player's cooldown and Lunge charges are isolated by UUID.
- No client-authoritative cooldown logic.
- No changes to Parry/Lunge timing, combat balance, XP cost, damage, or ability progression.
- No deletion of Stage 3 completion data or Final Forge prerequisites.
- No unrelated boss AI, world generation, arena, enchantment, or GUI redesign.
- Do not modify protected anvil transaction or arena structure files for this task.

## 6. Acceptance checks

- Two players have independent Parry deadlines and Lunge charge/recharge state.
- Disconnect/reconnect does not reset either player's saved cooldown/charges.
- Server restart does not reset persisted cooldown/charges.
- Server rejects client attempts made before the saved cooldown expires.
- HUD values are reconstructed from server state and remain display-only.
- Fallen Oathkeeper is Glowing through the encounter's phases; ordinary mobs/summons are unaffected.
- Five Oaths UI stays hidden after victory and after relog/restart, while Final Forge readiness remains intact.
- Sword Oathstrike tooltip contains one enchantment entry/name.
- Advancement styling matches Wellspring/Alveus without changing completion criteria.
- Build and GameTest both pass.
