# ERROR_LESSONS

## Historical — Better Advancements Talent selection integration

**Status:** superseded by the 2026-12-14 architecture migration. Better Advancements is no longer a supported ArcaneVault integration.

### Environment and artifact examined

- Minecraft Java 26.3
- Fabric Loader 0.20.1
- ArcaneVault 2.0.0
- Better Advancements 0.6.0.81 (Fabric)
- Better Advancements source commit: `aeb99d07e624336c62559a0555b45d1d64d41d2c`
- ArcaneVault Build #352 artifact: `AV-test-Oathstrike-1-5-2.0.0`
- Build #352 JAR SHA-256: `2193e59417aa5e9f26d3b8f4f3203da34238c318716f785ede2e1dd6424bc9b2`
- Source snapshot used by Build #352: `4da9167020da422169a56487e6bc7bf269f4e103`

### Findings

1. The JAR hash was verified against the artifact downloaded from GitHub Actions Build #352. The Better Advancements screen mixin, screen accessor, tab accessor, and Better Advancements mixin registration were present in that artifact.
2. The Better Advancements mod ID was `betteradvancements`; the optional mixin plugin's mod-presence check used the correct ID.
3. Better Advancements 0.6.0.81 calculated its window origin using `SIDE + (width - internalWidth) / 2` and `TOP + (height - internalHeight) / 2`. ArcaneVault's offsets (30 and 40) matched those constants.
4. Better Advancements rendered tooltips by subtracting `left + PADDING` and `top + 2 * PADDING`, then called `BetterAdvancementWidget.isMouseOver(..., zoom)`.
5. The confirmed source-level event-handling defect was that the Wellspring left-click branch updated `SelectedTalentNode` but returned without setting the cancellable callback's return value. The same click could continue through the remaining click handlers.
6. The corrected historical Better Advancements branch consumed the selection click with `cir.setReturnValue(true)`. This fix is retained as a lesson, not as an active dependency.

---

## Architecture migration — vanilla AdvancementsScreen Talent interface (2026-12-14)

**Status:** source implementation complete; Build/GameTest and manual client verification pending.

### Approved architecture

- Use Minecraft's vanilla `AdvancementsScreen` opened with `L` as the Talent interface.
- Remove Better Advancements as a compile-time target, runtime suggestion, Mixin target, accessor, and optional Mixin plugin condition.
- Keep the existing vanilla Advancement root and tab system.
- Wellspring I/II/III: left-click selects exactly one node; the selected node gets a visible outline and an actionbar instruction. Right-clicking Wellspring Vessel in inventory continues to request one level, with server-side validation.
- Alveus: right-click its node directly to request unlock; server-side requirements remain authoritative.
- Do not modify Oathstrike, Quarry, Leyline, or Preservation.

### Minecraft 26.3 bytecode verification

The mapped Minecraft 26.3 classes were inspected with `javap -constants -c -p` against the actual compile classpath on the public AV-Build runner. The audit confirmed the following method bodies and invocation order:

- `AdvancementsScreen.repositionElements` centers the vanilla panel using constants 252 and 140. `mouseClicked` independently recalculates the tab hit-test origin using those same dimensions.
- `AdvancementsScreen.extractWindow` blits `textures/gui/advancements/window.png` from UV (0,0), destination 252 × 140, texture size 256 × 256. The title is rendered separately at the original inset, so it remains at (left + 8, top + 6).
- `AdvancementsScreen.extractInside` renders the canvas at inset (9,18), with inside dimensions 234 × 113; the empty-state text uses center offsets 117 and 56.
- `AdvancementsScreen.extractTooltips` translates the graphics matrix to (left + 9, top + 18) before calling the selected tab's tooltip renderer.
- `AdvancementTab.extractContents` enables scissor for 234 × 113, centers the root at (117,56), draws 16 × 16 background tiles across loop bounds -1..15 and -1..8, then renders connectivity and widget states.
- `AdvancementTab.tick` checks mouse bounds against 234 × 113 and passes the relative mouse coordinates with `scrollX/scrollY` to `AdvancementWidget.isMouseOver`.
- `AdvancementTab.scroll` uses 234 × 113 for clamping. `canScrollHorizontally` and `canScrollVertically` use those same viewport dimensions.
- `AdvancementTab.extractTooltips` calls `AdvancementWidget.extractHover`; its vertical placement uses the 113-pixel vanilla canvas boundary.
- `AdvancementsScreen.mouseScrolled` passes wheel deltas multiplied by 16 to `AdvancementTab.scroll`; mouse dragging also calls the same scroll method.
- `AdvancementTabType` uses tab dimensions 28 × 32 and max 8 for ABOVE/BELOW, and 32 × 28 and max 5 for LEFT/RIGHT. RIGHT tabs use x=248; BELOW tabs use y=136. The last-tab sprite checks the enum's `max` field.

### Implementation rules

