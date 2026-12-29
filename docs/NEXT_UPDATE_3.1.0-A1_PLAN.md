# Next Update 3.1.0-A1 — Enchantment Upgrade & UnboundDungeon Expansion

**Status:** Partial implementation in progress. Lunge/Whirlwind Leyline accounting, Darkness refresh, radial Depth progression, mob nameplate updates, and NBT-ready Safe Area code are implemented with regression coverage. The owner-authored Safe Area NBT and chest delivery transaction remain pending. No NBT was created or modified.
**Target source branch:** `develop/3.0.0`
**Stable branch:** `stable/2.9.0` must remain untouched.
**Design date:** 29 December 2026
**Assets already present:** `NextUpdate3.1.0-A1/` (owner-authored PNG assets). New/revised Dungeon NBT templates are pending owner upload.

This document records the owner's approved direction and explicitly separates decisions from values that still require asset/source inspection.

---

## 1. Oathstrike Lunge + Whirlwind — Leyline XP correction

- Lunge itself consumes **0 Leyline XP**. Lunge must remain usable even when the Leyline XP Bank is empty.
- Leyline XP is checked only when the Whirlwind activation condition is reached.
- If the bank has enough XP for Whirlwind, consume the Whirlwind cost and activate it.
- If the bank is insufficient, Whirlwind does not activate and **no Leyline XP is consumed**.
- Failed Whirlwind activation must not partially debit the bank.
- Preserve the existing Lunge charges, movement, HUD, sweep-credit condition, and other Oathstrike behavior unless a separate approved change requires otherwise.
- Audit all activation paths so no earlier Lunge stage debits Leyline XP.

**Implementation status (source partial):** `requestLunge` now spends 0 Leyline XP and remains usable with an empty bank. The 8-XP debit remains exclusively inside actual Whirlwind activation; insufficient balance rejects the activation without a partial debit. GameTests cover free Lunge and the seven-XP rejection boundary.

## 2. UnboundDungeon — atmosphere

### 2.1 Darkness pulse

- Apply Darkness for **10 seconds**.
- Refresh/reapply it every **5 seconds** while the player is inside the Dungeon.
- Do not use an extremely long duration such as 100,000 minutes.
- Stop refreshing when the player leaves/disconnects. Do not erase unrelated effects owned by other systems; the ten-second Dungeon pulse expires naturally rather than forcibly removing a potentially shared Darkness effect.

**Implementation status (source partial):** Darkness lasts 200 ticks (10 seconds) and refreshes every 100 ticks (5 seconds) while alive inside the Dungeon. Leaving/disconnecting clears the refresh schedule; the active pulse expires naturally so another system's concurrent Darkness is not removed.

## 3. UnboundDungeon — Safe Area network

There are two distinct permanent Safe Area types:

1. **Spawn Safe Area:** the existing permanent safe area at the Dungeon's spawn/arrival region.
2. **Regular Safe Area:** additional permanent safe areas distributed in a matrix/grid as the player explores farther from the world spawn.

### 3.1 Placement spacing and matrix

- Use **500-block X/Z grid spacing** for regular Safe Areas. This is the distance between Safe Area locations, not the structure dimensions. The first owner-authored Safe Area template is planned at **9×9×9 blocks**. The code is ready; actual structures remain inactive until the owner uploads the NBT.
- Use the fixed Dungeon-world spawn origin (`DungeonGenerator.GRID_ORIGIN`) as the grid origin. Generate regular Safe Areas at grid intersections, excluding the origin occupied by Spawn Safe Area.
- Grid spacing is measured independently on X and Z; diagonal intersections are naturally farther away.
- A regular Safe Area is generated **once**, saved persistently, and never regenerated or removed by Dungeon session reset.
- Generation must be deterministic/idempotent: revisiting a grid cell must find the same Safe Area, not create a duplicate.
- Generate only when a player approaches within 128 blocks of an intersection and all template chunks are already loaded. Do not force-load distant chunks just to place a Safe Area.

**Implementation status:** Code is prepared to load `arcanevault:dungeon/safe_area` from `data/arcanevault/structure/dungeon/safe_area.nbt`. The first owner-authored template is expected to be **9×9×9 blocks**; it has not been uploaded yet. Generation is skipped while the owner NBT is absent, affected chunks must already be loaded, and each generated area is recorded persistently. No Safe Area NBT was created or modified.
- If the world spawn is changed, do not silently relocate or duplicate already-created Safe Areas; migration/re-anchoring requires an explicit policy.

### 3.2 Distance-based Depth progression

The owner has re-approved distance from spawn as a Depth progression source. This supersedes the older revision note that removed block-distance exploration progression.

