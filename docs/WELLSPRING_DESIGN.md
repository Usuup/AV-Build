> **Historical / superseded for ArcaneVault-Origin 1.0.0:** the Wellspring Vessel progression described below is not active in Origin. Its old item ID is retained only for existing-world compatibility; the Vessel service and recipe are disabled. The active XP bank is Leyline I, whose capacity scales with the number of Leyline-enchanted items carried.

# Wellspring & Alveus — Direct Advancement Unlock

Status: **ACC — VERIFIED IN CLIENT** (Minecraft Java 26.3, 15 December 2026).

This document records the final one-step interaction on the vanilla Advancement screen. The user confirmed the complete client checklist against `AV-test-Wellspring-Direct-Advancement-Unlock.jar`, Build #420, including Wellspring I–III, Alveus, zoom, panning, tabs, nine-slice frame, and End Gateway background.

## Direct interaction

- Open the vanilla Advancement screen with `L`.
- **Wellspring I, II, III:** right-click the exact Wellspring node to request its unlock. Left-click remains vanilla navigation/selection and does not create a persistent Talent selection state.
- **Alveus:** right-click its Advancement node directly; it continues to use its own `AlveusUnlockPayload` and server-side requirements.
- Wellspring client checks whether `arcanevault:wellspring_vessel` exists in the player's inventory. If absent, it displays actionbar feedback and does not send an unlock request.
- When available, the client sends `WellspringUnlockPayload` with the exact clicked Advancement ID.
- The server independently validates the requested ID, Vessel presence, next-level order, and stored XP. It consumes XP and awards only the requested Advancement after all checks pass.
- Server validation failures and success use actionbar feedback. No chat spam is introduced.

## Server authority and XP costs

The server remains authoritative. Client-side inventory checks are convenience feedback only; they do not weaken or replace server validation.

| Level | Stored XP required |
|---|---:|
| Wellspring I | 1,500 |
| Wellspring II | 3,000 |
| Wellspring III | 5,500 |

Rejected requests consume no XP and do not unlock a node. On success, the required stored XP is consumed, the Vessel remains in inventory, and its stored progress is reset according to the existing service behavior.

## Removed legacy interaction

- Two-step left-click node selection followed by right-clicking the Vessel in Inventory.
- `SelectedTalentNode` and its disconnect reset.
- `WellspringVesselInventoryClickMixin`, `InventoryScreenSlotAccessor`, and their Mixin registrations.
- Inventory click interception for Wellspring.
- Temporary `[Talent click]` / `[Vessel click]` diagnostics and the old selected-node status panel.

Right-clicking the Vessel in Inventory no longer unlocks Wellspring.

## Preserved Advancement GUI behavior

The direct-unlock change does not replace or redesign the vanilla Advancement GUI work. The following were confirmed in the same client verification:

- Dynamic canvas and node hit detection.
- Ctrl + mouse-wheel zoom from 0.5× to 1.6×.
- Canvas panning.
- Top-tab switching and tab hitboxes.
- Nine-slice frame and atlas UV rendering.
- Talent End Gateway background.
- Alveus direct-right-click request path.

## Automated verification

- [Build #420](https://github.com/Usuup/AV-Build/actions/runs/49455175601) — passed; release-profile JAR artifact was produced by the then-current mirror workflow.
- [GameTest #266](https://github.com/Usuup/AV-Build/actions/runs/49455175657) — passed, all 54 required tests.
- [Build #421](https://github.com/Usuup/AV-Build/actions/runs/49455565341) — passed on the mirror documentation/workflow follow-up snapshot.
- [GameTest #267](https://github.com/Usuup/AV-Build/actions/runs/49455565516) — passed on the same follow-up snapshot.
- The Build #420 JAR inspection recorded the expected direct-unlock classes and absence of the obsolete selection/inventory-click classes.

## Manual client verification

**Status: VERIFIED IN CLIENT — user-confirmed, 15 December 2026.**

- [x] Right-click Wellspring I with Vessel and sufficient stored XP.
- [x] Right-click Wellspring II/III and verify level-order validation.
- [x] Verify Vessel presence and XP requirements across Wellspring I–III.
- [x] Verify direct right-click on Alveus.
- [x] Verify right-clicking the Vessel in Inventory does not trigger unlock.
- [x] Verify Advancement zoom from 0.5× to 1.6×.
- [x] Verify canvas panning and top-tab switching.
- [x] Verify nine-slice frame and End Gateway background.

This client status is based on the project owner's explicit in-game confirmation. Dedicated-server startup and multiplayer compatibility remain separate verification states and are not claimed by this document.