- Dynamic window width/height use 85% of the GUI-scaled viewport, with vanilla 252 × 140 as the preferred minimum. If the actual viewport is smaller than that minimum, fit to the viewport instead of allowing negative origins.
- The window frame uses fixed 24 × 24 corners and 16-pixel tiled edge strips. The transparent center is not redrawn over the tree. The title stays at its vanilla inset.
- Tab edge offsets and per-edge capacity are derived from dynamic window dimensions. Base capacities remain 8 top/bottom and 5 left/right at vanilla 252 × 140.
- The inside scissor and background tile loops use the actual dynamic inside dimensions.
- Tree centering uses the zoom-adjusted visible canvas center (inside dimensions divided by zoom), not the raw screen-pixel center.
- Rendered connectivity and widgets are scaled around the canvas origin. The background remains viewport-sized and unscaled.
- Mouse coordinates are divided by zoom before vanilla tab hit testing. The same zoom-adjusted visible dimensions are used for bounds checks, scroll clamping, and scroll capability checks.
- Scroll and drag deltas are divided by zoom, preserving screen-space panning speed.
- Hover rendering and its tooltip use the same matrix transform as the tree; the tooltip's screen-edge decision is adjusted for the zoomed canvas.
- Ctrl + mouse wheel changes zoom from 0.5× to 1.6× in 0.1× steps and adjusts scroll offsets so the point beneath the cursor remains anchored.
- The Talent End Gateway background replaces the vanilla tile loop with one fill covering the complete dynamic canvas. Non-Talent tabs keep their vanilla background.
- The old fixed-position Talent tooltip override was removed because it prevented hover tooltips from following zoomed nodes.
- The selection outline is drawn around the actual 26 × 26 advancement frame, not the widget's outer origin.
- `LocalPlayer.displayClientMessage(Component, boolean)` is not present in 26.3. The selection instruction uses `Minecraft.getInstance().gui.hud.setOverlayMessage(Component, boolean)`.

### Source changes

- Better Advancements compile-only dependency, metadata suggestion, mixins/accessors, and conditional plugin were removed.
- Vanilla Advancement window, tab positions, tab capacity, inside canvas, background tiling, hover, scroll, and tooltip paths now share the responsive geometry and zoom state.
- Added the nine-slice frame, cursor-anchored Ctrl + wheel zoom, zoom-aware hover and panning, dynamic tab capacity, and full-canvas End Gateway background.
- Wellspring selection feedback and visual outline are retained. Alveus direct right-click and Vessel unlock payload/server validation are unchanged.
- No Oathstrike, Quarry, Leyline, or Preservation gameplay files were changed.

### Verification checklist

- [ ] Build through `Usuup/AV-Build` only; never run Build/GameTest workflows in the private source repository.
- [ ] Run all GameTests and inspect the exact resulting JAR and metadata.
- [ ] Inspect the JAR for absence of Better Advancements references/classes and presence of all vanilla layout/zoom mixins.
- [ ] Launch Minecraft 26.3 client and test `L`, large responsive panel, 9-slice frame, title position, and tab placement.
- [ ] Test Ctrl + Scroll in/out at minimum, default, and maximum zoom; verify the cursor anchor does not jump.
- [ ] Test normal scroll and drag panning at every zoom level.
- [ ] Test node hover, tooltip placement, Wellspring I/II/III selection and highlight, then right-click Vessel to unlock one level.
- [ ] Test Alveus direct right-click and its Wellspring I + 3,000 Vessel XP requirements.
- [ ] Test small and wide windows, multiple GUI scales, resize, tab switching, and screen close/reopen.
- [ ] Confirm Oathstrike, Quarry, Leyline, and Preservation regressions are absent.

Do not mark the migration 100% complete until the exact client GUI and interaction checks are confirmed in-game.


## Client regression — vanilla Talent hover and frame atlas (2026-12-14)

**Reported on Build #363:** Talent node icons rendered at one location but hover/click hit-tests resolved elsewhere; the expanded panel also showed a dark right-side strip and a degraded/dark frame.

### Root-cause candidates confirmed in source audit

1. Click handling read the tab's mutable `hovered` field directly and had no explicit shared contract with the last completed vanilla hit-test. The click path must consume a centralized `TalentHoverTracker` result captured immediately after `AdvancementTab.tick`; it must not reconstruct screen-space coordinates independently.
2. The 9-slice frame incorrectly derived right and bottom source UV coordinates from the expanded destination width/height (`u + width - corner`, `v + height - corner`). The source atlas remains the vanilla 252x140 frame regardless of destination dimensions. Expanded destination sizes therefore sampled outside the intended frame region, producing invalid/dark border pixels and seams.
3. The canvas geometry contract is `insideLeft = left + 9`, `insideTop = top + 18`, `insideWidth = windowWidth - 18`, and `insideHeight = windowHeight - 27`. The right and bottom edges must be derived from those same values.

### Patch applied

- Added `client/TalentHoverTracker` as the single source of truth for the last hit-tested widget and its owning tab.
- `AdvancementTabZoomMixin.tick` captures the exact `hovered` widget after vanilla's zoom-adjusted hit-test completes.
- `AdvancementsScreenWellspringMixin.mouseClicked` reads only the tracker for the selected tab; it no longer independently calculates a screen-space hitbox. Existing Wellspring actionbar/selection and Alveus direct-right-click behavior remain intact.
- Fixed 9-slice source UVs to use the fixed vanilla atlas coordinates: right edge U=228 and bottom edge V=116 for 24px corners in the 252x140 source region. Destination width/height remain dynamic.
- The frame blit uses the normal white-tinted GuiGraphicsExtractor blit path; no dark tint is applied.