- Measure horizontal X/Z distance from the fixed Dungeon-world spawn origin (`DungeonGenerator.GRID_ORIGIN`).
- Award **1 Depth Point per 100 blocks of new maximum radial distance reached**. Only a new personal distance record can award points; walking back and forth, revisiting a route, or repeatedly entering/leaving must not farm points.

**Implementation status:** Implemented as a session-scoped 100-block radial milestone from Dungeon spawn. Backtracking cannot award duplicates; kill points remain intact and the Marketplace multiplier is not applied a second time.
- Distance points feed the existing personal Depth Points curve; they do not directly set Mob Level.
- Preserve kill-based Depth Points. Preserve the separate time-based Dungeon difficulty rule: every completed 10-minute stage adds +2 Mob Levels for newly spawned mobs.
- Audit the current Depth curve and Depth Multiplier before implementation. Keep distance contribution bounded to the existing point economy; do not multiply it twice or add a second distance bonus.
- The 500-block Safe Area grid and 100-block distance milestones are deliberately related: reaching each new grid band also advances distance progression, but Safe Area creation itself grants no extra points.
- Verify that a player cannot gain distance points by changing dimensions, exploiting spawn changes, teleport loops, or coordinate overflow.

### 3.3 Safe Area structure and player permissions

- A central **Obsidian** feature is the exit/return route.
- Using the central Obsidian route returns the player to the exact pre-Dungeon return location recorded for that player. It must **not** send the player to the world's main spawn.
- The player remains in the same Safe Area where they used the exit route; the Safe Area itself is not reset or replaced.
- Birch Trapdoors are part of the authored Safe Area layout and must always remain **closed**. Prevent interaction/state changes from leaving them open.
- Players may place and break blocks inside the regular Safe Area. This permission is intentionally different from the protected Dungeon rooms. Scope it strictly to the Safe Area bounds and normal player permissions; do not allow edits outside the region.

**Implementation status:** Block break/place protection now allows edits only inside a recorded regular Safe Area. The reset and room-generation systems skip recorded Safe Area bounds; Crying Obsidian exits return to the player's saved pre-Dungeon location without moving them to Dungeon spawn during the last-player reset. Birch Trapdoors are forced closed, campfires provide one non-stacking pulse of +2 HP/+2 hunger/+2 saturation every 10 seconds, and mobs are purged from recorded Safe Areas.
- Preserve player-built blocks across Dungeon resets and server restarts.

### 3.4 Campfire recovery

- Add a designated campfire rest area.
- A player close to the campfire receives a recovery pulse every **10 seconds**:
  - **+2 HP** (one heart),
  - **+2 hunger points** (one drumstick),
  - **+2 saturation**.
- Proximity: within **6 blocks** of a live campfire block inside the Safe Area. Multiple campfires must not stack or multiply the same player's pulse.
- Apply recovery per player, server-authoritatively, and only while the player is in the Safe Area and within range.
- Clamp health, food, and saturation to their normal maximums. Saturation must respect valid food-level constraints.
- The pulse must not trigger repeatedly from chunk reloads, reconnects, or multiple campfire blocks during the same 10-second interval.

### 3.5 Copper storage chests — outbound item delivery

The Safe Area contains two deposit/storage chest variants:

- **Orange:** regular Copper Chest.
- **Green:** Oxidized Copper Chest.

**Implementation status:** The Safe Area scanner records both vanilla Copper Chest variants from the NBT and tracks chests placed by players. The custom deposit/delivery transaction and Leyline XP debit are not implemented yet; the exact safe retrieval path at the original location remains to be finalized.

Both variants accept items the player wants to send out when their inventory is full.

- On Dungeon entry, persist the player's original dimension and exact return position.
- Items deposited into either Safe Area chest are queued for delivery to that player's recorded pre-Dungeon location, not the world's spawn.
- Delivery must be persistent and idempotent. No item may be duplicated, voided, or dropped at an unsafe/unloaded location if the destination is unavailable.
- Deposited items are removed from the Safe Area chest only after the delivery transaction has been safely committed.
- If the player does not have enough Leyline XP, reject the deposit transaction without removing or losing any item.
- Both chest colors use the same economy unless later balancing shows a reason to distinguish them.

#### Proposed Leyline XP delivery cost (initial balance proposal)

Use an item-value budget so the cost accounts for both quantity and rarity:

| Value class | Value points per item | Examples (to be confirmed against the final item catalogue) |
|---|---:|---|
| Common | 1 | Basic blocks, ordinary food, common materials |
| Refined | 4 | Copper/Iron/Gold ingots and common processed materials |
| Rare | 16 | Diamond, Emerald, Enchanted Books, Dungeon upgrade materials |
| Very Rare | 64 | Netherite and unique/high-tier Dungeon rewards |

