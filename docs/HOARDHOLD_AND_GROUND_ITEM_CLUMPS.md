# Ground Item Clumps & Hoardhold — ArcaneVault 3.0.0-A9

## Ground item clumps

- Built-in client labels are shown for every ItemEntity within 64 blocks when its eye-to-item-center OUTLINE/NONE ray has no solid-block obstruction, regardless of crosshair direction. The label uses the clump attachment total when available and otherwise the vanilla stack count.
- Labels render with opaque white item names, opaque gold quantity, full-bright packed light via Minecraft 26.3 `LightCoordsUtil.FULL_BRIGHT`, see-through text rendering, and an explicit vanilla-style translucent nametag background; vanilla `customName` is never modified.

- Active immediately; no Talent unlock or player progression is required.
- Server-side merge radius: 0.75 blocks horizontally and 0.25 blocks vertically.
- Merge identity is exact item identity plus exact component equality (`ItemStack.isSameItemSameComponents`). Pickup-target UUID remains separate from Hoardhold's player-UUID-owned reserve identity.
- Maximum true pile count: 512.
- The visible `ItemStack` always stays within `1..getMaxStackSize()`. The true total is stored in a persistent Fabric entity attachment.
- Picking up a pile offers valid chunks no larger than `getMaxStackSize()`. Any count that cannot fit in the player's inventory remains in the ground entity.
- If the `item_clumps` mod is detected, ArcaneVault disables its own merge, normalization, and pickup interception hooks and delegates ground-entity merging and pickup to that mod.

## Hoardhold

Seven sequential Utility Talent nodes, hoardhold_1 through hoardhold_7, unlock one level at a time by right-clicking the next node after its requirements are met.

| Level | Reserve multiplier per item identity | Requirements for the next click |
|---:|---:|---|
| 1 | 2x base stack | 2 of the five tool Utility Talents; 128 blocks processed |
| 2 | 3x base stack | 384 blocks processed; own 1 Bundle |
| 3 | 4x base stack | 3 tool Utility Talents; 768 blocks processed |
| 4 | 5x base stack | 1,536 blocks processed; own 1 Chest and 1 Hopper |
| 5 | 6x base stack | 4 tool Utility Talents; 2,560 blocks processed |
| 6 | 7x base stack | 4,096 blocks processed; own 1 Shulker Box |
| 7 | 8x base stack | all 5 tool Utility Talents; 6,144 blocks processed |

The five counted tool Talents are Harvester, Smart Mine Selector (SMS), Timber, Veinminer, and Broadwork.

### UUID-owned reserve storage

- Each player's persistent Fabric attachment owns an independent list of exact item/component identities. There is no two-item drawer limit and no global shared player storage.
- Every stackable item (baseMaxStack > 1) can be captured from ground pickups and generic player-inventory add operations (including non-ground item insertion paths). Hoardhold keeps one active vanilla stack for each exact identity while reserve capacity is available; once reserve capacity is reached, additional items fall back to ordinary vanilla inventory stacks. Food and consumables are not excluded. Non-stackable items (baseMaxStack == 1) are never captured.
- For each exact identity, the reserve ceiling is baseMaxStack multiplied by (Hoardhold level + 1): a 64-stack item progresses from 128 to 512 total items; a 16-stack item progresses from 32 to 128.
- Inventory ItemStacks remain vanilla-valid. Reserve templates always serialize with count one; the separate integer count stores overflow, so no ItemStack count is forced above the codec range [1;99].
- Refill is based on the observed total count of each exact item/component identity across the active menu slots and carried cursor stack. A move, split, drag, hotbar swap, or shift-click between slots conserves that total and therefore does not withdraw anything from reserve. When a real count decrease is observed, at most that consumed amount is transferred from reserve into valid main-inventory stacks; if the active stack reached zero, a new vanilla-valid stack may occupy an empty slot. Intentional player drops are excluded from consumption refill, and changing menus resets the observation baseline.
- Tooltip lines are added only when the exact item/component identity has a non-empty reserve: Total Items : number/maxnumber and Total stack : total stacks [current stack/base stack].
- The compact held-item HUD uses the exact Lunge HUD Y coordinate. The server sends the per-item inventory/reserve snapshot only when its values change for that player's UUID.
- When keep_inventory=false, all remaining reserve entries drop as valid ground stacks; the player's Hoardhold level and processed-block progress remain permanent. With keep_inventory=true, reserve entries persist across respawn.
- Existing save data using the drawers attachment field remains readable; the list now accepts any number of identities.
- On player join and respawn, legacy over-limit inventory stacks are normalized transactionally into vanilla-valid stacks plus reserve/ordinary inventory slots. If every excess item cannot be accepted, the original stack and reserve data are restored unchanged.
- A full reserve never blocks pickup by itself: remaining items use ordinary vanilla inventory merge/empty-slot behavior. If both reserve and inventory are full, unaccepted pickup items remain at their original source or on the ground.

### GameTest coverage

GameTests cover the seven-level progression, per-item 2x..8x capacities for 64- and 16-stack items, rejection of non-stackables, exact item/component separation, any-stackable pickup and generic inventory-add capture, reserve-full vanilla fallback, full-inventory ground remainder, transactional legacy overstack migration/rollback, move/split conservation, empty-stack consumption refill, intentional-drop exclusion, vanilla-valid ItemStack/template counts, tooltip/HUD formatting and Y alignment, death drops, and per-player attachment isolation.

## 64-block label rendering update

- Candidate search uses a 64.0-block AABB around the interpolated eye position, then applies an exact Euclidean eye-to-item-center distance check. The boundary is inclusive; candidates beyond 64.0 are rejected.
- Every candidate still uses a direct OUTLINE/NONE block clip from the player's eye to the item center. The player does not need to face the item. A block hit at or before the item suppresses its label.
- Vanilla ItemEntity tracking is six chunks (96 blocks), so the built-in entity tracking lifetime already exceeds the 64-block label radius. Ground Item Clumps continues to send the initial total on START_TRACKING and subsequent authoritative total updates to tracked clients; no reduced-range cache path is introduced.
- The renderer submits its billboard text with `Font.DisplayMode.SEE_THROUGH` and `LightCoordsUtil.FULL_BRIGHT`, then submits a separate `0x40000000` translucent black background behind the text. Styled name and quantity remain opaque white/gold, and no entity shadow or block-light multiplier is applied.

- Final CI: Build #1199 SUCCESS; GameTests #1045 SUCCESS with 269/269 required tests passing in both release and test-100 profiles.


### Hoardhold inventory-conservation verification

- Source implementation commit `db81b3ee4d832a11eea32ee2338410a4cef0dc20`; AV-Build mirror implementation commit `9cf22b86af815f5bee7f7fefd6ca3213931927ce`.
- Build #1237 passed release and test-100. Fabric GameTests #1083 passed 285/285 required tests in both profiles.
- Manual inventory GUI interactions, multiplayer contention, and real save/reload migration remain separate client/runtime checks.


### Hoardhold reserve identity refinement

- Each reserve batch is represented by its own UUID-bearing drawer entry. Equal item/component templates are intentionally retained as separate records.
- Legacy drawer entries without an ID receive a fresh UUID during decoding. Legacy counts are not clamped to the current level capacity.
- Consumption tracking remains exact item + components across the active menu and cursor. Slot transfers/splits/swaps preserve the aggregate and do not request refill.
- A refill request is capped at the observed decrease. Reserve is decremented only by the amount accepted by the destination inventory; a full destination leaves reserve untouched.
- GameTests cover duplicate drawer separation, over-capacity legacy preservation, partial consumption, split/move/swap, and full destination inventory.