### Verification required

- [ ] Build and all GameTests pass on public AV-Build.
- [ ] Inspect final JAR for tracker class and updated mixins.
- [ ] In client, hover and click Wellspring I/II/III and Alveus at zoom 0.5x, 1.0x, and 1.6x.
- [ ] Verify cursor hit-test remains aligned after panning and tab switching.
- [ ] Verify all four frame edges, corners, and right-side canvas edge have no dark seam/gap.
- [ ] Re-test Vessel unlock and Alveus server validation.

Do not mark client verification complete until these tests are repeated in-game.


## Client regression — Talent hover coordinate fallback (2026-12-14)

**Status:** source patch applied; public Build/GameTest and in-game client verification pending.

### Audit clarification

- `AdvancementsScreenWindowMixin` replaces the 252 × 140 constants used by `repositionElements`; the resulting `leftPos` and `topPos` are the dynamic window origin, not the old vanilla-sized origin.
- Vanilla's `AdvancementsScreen.extractTooltips` path derives the tab mouse coordinates from the inside origin at `leftPos + 9` and `topPos + 18`. The patch now centralizes those offsets as `AdvancementScreenLayout.insideLeft(leftPos)` and `insideTop(topPos)`, and uses the same helpers for zoom anchoring and click fallback.
- Important coordinate-space distinction: `insideWidth/insideHeight` are screen-space dimensions. `visibleWidth/visibleHeight` are tree-space dimensions after dividing by zoom. They must not be forced equal except at 1.0× zoom; doing so would break hover bounds, centering, and scroll clamping at other zoom levels. Keep `ceil(insideDimension / zoom)` for tree-space bounds.
- The vanilla `AdvancementTab.tick` hit-test may not have refreshed the tracker at the instant a click event arrives. Therefore a null tracker result now triggers a synchronous fallback over the tab's own `widgets` map, using the same `AdvancementWidget.isMouseOver(scrollX, scrollY, mouseX, mouseY)` method and integer scroll offsets as the vanilla path.
- Both the normal tick path and click fallback unscale local canvas coordinates with floor rounding, avoiding inconsistent truncation around pixel boundaries.
- A left-click inside the actual canvas that hits no node now displays a short actionbar diagnostic; clicks outside the canvas are not treated as node misses.

### Patch applied

- Added the `widgets` accessor to `AdvancementTabAccessor`.
- Added shared dynamic inside-origin helpers to `AdvancementScreenLayout`.
- Updated `AdvancementsScreenZoomMixin` to use the shared inside-origin helpers for cursor-anchored zoom.
- Updated `AdvancementsScreenWellspringMixin` with a direct widget hit-test fallback and a no-node canvas feedback message.
- Updated `AdvancementTabZoomMixin` to use the same floor rounding for the vanilla tick hit-test.
- No Wellspring unlock validation, Alveus server requirement, Oathstrike, Quarry, Leyline, or Preservation logic was changed.

### Verification required

- [ ] Build the exact patched source snapshot through public `Usuup/AV-Build`.
- [ ] Run all GameTests and inspect the resulting JAR for the new widget accessor and updated mixins.
- [ ] Test hover and left-click on Wellspring I/II/III at zoom 0.5×, 1.0×, and 1.6×.
- [ ] Test click fallback immediately after moving the cursor, including after panning and tab switching.
- [ ] Verify a click in empty canvas shows the diagnostic, while a click outside the canvas does not.
- [ ] Re-test right-click Wellspring Vessel and direct right-click Alveus.
- [ ] Do not mark the GUI regression fully fixed until client-side manual checks are confirmed.

## Client regression — migrate Talent click handling to Fabric Screen API (2026-12-14)

**Status:** Fabric event listener added; Build/GameTest and client verification pending.

### Important 26.3 method audit

- The Minecraft 26.3 mapped API documentation lists AdvancementsScreen.mouseClicked(MouseButtonEvent, boolean) and AdvancementsScreen.mouseScrolled(double, double, double, double) as methods declared by AdvancementsScreen. Therefore, the claim that these two methods are simply inherited from Screen is not supported by the 26.3 API documentation.
- Nevertheless, the Talent click path has been moved off the Mixin injection and onto Fabric's per-screen ScreenMouseEvents.allowMouseClick event, registered from ScreenEvents.AFTER_INIT. This provides an independent input entry point and makes the event invocation observable in the log.
- AdvancementsScreenZoomMixin continues to target mouseScrolled; the 26.3 API lists that method on AdvancementsScreen, so it is not removed as an inherited-method target.
- AdvancementsScreenWindowMixin continues to target the screen's own repositionElements, extractInside, and extractWindow methods. Its old click-constant modifiers were removed because click interception and click-coordinate handling now belong to the Fabric event listener.

### Patch applied