- Sum value points across the deposited item count.
- Cost = **ceil(total value points / 16)** Leyline XP.
- Minimum cost for any non-empty delivery is **1 Leyline XP**.
- Example: 64 Common items cost 4 XP; 16 Refined items cost 4 XP; 1 Rare item costs 1 XP; 1 Very Rare item costs 4 XP.
- The item-value registry must be explicit and server-side. Unknown/unregistered items must not default to free delivery; classify them safely or reject until assigned a value.
- This is a proposed starting economy for playtesting. Revisit only after observing actual item throughput and Leyline XP availability.

**Open technical detail:** the precise delivery receiver at the original location (e.g. a persistent linked parcel/container or another safe retrieval mechanism) must be chosen during source audit. Do not assume a chest exists at the recorded coordinates, and never spawn a pile of items in an unloaded or obstructed position.

## 4. UnboundDungeon — mob nameplate and health/armor display

- Remove the remaining duplicate mob nameplate.
- Keep the custom Dungeon information label as the primary floating label.
- Vanilla mob name text should appear only when the player's crosshair is targeting that mob; it must not render as a second always-visible label.
- Add a compact health/armor row directly beneath the mob information:
  - Minecraft heart icon + current HP,
  - Minecraft armor icon + armor points.
- Values must reflect the mob's current server-authoritative health and armor state; do not show stale cached values.
- Preserve line-of-sight/occlusion behavior: custom floating labels must not show through walls.
- Keep rendering bounded and avoid per-frame expensive entity scans; reuse the existing nameplate performance budget.

**Implementation status:** Implemented live HP/armor display beneath the custom nameplate; vanilla name text is shown only for the crosshair-targeted mob. Existing occlusion and render-count limits are preserved.

## 5. UnboundDungeon — room expansion and loot

- Integrate the owner's new and revised room templates only after they are uploaded.
- Do not fabricate replacement NBTs, overwrite owner-authored NBTs, or alter existing authored templates without explicit approval.
- Inspect each new NBT's dimensions, palette, block entities, inventories, entities, origin, and rotation behavior before adding it to the generation pool.
- Preserve safe-area and spawn-room protection when expanding room generation.
- Change Dungeon loot toward **Enchantment Upgrade materials**. The final material catalogue and drop weights depend on the owner-authored assets and the upgrade-system balance pass.
- Do not continue treating ordinary Dungeon drops as the final loot economy once the upgrade-material pool is approved.

## 6. Enchantment Upgrade System — reusable prototype

The first implementation must be a reusable framework, not a one-off recipe for one enchantment.

### 6.1 Upgrade transaction inputs

For one selected enchantment on an eligible item:

1. The equipment/item being upgraded, with the target enchantment already present.
2. The base material associated with that equipment (or a deliberate substitute for items without a conventional material, e.g. Shears and Fishing Rod).
3. The generic Upgrade Item from the new asset set.
4. An enchantment-related material selected for that enchantment.
5. Player XP cost for the requested level.

- Upgrade one enchantment level per transaction.
- Do not accidentally upgrade every enchantment on the item.
- Validate item compatibility, current enchantment level, next level, all materials, XP, and server-side transaction state before consuming anything.
- If any validation fails, consume nothing.
- Preserve unrelated enchantments, item components, durability, custom data, and item identity.
- Material and XP costs are configured per enchantment and per target level, not hardcoded into the core transaction.

### 6.2 Reusable architecture

- **Upgrade Core:** validates and commits one atomic upgrade transaction.
- **Recipe/Cost Registry:** maps enchantment + current/target level + equipment family to material requirements and XP costs.
- **Equipment Material Resolver:** maps weapons/tools/armor and non-standard items (e.g. Shears/Fishing Rod) to the correct base material or approved substitute.
- **Upgrade UI:** not implemented yet. It must use the owner's tile PNG assets and read requirements from the registry; the GUI must not own the authoritative transaction logic.
- New enchantments should be supported by registering their costs/materials, without implementing a new upgrade engine.

**Implementation status:** `EnchantmentUpgradeService` now provides a server-authoritative transaction core, per-enchantment/level/equipment-family recipe registry with preview getters, and equipment-material resolver. It validates all four input slots and XP before mutation, upgrades exactly one level, preserves unrelated enchantments/components/durability/custom data, consumes one of each material, and rejects unsupported equipment with an empty Optional. Standard material families and explicit Shears/Fishing Rod substitutes are supported. The prototype currently expresses XP cost in **levels**. The registry has no default recipes yet; no material costs were invented.
- The transaction prototype is covered by GameTests for successful one-level upgrade, preserved item components, material consumption, and insufficient-XP atomic rejection. Bastion may be used as the first real recipe after its material mapping is approved; its specific recipe and XP numbers remain subject to a separate balance decision.

### 6.3 Asset inventory

Owner-authored assets currently present under `NextUpdate3.1.0-A1/` include:

