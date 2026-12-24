# Ground Item Clumps & Hoardhold — ArcaneVault 3.0.0-A7

## Ground item clumps

- Built-in client labels are shown for every ItemEntity within 64 blocks when its eye-to-item-center OUTLINE/NONE ray has no solid-block obstruction, regardless of crosshair direction. The label uses the clump attachment total when available and otherwise the vanilla stack count.
- Labels render with opaque white item names, opaque gold quantity, full-bright packed light via Minecraft 26.3 `LightCoordsUtil.FULL_BRIGHT`, see-through text rendering, and an explicit vanilla-style translucent nametag background; vanilla `customName` is never modified.

- Active immediately; no Talent unlock or player progression is required.
- Server-side merge radius: 0.75 blocks horizontally and 0.25 blocks vertically.
- Merge identity is exact item identity plus exact component equality (`ItemStack.isSameItemSameComponents`). Pickup-target UUID and Hoardhold provenance are also kept separate so item ownership and reserve eligibility are not mixed.
- Maximum true pile count: 512.
- The visible `ItemStack` always stays within `1..getMaxStackSize()`. The true total is stored in a persistent Fabric entity attachment.
- Picking up a pile offers valid chunks no larger than `getMaxStackSize()`. Any count that cannot fit in the player's inventory remains in the ground entity.
- If the `item_clumps` mod is detected, ArcaneVault disables its own merge, normalization, and pickup interception hooks and delegates ground-entity merging and pickup to that mod.

## Hoardhold

One Utility Talent node, `talent_tree/skill/utility/hoardhold`, supports seven explicit right-click upgrades. The server validates every request; satisfying requirements never upgrades a level automatically.

| Level | Reserve capacity | Requirements for the next click |
|---:|---:|---|
| 1 | 128 | 2 of the five tool Utility Talents; 128 blocks processed |
| 2 | 192 | 384 blocks processed; own 1 Bundle |
| 3 | 256 | 3 tool Utility Talents; 768 blocks processed |
| 4 | 320 | 1,536 blocks processed; own 1 Chest and 1 Hopper |
| 5 | 384 | 4 tool Utility Talents; 2,560 blocks processed |
| 6 | 448 | 4,096 blocks processed; own 1 Shulker Box |
| 7 | 512 | all 5 tool Utility Talents; 6,144 blocks processed |

The five counted tool Talents are Harvester, Smart Mine Selector (SMS), Timber, Veinminer, and Broadwork.

### Reserve drawers and item eligibility

- Exactly two drawers are available per player; each drawer holds one exact item/component identity.
- The capacity values above are the combined item count across both drawers.
- Only stackable raw-material drops explicitly produced by the five tool Utility Talent processing paths are eligible. Hoardhold rejects stacks with FOOD or CONSUMABLE components, as well as every non-stackable stack; this excludes ready-to-eat food, potions, gear, and unrelated dungeon loot.
- The drawer attachment stores a one-count template ItemStack plus a separate integer total. No slot or template stores an over-limit ItemStack count.
- On each server tick, newly available inventory space is replenished from the drawers. This covers item use, discard, and transfers out of the inventory.
- When `keep_inventory=false`, all drawer contents are emitted as valid ground piles at the death position; the attachment is cleared of drawer contents but keeps the player's Hoardhold level and processed-block progress. When `keep_inventory=true`, drawers remain attached across respawn.
- If `item_clumps` is active, ground-entity pickup interception is delegated to it to avoid competing with its virtual mega-stack count. Hoardhold's existing drawers and automatic inventory refill remain active; newly picked-up ground materials are not diverted into Hoardhold while that compatibility mode is active.

### UI and networking

- Hover tooltip remains compact and only shows the node title plus the Left Shift / Left Ctrl hints.
- Left Shift uses the advancement's full description.
- Left Ctrl uses a server-synchronized progress snapshot and renders each requirement as `current/required` in the scrollable lower-right Talent information panel.
- Right-click sends the requested next level to the server. The server revalidates the current level, Talent unlock count, processed-block count, and required inventory items before changing the persistent attachment.

## GameTest coverage

`HoardholdGameTests` covers:
- Clumps active without unlock, capped at 512, and component/item identity separation.
- Entity save/load through the same ValueInput/ValueOutput serialization path used by EntityStorage, while checking the visible stack count remains valid.
- Runtime compatibility predicate for `item_clumps`.
- Explicit Level 1–7 click progression, exact capacities, and non-automatic unlocking.
- Two-drawer capacity, component identity separation, automatic refill after consume/move/discard, and valid template counts.
- Per-player attachment isolation.
- Death drops with keep-inventory on/off while retaining permanent progression.
- Left Ctrl requirement X/N formatting and lower-right panel anchoring.


## 64-block label rendering update

- Candidate search uses a 64.0-block AABB around the interpolated eye position, then applies an exact Euclidean eye-to-item-center distance check. The boundary is inclusive; candidates beyond 64.0 are rejected.
- Every candidate still uses a direct OUTLINE/NONE block clip from the player's eye to the item center. The player does not need to face the item. A block hit at or before the item suppresses its label.
- Vanilla ItemEntity tracking is six chunks (96 blocks), so the built-in entity tracking lifetime already exceeds the 64-block label radius. Ground Item Clumps continues to send the initial total on START_TRACKING and subsequent authoritative total updates to tracked clients; no reduced-range cache path is introduced.
- The renderer submits its billboard text with `Font.DisplayMode.SEE_THROUGH` and `LightCoordsUtil.FULL_BRIGHT`, then submits a separate `0x40000000` translucent black background behind the text. Styled name and quantity remain opaque white/gold, and no entity shadow or block-light multiplier is applied.

- Final CI: Build #1199 SUCCESS; GameTests #1045 SUCCESS with 269/269 required tests passing in both release and test-100 profiles.