- Added client/TalentScreenMouseEvents, registered by ArcaneVaultClient during client initialization.
- ScreenEvents.AFTER_INIT registers ScreenMouseEvents.allowMouseClick(screen) only when the initialized screen is AdvancementsScreen.
- The listener directly tests the click against the selected tab's AdvancementWidget map using the current zoom and scroll state; it no longer depends on TalentHoverTracker or the old AdvancementsScreenWellspringMixin.mouseClicked injection.
- A Wellspring I/II/III left-click sets SelectedTalentNode, shows the selection actionbar, and returns false from the allow event to consume the click before vanilla can begin a drag.
- A left-click on another Talent node is also consumed and shows a short detection message.
- A right-click on Alveus sends the existing AlveusUnlockPayload, clears Wellspring selection, and consumes the click. If the channel is unavailable, the listener reports that instead of silently allowing the click through.
- A left-click in empty canvas displays 'Talent click received — no node detected'; it is allowed through so normal canvas interactions remain available.
- Added AdvancementsScreenAccessor for the selected tab and dynamic screen origin.
- Removed AdvancementsScreenWellspringMixin from the active Mixin configuration and removed its obsolete source file.
- No Wellspring server validation, Vessel unlock flow, Oathstrike, Quarry, Leyline, or Preservation behavior was changed.

### Verification required

- [ ] Build the exact patched source snapshot on public Usuup/AV-Build.
- [ ] Run all GameTests and inspect the exact resulting JAR.
- [ ] Confirm the client log prints '[Talent input] Fabric mouse-click listener registered' when the Advancement screen opens.
- [ ] Left-click Wellspring I/II/III and confirm the selection actionbar and visible outline.
- [ ] Click empty canvas and confirm the no-node diagnostic; verify ordinary pan still works.
- [ ] Right-click Alveus and confirm the unlock request is sent and server validation remains authoritative.
- [ ] Re-test Wellspring Vessel right-click unlock.
- [ ] Do not mark the GUI regression fully fixed until the user confirms these in-game checks.

## Regression investigation — restore historical vanilla hover hit-test (2026-12-14)

**Status:** source patch applied; public Build/GameTest and in-game verification pending.

### Historical comparison

The earlier `feature/oathstrike-levels-1-5` implementation of `AdvancementsScreenWellspringMixin` did not reconstruct a widget hitbox from screen coordinates. It read the active tab's `hovered` widget through `AdvancementTabAccessor.arcanevault$getHovered()`, then matched the resulting `AdvancementHolder.id()`. The current listener introduced a second, independent hit-test by iterating the widget map and calling `AdvancementWidget.isMouseOver` itself.

That is a real architectural divergence from the previously working implementation. It does not, by itself, prove which individual offset caused the regression, but it makes the duplicate click-side hit-test the first thing to remove.

### Render and hit-test coordinate contract

- `AdvancementsScreen.extractTooltips` moves the render origin to the inside canvas at `leftPos + 9`, `topPos + 18`.
- `AdvancementTab.extractContents` centers the tree using the viewport dimensions. On its first centered pass, the tab's `centered` state initializes `scrollX/scrollY` from the tree bounds and the current zoom-adjusted visible viewport.
- Connectivity and widget rendering are scaled by `AdvancementZoomState.getZoom()` around that canvas origin.
- `AdvancementsScreen` supplies mouse coordinates relative to the inside canvas to `AdvancementTab.tick`. `AdvancementTabZoomMixin.tick` converts those coordinates to tree-space with floor rounding: `floor(relativeMouse / zoom)`.
- Vanilla's `AdvancementTab.tick` then performs the authoritative widget hit-test using its current `scrollX/scrollY`. The centering offset is already represented by those scroll values; subtracting the viewport center again in a second click transform would double-apply centering.
- Therefore the reliable click result is the same widget produced by `AdvancementTab.tick`, not a second reconstruction in the Screen API listener.

### Patch applied

- `TalentScreenMouseEvents` now reads `TalentHoverTracker.getHovered(selectedTab)`, with the tab's vanilla `hovered` accessor as a fallback. This restores the historical source of the selected widget while retaining Fabric's `allowMouseClick` event and click consumption.
- Removed the listener's independent widget-map loop and duplicate `isMouseOver` hit-test.
- Added one `LOGGER.info` line per click in `AdvancementsScreen`. It records screen click coordinates, inverse-zoomed canvas coordinates, current `scrollX/scrollY`, zoom, `wellspring_1` widget coordinates, and the hovered node ID (or `NONE`).
- The logged canvas coordinates use the exact same origin and floor-unscale rule as `AdvancementTabZoomMixin.tick`. The tab's centering and scroll values are not subtracted twice.
- Wellspring selection, outline state, Vessel unlock flow, Alveus payload, and server validation are unchanged.

### Verification required