- `azure_crystal.png`
- `azure_crystal_ore.png`
- `azure_ingot.png`
- `crimson_crystal.png`
- `crimson_crystal_ore.png`
- `crimson_ingot.png`
- `deepslate_azure_crystal_ore.png`
- `deepslate_crimson_crystal_ore.png`
- `karsha_coin.png`
- `tile000.png` through `tile006.png`

Asset names are recorded from the branch tree. Inspect actual PNG dimensions, transparency, tile layout, and intended role before writing resource definitions or GUI code. Do not infer final item IDs or recipes from filenames alone.

## 7. Implementation order and dependencies

1. Re-read the current source and project lessons; verify the active `develop/3.0.0` head and A102 baseline.
2. Fix Lunge/Whirlwind Leyline XP transaction semantics.
3. Implement Darkness 10s duration / 5s refresh and add regression tests.
4. **Done:** Audited Depth curve, multiplier, and spawn-origin tracking; implemented one-time max-radial-distance Depth milestones and the 500-block Safe Area grid while preserving kill/time scaling.
5. **Code ready; NBT pending:** Persistent Safe Area records, central **Crying Obsidian** return route, closed Birch Trapdoors, scoped block editing, campfire recovery, mob exclusion, and generator/reset protection.
6. Design and test atomic Copper Chest deposit/delivery with the proposed value-point Leyline cost. Confirm the exact retrieval mechanism at the original location before coding the delivery path.
7. **Done:** Removed duplicate vanilla nameplates and added bounded live HP/armor display.
8. Inspect and integrate owner-uploaded NBT rooms.
9. **Core implemented:** Upgrade Core/Recipe Registry/Equipment Material Resolver are prepared and GameTest-covered. The custom UI and real recipe catalogue remain pending asset/layout audit and material-cost approval.
10. Rebalance Dungeon loot around approved upgrade materials.
11. **Current partial snapshot verified:** release/test-100 Build and GameTests passed through AV-Build on source `d078dbc011ec4e1453f8f101252e47b0bb157957`. Repeat the full CI/provenance audit after NBT integration, recipe/UI completion, and loot rebalance. Manual client checks remain separate.

## 8. Explicit pending inputs / stop points

- The first Safe Area NBT is planned at **9×9×9 blocks** and has **not yet been uploaded**. Other new/revised Dungeon NBT files are also pending. Do not fabricate templates or implement their room-generation weights/placement before inspecting the owner-uploaded files.
- The precise upgrade material per enchantment, per-level material quantities, and XP costs are **not finalized**. The framework supports recipe registration; do not invent default recipes. The prototype currently interprets XP cost as levels rather than raw XP points; confirm this unit before registering real recipes.
- The custom Enchantment Upgrade GUI and the final role/layout of `tile000.png` through `tile006.png` are not implemented/confirmed.
- The exact outbound delivery receiver at the player's pre-Dungeon location must be selected after inspecting existing storage/recovery architecture.
- Copper Chest block IDs are detected as `copper_chest` (orange) and `oxidized_copper_chest` (green); the custom delivery transaction still needs implementation.
- The 500-block grid and 6-block campfire range are implemented and covered by GameTests. The value-point Leyline pricing is the approved initial balance proposal and still needs playtesting.

---

**Repository/CI rule:** `Usuup/ArcaneVault` remains source of truth. Never create workflows in ArcaneVault; build/test workflows remain in `Usuup/AV-Build`. After each source implementation commit, sync only the approved files to AV-Build, update `UPSTREAM_SOURCE_COMMIT` and the GameTest provenance allowlist, then wait for release and test-100 Build/GameTests before reporting JARs. Never modify `stable/2.9.0`.


### Owner NBT refresh — 29/12/2026

- New 9×9×9 pool: land/deepslate variants, building variants, and tree decoration; filenames use the dimension prefix.
- New 18×9×18 pool: area meeting and building execution/market variants.
- Permanent spawn is now the owner-authored 27×9×27 building_spawn NBT.
- Regular Safe Area is the owner-authored 27×9×27 building_safearea NBT on the existing 500-block X/Z grid.
- The 90×45×90 land_forest NBT is present but held out of the 9×9/18×18 picker. It needs a dedicated multi-cell reservation, mob/loot, and reset footprint design.
- Legacy ladder/normal room names are removed from the room selection pool. Categories are land, building, decoration, and large-group area/building.
- Death/respawn receives a 10-second grace period; abandoned sessions use the bounded reset and verification path.
- Bow and crossbow spread is increased to reduce excessive ranged accuracy.
- Safe Area chest scanning accepts waxed orange Copper Chest only; Recovery Chest access uses waxed oxidized green Copper Chest.
- Binary NBT palette, block-entity, and origin verification remains a release QA item; CI GameTests validate dimensions and native placement.
