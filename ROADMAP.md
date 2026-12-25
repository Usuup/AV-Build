# ArcaneVault 3.0.0 — UI/UX Roadmap

**Status:** Phase 1 implementation in progress; this document tracks approved UI work.  
**Source branch:** `develop/3.0.0`  
**Stable baseline:** `stable/2.9.0` is read-only and must not be modified.

This roadmap records the approved direction for the Riftvault and Talent interfaces based on the in-game screenshots and feedback from 25 December 2026. It uses a **Work Breakdown Structure (WBS)**: a tree-shaped decomposition of outcomes into phases and small, verifiable tasks.

## Goals

1. Make Riftvault storage slots visually distinct from the player's inventory.
2. Integrate Riftvault access into the inventory without overlapping vanilla controls or active status-effect panels.
3. Replace the cramped Talent information tooltip/panel with a dedicated ArcaneVault Talent interface while retaining the existing progression and unlock authority.
4. Preserve gameplay, storage, progression, and compatibility behavior while changing presentation and navigation.

## WBS — implementation tree

```text
ArcaneVault UI/UX
|
+-- 1. Riftvault Inventory Experience             [FIRST]
|   |
|   +-- 1.1 Audit current menu, screen, slot coordinates, and inventory mixins [x]
|   +-- 1.2 Render a visible vanilla-style background for every storage slot [x]
|   |       +-- Empty slots must be visible
|   |       +-- Use a chest / ender-chest visual language; no new item or block
|   +-- 1.3 Separate storage and player inventory using vanilla chest layout [x]
|   |       +-- Remove redundant section headings; retain only compact capacity
|   |       +-- "RIFTVAULT STORAGE" header and capacity indicator
|   |       +-- "PLAYER INVENTORY" header
|   |       +-- Clear divider / spacing between the two slot groups
|   +-- 1.4 Add an inventory-side Riftvault tab [in progress]
|   |       +-- Use an Ender Chest item icon with vanilla button styling
|   |       +-- Prefer the right side when safe space exists
|   |       +-- Do not overlap active status-effect icons or panels
|   |       +-- Recalculate available space for different GUI scales / widths
|   +-- 1.5 Implement the compact-screen fallback
|   |       +-- Place the toggle on the left, vertically aligned with inventory
|   |       +-- Opening Riftvault shifts the inventory right to make room
|   |       +-- Closing control remains beside the Riftvault panel
|   +-- 1.6 Return to player inventory on Escape from Riftvault [x]
|   +-- 1.7 Preserve existing server-authoritative menu behavior
|   |       +-- Click, drag, swap, shift-click, and cursor transfers
|   |       +-- UUID-specific persistence and 9-slot-per-level capacity
|   |       +-- Existing Ground Item Clumps behavior remains untouched
|   +-- 1.8 Verify screenshots at multiple GUI scales, alternate resource packs, and with status effects active
|
+-- 2. Dedicated ArcaneVault Talent Interface
|   |
|   +-- 2.1 Design the screen layout before implementation
|   |       +-- Talent graph / node navigation as the primary area
|   |       +-- Persistent detail panel with readable width and height
|   |       +-- Clear status, effect, requirements, and progress sections
|   +-- 2.2 Build a dedicated client screen for ArcaneVault Talent navigation
|   +-- 2.3 Keep vanilla Advancement data as the progression source of truth
|   |       +-- Existing advancement IDs, criteria, rewards, and unlock state
|   |       +-- Existing server-side validation and unlock payloads
|   |       +-- Other vanilla Advancement tabs remain available
|   +-- 2.4 Move the selected node title into the detail panel
|   |       +-- Remove the misplaced bottom-left duplicate title
|   |       +-- No important node name should depend on a tiny floating tooltip
|   +-- 2.5 Preserve node navigation, unlock interactions, and progress visibility
|   +-- 2.6 Verify long descriptions, locked/unlocked states, and GUI scaling
|
+-- 3. UI integration and release verification
    |
    +-- 3.1 Check compatibility with vanilla inventory and status-effect UI
    +-- 3.2 Check keyboard/controller-independent mouse navigation
    +-- 3.3 Check resize, GUI scale, and narrow-window fallback behavior
    +-- 3.4 Run Build + Fabric GameTests (release and test-100)
    +-- 3.5 Inspect packaged JAR and perform manual client visual playtest
    +-- 3.6 Record screenshots, outcomes, and remaining limitations
```

## Execution order and acceptance gates

### Phase 1 — Riftvault Inventory Experience

**Priority:** P0 — start here.

Reason: the current in-game screenshot shows that empty storage slots are not visually apparent, storage and player inventory are hard to distinguish, and the Riftvault button overlaps existing inventory controls. These directly affect basic usability.

Acceptance criteria:

- Every unlocked Riftvault slot has a visible vanilla-style slot background, including empty slots.
- Riftvault and player inventory have separate labels and unmistakable visual boundaries.
- The preferred right-side tab does not overlap status effects or other vanilla UI.
- When the right-side layout cannot fit, the left-side compact fallback shifts the inventory to make room and provides a nearby close toggle.
- Existing storage data, capacity progression, menu interactions, and item conservation remain unchanged.
- Manual screenshots confirm behavior at more than one GUI scale, including a player with active status effects.

### Phase 2 — Dedicated Talent Interface

**Priority:** P1 — begin after Phase 1's layout and interaction behavior are accepted.

The current Advancement screen's small bottom-left title and constrained information panel are not a good long-term reading experience. A dedicated interface is preferred over continually enlarging a tooltip.

Design direction:

- Main region: navigable Talent graph with node connections and clear selected/locked/unlocked states.
- Detail region: wider panel with the node name, status, effect, requirements, and progress.
- Long descriptions must wrap and scroll within the detail region without hiding the selected node or important controls.
- The existing Advancement system remains authoritative for progression. The custom interface is a presentation/navigation layer, not a second progression database.
- Preserve vanilla Advancement access for non-ArcaneVault tabs.

Acceptance criteria:

- Node titles appear beside the detail content, not in the screen's bottom-left corner.
- Long text remains readable at supported GUI scales.
- Unlock requests still go through existing server-side validation.
- Existing advancement progress and unlock state remain consistent before and after reopening the screen.

### Phase 3 — Integration and release verification

**Priority:** P1 — required before declaring the UI work complete.

- Test inventory, Riftvault, status-effect panels, and Talent interface together.
- Test narrow and wide windows, multiple GUI scales, empty/full storage, and maximum seven-row capacity.
- Run both AV-Build workflows and require all release and test-100 jobs to pass.
- Inspect the exact release JAR.
- Manual client playtesting is a separate acceptance gate; successful compilation and GameTests do not prove visual correctness.

## Non-goals and invariants

- Do not add weapons, armor, items, blocks, crafting materials, or crafting stations for this UI work.
- Do not change Riftvault capacity progression or its player-specific storage model.
- Do not alter Ground Item Clumps behavior.
- Do not replace Advancement progression, criteria, rewards, or server validation with a parallel client-owned system.
- Do not modify `stable/2.9.0`.
- Do not modify `oathkeeper_arena.nbt` or the Soul Lantern Wall layout.
- Do not add GitHub Actions workflows to ArcaneVault.
- Do not mirror `CustomAnvilTransaction.java` into AV-Build.

## Change and verification protocol

For every implementation commit:

1. Work only on `develop/3.0.0`.
2. Keep source changes in ArcaneVault.
3. Synchronize the exact source snapshot to AV-Build; update `UPSTREAM_SOURCE_COMMIT` and both Build/GameTest provenance allowlists in the same mirror update.
4. Run Build and Fabric GameTests to completion for both `release` and `test-100`.
5. Inspect the artifact and distinguish automated results from manual client verification.
6. Update this roadmap's checkboxes/status and the changelog only when evidence supports the status.

**Current execution status:** Phase 1 is in progress. Tasks 1.1–1.3 are implemented in source and awaiting automated CI plus manual in-client visual confirmation. Task 1.4 has an initial left-side tab placement; responsive side-by-side expansion and GUI-scale/effect-panel checks remain open. No manual visual acceptance is claimed yet.


## Shared GUI visual standard

All custom ArcaneVault interfaces follow the vanilla-first resource-pack-aware rules in [docs/GUI_STYLE_GUIDE.md](docs/GUI_STYLE_GUIDE.md). Use vanilla GUI textures, GUI-atlas sprites, item icons, and button states wherever suitable; avoid hard-coded panel/slot art and duplicated vanilla textures. This applies to future custom Talent UI as well as Riftvault.

**Latest Riftvault iteration:** section headings have been removed, the screen uses the vanilla generic chest background plus vanilla slot sprite for the seventh row, the Inventory launcher uses an Ender Chest icon, and Escape returns to the player's Inventory. These changes are implemented in source. Build #1264 and Fabric GameTests #1110 passed (268/268 required tests in release and test-100); manual client visual, resource-pack, and Escape-flow verification remain pending.

## Talent Interface — native Button node interaction

- The standalone Talent screen now uses one registered vanilla `Button` widget per Talent node in a fixed-gap grid. Node selection is handled by the widget callback and immediately updates the detail panel.
- The node area uses vertical wheel scrolling only; free panning, zoom, and manual node hit-testing are removed.
- The right-side `UNLOCK` widget reuses the existing client request actions and remains disabled unless the selected node is available and has a supported manual-unlock path. Advancement progress remains server-authoritative.
- Legacy AdvancementScreen / AdvancementTab GUI mixins and their old detail-panel support are removed. Build, GameTests, and manual visual verification are separate acceptance checks.