- [ ] Build the exact source snapshot through public `Usuup/AV-Build`.
- [ ] Run all GameTests and inspect the resulting JAR and mixin registration.
- [ ] In-game, confirm the listener registration log appears when opening the Advancement screen.
- [ ] Click Wellspring I/II/III and Alveus at 0.5×, 1.0×, and 1.6× zoom, including after panning and the first centered render.
- [ ] Compare the single `[Talent click]` log line with the visible node and its widget coordinates.
- [ ] Verify empty-canvas clicks still permit normal panning.
- [ ] Do not mark the regression fully fixed until the user confirms client-side testing.


## Client regression — dynamic Advancement canvas hover and tab-click passthrough (2026-12-15)

**Status:** source patch applied; public Build/GameTest and in-game verification pending.

### Confirmed failure pattern from user-provided latest.log

- A node click inside the old 234 × 113 vanilla viewport resolves correctly.
- A node click at larger tree-space coordinates such as (253, 166) resolves to `NONE`.
- Clicking an Advancement tab while the previously hovered Talent node remains selected is also blocked by the Talent listener.

### Root cause and corrections

1. **Fixed hover viewport.** Vanilla `AdvancementTab.tick` contains a hard-coded 234 × 113 hover gate. The earlier constant modifier did not provide a sufficiently explicit final guarantee for the final `hovered` state. `AdvancementTabZoomMixin` now recomputes the final hovered widget at the end of `tick` using:
   - `visibleWidth = ceil(insideWidth / zoom)`
   - `visibleHeight = ceil(insideHeight / zoom)`
   - tree-space mouse coordinates already unscaled by the same `floor(relativeMouse / zoom)` rule as the render transform
   - `Mth.floor(scrollX/scrollY)` and vanilla `AdvancementWidget.isMouseOver`
   The result is assigned to the tab's actual `hovered` field and captured by `TalentHoverTracker`. This explicitly replaces the old viewport gate, including when the pointer is beyond 234 × 113.

2. **Tab click passthrough.** The Fabric `allowMouseClick` listener previously inspected the last hovered widget without first checking whether the click was inside the inner canvas. A stale hovered Talent node could therefore cause a click on a frame/tab outside the canvas to be consumed as a Talent click. The listener now immediately returns `true` for clicks outside `insideLeft..insideRight` and `insideTop..insideBottom`, allowing vanilla `AdvancementsScreen.mouseClicked` and its tab hit-tests to run. Existing dynamic tab rendering and hitbox positioning share `AdvancementScreenLayout.windowWidth/windowHeight` through `AdvancementTabTypeLayoutMixin.getX/getY` and `AdvancementsScreenWindowMixin.repositionElements`; do not revert either path to vanilla 252 × 140 offsets.

3. **Persistent visible selection feedback.** The actionbar overlay is hidden behind the Advancement screen. The listener now registers `ScreenEvents.afterExtract` for Advancement screens and draws a dark, high-contrast, word-wrapped status panel directly over the canvas:
   `Selected: Wellspring I — Right-click Wellspring Vessel in inventory`
   The level changes for Wellspring II/III. The existing double-outline mixin remains responsible for highlighting the selected node.

### Verification checklist

- [ ] Build the exact patched source snapshot through public `Usuup/AV-Build`.
- [ ] Run all Minecraft 26.3 Fabric GameTests and inspect the exact resulting JAR.
- [ ] Test node hover/click at tree-space coordinates beyond 234 × 113, including around (253, 166).
- [ ] Test zoom 0.5×, 1.0×, and 1.6×, before and after panning and first centered render.
- [ ] With a Talent node hovered, click each Advancement tab near all four window edges; confirm tab changes and no Talent action is triggered.
- [ ] Confirm Wellspring selection status is visible above the Advancement screen and the selected node has the high-contrast outline.
- [ ] Right-click Wellspring Vessel in inventory and verify the existing unlock validation still works.
- [ ] Right-click Alveus and verify the existing unlock payload/server validation.
- [ ] Do not mark the GUI regression fully fixed until the user confirms client-side testing.


## Client regression — Wellspring Vessel click feedback and Advancement tab edge hitboxes (2026-12-15)

**Status:** source patch applied; public Build/GameTest and manual client verification pending.

### Audit findings

1. The previous `WellspringVesselInventoryClickMixin` only injected into `slotClicked` and silently returned when no Wellspring node was selected or when the payload channel was unavailable. It did not report the Vessel's stored XP or compare the selected node with the Vessel's next unlock level. This made a valid right-click indistinguishable from a click that never reached the handler.
2. The Vessel click is now intercepted at the head of `AbstractContainerScreen.mouseClicked(MouseButtonEvent, boolean)`, before vanilla inventory actions and third-party slot helpers. It resolves the slot using vanilla's coordinate-aware `getHoveredSlot(mouseX, mouseY)` invoker and only consumes a right-click on the Wellspring Vessel in the player InventoryScreen. Other slots and other mouse buttons remain vanilla behavior.
3. Client feedback is emitted to the chat as a client system message for no selection, invalid unlock order, insufficient Vessel XP, unavailable networking, and a sent unlock request. XP and level checks are read from the clicked Vessel stack using the same shared helpers/constants as the server service; the server remains authoritative and performs the final validation and consumption.
4. The prior Advancement tab hit-test trusted the arguments supplied by vanilla's click path. The mixin now resolves the active AdvancementsScreen's actual `leftPos/topPos`, then calculates the tab rectangle from the same dynamic `getX(index)/getY(index)` and tab width/height used by rendering. This keeps edge tabs and their hitboxes aligned after the responsive window layout changes.

