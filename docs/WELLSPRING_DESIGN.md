# Wellspring — Direct Advancement Unlock Design

Status: **ACC — approved by project owner (Usuup), 15 December 2026. Build #420 and GameTest #266 passed (54/54); manual client verification pending.**

## Interaction

- Open the vanilla Talent Advancement screen with `L`.
- Right-click directly on Wellspring I, II, or III.
- The client checks whether `arcanevault:wellspring_vessel` exists anywhere in the player's inventory.
- If no Vessel exists, show `Wellspring Vessel not found in inventory` in the actionbar and do not send a request.
- If the payload channel is available, send `WellspringUnlockPayload` containing the exact Advancement ID that was right-clicked.
- Left-click remains vanilla node selection/navigation. Wellspring does not use a separate selected-node state.

## Server authority

The server remains authoritative and must independently validate, in order:

1. The requested ID is exactly Wellspring I, II, or III.
2. A Wellspring Vessel exists in the player's inventory.
3. The requested level is exactly the next level after the Vessel's stored level.
4. The Vessel has enough stored XP for that level.

XP costs remain:

| Level | Stored XP required |
|---|---:|
| Wellspring I | 1,500 |
| Wellspring II | 3,000 |
| Wellspring III | 5,500 |

Only after every validation passes does the server set the Vessel's stored level, consume the required XP, award the matching Advancement, and send success feedback. Rejected requests consume no XP and do not unlock a node. The existing server receiver and validation service remain the authority; client checks are convenience feedback only.

## Feedback

- Client-side missing Vessel / unavailable network feedback uses the actionbar.
- Server validation failures and success use the existing server actionbar feedback.
- No chat spam is introduced.

## Removed interaction

- No left-click selection state for Wellspring.
- No `SelectedTalentNode` persistence.
- No requirement to close Advancement and right-click the Vessel in Inventory.
- No InventoryScreen / AbstractRecipeBookScreen Vessel click interception.
- No temporary `[Talent click]` or `[Vessel click]` diagnostic logging.

## Scope guard

Do not alter Advancement node positions, canvas coordinates, zoom, tab rendering/hitboxes, vanilla hover detection, or unrelated Alveus behavior as part of this interaction change.