### Manual verification checklist

- [ ] Right-click a Vessel with no selected Talent node; chat reports `[ArcaneVault] No Wellspring node selected.` and the Vessel does not move.
- [ ] Select Wellspring II/III while the Vessel is at level 0; chat identifies the earlier Wellspring level that must be unlocked first.
- [ ] Select the next Wellspring level with insufficient XP; chat shows the exact current and required XP values.
- [ ] Select the next level with enough XP; chat reports the unlock request, then the server confirms success or reports its authoritative rejection.
- [ ] Confirm the log includes `[Wellspring Vessel] Inventory right-click detected` for each right-click on the Vessel.
- [ ] Test the Vessel right-click with Inventory Profiles Next and Mouse Tweaks enabled; confirm the request feedback appears and ordinary inventory clicks remain unaffected.
- [ ] Click Advancement tabs along the top edge, including near screen Y=3; confirm the active tab changes and the rendered tab rectangle matches the hitbox.
- [ ] Test top, bottom, left, and right tabs at multiple GUI scales and after resizing the game window.
- [ ] Do not mark either regression fully fixed until the user confirms the in-game checks.

### 26.3 mapped client API correction

- The first CI compile caught two client API names that differ from the older/NeoForge examples: the active screen is read with `Minecraft.getInstance().gui.screen()`, not a `Minecraft.screen` field; chat is accessed through `Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(...)`, not `Gui.getChat()`.
- Correct both references before rerunning Build and GameTests. This is a compile-time API correction only; it does not change the click or hit-test behavior.


## Client regression — InventoryScreen inherits recipe-book click handler (2026-12-15)

**Status:** source correction applied; public Build/GameTest and manual client verification pending.

### Confirmed 26.3 method dispatch

- Minecraft 26.3's mapped API lists `AbstractContainerScreen.mouseClicked(MouseButtonEvent, boolean)`, but the player `InventoryScreen` inherits its implementation from `AbstractRecipeBookScreen`, not directly from `AbstractContainerScreen`.
- The previous Mixin targeted `AbstractContainerScreen.mouseClicked`. Since Mixin injections attach to the method declared on the target class and are not inherited by overriding methods, the injection could be skipped for the actual E-key inventory screen. This explains why Build #411 could compile successfully while the user saw no Vessel handler log or chat feedback.
- The exact click-coordinate slot lookup remains valid: 26.3 exposes the private `AbstractContainerScreen.getHoveredSlot(double, double)` method. The invoker calls it with the current `MouseButtonEvent.x()/y()`, avoiding reliance on a stale render-frame `hoveredSlot`.

### Patch applied

- Retargeted `WellspringVesselInventoryClickMixin` to `AbstractRecipeBookScreen`, where the inherited player InventoryScreen click method is actually dispatched.
- Added an info log for every right-click reaching this recipe-book inventory screen, including runtime screen class, mouse coordinates, and whether it is the player InventoryScreen.
- Added a second log for the resolved slot index, item registry ID, and whether the item is the Wellspring Vessel. A recognized Vessel also logs the active selected Talent and logs when the `WellspringUnlockPayload` is sent.
- A Vessel click is consumed at the head of the actual inventory handler, before vanilla item movement and inventory helper logic. Other slots and other mouse buttons continue through normal behavior.
- Kept the existing client chat feedback and server-authoritative unlock checks. No Advancement screen, zoom, tab, node hit-test, Talent selection, or server unlock logic was changed.

### Manual verification checklist

- [ ] Right-click any item in E inventory; log shows `[Vessel click] right-click reached` and resolved slot/item.
- [ ] Right-click Wellspring Vessel; log shows `vessel=true` and chat shows the relevant feedback.
- [ ] With no Talent selected, confirm `[ArcaneVault] No Wellspring node selected.`
- [ ] Select Wellspring I with insufficient XP; confirm exact current/required XP feedback.
- [ ] Select Wellspring II/III out of order; confirm the prior level requirement.
- [ ] With enough XP, confirm `sent WellspringUnlockPayload`, client "Unlocking..." feedback, and server unlock confirmation.
- [ ] Repeat with Inventory Profiles Next and Mouse Tweaks enabled.
- [ ] Confirm ordinary item right-clicks and left-click inventory behavior remain unchanged.
- [ ] Reconfirm Advancement tabs and Wellspring node selection remain working; no Advancement code was changed in this patch.
- [ ] Do not mark the client regression fully fixed until user confirms in-game results.


## Client regression — persist Wellspring selection and move Vessel feedback to actionbar (2026-12-15)

**Status:** source correction applied; public Build/GameTest and manual client verification pending.

### Confirmed failure pattern from Build #416 latest.log

- Advancement logged a successful match for `arcanevault:talent_tree/passive/resource/wellspring_1`.
- Inventory logged `slot=37 item=arcanevault:wellspring_vessel vessel=true`.
- Vessel handling then read `selected=null`. The failure is between node matching and shared selection state, not in hitboxes or slot detection.

### Patch applied

- `TalentScreenMouseEvents` logs `[Talent click] stored=<id>` immediately after storing the clicked node.
- `SelectedTalentNode` explicitly saves valid Wellspring I/II/III IDs and logs requested/stored values. Non-Wellspring IDs are ignored rather than clearing a prior Wellspring selection.
- Explicit `clear()` calls are logged. There is no screen-close/Esc reset, so closing Advancement does not clear the static selection.
- All Vessel feedback (no selection, unlock order, already unlocked, insufficient XP, networking unavailable, and unlock request) now uses `Minecraft.gui.hud.setOverlayMessage(...)` instead of chat.
- Vessel click interception, slot lookup, item recognition, XP/level validation, payload, Advancement coordinates, zoom, tabs, and node hit-test are unchanged.

### Manual verification

- [ ] Click Wellspring I/II/III; confirm saved/stored logs match.
- [ ] Press Esc, open inventory, right-click Vessel; confirm `selected=<same id>`.
- [ ] Confirm all Vessel feedback appears in the actionbar and does not add chat lines.
- [ ] Test no selection, insufficient XP, out-of-order, already unlocked, unavailable networking, and successful request.
- [ ] Confirm tabs, zoom, node matching, and Vessel slot detection remain unchanged.
- [ ] Do not mark fully fixed until client-side confirmation.


## Design change — direct right-click Wellspring Advancement unlock (2026-12-15)

**Status:** source implementation complete; Build #420 and GameTest #266 passed (54/54); manual in-game client verification pending.

### Approved interaction

- Right-click Wellspring I, II, or III directly in the vanilla Advancement screen.
- The client checks the player's inventory for a Wellspring Vessel and sends `WellspringUnlockPayload` with the exact clicked Advancement ID.
- The server independently validates the requested node, Vessel presence, next-level order, and stored XP before consuming XP and awarding the Advancement.
- Client missing-Vessel/network feedback and server validation/success feedback use the actionbar.

### Removed

- The two-step left-click selection plus InventoryScreen Vessel right-click flow.
- The `SelectedTalentNode` class and disconnect reset.
- The `WellspringVesselInventoryClickMixin` and its slot accessor / mixin registrations.
- Temporary `[Talent click]` and `[Vessel click]` diagnostics and the old persistent selected-node status panel.

### Scope preserved

- Advancement hover detection, canvas bounds, coordinates, zoom, tabs, and tab hitboxes are unchanged.
- Existing `WellspringVesselService.unlock` remains server-authoritative; no server validation or XP cost rules are weakened.
- Alveus retains its separate direct-right-click payload behavior.

### Automated verification

- [x] Build #420 passed: https://github.com/Usuup/AV-Build/actions/runs/49455175601
- [x] GameTest #266 passed: 54/54 required tests: https://github.com/Usuup/AV-Build/actions/runs/49455175657
- [x] JAR inspected: no SelectedTalentNode, WellspringVesselInventoryClickMixin, or InventoryScreenSlotAccessor classes; no temporary [Talent click]/[Vessel click] diagnostics.

### Manual verification checklist

- [ ] Right-click Wellspring I/II/III with a Vessel; verify the matching payload request reaches the server.
- [ ] Right-click without a Vessel; verify actionbar feedback and no payload.
- [ ] Test insufficient XP, Wellspring II/III out of order, and already-unlocked levels; verify server rejection consumes no XP.
- [ ] With sufficient XP, verify only the next level unlocks and the correct XP cost is consumed.
- [ ] Confirm Vessel right-click in Inventory no longer triggers a Wellspring unlock.
- [ ] Confirm Advancement left-click, zoom, tabs, node hover detection, and Alveus remain functional.
- [ ] Do not mark client behavior fully verified until the user confirms the in-game test.


---

### ArcaneVault 2.7.0 — Kesalahan AV-016 — 18/12/2026

**Title:** Stage 3 Encounter Tick Infinite Iteration / Watchdog Freeze

**Status:** Source hotfix committed; Build #627 **SUCCESS**; GameTest #473 **SUCCESS (135/135)**. Dedicated-server reproduction remains a manual validation item.

1. **Symptom**
   - Watchdog reported a 167123 ms server tick, with the stack trace inside `OathkeeperStage3Service.tick` and a Guava iterator over `level.getAllEntities()`.

2. **Root cause**
   - The active tick iterated a live entity collection while boss Crossbow skills could spawn projectile entities into that same level.
   - The previous target selection also queried nearby entities and streamed a minimum-distance result on every tick.

3. **Fix**
   - Resolve the active boss from the duel record's UUID instead of scanning all loaded entities.
   - Select targets from the filtered active-player list.
   - Cap dropped Trial-item restoration scans at 4096 loaded entities per dimension.
   - Delegate Anvil interactions to Stage 3 when Alveus does not actually repair durability; require a ready Oathbound UUID and an Anvil within five blocks for confirm.
   - Preserve Stage 2 parry values and main-arm-only parry pose.

4. **Prevention**
   - Never mutate a live entity collection during its iteration.
   - Drive combat ticks from active duel UUIDs and active players.
   - Bound all cleanup scans.

5. **Verification**
   - Initial GameTest attempts #469–#472 exposed fixture issues: custom dimension availability, unsupported timeout annotation property, and radius/timeout assumptions. The final fixture is dimension-independent and stresses 200 bounded controller iterations with projectile spawns.
   - Build #627: **SUCCESS** — https://github.com/Usuup/AV-Build/actions/runs/50235488553.
   - GameTest #473: **SUCCESS**, **135/135 required tests passed** — https://github.com/Usuup/AV-Build/actions/runs/50235488510.
   - Source commit `01f19be45fc14a39d8badc2bd1144cdd0b3d67df`; mirror commit `53a470f63c4285a80eace9f8a8c708b401589bea`.
   - JAR SHA-256 `2660ac52d9c1d42cf74c75789ea70e3c3662b49dbcf39c3a82ec11d8124e0789`, 399694 bytes.
   - No claim of dedicated-server reproduction or manual multiplayer validation.

6. **Impact**
   - Stage 1, Stage 2, and Stage 3 Core gameplay values remain unchanged.
   - The active tick no longer performs an unbounded world entity scan. A fixed sub-1 ms runtime cannot be guaranteed across hardware.

7. **Reference**
   - Source branch `feature/oathbound-stage-3-void-arena`.
   - Source commit `01f19be45fc14a39d8badc2bd1144cdd0b3d67df`.
   - AV-Build mirror commit `53a470f63c4285a80eace9f8a8c708b401589bea`.
### ArcaneVault 2.7.0 — Kesalahan AV-017 — 18/12/2026

**Title:** Oathbound Forge Ownership, Arena Cleanup, and Contextual Fallen Oathkeeper AI

**Status:** Source implementation committed; Build #633 **SUCCESS**; GameTest #479 **SUCCESS (138/138)**. Dedicated-server and multiplayer validation remain pending.

1. **Requirements**
   - One Oathbound weapon UUID per player per WeaponCategory.
   - Stage 2 quest, portal, Trial Oathstrike V, and Sigil paths must validate ownership.
   - New boss sessions must clean leftovers, and the boss must select weapons/skills contextually.

2. **Implementation**
   - Persisted `Player UUID + WeaponCategory` ownership in SavedData for SWORD, AXE, SHIELD, HOE, and CROSSBOW.
   - Reject duplicate Sword forging; add OP2+ `/arcanevault oathbound reset [player]`, blocked during an active Trial.
   - Validate ownership for quest progress, portal entry, Trial restoration, and Sigil reward.
   - Use a bounded Void Arena AABB query to remove non-player living entities and projectiles before a new spawn and periodically while idle.
   - Adapt boss weapon choice to distance, line of sight, player weapon usage, and Adaptive Counter; five loadouts and fifteen skills are covered.

3. **Issues caught during implementation**
   - The target 26.3 Entity API did not expose the assumed scoreboard-tag getter; cleanup now uses a bounded region query.
   - The target mappings did not expose the initially assumed item subclass names; player weapon classification now uses item registry keys.
   - Old GameTests assumed one player could forge multiple Swords; fixtures now use separate players.
   - The offline cure fixture now registers its weapon UUID to the offline owner before progress is credited.
   - The public mirror retains its sanitized GameTest fixture and excludes private `CustomAnvilTransaction.java` references.

4. **Verification**
   - Build #633: **SUCCESS** — https://github.com/Usuup/AV-Build/actions/runs/50243472291.
   - GameTest #479: **SUCCESS**, 138/138 — https://github.com/Usuup/AV-Build/actions/runs/50243472398.
   - Source implementation `694e5dc255d15164f0287e758857eeb314c8a7f8`; final source fixture `23fed334dc3562996011feb7dc52c347ad53a1f1`.
   - AV-Build snapshot `ea79eddb5227e80fb08c4d4ca003427af13b68fa`.
   - JAR SHA-256 `07e9f53195ddb24dcb48a10f647e27bb61e21383474427bc479ef1ad1c545b42`, 411001 bytes.

5. **Validation boundary**
   - CI verifies compilation, packaging, ownership, loadout, AI selector, and cleanup tests.
   - Dedicated-server restart recovery, multiplayer, Alveus/Punchy, and client visual behavior still need live testing.
   - No hardware-independent sub-1 ms tick guarantee is claimed.


### Final follow-up — Adaptive Counter selector correction (18/12/2026)
- Corrected the default-Sword collision so a Hoe-heavy player's Sword counter is retained as an explicit 100-tick adaptive response.
- A main-hand Bow/Crossbow triggers the Crossbow counter at any distance.
- Final Build #635 **SUCCESS**; GameTest #481 **SUCCESS (138/138)**.
- Source `b851ffcf27daf594aeed277a0c7492487f69849d`; mirror `11659e2bad210d948609bf2d1c58d541f26222c7`.
- JAR SHA-256 `97885ad9a587e409b6d2c83f06a0e6dcc824487f8b6eaf4cd3039bfea0072496`.
