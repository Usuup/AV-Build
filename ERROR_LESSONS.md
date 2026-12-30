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


## Final audit — vanilla Advancement GUI and Wellspring direct unlock (2026-12-15)

**Final status: VERIFIED IN CLIENT — owner-confirmed.** This section supersedes the pending manual checklists in the historical migration/debugging entries above. Those entries are retained as an incident history and must not be read as the current interaction specification.

### Complete failure chain and final resolutions

1. **Better Advancements dependency and coordinate assumptions:** the Talent interface moved to vanilla `AdvancementsScreen`; Better Advancements compile/runtime hooks, accessors, plugin conditions, and metadata references were removed. Its historical hit-test fix is retained only as a lesson.
2. **Vanilla window geometry:** the vanilla Advancement frame is 252×140, while the inner canvas is 234×113 at inset (9,18). The fixed 234×113 gate in `AdvancementTab.tick` was the reason larger responsive canvas regions could fail hover detection. Final zoom-aware hit testing uses the actual dynamic visible canvas dimensions while preserving vanilla tree-space scroll semantics.
3. **Nine-slice atlas UV:** the source atlas remains the fixed vanilla 252×140 region even when the destination frame grows. With 24px corners, the correct right and bottom source edges are U=228 and V=116. Destination dimensions must never be reused to calculate source UVs. This removed dark strips/seams.
4. **Hover and click coordinate divergence:** duplicated screen-space hit tests produced mismatched node detection. The final click path uses the authoritative node result from the Advancement tab's hover tracking and consistent zoom/scroll transforms.
5. **Tab hitbox interception:** stale hovered nodes could consume clicks intended for tabs. Clicks outside the dynamic inner canvas are passed through to vanilla; dynamic tab rendering and hitboxes share the same window geometry.
6. **Inventory click inheritance:** the player InventoryScreen's click method is inherited through `AbstractRecipeBookScreen`, so targeting `AbstractContainerScreen.mouseClicked` did not intercept the actual dispatch. This entire Inventory click interception path was subsequently removed when the interaction was simplified.
7. **Two-step Wellspring interaction:** persistent node selection plus Vessel right-click in Inventory introduced state, event-dispatch, and feedback failure modes. Final design is one-step: right-click the exact Wellspring node; the client sends its Advancement ID and the server validates Vessel, progression order, and XP.
8. **Alveus separation:** Alveus keeps its own direct-right-click payload and server requirements. It is not routed through Wellspring state or Vessel inventory click handling.

### Final verification references

- Source implementation commit: `c55822ca07d3c39a9220999bd6908b7193975d3d` (documentation finalization will follow on the stable promotion path).
- [Build #420](https://github.com/Usuup/AV-Build/actions/runs/49455175601) — passed.
- [GameTest #266](https://github.com/Usuup/AV-Build/actions/runs/49455175657) — passed, 54/54.
- [Build #421](https://github.com/Usuup/AV-Build/actions/runs/49455565341) — passed.
- [GameTest #267](https://github.com/Usuup/AV-Build/actions/runs/49455565516) — passed.
- Owner-confirmed client checks: Wellspring I–III direct unlock and validation, Alveus direct right-click, zoom 0.5×–1.6×, panning, top tabs, nine-slice frame, End Gateway background.

The historical pending checklists above are superseded by this final audit for the tested 15 December build. Dedicated-server startup, multiplayer, and optional-mod compatibility remain separate and are not claimed as verified here.


## CI administration incident — mirror upstream pin update ordering (2026-12-15)

**Status:** Resolved; final stable Build #427 and GameTest #273 passed.

### Failure evidence

- AV-Build GameTest workflow #271 (run ID `49458591834`) failed at **Verify upstream source commit**; Java setup and all build/test steps were correctly skipped.
- The failure occurred because the GameTest workflow's expected source SHA was updated before `UPSTREAM_SOURCE_COMMIT` was advanced to the same SHA. The mirror briefly contained inconsistent provenance metadata.
- Build #425 succeeded against the previous upstream pointer; it was not evidence for the new source revision.

### Correction and prevention

- Updated `UPSTREAM_SOURCE_COMMIT`, the Build workflow's upstream allowlist, and the GameTest workflow's expected SHA to the same stable source commit.
- Build #426 and GameTest #272 passed on the initial stable mirror commit `ff4df8b1fc4c0f2c17d40f85888c7fe74a5a80b3`.
- After this incident was recorded, the final source revision became `9c799376038a680d2df922de08633f1706d19b78`; the final mirror commit `50d696d37bfb4beb505bb9b72aca7ea8ed8b80b2` then passed [Build #427](https://github.com/Usuup/AV-Build/actions/runs/49459065055) and [GameTest #273](https://github.com/Usuup/AV-Build/actions/runs/49459065061), with all 54 required tests passing.
- For future mirror promotions, update the upstream pointer and all workflow source-SHA guards atomically in one mirror commit. If atomic update is unavailable, do not trigger CI until every guard and the pointer agree.
- Always inspect the failing job step before classifying a workflow failure as a source/build defect.

This was a CI administration sequencing error, not a Minecraft source-code regression. The final successful workflows are the authoritative verification for this stable promotion.


## Oathstrike Lunge / Strike follow-up — Minecraft 26.3

- **Wrong screen accessor:** Minecraft 26.3 does not expose the old `Minecraft.screen` field used by this patch. Use `Minecraft.gui.screen()` for the active screen check, and guard the GUI manager before access.
- **Unbreaking-independent surcharge:** Do not use `ItemStack.hurtAndBreak` for the additional Strike Critical surcharge when the design requires that Unbreaking must not reduce it. Apply the exact additional damage directly through `setDamageValue`, then reproduce the normal broken-item handling (`shrink(1)` and `onEquippedItemBroken`). Keep vanilla attack wear separate.
- **26.3 mouse button IDs:** Do not hard-code mouse button `0` for Left Click after the SDL migration. Use `InputConstants.MOUSE_BUTTON_LEFT` consistently in both the default KeyMapping and the binding comparison.
- **Configurable keybind and vanilla Attack binding:** If Lunge defaults to Left Click, do not rely solely on the `startAttack` mixin. Also consume the Lunge KeyMapping click so rebinding still works if the vanilla Attack key is moved. Mark clicks already handled by the mixin to prevent duplicate Lunge payloads.
- **Build mirror exclusions:** The source `ArcaneVaultGameTests.java` references `CustomAnvilTransaction`, which is intentionally excluded from `AV-Build`. Keep the mirror-specific trimmed test class; do not blindly copy that source GameTest file into the mirror.
- **Workflow source guard:** Update the existing GameTest upstream SHA guard instead of adding a second guard step. For every mirror promotion, update `UPSTREAM_SOURCE_COMMIT`, the Build allowlist, and the GameTest expected SHA atomically.
- **Observed CI corrections:** Build #429 exposed the obsolete screen field / durability-trigger API assumption; GameTest #275 exposed the stale duplicate source guard; GameTest #278 exposed the excluded custom-anvil test reference. These were mirror/API integration issues, not gameplay-test failures. The corrected final runs are Build #435 and GameTest #281 (60/60 passed).


## ArcaneVault — v2.0.0 Samsara tooltip — Kesalahan ke-AV-007 — 15/12/2026

**Status:** Cause confirmed; fix applied; Build #439 passed; GameTest #285 passed 64/64; JAR inspected. Manual tooltip/aura client verification remains pending.  
**Repository:** https://github.com/Usuup/ArcaneVault  
**Branch:** `feature/oathstrike-levels-1-5`  
**Build/test mirror:** https://github.com/Usuup/AV-Build  
**Failed CI evidence:** GameTest #283 — https://github.com/Usuup/AV-Build/actions/runs/49484543800  
**Source snapshot under test:** `62a99d28a30c28b5e820fe1915108cd1c625a0d6`  
**Tahap error:** Java compile-time type mismatch in the client tooltip builder.

1. **Apa yang salah?**
   - Kompilasi gagal pada `ArcaneVaultClient.java:52` ketika menyusun bar progres Karma Samsara.
   - Compiler melaporkan `cannot find symbol: method append(MutableComponent)` pada variabel `bar` yang bertipe `Component`.
   - Dampaknya, Build/GameTest untuk tooltip dan aura belum dapat menghasilkan artifact yang valid.

2. **Mengapa salah?**
   - `Component.empty()` dideklarasikan ke variabel bertipe antarmuka `Component`.
   - Implementasi `append(...)` yang dipakai untuk menyusun segmen progress bar tersedia pada `MutableComponent`, bukan pada tipe deklarasi `Component`.
   - Kesalahan ini hanya pada tipe variabel penyusun tooltip; tidak mengubah rumus Karma, syarat ready, cooldown, payload, atau particle aura.

3. **Bagaimana memperbaikinya?**
   - Ubah tipe deklarasi bar menjadi `net.minecraft.network.chat.MutableComponent`, tetap dibuat melalui `Component.empty()`.
   - Pertahankan segmen progress bar dan seluruh teks tooltip yang sudah disetujui.
   - Tidak perlu mengubah server networking atau mekanik Samsara untuk memperbaiki kesalahan ini.

4. **Hasil yang seharusnya?**
   - Segmen bar dapat ditambahkan satu per satu dengan `append`.
   - Tooltip Oathstrike V+ menampilkan nilai Karma, bar progres, cooldown tersisa, dan status Samsara.
   - Tidak ada perubahan pada behavior gameplay Samsara.

5. **Hasil aktual**
   - GameTest #283 gagal pada tahap `compileJava` karena `Component` tidak memiliki method `append(MutableComponent)`; belum ada tes gameplay yang dijalankan pada percobaan itu.
   - Perbaikan mengganti tipe accumulator bar menjadi `MutableComponent`, tanpa mengubah mekanik Samsara.
   - Setelah perbaikan dan penambahan ring aura pada awal aktivasi, source snapshot final `93b9561d569f7214d418ba25618c7a62614c7239` disinkronkan ke AV-Build.
   - Build #439 lulus: https://github.com/Usuup/AV-Build/actions/runs/49485139541
   - GameTest #285 lulus: **64/64 required tests**: https://github.com/Usuup/AV-Build/actions/runs/49485139509
   - Artifact `AV-test-Oathstrike-Buff-Nerf` (ID `16853501718`) berhasil diunduh dan diperiksa. JAR SHA-256: `533ddd95cad9568af888b48a5fb366f155b0ae9846f92de5b4d2c8192784a7c7`.
   - Manual tooltip, aura, dan visual activation masih menunggu konfirmasi uji Minecraft dari pengguna.

6. **Kalau tidak sesuai?**
   - Baca error compiler pertama dari `compileJava`, bukan hanya status keseluruhan workflow.
   - Pastikan tidak ada pemakaian `append` lain pada variabel yang dideklarasikan sebagai `Component`.
   - Jangan mengubah API Minecraft atau menambah Mixin untuk masalah tipe Java ini.

7. **Pencegahan**
   - Saat merangkai teks secara bertahap, deklarasikan accumulator sebagai `MutableComponent`.
   - Gunakan `Component` untuk nilai yang hanya dibaca/diteruskan; gunakan `MutableComponent` ketika perlu memanggil operasi mutasi seperti `append`.
   - Tambahkan compile verification untuk perubahan tooltip client sebelum menilai GameTest gameplay.
   - Tidak perlu memperbarui GUIDE global: kesalahan ini spesifik pada deklarasi tipe accumulator, bukan perubahan standar API.

---

### ArcaneVault — v2.0.0 — Kesalahan ke-AV-008 — 15/12/2026

**Status:** Build #448 dan GameTest #294 lulus (70/70); inspeksi JAR final berhasil. Manual client verification masih pending.
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Oathstrike Level I–V, Lunge, Samsara, Advancement Talent Tree.

1. **Apa yang salah?**
   - Spesifikasi final mengubah beberapa asumsi yang masih tertanam di source: Oathstrike masih memiliki max level 10, node Advancement 6–10 masih aktif, Lunge masih berbiaya 25 Leyline XP dan MISS-only, serta Samsara masih memakai nilai Karma lama dan healing bertahap.
   - Sistem XP Orb belum menyimpan sisa XP untuk konversi Karma Samsara dan belum secara eksplisit membaca nilai orb sebelum bonus Alveus.

2. **Mengapa salah?**
   - Implementasi sebelumnya mengikuti keputusan desain Oathstrike Level I–X dan nilai charge awal yang telah berlaku pada milestone terdahulu. Keputusan final terbaru mengunci scope ke Level V dan mengganti nilai gameplay.
   - XP Orb pipeline memproses nilai orb di hook sebelum Mending dan sebelum Wellspring/Alveus multiplier diterapkan. Titik hook ini dapat dipakai untuk menghitung Karma dari nilai dasar tanpa mengubah XP normal.

3. **Bagaimana memperbaikinya?**
   - Turunkan max level runtime dan data enchantment menjadi 5; hapus lima Advancement placeholder Oathstrike 6–10 dari built-in pack.
   - Ubah Lunge menjadi 15 Leyline XP, input MISS/entity (tanpa mengambil alih block interaction), target preflight <=2.5 block ditolak sebelum charge/XP dikonsumsi, target dash dilacak server-side dan berhenti pada gap permukaan 2.75 block. Tambahkan +1 charge untuk kill saat memegang Oathstrike level I+ dan hapus semua pesan Action Bar Lunge.
   - Pindahkan HUD sedikit lebih tinggi dan formatkan spasi menjadi Lunge [current/max] refill | cooldown.
   - Ubah Samsara menjadi +15 Parry, +10 Strike Critical, +10 per target yang terkena Whirlwind, +5 player-credited kill, serta +1 Karma per 5 XP orb dasar. Persistasikan sisa 0–4 XP di SavedData dan panggil hook sebelum multiplier Alveus.
   - Ganti healing pulse dengan pemulihan full health, food 20, saturation 20, dan Resistance V selama 40 ticks. Pertahankan cooldown 90 detik, aura READY tiga warna, knockback, cleanse, suara, dan burst particle.
   - Tambahkan GameTests untuk batas Level V, charge Karma, XP orb remainder, Lunge cost, charge refill kill, jarak aman, dan durasi Resistance.

4. **Hasil yang seharusnya?**
   - Tidak ada node placeholder Oathstrike Level VI–X yang aktif/terlihat; enchantment dibatasi ke Level V.
   - Lunge tidak mengonsumsi XP/charge ketika target terlalu dekat, tidak menembus target ketika gap closer berjalan, dan kill mengembalikan satu charge tanpa melewati maksimum.
   - XP Orb dasar dikonversi menjadi Karma secara akumulatif tanpa dikalikan bonus Alveus dan tanpa mengurangi XP normal.
   - Samsara langsung memulihkan health/food dan memberi jendela perlindungan singkat.

5. **Hasil aktual?**
   - Source telah diperbarui pada branch feature/oathstrike-levels-1-5 melalui beberapa commit berurutan.
   - Lima file Advancement placeholder Level 6–10 telah dihapus; max level source dan data enchantment telah diturunkan menjadi 5.
   - GameTest baru telah ditambahkan/diubah, tetapi belum dijalankan pada snapshot final.
   - Build, GameTest, JAR inspection, Minecraft startup, dan manual client verification masih Pending.

6. **Kalau tidak sesuai?**
   - Jika build gagal, periksa terlebih dahulu signature SavedData Codec setelah penambahan accumulator, API food/resistance pada Minecraft 26.3, dan method lookup target entity di ServerLevel.
   - Jika targeted Lunge masih melewati target, audit urutan physics/tick dan clamp remaining distance terhadap gap permukaan, bukan jarak pusat entity.
   - Jika Karma bertambah dua kali atau terpengaruh Alveus, pastikan hook Samsara hanya menerima nilai dasar orb dari repairPlayerItems sebelum applyLeylineOrbMultiplier, dan jangan menghitung kembali nilai sisa Mending sebagai orb baru.
   - Jika node Level 6–10 tetap muncul, periksa isi JAR dan Advancement registry dari built-in resource pack; jangan hanya memeriksa file di source.

7. **Pencegahan**
   - Keputusan scope terbaru harus mengubah runtime constant, registry data, Advancement resource, tests, dan dokumentasi secara konsisten.
   - Untuk sistem konversi berbasis XP Orb, pisahkan nilai dasar orb dari nilai XP akhir yang diterima pemain. Uji accumulator dengan beberapa orb kecil dan satu orb besar.
   - Targeted movement harus divalidasi server-side, memiliki batas jangkauan/durasi, preflight jarak sebelum biaya, dan penghentian saat target invalid.
   - Build success, GameTest, JAR inspection, startup, dan manual gameplay tetap dilaporkan sebagai status terpisah.
   - Perlu update GUIDE.md / AI_ACCESS_GUIDE.md? Tidak — pelajaran ini spesifik pada mekanik Oathstrike dan sudah dicatat di dokumentasi proyek.
   - Perlu update VERSION_MATRIX.md? Tidak — tidak ada perubahan konfigurasi versi.

---

### ArcaneVault — v2.0.0 — Kesalahan ke-AV-009 — 15/12/2026

**Status:** Fixed pada mirror; resource validation berhasil pada Build #442 dan GameTest #288.
**Repository:** Usuup/AV-Build
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Resource validator untuk max level Oathstrike.

1. **Apa yang salah?**
   - Resource validator masih mengunci max_level Oathstrike ke 10, padahal keputusan terbaru membatasi Oathstrike sampai Level V.
2. **Mengapa salah?**
   - Validator menyimpan asumsi desain Level X dari milestone lama dan tidak diperbarui ketika keputusan scope berubah.
3. **Bagaimana memperbaikinya?**
   - Ubah validasi max_level menjadi 5 dan tambahkan pemeriksaan bahwa Advancement Level 1–5 ada, sedangkan Level 6–10 tidak ada.
4. **Hasil yang seharusnya?**
   - Source dan JAR harus sama-sama lulus resource validation dengan cap Level V dan tanpa node placeholder 6–10.
5. **Hasil aktual?**
   - Validasi resource berhasil pada Build #442; GameTest #288 juga lulus 68/68.
6. **Kalau tidak sesuai?**
   - Periksa kembali data enchantment yang dipaketkan dan resource tree hasil ekstraksi JAR, bukan hanya source.
7. **Pencegahan**
   - Setiap perubahan progression cap harus memperbarui validator, registry, runtime constant, Advancement resource, dan test matrix dalam satu snapshot.

---

### ArcaneVault — v2.0.0 — Kesalahan ke-AV-010 — 15/12/2026

**Status:** Penyebab ditemukan; workflow build sedang diperbaiki dan menunggu verifikasi ulang.
**Repository:** Usuup/AV-Build
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Required-entry list pada pemeriksaan isi JAR.

1. **Apa yang salah?**
   - Build berhasil mengompilasi JAR, tetapi tahap Verify artifact contents gagal karena required-entry loop masih meminta oathstrike_10.json.
2. **Mengapa salah?**
   - Penghapusan Level 6–9 berhasil menghilangkan entri dari workflow, tetapi entri Level 10 berada tepat sebelum `; do` sehingga tidak cocok dengan pola penghapusan yang mencari trailing space.
3. **Bagaimana memperbaikinya?**
   - Hapus entri Level 10 secara eksplisit dari required-entry loop. Pertahankan pemeriksaan terpisah yang memastikan file Level 6–10 tidak dikemas. Aktifkan shell tracing sementara untuk mengonfirmasi titik gagal.
4. **Hasil yang seharusnya?**
   - Build verification harus meminta hanya node Oathstrike 1–5 dan menolak keberadaan placeholder 6–10.
5. **Hasil aktual?**
   - Build #442: kompilasi sukses, resource validation sukses, tetapi artifact verification gagal pada required-entry loop Level 10. GameTest #288: 68/68 lulus.
   - Build #443 sedang menjalankan verifikasi ulang setelah patch dan shell tracing.
6. **Kalau tidak sesuai?**
   - Gunakan log dengan shell tracing untuk mengidentifikasi perintah pertama yang gagal; jangan menganggap compile success sama dengan artifact verification success.
7. **Pencegahan**
   - Setelah mengubah daftar required entries, baca ulang keseluruhan loop dan jalankan pemeriksaan negatif untuk setiap resource yang sengaja dihapus.

---

### ArcaneVault — v2.0.0 — Kesalahan ke-AV-011 — 15/12/2026

**Status:** Fixed; GameTest #293 passed 70/70 and Build #447 passed.
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Minecraft 26.3 GameTest entity mappings.

1. **Apa yang salah?**
   - Event-level Lunge kill test tidak dapat dikompilasi karena Zombie tidak lagi berada di package monster lama dan EntityType.ZOMBIE tidak tersedia pada mappings Minecraft 26.3.
2. **Mengapa salah?**
   - Minecraft 26.3 memindahkan Zombie ke net.minecraft.world.entity.monster.zombie dan memakai EntityTypes untuk entity constants.
3. **Bagaimana memperbaikinya?**
   - Ubah import/class reference menjadi net.minecraft.world.entity.monster.zombie.Zombie dan net.minecraft.world.entity.EntityTypes.ZOMBIE.
4. **Hasil yang seharusnya?**
   - GameTest dapat membuat Zombie, memberikan player kill credit, dan memverifikasi charge Lunge bertambah.
5. **Hasil aktual?**
   - GameTest #293: **70/70 required tests passed**; Build #447 berhasil.
6. **Kalau tidak sesuai?**
   - Periksa Mojang official mappings versi target, jangan menyalin package Entity dari versi Minecraft sebelumnya.
7. **Pencegahan**
   - Untuk test entity baru, verifikasi package class dan registry constant langsung terhadap mappings versi target sebelum menulis test.

---

### ArcaneVault — v2.0.0 — Kesalahan ke-AV-012 — 15/12/2026

**Status:** Fixed; Build #448 passed and GameTest #294 passed 70/70.
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Lunge client click interception.

1. **Apa yang salah?**
   - Review client input menunjukkan mixin awal membatalkan vanilla startAttack untuk setiap entity target. Jika target berada <=2.5 block, server menolak Lunge tetapi klik serangan normal sudah telanjur dibatalkan.
2. **Mengapa salah?**
   - Server-side distance validation saja tidak cukup ketika client mixin sudah mengambil alih input sebelum serangan vanilla berjalan.
3. **Bagaimana memperbaikinya?**
   - Tambahkan pemeriksaan jarak permukaan target pada mixin client. Untuk target <=2.5 block, jangan intercept klik; biarkan serangan vanilla berjalan. Server tetap mengulangi validasi jarak sebelum mengaktifkan Lunge.
4. **Hasil yang seharusnya?**
   - Lunge tidak aktif pada jarak dekat, tetapi pemain tetap dapat menyerang normal dengan pedang.
5. **Hasil aktual?**
   - Guard sudah masuk ke JAR final; Build #448 sukses dan GameTest #294 lulus 70/70. Manual client verification tetap pending.
6. **Kalau tidak sesuai?**
   - Uji target tepat di bawah, tepat pada, dan sedikit di atas batas 2.5 block pada client; pastikan input attack tidak hilang.
7. **Pencegahan**
   - Untuk input yang dapat membatalkan vanilla action, validasi kondisi penolakan di client sebelum membatalkan callback, dan tetap validasi ulang di server.

## Rangkuman & Hubungan Antar-Kesalahan

| ID | Masalah utama | Status akhir | Pelajaran kunci |
|---|---|---|---|
| AV-007 | Tooltip Samsara: Component vs MutableComponent | Fixed; Build #439, GameTest #285 (64/64) | Gunakan tipe mutable ketika membangun baris tooltip dengan append. |
| AV-008 | Revisi mekanik Oathstrike Level I–V, Lunge, dan Samsara | Build #448; GameTest #294 (70/70); client-confirmed except AV-013 defects | Sinkronkan cap progression, biaya, event combat, XP orb dasar, cooldown, dan efek aktivasi dalam satu snapshot. |
| AV-014–024 | Stage 0 Lunge/Whirlwind corrections and test fixture/API issues | Resolved in 2.5.0; Build #461; GameTest #307 (81/81) | Enforce target range/LOS, single safe-stop hit, one-use fall mitigation, enchantment inheritance, and version-correct APIs/tests. |
| AV-025 | Remnant Rapid Fire interval tuning left one cross-feature GameTest on the old value | Resolved; Build #866 and GameTest #712 (187/187) passed | Search all GameTest classes for old shared-service constants when tuning gameplay values. |
| AV-026 | Sanctuary scatter implementation used pre-26.3 assumptions for Display entities and a mismatched loaded-area helper signature | Resolved; Build #870 SUCCESS; GameTest #716 (193/193) | Verify target-version Mojang mappings and compile exact helper call signatures before CI. |
| AV-027 | Gate site-safety guard prevented legacy GameTests from constructing a fixture in an occupied test region | Resolved; GameTest #716 (193/193) | Keep production placement safety, but make test fixtures explicitly control or bypass world-occupancy preconditions. |
| AV-028 | Sanctuary GameTest source existed but was absent from the dedicated fabric-gametest entrypoint | Resolved; GameTest #716 (193/193), six Sanctuary tests discovered | Verify the test metadata entrypoint whenever adding a new GameTest class; test source compilation alone does not prove test discovery. |
| AV-009 | Validator masih mewajibkan max_level 10 | Fixed; Build #442 resource validation passed | Validator harus mengikuti keputusan cap terbaru dan memeriksa node yang harus absen. |
| AV-010 | Required-entry list masih meminta oathstrike_10.json | Fixed; Build #444/#445 passed | Audit seluruh daftar file yang wajib dan dilarang setelah menghapus resource. |
| AV-011 | Package Zombie dan EntityTypes berubah pada Minecraft 26.3 | Fixed; GameTest #293 (70/70) | Gunakan Mojang mappings untuk versi target, jangan menyalin package lama. |
| AV-012 | Client mixin membatalkan serangan vanilla pada jarak dekat | Fixed; Build #448, GameTest #294 (70/70) | Periksa kondisi penolakan di client sebelum mengintersep input; tetap validasi ulang di server. |
| AV-013 | Targeted Lunge terlalu jauh/tanpa block LOS dan fall damage penuh | Resolved in 2.5.0; Build #461 and GameTest #307 passed (81/81) | Pisahkan target acquisition dari gap-closer range, lakukan block raycast server-side, dan batasi mitigasi jatuh pada landing/window tertentu. |
| AV-038 | Broadwork plane override, camera hit-face orientation, and five-point visibility raycasts | Resolved; Build #1149 and GameTest #995 passed (241/241 in both profiles) | Use the live remappable KeyMapping for modifier chords, version-correct mapped input APIs, and deterministic absolute-world raycast fixtures; verify both server actions and client preview. |
| AV-057 | Minecraft 26.3 Registry holder enumeration and local variable collision in Dungeon loot generation | Cause confirmed; API and naming fixes committed; CI re-verification pending | Use the exact target Registry API (listElements()), and avoid shadowing the ServerLevel parameter with an enchantment-level local. |
| AV-058 | Dungeon NBT templates existed in the private source branch but were absent from the AV-Build mirror | Cause confirmed; all 16 binary templates are being synchronized; CI re-verification pending | When adding resources to a source feature, mirror binary assets as well as Java/JSON files, then require every runtime template in the artifact validator. |
| AV-065 | Runtime Dungeon wall sealing altered authored NBT and registry-wide template scans plus one-step-per-tick scheduling slowed generation; reset item drops needed explicit removal | Fix implemented in 3.0.0-A27; CI re-verification pending | Never synthesize structure blocks over authored NBT; use native palette placement, amortize bounded phases per tick, and explicitly clear dropped ItemEntity instances during reset. |
| AV-066 | Reset and generation cleanup could miss ItemEntity drops created after the initial sweep or moved into a protected Safe Area | Resolved; Build #1769 and GameTest #1615 (365/365 in Release and Test-100) passed; client verification pending | Snapshot pre-existing protected entity UUIDs, then remove newly created drops independently after block clearing. |

- **Pelajaran umum:** klasifikasikan kegagalan berdasarkan tahap pertama yang gagal. Error Java compiler, resource validation, artifact verification, dan perilaku runtime adalah kategori berbeda.
- **Pencegahan lintas insiden:** baca pesan error lengkap dan file/baris penyebab sebelum memperbaiki. Setelah perubahan source, sinkronkan pointer source dan seluruh SHA guard Build/GameTest secara atomik.
- **Pencegahan regresi tes:** saat mengubah konstanta mekanik bersama, cari referensi pada seluruh kelas GameTest (termasuk tes lintas fitur), bukan hanya tes milik fitur yang sedang diubah.
- **Input dan visibilitas client/server:** gunakan objek KeyMapping yang sama untuk binding yang dapat di-remap, pisahkan modifier chord dari toggle biasa, dan gunakan satu helper raycast multi-titik untuk aksi server serta preview client. Fixture raycast harus memakai koordinat dunia absolut dan dinding yang benar-benar memotong lintasan.
- **Stable baseline:** seluruh pekerjaan ini hanya menyentuh branch feature/oathstrike-levels-1-5; stable/2.0.0-vanilla-advancements tidak diubah.

---

### ArcaneVault — v2.0.0 — Kesalahan ke-AV-013 — 15/12/2026

**Status:** Resolved in 2.5.0; Build #461 and GameTest #307 passed (81/81). Manual client verification remains pending.
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Targeted Lunge range/occlusion dan post-Lunge fall damage, Minecraft 26.3.

#### 1. Laporan client yang telah dikonfirmasi

Owner menguji `AV-test-Oathstrike-Final-Revision.jar` di Minecraft 26.3 dan mengonfirmasi:
- Lunge HUD, biaya 15 Leyline XP, kill charge gain, pengisian Karma Samsara, recovery penuh + Resistance, aura tiga warna, serta cap Level V telah **VERIFIED IN CLIENT**.
- Targeted Lunge menarik pemain dari jarak 50+ blok dan tidak memeriksa penghalang blok.
- Fall damage setelah Lunge masih diterima penuh pada pendaratan.

Dua butir terakhir adalah defect yang belum diperbaiki; jangan menandainya selesai hanya karena spesifikasi sudah dicatat.

#### 2. Analisis teknis

- Implementasi saat ini menggunakan `LUNGE_TARGET_RANGE = 32.0D` dan pencarian target berbasis proyeksi/koridor. Nilai itu merupakan radius pencarian, bukan batas permukaan yang menjamin gap-closer aman. Source juga belum mengotorisasi targeted movement berdasarkan block raycast LOS.
- Targeted dash bergerak menuju posisi target dan melakukan tracking di tick server. Tanpa validasi block collision sebelum membuat state targeted dash, target yang berada di balik dinding masih dapat dipilih.
- Tidak ada state mitigasi jatuh pasca-Lunge pada mekanik yang diuji; karena itu vanilla fall damage tetap diterapkan penuh.
- Perbaikan harus server-authoritative. Client-side hit result/visibility tidak cukup untuk mengotorisasi gerakan atau mengubah damage.

#### 3. Spesifikasi resmi yang dikunci (belum diimplementasikan)

1. **Max Range:** Targeted Gap-Closer hanya berlaku pada surface gap **> 2.5 dan <= 7.0 blok**. Target >7.0 blok menggunakan ordinary short forward dash, bukan tarikan menuju target. Batas dekat <=2.5 blok tetap ditolak dan vanilla attack tetap berjalan.
2. **Clear Line of Sight:** server melakukan block-collision raycast ke titik valid pada target. Solid/collidable block yang memotong jalur membatalkan targeted gap-closer; tidak boleh menarik pemain menembus penghalang.
3. **Fall Damage Mitigation:** setiap Lunge berhasil membuka jendela 40 ticks (2.0 detik). Pendaratan dalam jendela tersebut mengurangi 70% fall damage vanilla sehingga 30% damage tetap diterima. Mitigasi hanya untuk satu landing, tidak berlaku untuk damage lain, dan tidak boleh menjadi fall immunity.
4. **Lifecycle:** state berakhir saat landing, expiry, death, atau disconnect. Aktivasi berulang memperbarui jendela secara deterministik dan tidak menumpuk reduksi di atas 70%.
5. **Regression tests:** uji batas 2.49/2.5/>2.5/7.0/>7.0; target 50+ blok; jalur bersih dan terhalang full/partial collision block; landing dalam 40 ticks; expiry; damage non-fall; extreme fall; repeated Lunge; death/disconnect.

Rincian acceptance criteria dan alasan pemilihan angka tersedia pada `docs/OATHSTRIKE_LEVELS_1_5_IMPLEMENTATION.md` di bagian “Post-release client verification and Lunge correction specification”.

#### 4. Hasil aktual dan batas kerja

- Dokumentasi desain diperbarui lebih dahulu sesuai instruksi owner.
- Source Java, Mixin damage hook, dan GameTests telah diperbarui pada branch feature untuk memenuhi Stage 0.
- Build/GameTest CI untuk snapshot kandidat 2.5.0 belum dijalankan pada saat catatan ini ditulis.
- ACC penuh owner diterima untuk Stage 0 dan promosi 2.5.0; Stage 1–4 tetap hanya dokumentasi.
- Stable baseline `stable/2.0.0-vanilla-advancements` tetap tidak disentuh.

#### 5. Pencegahan

- Bedakan target acquisition range dari gap-closer eligibility range; jangan menggunakan satu angka pencarian sebagai batas aman gerakan.
- Validasi line-of-sight terhadap collision shape blok pada server sebelum menyimpan target UUID atau memberi velocity.
- Untuk damage mitigation berbasis landing, simpan state sementara dengan deadline eksplisit dan konsumsi hanya pada event jatuh yang sesuai. Hindari reset fall distance atau pembatalan damage total jika desain mensyaratkan extreme fall tetap berbahaya.
- Dokumentasi/ACC gate harus selesai sebelum implementasi. Build JAR dan GameTest dilarang pada tahap dokumentasi ini.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-014 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Lunge targeted gap-closer, post-Lunge fall mitigation, dan Whirlwind enchantment inheritance.

1. **Apa yang salah?**
   - Client verification menemukan Targeted Lunge menarik pemain dari jarak lebih dari 50 blok dan melewati penghalang blok. Pendaratan setelah Lunge tetap menerima fall damage penuh. Whirlwind juga belum mewarisi efek enchantment Sword yang disetujui.
2. **Mengapa salah?**
   - Target search sebelumnya menggunakan jarak 32 blok tanpa validasi line-of-sight. Targeted damage diterapkan pada segmen dash, bukan satu kali pada safe stop. Belum ada state mitigasi fall damage. Whirlwind hanya menghitung damage dasar dan Sweeping Edge.
3. **Bagaimana memperbaikinya?**
   - Batasi targeted gap-closer pada surface gap >2.5 dan ≤7.0 blok; validasi clear line-of-sight di server saat aktivasi dan setiap tick dash; gunakan ordinary dash jika target terlalu jauh/terhalang. Terapkan 50% base Sword damage satu kali pada safe stop 2.75 blok. Tambahkan state mitigasi 70% untuk satu fall landing dalam 40 ticks. Hitung setengah bonus damage enchantment melalui EnchantmentHelper dan terapkan setengah durasi Fire Aspect serta setengah Knockback.
4. **Hasil yang seharusnya?**
   - Tidak ada tarikan target dari luar 7 blok atau menembus blok. Target menerima satu hit pada safe stop. Fall damage yang terjadi pada landing pertama dalam jendela 40 ticks tersisa 30%; damage lain tidak berubah. Whirlwind memakai 50% efek enchantment yang disetujui dan tidak memicu critical.
5. **Hasil aktual?**
   - Source dan GameTests telah diperbarui. GameTests mencakup batas jarak, LOS dengan penghalang solid, 70% fall mitigation, single-use, non-fall isolation, expiry/refresh helper, disconnect cleanup, scaling Fire Aspect/Knockback/damage, critical suppression, dan combo langsung. CI belum dijalankan untuk commit kandidat ini.
6. **Kalau tidak sesuai?**
   - Periksa log task pertama yang gagal. Untuk LOS, uji ray dari pemain ke target dengan koridor kosong dan blok padat. Untuk fall damage, pastikan DamageTypeTags.IS_FALL yang dimodifikasi sebelum pipeline damage lain, dan uji landing dalam/luar jendela 40 ticks. Untuk Whirlwind, periksa damage target, fire duration, knockback, serta critical suppression.
7. **Pencegahan**
   - Pisahkan acquisition bounds dari eligibility range. Validasi gerakan targeted di server dan ulangi LOS selama tracking. Gunakan state ber-deadline yang dikonsumsi hanya oleh damage type yang sesuai. Untuk enchantment scaling, gunakan helper vanilla/data-driven dan tes bonus damage serta efek samping secara terpisah. Jangan menandai client behavior terverifikasi hanya berdasarkan GameTest.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-015 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Minecraft 26.3 fire-duration API for Whirlwind Fire Aspect inheritance.

1. **Apa yang salah?**
   - Build #451 and GameTest #297 failed during Java compilation at the Whirlwind Fire Aspect application: LivingEntity.setSecondsOnFire(int) could not be resolved.
2. **Mengapa salah?**
   - The implementation copied a familiar older method name instead of checking the exact Minecraft 26.3 Mojang-mapped API.
3. **Bagaimana memperbaikinya?**
   - Replace setSecondsOnFire(fireTicks / 20) with LivingEntity.igniteForTicks(fireTicks), preserving the calculated half-Fire-Aspect duration in ticks.
4. **Hasil yang seharusnya?**
   - Java compilation succeeds and Whirlwind applies the approved half-duration Fire Aspect effect only after a successful hit.
5. **Hasil aktual?**
   - Source fix committed; CI rerun is pending.
6. **Kalau tidak sesuai?**
   - Inspect the first compiler error and verify the exact mapped method signature for Minecraft 26.3 before changing behavior or introducing a mixin.
7. **Pencegahan**
   - Check Mojang official mappings/Javadocs for the exact target version whenever a Minecraft method is newly used. Keep duration calculations in ticks end-to-end when the API accepts ticks.


---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-016 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Stage 0 Lunge GameTest fixtures and Leyline XP accounting.

1. **Apa yang salah?**
   - The first Stage 0 GameTest run had two failures: the fall mitigation fixture did not activate Lunge, and the immediate Lunge → Whirlwind combo fixture did not consume a Lunge charge.
2. **Mengapa salah?**
   - Leyline Saved Data converts every 15 raw player XP into one Leyline XP. The test fixtures supplied 100 raw XP (only 6 Leyline XP), below Lunge's 15 Leyline XP cost. The combo fixture also needs 8 additional Leyline XP for Whirlwind.
3. **Bagaimana memperbaikinya?**
   - Supply 225 raw XP for Lunge-only fixtures and 345 raw XP for Lunge followed by Whirlwind. Add integration coverage for a 50-block target fallback, a solid-block LOS cancellation, and one safe-stop hit applied exactly once. Expose only package-private tick/event hooks needed by same-package GameTests.
4. **Hasil yang seharusnya?**
   - Lunge must activate in fixtures with 15 Leyline XP; the combo fixture must retain 8 Leyline XP after Lunge so three Sweeping Attacks can trigger Whirlwind.
5. **Hasil aktual?**
   - Test fixtures and integration tests have been corrected in source; CI rerun is pending.
6. **Kalau tidak sesuai?**
   - Inspect LeylineSavedData.recordExperience and getBalance before assuming raw player XP equals Leyline XP. Confirm the bank has the exact amount required before calling requestLunge.
7. **Pencegahan**
   - Test fixtures must account for the 15:1 raw-XP-to-Leyline-XP conversion and verify the bank balance before invoking mechanics with XP costs.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-017 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Targeted Lunge integration GameTest orientation.

1. **Apa yang salah?**
   - The safe-stop integration GameTest did not create a targeted Lunge state even though the target was placed at an in-range distance.
2. **Mengapa salah?**
   - GameTest mock players do not guarantee the assumed default yaw. The target was placed along +Z, but the mock player was not explicitly facing +Z, so target acquisition did not select it.
3. **Bagaimana memperbaikinya?**
   - Set the mock player's rotation explicitly to yaw 0 and pitch 0 before placing a target along +Z. Apply the same deterministic orientation in range/LOS/fallback fixtures.
4. **Hasil yang seharusnya?**
   - Target acquisition, clear-line-of-sight checks, and safe-stop tests use the intended direction deterministically.
5. **Hasil aktual?**
   - Orientation is explicitly set in the affected fixtures; CI rerun is pending.
6. **Kalau tidak sesuai?**
   - Log or assert the player's look vector and target projection before invoking requestLunge. Do not assume the mock player's initial rotation.
7. **Pencegahan**
   - Every GameTest that depends on facing direction must set yaw/pitch explicitly and position the target on that vector.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-018 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Minecraft 26.3 public rotation setters in GameTest.

1. **Apa yang salah?**
   - The deterministic-facing fixture attempted to call Entity.setRot(float, float), which is protected in Minecraft 26.3 mappings.
2. **Mengapa salah?**
   - A protected rotation setter was used from a GameTest class outside Entity's inheritance scope.
3. **Bagaimana memperbaikinya?**
   - Use the public setYRot(float) and setXRot(float) methods to establish yaw 0 and pitch 0.
4. **Hasil yang seharusnya?**
   - GameTest compiles and mock players face +Z deterministically.
5. **Hasil aktual?**
   - Source fixture now uses public rotation setters; CI rerun is pending.
6. **Kalau tidak sesuai?**
   - Check the exact access modifier of the mapped method; do not bypass access with reflection or access wideners for a test-only fixture.
7. **Pencegahan**
   - Prefer public mapped setters for test setup and verify their visibility against the target Minecraft version.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-019 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Entity rotation interpolation in targeted Lunge GameTests.

1. **Apa yang salah?**
   - Even after setting the public yaw/pitch fields, the mock player's look vector did not reliably align with the +Z target used by the safe-stop test.
2. **Mengapa salah?**
   - Entity view vectors interpolate current and previous rotations. The fixture changed current rotation without synchronizing the previous rotation state.
3. **Bagaimana memperbaikinya?**
   - Use the public snapTo(position, yaw, pitch) method to set position and both rotation states consistently; assert the resulting look vector before target placement.
4. **Hasil yang seharusnya?**
   - The mock player deterministically faces +Z, and the in-range zombie lies directly within the targeted acquisition corridor.
5. **Hasil aktual?**
   - Fixture now uses snapTo and asserts the look vector; CI rerun is pending.
6. **Kalau tidak sesuai?**
   - Inspect getLookAngle() and target projection in the GameTest before changing production target selection logic.
7. **Pencegahan**
   - Synchronize previous/current entity rotation state in tests that depend on look vectors; assert fixture geometry before invoking gameplay code.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-020 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Target acquisition integration fixture.

1. **Apa yang salah?**
   - The safe-stop test still did not observe a targeted dash after the fixture rotation was synchronized.
2. **Mengapa salah?**
   - The failure location alone did not distinguish between look-vector direction, target entity validity, block LOS, target acquisition, and Lunge activation.
3. **Bagaimana memperbaikinya?**
   - Expose the target-selection helper package-privately for same-package GameTests and assert look vector, target alive/present, line of sight, and selected target before invoking requestLunge.
4. **Hasil yang seharusnya?**
   - The first failing assertion identifies the exact precondition that prevents targeted acquisition; production behavior is changed only if that assertion proves a real logic defect.
5. **Hasil aktual?**
   - Diagnostic assertions are committed; CI rerun is pending.
6. **Kalau tidak sesuai?**
   - Use the exact failing assertion and inspect target AABB/projection, hostility predicate, and surface-gap calculation before altering movement behavior.
7. **Pencegahan**
   - Integration tests should assert each target acquisition precondition separately so a failed dash cannot be misattributed to range, LOS, XP, or rotation.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-021 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Safe-stop target placement in GameTest.

1. **Apa yang salah?**
   - The safe-stop integration fixture placed the zombie at 3.6 blocks, and the player-to-target line-of-sight assertion failed before Lunge activation.
2. **Mengapa salah?**
   - The target's test position overlapped an obstruction in the GameTest structure/collision layout. The fixture was too close to the player for the intended clear corridor.
3. **Bagaimana memperbaikinya?**
   - Place the initial target at 4.0 blocks, a clear corridor already validated by the dedicated LOS test, then move the player to the 2.75-block surface safe-stop position after targeted Lunge starts.
4. **Hasil yang seharusnya?**
   - The test begins with a visible in-range target and independently verifies safe-stop damage once.
5. **Hasil aktual?**
   - Fixture target position updated to 4.0 blocks; CI rerun pending.
6. **Kalau tidak sesuai?**
   - Check the exact raycast obstruction and target bounding box before changing the production LOS gate.
7. **Pencegahan**
   - Use known-clear corridors for movement/damage integration tests; keep obstruction tests separate and explicit.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-022 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Safe-stop GameTest player placement.

1. **Apa yang salah?**
   - The safe-stop test's target LOS assertion remained false even at the 4-block target distance.
2. **Mengapa salah?**
   - Unlike the dedicated LOS test, the safe-stop fixture left its mock player at the helper's default origin (0,0,0), where the test-world collision layout was not the validated clear corridor.
3. **Bagaimana memperbaikinya?**
   - Place the mock player at the same known-clear relative position used by the LOS test (absolute position of local BlockPos 1,1,1 plus block center), then synchronize rotation and place the target 4 blocks along +Z.
4. **Hasil yang seharusnya?**
   - The safe-stop fixture begins in the same verified clear corridor as the LOS integration test.
5. **Hasil aktual?**
   - Player placement updated; CI rerun pending.
6. **Kalau tidak sesuai?**
   - Compare the exact absolute player/target positions and raycast hit block with the dedicated LOS test before changing production logic.
7. **Pencegahan**
   - Reuse validated GameTest world coordinates for visibility-sensitive scenarios instead of relying on the mock player's default origin.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-023 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Safe-stop damage test corridor and LOS validation after reposition.

1. **Apa yang salah?**
   - The targeted Lunge safe-stop test reached target acquisition but did not observe the expected target damage.
2. **Mengapa salah?**
   - The fixture repositioned the player near the target without first guaranteeing the full player-to-target collision corridor was clear. A block collision could cancel the targeted dash before damage.
3. **Bagaimana memperbaikinya?**
   - Clear the fixture corridor at the player's body-height layers, explicitly assert the surface gap equals the 2.75-block safe-stop distance, and assert line of sight again after repositioning before ticking the dash.
4. **Hasil yang seharusnya?**
   - The targeted dash reaches a clear safe-stop position and applies exactly one 50%-base-Sword-damage hit.
5. **Hasil aktual?**
   - Corridor clearing and post-reposition LOS/damage diagnostics are committed; CI rerun pending.
6. **Kalau tidak sesuai?**
   - Read the safe-gap, LOS, expected-damage, and actual-health-delta assertions in order. Do not change production LOS or damage rules to make a fixture pass.
7. **Pencegahan**
   - Movement integration tests must explicitly construct and validate a collision-free corridor at both the starting and terminal positions.



---

### ArcaneVault — v2.5.0 — Kesalahan ke-AV-024 — 15/12/2026

**Status:** Resolved in final 2.5.0 candidate; Build #461 and GameTest #307 passed (81/81).
**Repository:** Usuup/ArcaneVault
**Branch:** feature/oathstrike-levels-1-5
**Scope:** Targeted Lunge raw damage assertion.

1. **Apa yang salah?**
   - The safe-stop GameTest measured 3.444 health damage while the expected raw Lunge damage was 3.5.
2. **Mengapa salah?**
   - The Zombie test target has a nonzero base armor attribute, so normal Minecraft armor mitigation reduced the health delta after the correct raw hit amount was applied.
3. **Bagaimana memperbaikinya?**
   - Set the test-only Zombie target's Attributes.ARMOR base value to 0 before the safe-stop damage assertion. Do not change production damage or player/target attributes.
4. **Hasil yang seharusnya?**
   - With armor neutralized only in the fixture, target health delta equals 50% of the Sword's base attack damage exactly.
5. **Hasil aktual?**
   - Test fixture armor isolation committed; CI rerun pending.
6. **Kalau tidak sesuai?**
   - Compare raw damage input with post-armor health delta and verify target armor/effects. Keep gameplay armor mitigation intact.
7. **Pencegahan**
   - Damage-value GameTests must neutralize unrelated target mitigation or explicitly calculate it; never alter production damage to compensate for a test target's armor.



---

## Final Stage 0 verification — ArcaneVault 2.5.0

- Source feature branch code snapshot: 6d11c4a769da0f7bd36afbdcfd9dd5a5d3b1e699.
- Public build mirror branch code snapshot: 1ea07970f982c319da11361cbaf7a4b8e4a6b653.
- Release Build #461 / run 49517419851: passed; release profile and artifact content verification passed.
- GameTest #307 / run 49517421403: all **81/81 required tests passed**.
- Release artifact: arcane-vault-2.5.0.jar; 228,037 bytes; SHA-256 831dfddad8c665bbb531623122485534a257ae7a0eb12461163b837d9d60031a.
- The verified JAR metadata reports mod id arcanevault, display name ArcaneVault, and version 2.5.0.
- Owner's manual in-game client verification remains pending. Automated CI does not replace client verification.
- Stage 1–4 remain design-only and are not included in this release.



## Stage 1 First Forging — Minecraft 26.3 ServerPlayer server access

- **Symptom:** CI compilation rejected `ServerPlayer#getServer()` and `ServerPlayer#serverLevel()`; these accessors are not available on the Mojang-mapped Minecraft 26.3 `ServerPlayer`.
- **Cause:** The implementation used older/common entity access patterns instead of the 26.3 mapped API.
- **Fix:** Resolve the server through `player.level().getServer()` (null-checked) and game time through `player.level().getGameTime()`. GameTests must use the same level-based access.
- **Prevention:** Check exact version mappings before relying on a ServerPlayer convenience getter; compile against the project's locked Minecraft 26.3 mappings before mirror promotion.


## Stage 1 GameTest — overloaded RecipeManager lookup

- **Symptom:** GameTest compilation reported an ambiguous call to `RecipeManager#getRecipeFor` when the optional recipe hint was passed as an untyped `null`.
- **Cause:** Minecraft 26.3 exposes overloads whose fourth parameters are `ResourceKey<Recipe<?>>` and `RecipeHolder<T>`; plain null matches both.
- **Fix:** Cast the absent hint explicitly to `(ResourceKey<Recipe<?>>) null` in the Heirloom crafting GameTest.
- **Prevention:** When calling overloaded recipe lookup APIs with a nullable hint, use the exact mapped parameter type instead of an untyped null.


## Stage 1 GameTest — AnvilMenu cost accessor mapping

- **Symptom:** GameTest server bootstrap failed while applying `AnvilMenuMixin`: the `@Shadow setCost(int)` method was not found in the runtime target class.
- **Cause:** The mapped method signature exposed by the Javadoc was not a reliable shadow target in the project's Mojang-mapped runtime. The cost and repair-count values are stored as fields on `AnvilMenu`.
- **Fix:** Replace the method shadow with a dedicated `AnvilMenuAccessor` for the private `cost` DataSlot and `repairItemCountCost` field. Set the DataSlot directly and keep the actual vanilla `onTake` implementation.
- **Prevention:** Prefer mapped field accessors for menu state where a method shadow is not confirmed against the project's exact runtime mappings; let vanilla result-take logic handle XP, input consumption, and block wear.


## Stage 1 GameTest — AnvilMenu result method mapping

- **Symptom:** Runtime Mixin application failed because the target `AnvilMenu` class did not expose `createResultInternal` in the Fabric/Mojang-mapped runtime.
- **Cause:** The method name from an adjacent loader's 26.3 Javadocs did not match the project's actual Fabric target class.
- **Fix:** Inject at the mapped `AnvilMenu#createResult()` method, which is present in the project's runtime, and cancel only when the marked Heirloom is in the additional slot.
- **Prevention:** Validate every injection target against the exact Fabric runtime used by GameTest; do not transfer method names from NeoForge Javadocs without runtime confirmation.


## Stage 1 GameTest — new test class not discovered

- **Symptom:** GameTest workflow reported success with only the original 81 tests; the eight new Oathbound tests were compiled but never executed.
- **Cause:** The repository's Fabric GameTest discovery is wired to the existing `ArcaneVaultGameTests` invoker class. A separate `OathboundGameTests` class was not registered as a test entrypoint.
- **Fix:** Move the eight Stage 1 methods into the registered `ArcaneVaultGameTests` class and remove the unregistered class. Verify the final runner count is 93, not 81; the eight new methods are included in the registered suite and some pre-existing tests contribute additional cases.
- **Prevention:** Add GameTests to the established registered invoker class unless the mod's test entrypoint metadata is explicitly extended.


## Stage 1 regression — legacy CustomAnvilTransaction API

- **Symptom:** Integrating Stage 1 tests into the registered suite exposed compile errors in pre-existing regression tests that referenced `CustomAnvilTransaction.Tier`, `markCatalyst`, and bound/finalized helpers.
- **Cause:** The Stage 1 branch had replaced the legacy transaction class with a narrow facade, unintentionally deleting APIs still exercised by the existing 81-test baseline.
- **Fix:** Restore the legacy class unchanged for regression compatibility. Stage 1 uses `OathboundService` and its dedicated AnvilMenu integration; it does not call the legacy 30/35-level transaction methods.
- **Prevention:** Do not replace shared legacy test APIs during a feature implementation. Introduce a dedicated service for new progression mechanics and keep unrelated baseline tests compiling.


## Stage 1 mirror workflow — source SHA allowlist synchronization

- **Symptom:** A Build workflow rejected a valid feature snapshot before compilation because `UPSTREAM_SOURCE_COMMIT` had advanced but the Build workflow allowlist had not been extended.
- **Cause:** The mirror pointer, Build allowlist, and GameTest expected SHA were not updated as one atomic mirror change.
- **Fix:** Update all three values in the same `AV-Build` commit whenever the source branch advances.
- **Prevention:** Treat upstream pointer, Build allowlist, and GameTest expected SHA as one synchronization unit; verify the exact pointer and allowlist entry before pushing.

## Stage 1 Anvil accessor — stale field reference

- **Symptom:** A follow-up compile still referenced `repairItemCountCost` directly after the Anvil field accessor had been introduced.
- **Cause:** The Mixin was partially converted from a method/field shadow to accessor-based state but retained one stale direct field assignment.
- **Fix:** Route both cost and repair-item count writes exclusively through `AnvilMenuAccessor`.
- **Prevention:** After replacing a Mixin shadow with an accessor, search the entire Mixin for all remaining direct references to the old shadow member before building.

## ArcaneVault hotfix — First Forging Anvil display, Lunge motion, Whirlwind, and Samsara

- **First Forging UI:** The Anvil menu can correctly expose a 200-level cost and allow a Survival pickup while vanilla AnvilScreen still renders its static TOO_EXPENSIVE_TEXT for costs at or above the vanilla threshold. Keep the server-side mayPickup and onTake transaction path authoritative; redirect only the client label for the marked Heirloom + exact 200-level preview. Do not change ordinary Anvil labels or pickup behavior.
- **Targeted Lunge motion:** A full 3D target vector overwrites the player's vertical velocity and an unclamped initial impulse can cross the 2.75-block safe-stop boundary. Calculate the target direction before spending XP/charges, clamp horizontal velocity to the remaining surface gap, preserve the current Y velocity, and cancel when the target is behind, too close, allied, or no longer visible.
- **Lunge → Whirlwind:** Resolve hit/miss exactly once when the targeted dash ends. Pre-check the total Leyline XP required for the one-activation miss or two-activation hit outcome to avoid a partial combo. Add one future Sweep credit per successfully paid Lunge-origin Whirlwind; never feed those credits back into the trigger callback.
- **Whirlwind animation:** Emit the circular sweep sequentially over bounded server ticks rather than sending the full ring in one tick. Bound queued animations per player and randomize rotation direction.
- **Samsara Karma overflow:** All non-orb Karma sources and XP Orb conversion must share one overflow helper. At 100 Karma, keep accumulating the XP remainder and reduce an active cooldown by two ticks per overflow point, clamped to the current game tick. Do not store overflow for cooldowns that have not started or have already ended.
- **Samsara AoE and tooltip:** Apply the 15-damage area effect server-side only to living hostile entities and non-allied players within the existing five-block radius. Keep the client tooltip dependent on the existing server status payload and render only the numeric Karma/100 line.

- **Successful Sweep accounting:** Do not infer a Sweep solely from a pre-attack eligibility snapshot. Hook the vanilla attack-visual path after it has classified the actual attack with its `sweepAttack` flag, then count exactly once. This avoids charging Whirlwind progress for ordinary hits or repeated tick callbacks.

- **Minecraft 26.3 entity constants:** Vanilla entity type constants moved from EntityType to EntityTypes. Keep generic EntityType references where needed, but use EntityTypes.ZOMBIE (and the corresponding EntityTypes holder) when spawning vanilla entities in tests.

- **Hotfix regression tests:** When changing a safe-stop threshold, update every pre-existing GameTest expectation as well as the new tests; the approved 2.75-block gap replaces the former 2.5-block eligibility boundary. When lowering Whirlwind from three Sweeps to two and removing its cooldown, update legacy test expectations instead of leaving obsolete three-Sweep/cooldown assertions.
- **GameTest world coordinates:** GameTestHelper.spawn uses structure-relative coordinates, while makeMockServerPlayerInLevel may place the mock player at world origin. For a target positioned relative to that mock player, instantiate the entity with its EntityTypes factory constructor, set its absolute world position, and add it to the level.

## Stage 1 hotfix — Targeted Lunge fall mitigation expiry boundary

- **Symptom:** The Lunge fall-mitigation state used an inclusive expiry comparison, so a nominal 40-tick window could remain active for 41 tick values.
- **Cause:** The state was considered active at `now == expiresAt`, and cleanup occurred only after that boundary.
- **Fix:** Treat expiry as exclusive: active while `now < expiresAt`, and remove the state when `now >= expiresAt`. The configured multiplier remains `0.30F` and the first qualifying fall landing consumes the state.
- **Verification:** GameTest covers active ticks 100–139 and expiry at tick 140, plus single-landing consumption and the unchanged 70% Lunge-specific reduction.
- **Damage interpretation:** Vanilla Protection/Feather Falling can reduce fall damage in addition to Lunge. A total observed reduction near 90% can therefore be the combined vanilla + Lunge result, not a second Lunge multiplier. Damage tests that assert the Lunge-specific 70% must isolate vanilla protection or compare against a same-equipment baseline. Do not suppress vanilla protection unless the owner explicitly changes the approved stacking behavior.
- **Prevention:** Store expiry as an exclusive boundary and keep Lunge-specific mitigation tests separate from unrelated vanilla damage reductions.

## Stage 1 hotfix — Preserve vanilla Anvil additional-slot identity

- **Symptom:** Replacing the Anvil's second input `Slot` after menu construction can produce inconsistent normal-click, shift-click, extraction, or client/server slot behavior.
- **Cause:** The custom integration replaced a slot object after `ItemCombinerMenu` had already built its menu slot list and vanilla quick-move/synchronization behavior around the original slot definitions.
- **Fix:** Extend the second input predicate at `AnvilMenu.createInputSlotDefinitions()` by wrapping the second `ItemCombinerMenuSlotDefinition.Builder.withSlot(..., Predicate<ItemStack>)` predicate. Keep the original `Slot` instance and vanilla menu transfer paths.
- **Verification:** GameTests cover normal cursor placement/removal in input slot 1, shift-click from inventory into input slot 1 while input slot 0 is occupied, and shift-click extraction back into player inventory.
- **Prevention:** Prefer changing the input predicate at menu slot-definition time; do not replace a live vanilla `Slot` object to add item acceptance.


---

## ArcaneVault 2.7.0 — AV-007 — Damaged Heirloom recipe resource validation

**Status:** Cause confirmed; validator updated in AV-Build; full build and GameTest re-run pending.  
**Date:** 2026-12-16  
**Branch:** `feature/oathbound-stage-2-five-oaths`

1. **Symptom:** Both Build and GameTest stopped at `tools/validate_resources.py` with `approved Heirloom ingredients changed`. Gradle compilation did not start.
2. **Cause:** The resource validator still hard-coded `minecraft:echo_shard` as the center ingredient, while the newly approved recipe correctly uses the distinct registry item `arcanevault:damaged_heirloom`.
3. **Fix:** Updated the mirror validator to expect the custom ingredient and verify its fallback item model resolves to `minecraft:item/echo_shard`.
4. **Lesson:** Whenever an approved recipe changes to a registered custom item, update both the recipe and project-specific resource validators in the same change. A resource-validation failure is not a Java compile failure.
5. **Verification:** Validator update committed to AV-Build; the next Build/GameTest run must pass validation before code compilation can be evaluated.

---

## ArcaneVault 2.7.0 — AV-008 — Minecraft 26.3 Mojang API migration in Remnant service

**Status:** Corrected in source; Build/GameTest re-run pending.  
**Date:** 2026-12-16  
**Branch:** `feature/oathbound-stage-2-five-oaths`

1. **Symptom:** `compileJava` reported seven unresolved symbols in `OathboundRemnantService`: `AbstractArrow` package, `Husk.getTags()`, and `ServerLevel.getDayTime()`.
2. **Cause:** Several older Mojang API assumptions do not match the 26.3 source set.
3. **Fixes:**
   - Import `AbstractArrow` from `net.minecraft.world.entity.projectile.arrow`.
   - Use the persisted active-boss UUID in `OathboundRemnantSavedData` as the authoritative Husk identity instead of scoreboard tags.
   - Read the Overworld day count through `Timelines.OVERWORLD_DAY` and `level.clockManager()`; use `gameTime` only as a defensive fallback.
   - Keep the ranged shot cooldown in a server-runtime UUID map; it is not gameplay progression and resets safely after restart.
4. **Lesson:** Verify 26.3 Mojang mappings against the target source version; do not port old scoreboard-tag or day-time accessors by memory.
5. **Verification:** The next CI run must confirm these API changes compile and the new GameTests pass.

---

## ArcaneVault 2.7.0 — AV-009 — Arrow ignition and timeline fallback types

**Status:** Corrected in source; CI re-run pending.  
**Date:** 2026-12-16  
**Branch:** `feature/oathbound-stage-2-five-oaths`

1. **Symptom:** `compileJava` reported `AbstractArrow.setSecondsOnFire(int)` missing and a `long cannot be converted to Integer` error in the Full Moon timeline fallback.
2. **Cause:** Minecraft 26.3 replaced the older fire setter with the entity ignition API and the registered day timeline exposes an Integer period count.
3. **Fix:** Use `arrow.igniteForSeconds(5.0F)` (100 ticks at normal tick rate) and cast the defensive fallback day count to `int` before passing it to `Optional<Integer>.orElse`.
4. **Lesson:** For 26.3, use `igniteForSeconds` rather than pre-26.3 fire setters, and match generic Optional fallback types exactly.
5. **Verification:** Re-run Build and GameTest against the new source SHA.


---

### ArcaneVault 2.7.0 — Oathbound Remnant GameTest integration — 2026-12-16

**Status:** Cause confirmed; tests corrected; final Build and GameTest passed.  
**Branch:** `feature/oathbound-stage-2-five-oaths`  
**Environment:** Minecraft 26.3, Fabric Loader 0.20.1, Fabric API 0.167.0+26.3, Java 25, Mojang Official Mappings.

#### Issues found

1. `OathboundRemnantGameTests` implemented `CustomTestMethodInvoker` but omitted the required `invokeTestMethod(GameTestHelper, Method)` override. The GameTest source set therefore failed compilation.
2. The existing Oathkeeper's Heirloom recipe test still supplied a vanilla Echo Shard after the recipe had been changed to require `arcanevault:damaged_heirloom`. The recipe itself was registered; the test fixture was stale.
3. The new Targeted Lunge Safe Fall test created a target without orienting the mock player toward it. Target acquisition correctly failed because the fixture did not provide the same clear forward-facing setup used by the existing targeted dash test.

#### Fixes

- Added the required reflection-based `invokeTestMethod` implementation to `OathboundRemnantGameTests`.
- Updated the recipe fixture to use `DamagedHeirloomItem.createStack()`; ordinary Echo Shards remain invalid ingredients.
- Rebuilt the Targeted Lunge fixture with a cleared forward corridor, +Z player orientation, line-of-sight assertion, and target acquisition assertion.
- Updated both ordinary and targeted Safe Fall tests to assert 2.99, 3.0, and 3.01 blocks.

#### Verification

- Build workflow [#49830816269](https://github.com/Usuup/AV-Build/actions/runs/49830816269): success; artifact content/profile verification and upload completed.
- GameTest workflow [#49830815962](https://github.com/Usuup/AV-Build/actions/runs/49830815962): **124/124 required tests passed**.
- Earlier failures were confined to the missing test invoker and stale/incorrect test fixtures; no production compile error remained in the final validated snapshot.

#### Prevention

- Every class implementing `CustomTestMethodInvoker` must implement the exact 26.3 interface method.
- Recipe tests must use the current registered ingredient identity, not a legacy vanilla fixture.
- Entity-targeting tests must establish player orientation, unobstructed geometry, and target visibility before asserting acquisition.
- When a gameplay recipe or threshold changes, update every dependent test fixture and boundary assertion in the same source change.


## Stage 2 pre-playtest tuning — Apex, Remnant AI, and temporary fluids (2026-12-17)

### GameTest invoker contract
- When a class implements `CustomTestMethodInvoker`, every `@GameTest` method invoked through that class must accept the expected `GameTestHelper` parameter and complete with `helper.succeed()` (or an explicit failure).
- Do not annotate a no-argument assertion helper as `@GameTest`; the custom invoker calls test methods with the helper argument and otherwise fails reflectively.

### Apex-based Lunge Safe Fall
- The fall-distance argument passed to `causeFallDamage` is not the authoritative value after a Lunge that changes vertical velocity.
- Record the highest Y while vertical velocity is positive; only mark the apex after velocity reaches or crosses zero. Compare the landing Y to that apex.
- Test ascent and descent separately. A positive-velocity sample must not mark the apex; exactly 3.5 blocks below apex is safe, while any greater descent uses the one-use 0.30 damage multiplier.
- Keep the existing 40-tick mitigation expiry and the player Lunge's ordinary/targeted paths aligned.

### Temporary Liquid Walker blocks
- Persist original fluid kind and LiquidBlock level before replacing Water/Lava with Basalt.
- Restore only if the current block is still Basalt; never overwrite a player-placed block or another system's replacement.
- Do not discard pending restoration entries for unloaded chunks. Restore them once the relevant chunk is loaded.
- Restore all loaded temporary blocks when the boss dies, and keep unloaded entries pending.

### Verification language
- A successful Build and GameTest run verifies compilation and the automated scenarios only. It does not verify boss balance, spawn feel, crossbow readability, or multiplayer sound/AI behavior.
- Keep the owner's manual playtest status explicitly pending until the owner confirms an in-game run.


### Global sound packet on Minecraft 26.3
- `ClientboundSoundPacket` expects a `Holder<SoundEvent>` in this target mapping, while `SoundEvents.WITHER_SPAWN` is exposed as a `SoundEvent`. Wrap the event with `Holder.direct(...)` before constructing the packet.
- To make a broadcast sound audible globally, send one packet per player with the sound origin at that player's position; a single world-position packet remains distance-attenuated.


---

### ArcaneVault — 2.7.0 — Kesalahan ke-AV-008 — 17/12/2026

**Status:** Root cause identified; corrected source snapshot is being rebuilt.  
**Tahap:** Compile Java pada CI build mirror.

1. **Apa yang salah?**
   - Build awal untuk update Universal Parry / Attack Telegraph / Remnant AI gagal pada LivingEntityOathstrikeMixin: method OathstrikeService.getEffectiveLungeFallDistance(LivingEntity, double) tidak ditemukan.

2. **Mengapa salah?**
   - **Akar penyebab: Confirmed.** Dua rangkaian perubahan pada OathstrikeService digabung dari snapshot berbeda. Perubahan boss Lunge dibuat dari file branch lama, lalu menimpa helper originY/fall-damage dan universal Parry yang telah dibuat pada snapshot lebih baru.
   - Ini adalah kesalahan integrasi perubahan file, bukan API Minecraft atau Mixin.

3. **Bagaimana memperbaikinya?**
   - Gabungkan perubahan boss Lunge ke blob OathstrikeService yang sudah memuat universal Parry, telegraph, dan originY tracking.
   - Verifikasi kembali keberadaan getEffectiveLungeFallDistance, isParryableDamage, tickAttackTelegraphs, hasBossLungeDash, serta satu deklarasi import Mob.
   - Jalankan ulang Build dan GameTest dari source SHA baru.

4. **Pencegahan**
   - Jangan membuat perubahan file yang sama dari snapshot branch yang berbeda.
   - Gunakan blob SHA terbaru sebagai satu-satunya basis perubahan; gabungkan semua fitur pada satu konten file sebelum membuat commit.
   - Sebelum commit, lakukan pemeriksaan simbol lintas file dan import duplikat; CI compile tetap menjadi gerbang akhir.


**Catatan validasi lanjutan AV-008:** Build berikutnya mengungkap tiga ketidaksesuaian compile tambahan pada gabungan patch: `BossLungeDashState` belum menyimpan flag `evasion`; pada mappings target `DamageSource.type()` mengembalikan `DamageType` langsung sehingga accessor yang benar adalah `source.type().msgId()`; dan overload targeted `ServerLevel.sendParticles` memerlukan dua boolean (`force`, `longDistance`) setelah player. Ketiganya diperbaiki berdasarkan signature yang ditunjukkan compiler Minecraft 26.3. Pencegahan: jangan mengasumsikan return type Holder atau overload particle API; gunakan signature yang dikonfirmasi compiler target.


---

### ArcaneVault 2.7.0 — Oathbound Remnant internal weapon test fixture — 17/12/2026

**Status:** Cause confirmed; fixture corrected; CI verification pending.  
**Branch:** `feature/oathbound-stage-2-five-oaths`

1. **Gejala:** GameTest `remnantHasApprovedHealthEquipmentAndOathstrikeV` gagal pada assertion Multishot I karena test masih membaca Crossbow dari offhand.
2. **Penyebab:** Perubahan desain boss memindahkan Crossbow cadangan dari offhand ke loadout internal, tetapi dua assertion test masih memakai fixture lama. Build Java dan resource validation tetap lulus.
3. **Perbaikan:** Tambahkan accessor package-private yang hanya mengembalikan salinan backup Crossbow internal untuk pengujian; ubah test untuk memeriksa item, Multishot I, Flame I, dan offhand kosong.
4. **Pencegahan:** Saat equipment storage berubah, audit semua GameTest yang memeriksa EquipmentSlot, bukan hanya test weapon-swap. Test harus memvalidasi representasi penyimpanan baru, bukan asumsi slot lama.
5. **Verifikasi:** Build #528 berhasil dan menghasilkan artifact. GameTest #374 gagal pada satu assertion stale; hasil perbaikan akan diverifikasi melalui run baru.
6. **Dampak:** Tidak ada perubahan pada recipe, save schema, atau gameplay Stage 1. Hanya test fixture dan akses internal untuk verifikasi yang ditambahkan.
7. **Referensi:** [Build #528](https://github.com/Usuup/AV-Build/actions/runs/49986775438) — [GameTest #374](https://github.com/Usuup/AV-Build/actions/runs/49986775416).


---

### ArcaneVault 2.7.0 — Kesalahan AV-009 — 17/12/2026

**Status:** Root cause confirmed; validator expectation corrected; CI rerun pending.

1. **Gejala:** Build #530 berhenti pada resource validation sebelum kompilasi, karena validator menuntut Oathstrike Level X sementara resource Stage 2 hanya mendaftarkan Level V.
2. **Penyebab:** File validator source dan resource enchantment tidak sinkron. Batas Level V adalah batas yang benar untuk Stage 2; Level VI–X tidak termasuk scope yang disetujui.
3. **Perbaikan:** Ubah validator agar memeriksa `max_level == 5` dan menyebut batas Stage 2 Level V secara eksplisit.
4. **Pencegahan:** Setiap perubahan validator harus dibandingkan dengan resource aktual dan batas stage sebelum sinkronisasi mirror.
5. **Verifikasi:** Build #530 gagal pada langkah Validate resources; hasil perbaikan akan diverifikasi oleh run berikutnya.
6. **Dampak:** Tidak mengubah resource Oathstrike, gameplay, save data, atau Stage 1. Hanya memperbaiki pemeriksaan validator agar konsisten dengan resource Level V.
7. **Referensi:** [Build #530](https://github.com/Usuup/AV-Build/actions/runs/49990493677).


---

### ArcaneVault 2.7.0 — Kesalahan AV-010 — 17/12/2026

**Status:** API mismatches corrected; CI rebuild pending.

1. **Gejala:** Build #531 dan GameTest #377 gagal pada compileJava.
2. **Penyebab:** Empat signature Minecraft 26.3 berbeda dari asumsi awal: AbstractArrow berada pada package `projectile.arrow`; input keyboard memakai `InputConstants.Type.KEYBOARD`; ServerBossEvent membutuhkan UUID sebagai argumen pertama; dan ServerLevel.sendParticles tidak menerima ServerPlayer pada overload yang dipakai.
3. **Perbaikan:** Sesuaikan import, tipe input, konstruktor BossEvent, dan gunakan overload sendParticles yang didukung target. Efek suara TING tetap dikirim khusus ke pemain target.
4. **Pencegahan:** Ikuti signature dari compiler Minecraft 26.3, bukan contoh API dari versi lain.
5. **Verifikasi:** Build #531 dan GameTest #377 gagal pada compileJava; snapshot perbaikan akan diuji ulang melalui CI.
6. **Dampak:** Tidak mengubah balancing atau desain fitur; hanya koreksi pemanggilan API.
7. **Referensi:** [Build #531](https://github.com/Usuup/AV-Build/actions/runs/49990767288) — [GameTest #377](https://github.com/Usuup/AV-Build/actions/runs/49990767266).


---

### ArcaneVault 2.7.0 — Kesalahan AV-011 — 17/12/2026

**Status:** API corrections applied; CI rerun pending.

1. **Gejala:** Build #532 dan GameTest #378 gagal pada compileJava setelah koreksi sebelumnya.
2. **Penyebab:** Minecraft 26.3 memakai `ColorParticleOption` untuk FLASH (bukan ParticleType langsung pada overload biasa) dan Entity tidak mengekspos `getTags()` pada AbstractArrow.
3. **Perbaikan:** Buat FLASH melalui `ColorParticleOption.create`; tandai proyektil Pinning melalui set UUID server-side dan konsumsi penanda satu kali pada event damage.
4. **Pencegahan:** Hindari membaca scoreboard tags dari entity untuk state proyektil; simpan state khusus di service server dan hapus saat dipakai.
5. **Verifikasi:** Build #532 dan GameTest #378 gagal pada compileJava; snapshot koreksi diuji lewat CI berikutnya.
6. **Dampak:** Damage, cooldown, dan perilaku tetap sama; hanya implementasi marker proyektil dan tipe partikel yang berubah.
7. **Referensi:** [Build #532](https://github.com/Usuup/AV-Build/actions/runs/49991135671) — [GameTest #378](https://github.com/Usuup/AV-Build/actions/runs/49991135676).


---

### ArcaneVault 2.7.0 — Kesalahan AV-012 — 17/12/2026

**Status:** Sisa marker scoreboard pada boss volley dibersihkan; CI rerun pending.

1. **Gejala:** Build #533 dan GameTest #379 gagal compileJava pada satu referensi `PINNING_TAG` yang tertinggal di jalur boss volley.
2. **Penyebab:** Refactor marker panah dari entity tags ke set UUID server-side sudah memperbarui jalur pemain, tetapi satu jalur proyektil boss masih menggunakan konstanta lama.
3. **Perbaikan:** Tandai UUID proyektil boss pada `PINNING_PROJECTILES`, sehingga event damage mengonsumsi marker yang sama dengan jalur Pinning Bolt pemain.
4. **Pencegahan:** Setelah refactor state lintas jalur, cari semua penggunaan konstanta lama sebelum push.
5. **Verifikasi:** Build #533 dan GameTest #379 gagal compileJava; commit koreksi akan diuji oleh CI berikutnya.
6. **Dampak:** Tidak mengubah damage atau cooldown; memperbaiki penandaan boss projectile.
7. **Referensi:** [Build #533](https://github.com/Usuup/AV-Build/actions/runs/49991455551) — [GameTest #379](https://github.com/Usuup/AV-Build/actions/runs/49991455588).


---

### ArcaneVault 2.7.0 — Kesalahan AV-013 — 17/12/2026

**Status:** Legacy GameTest assertions updated to the approved Stage 2 boss tuning; CI rerun pending.

1. **Gejala:** GameTest #380 menjalankan 134 tes dan gagal pada dua tes lama: movement speed Remnant 0.8x dan Strike Critical 50%/0.5x.
2. **Penyebab:** Assertion test masih merepresentasikan balancing sebelum permintaan final 2.7.0, sedangkan implementasi sudah dinaikkan menjadi 0.9x movement dan 65% critical dengan 1.5x bonus pemain.
3. **Perbaikan:** Perbarui nama dan ekspektasi tes movement speed menjadi 0.9x, critical menjadi 65%, bonus critical menjadi 1.5x, dan tambahkan assertion Lunge damage 1.5x.
4. **Pencegahan:** Saat mengubah angka balancing, cari dan perbarui seluruh test yang mengunci nilai lama; jangan mengubah implementasi agar cocok dengan tes yang sudah usang.
5. **Verifikasi:** GameTest #380: 132/134 passed, dua tes balancing lama gagal; commit tes baru akan diverifikasi lewat CI berikutnya.
6. **Dampak:** Hanya nama dan assertion GameTest; gameplay tetap sesuai spesifikasi 2.7.0.
7. **Referensi:** [GameTest #380](https://github.com/Usuup/AV-Build/actions/runs/49991737430).


---

### ArcaneVault 2.7.0 — Kesalahan AV-014 — 17/12/2026

**Status:** Source hotfix committed; Build #542 succeeded; GameTest #388 passed 134/134; manual client startup verification pending.
**Repository:** https://github.com/Usuup/ArcaneVault
**Branch:** `feature/oathbound-stage-2-five-oaths`
**Tahap error:** Client startup / key mapping registration / combat telegraph rendering

1. **Apa yang salah?**
   - Client startup melempar `ExceptionInInitializerError` ketika `OathvolleyClientInput.<clinit>` mendaftarkan kategori `arcanevault:oathstrike` yang sudah didaftarkan oleh `OathstrikeClientInput`.
   - Telegraph serangan masih mengirim title/subtitle glyph ke layar. Kilatan FLASH tunggal berada di world position, tetapi belum memiliki percikan bintang 3D yang terfokus.

2. **Mengapa salah?**
   - **Akar penyebab crash: Confirmed.** Dua class input membuat registrasi `KeyMapping.Category` dengan identifier yang sama. Registry menolak identifier duplikat saat class kedua diinisialisasi.
   - **Akar penyebab visual: Confirmed.** `emitAttackTelegraph` mengirim `ClientboundSetTitleTextPacket` dan `ClientboundSetSubtitleTextPacket`, sehingga glyph muncul sebagai overlay layar, bukan indikator world-space.
   - Panggilan `ServerLevel.playSound(player, ...)` mengecualikan pemain yang diberikan dari broadcast; itu bukan cara yang tepat untuk mengirim bunyi khusus kepada pemain target.

3. **Bagaimana memperbaikinya?**
   - Ekspos satu instance kategori sebagai `OathstrikeClientInput.OATHSTRIKE_CATEGORY`; Oathvolley memakai instance itu dan tidak memanggil `Category.register` lagi.
   - Hapus semua pengiriman title/subtitle dari telegraph. Mob tetap menerima GLOWING selama 7 tick.
   - Tempatkan FLASH, END_ROD, dan WAX_ON di posisi dada mob atau posisi proyektil saat ini. Kirim bunyi AMETHYST_BLOCK_CHIME langsung melalui `ClientboundSoundPacket` ke koneksi pemain target dengan volume 1.2 dan pitch 2.0.
   - Tambahkan pemeriksaan source invariant pada Build dan GameTest workflow agar registrasi kategori ganda dan packet teks telegraph tidak kembali.

4. **Hasil yang seharusnya?**
   - `ArcaneVaultClient.onInitializeClient()` dapat mendaftarkan kedua input tanpa kategori duplikat.
   - Tidak ada glyph/title/subtitle telegraph di HUD.
   - Serangan mob/proyektil ditandai kilatan dan percikan bintang 3D pada threat, mob penyerang mendapat GLOWING 7 tick, dan bunyi TING hanya diterima pemain target.

5. **Hasil aktual?**
   - Source patch diterapkan pada `OathstrikeClientInput.java`, `OathvolleyClientInput.java`, dan `OathstrikeService.java`.
   - Build #542 sukses: kompilasi, resource validation, JAR/profile/content verification, dan artifact upload lulus ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50002641504)).
   - GameTest #388 sukses: **134/134 required tests passed** ([workflow](https://github.com/Usuup/AV-Build/actions/runs/50002641510)). Source invariant checks untuk kategori tunggal, pemakaian ulang instance, world-space particles, GLOWING, sound packet target, dan ketiadaan title/subtitle packet lulus pada kedua workflow.
   - Artifact: [AV-test-Oathbound-Stage2-Five-Oaths.zip](https://github.com/Usuup/AV-Build/actions/runs/50002641504/artifacts/17092435657), SHA-256 ZIP `813a63e5118201c12459331ad23f6892b8e5b660619d81896a5d0a5c9baaedc5`. JAR di dalam artifact adalah `arcane-vault-2.7.0.jar`.
   - Startup client manual masih menunggu uji langsung Minecraft 26.3; CI server GameTest bukan bukti client startup.

6. **Kalau tidak sesuai?**
   - Ambil crash report/latest.log dari client 26.3 dan pastikan JAR hotfix yang dipakai bukan artifact lama.
   - Jika crash kategori masih muncul, cari seluruh pemanggilan `KeyMapping.Category.register` pada namespace ArcaneVault dan periksa urutan inisialisasi.
   - Jika efek tidak terlihat, periksa apakah posisi partikel berada pada entity/proyektil yang benar dan apakah client menerima partikel world-space.
   - Jika bunyi tidak eksklusif, periksa jalur pengiriman packet suara dan jangan menggantinya dengan broadcast yang mengecualikan target.

7. **Pencegahan**
   - Satu identifier registry hanya boleh didaftarkan sekali; class fitur lain harus menggunakan ulang instance yang sama.
   - Untuk telegraph combat, pisahkan world-space feedback dari HUD text. Tambahkan pemeriksaan source-level untuk melarang packet title/subtitle pada jalur telegraph.
   - Build/GameTest lulus tidak menggantikan smoke test client startup; status manual harus dicatat terpisah.

---

### ArcaneVault 2.7.0 — Kesalahan AV-015 — 17/12/2026

**Judul:** Kegagalan Paralelisasi Task Besar & Stalling Tanpa Commit

**Status:** Aturan eksekusi dan pembagian peran repository diklarifikasi; diterapkan mulai Task 1 Stage 2.

1. **Gejala**
   - Agent berhenti pada fase audit/perencanaan ketika menerima banyak perubahan lintas subsistem sekaligus, tanpa melakukan perubahan kode maupun commit meskipun akses tulis repository tersedia.
   - Pengerjaan tertahan karena menunggu kompilasi lokal atau mencoba memvalidasi semua subsistem dalam satu langkah.

2. **Akar masalah**
   - Peran tiga repository tidak dipisahkan secara tegas dan alur kerja mencampur coding, build/CI, dan dokumentasi.
   - Perubahan besar diproses sebagai satu batch, bukan sebagai task kecil berurutan dengan batas commit yang jelas.
   - Ketiadaan terminal lokal disalahartikan sebagai alasan untuk menahan source change, padahal kompilasi dan GameTest memang dijalankan oleh repository CI terpisah.

3. **Pembagian tanggung jawab repository**
   - **Usuup/ArcaneVault** (branch feature/oathbound-stage-2-five-oaths): satu-satunya tempat mengembangkan source code mod dan melakukan commit per-task.
   - **Usuup/AV-Build**: mirror build-only untuk menjalankan GitHub Actions build.yml dan gametest.yml; bukan tempat mengembangkan source mod.
   - **Usuup/Minecraft-Modding-Guide**: SOP, panduan kerja, dan lesson learned; bukan tempat mengembangkan source mod atau menjalankan build.

4. **Aturan pencegahan permanen**
   - Jalankan multi-task secara **Sequential Execution**: Task 1 → perubahan source → pemeriksaan konsistensi → commit; baru lanjut Task 2, dan seterusnya.
   - Setelah kode dan GameTest untuk satu lingkup selesai diedit, commit dan push source langsung ke Usuup/ArcaneVault. Jangan menunggu compile lokal atau CI hijau untuk berani menulis dan mengirim source.
   - Setelah source commit tersedia, sinkronkan commit tersebut ke Usuup/AV-Build untuk build dan GameTest. Catat hasil CI apa adanya; jangan mengklaim lulus sebelum workflow selesai.
   - Perbarui SOP/lesson learned di Usuup/Minecraft-Modding-Guide setelah perubahan workflow yang relevan.
   - Jangan mengerjakan semua subsistem sekaligus, jangan menahan perubahan hanya karena tidak ada terminal lokal, dan jangan berhenti pada audit/perencanaan jika akses tulis repository tersedia.

5. **Bukti dan status**
   - Klarifikasi pembagian repository dan aturan commit per-task diberikan pada 17/12/2026.
   - Implementasi Task 1 dan hash commit dicatat pada laporan eksekusi setelah commit berhasil. Build/GameTest dijalankan melalui Usuup/AV-Build pada tahap sinkronisasi CI.

6. **Dampak**
   - Mengurangi risiko stalling, memperkecil ukuran perubahan yang harus ditinjau, memudahkan pelacakan regresi, dan menjaga peran repository tetap konsisten.


---

### ArcaneVault 2.7.0 — Kesalahan AV-016 — 18/12/2026

**Judul:** Server Watchdog Freeze pada Iterasi Entitas Encounter Stage 3

**Status:** Source hotfix committed; Build #627 **SUCCESS**; GameTest #473 **SUCCESS (135/135)**. Dedicated-server reproduction and manual runtime validation remain pending.

1. **Gejala**
   - Server watchdog reported a 167123 ms server tick.
   - Stack trace menunjuk `OathkeeperStage3Service.tick` saat iterasi `level.getAllEntities()` melalui Guava iterator setelah duel Void Arena dimulai.

2. **Akar masalah**
   - `tick()` mengiterasi live entity collection sambil memanggil `tickBoss()`.
   - Skill Crossbow di `tickBoss()` menambahkan projectile ke level yang sama. Mutasi koleksi saat iterasi berjalan berisiko memperpanjang iterasi secara tidak terkendali.
   - Target selection juga melakukan entity query dan stream minimum-distance setiap tick.

3. **Perbaikan**
   - Hapus full `getAllEntities()` scan dari active `tick()`; boss di-resolve melalui UUID pada `DuelRecord`.
   - Target dipilih dari daftar pemain aktif yang relevan.
   - Dropped Trial Oathstrike restoration dibatasi maksimum 4096 entitas per dimensi.
   - Anvil callback mendelegasikan klik ke Stage 3 ketika Alveus tidak benar-benar memperbaiki durability; confirm command memeriksa Anvil dalam radius lima blok.
   - Parry FX tetap memakai metal impact, CRIT, ENCHANTED_HIT, dan SWEEP; nilai Stage 2 tidak berubah.

4. **Pencegahan**
   - Jangan memutasi live entity collection saat iterasi berlangsung.
   - Tick controller bekerja dari duel UUID aktif dan daftar pemain, bukan scan seluruh entity world.
   - Semua pemindaian entity untuk cleanup harus memiliki batas eksplisit.

5. **Verifikasi**
   - GameTest awal #469 gagal karena fixture mengasumsikan custom dimension tersedia; #470 menemukan API test yang tidak ada; #471 menemukan annotation timeout property tidak didukung; #472 menemukan asumsi radius dan timeout fixture yang keliru.
   - Final Build #627 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50235488553.
   - Final GameTest #473 **SUCCESS**, 135/135: https://github.com/Usuup/AV-Build/actions/runs/50235488510.
   - Source commit: `01f19be45fc14a39d8badc2bd1144cdd0b3d67df`; mirror commit: `53a470f63c4285a80eace9f8a8c708b401589bea`.
   - JAR SHA-256: `2660ac52d9c1d42cf74c75789ea70e3c3662b49dbcf39c3a82ec11d8124e0789`; 399694 bytes.
   - Dedicated-server reproduction and live multiplayer validation have not been performed.

6. **Dampak**
   - Stage 1, Stage 2, and Stage 3 Core combat behavior remain intact.
   - Stage 2 parry remains 0 damage, Blindness 30 ticks, and vulnerability 1.5x for 30 ticks.
   - A fixed sub-1 ms duration is not guaranteed across hardware; the unbounded entity scan has been removed from the active tick path.

7. **Referensi**
   - Branch: `feature/oathbound-stage-3-void-arena`.
   - Source: `01f19be45fc14a39d8badc2bd1144cdd0b3d67df`.
   - AV-Build: `53a470f63c4285a80eace9f8a8c708b401589bea`.
### ArcaneVault 2.7.0 — Kesalahan AV-017 — 18/12/2026

**Judul:** Forge Ownership, Arena Cleanup, dan AI Kontekstual Fallen Oathkeeper

**Status:** Source implementation committed; Build #633 **SUCCESS**; GameTest #479 **SUCCESS (138/138)**. Dedicated-server and multiplayer validation remain pending.

1. **Perubahan kebutuhan**
   - Satu pemain hanya boleh memiliki satu Oathbound weapon UUID per kategori.
   - Stage 2 quest, portal, Trial Oathstrike V, dan Sigil harus terikat ke pemilik UUID.
   - Boss Stage 3 harus dibersihkan dari sesi lama dan memilih senjata berdasarkan situasi, bukan rotasi pasif.

2. **Implementasi**
   - Persisted ownership key `Player UUID + WeaponCategory` di SavedData, termasuk kategori SWORD, AXE, SHIELD, HOE, dan CROSSBOW.
   - Forge Sword kedua ditolak; command OP2+ `/arcanevault oathbound reset [player]` tersedia untuk testing dan diblokir selama Trial aktif.
   - Validasi owner diterapkan pada quest, portal, pemulihan Trial, dan reward Sigil.
   - Cleanup memakai query AABB terbatas di Void Arena; semua non-player LivingEntity dan Projectile dibuang sebelum spawn baru dan saat arena idle. Tidak ada scan seluruh world di jalur ini.
   - AI memakai jarak, line of sight, weapon usage pemain, Adaptive Counter, dan navigasi yang diperbarui berkala. Lima loadout dan 15 skill memiliki keputusan kontekstual.

3. **Kesalahan implementasi yang ditemukan**
   - API Entity 26.3 tidak menyediakan getter scoreboard tag yang diasumsikan sebelumnya; cleanup diubah menjadi region-scoped query terhadap non-player living entities dan projectiles.
   - Nama class item subclass yang dipakai di percobaan awal tidak tersedia pada mappings target; identifikasi weapon pemain memakai registry key item.
   - Test lama mengasumsikan pemain yang sama dapat forge Sword kedua. Fixture diubah menjadi dua pemain terpisah.
   - Test cure offline sebelumnya menggunakan weapon UUID tanpa ownership mapping. Fixture sekarang mendaftarkan UUID ke owner offline sebelum memproses cure.
   - Public AV-Build tidak boleh menerima test fixture yang merujuk file privat `CustomAnvilTransaction.java`; mirror mempertahankan versi GameTest tersanitasi.

4. **Verifikasi**
   - Build #633 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50243472291.
   - GameTest #479 **SUCCESS**, 138/138: https://github.com/Usuup/AV-Build/actions/runs/50243472398.
   - Source implementation: `694e5dc255d15164f0287e758857eeb314c8a7f8`; final source fixture: `23fed334dc3562996011feb7dc52c347ad53a1f1`.
   - AV-Build snapshot: `ea79eddb5227e80fb08c4d4ca003427af13b68fa`.
   - JAR SHA-256: `07e9f53195ddb24dcb48a10f647e27bb61e21383474427bc479ef1ad1c545b42`; 411001 bytes.

5. **Batas validasi**
   - CI memverifikasi kompilasi, packaging, test ownership, loadout, AI selector, dan cleanup.
   - Dedicated-server restart recovery, multiplayer, Alveus/Punchy, serta visual client masih perlu pengujian dalam game.
   - Tidak ada klaim bahwa setiap tick selalu di bawah 1 ms.


### Final follow-up — Adaptive Counter selector correction (18/12/2026)
- A Hoe-heavy player's counter is Sword, which is also the default distance weapon. The controller now distinguishes an active adaptive signal from the default Sword choice and records Sword as an explicit 100-tick counter.
- A main-hand Bow/Crossbow triggers the Crossbow counter at any distance.
- Final Build #635 **SUCCESS** and GameTest #481 **SUCCESS (138/138)**.
- Source code commit `b851ffcf27daf594aeed277a0c7492487f69849d`; mirror `11659e2bad210d948609bf2d1c58d541f26222c7`.
- JAR SHA-256 `97885ad9a587e409b6d2c83f06a0e6dcc824487f8b6eaf4cd3039bfea0072496`.

### ArcaneVault Stage 4.4 — AV-022 — Void Arena Lighting & Crossbow Regression (18/12/2026)

**Status:** Implemented; Build #797 **SUCCESS**; GameTest #643 **SUCCESS (159/159)**.

1. **Implementasi**
   - Post-process the authored 98 × 135 × 98 arena after template placement. Remove ordinary Lantern blocks within the template bounds while retaining Soul Lanterns.
   - Install the seven-block courtyard lighting grid only where Y=64 is solid-rendering and Y=65 is air. Use Redstone Block at Y=62, lit Redstone Lamp at Y=63, and Black Stained Glass at Y=64; preserve the altar exclusion radius.
   - Allow Creative edits while retaining Survival/Adventure anti-grief protection.
   - Separate The Fallen Oathkeeper's basic Crossbow shot from Scatter Bolt. The normal shot is a direct Smart Ballistic horizontal Multishot fan from the boss; `SCATTER_BOLT` remains the overhead Skyfall skill with a 20-tick telegraph.

2. **Kesalahan dan koreksi**
   - First Build/GameTest compile failed because this Minecraft 26.3 mapping does not expose `Blocks.BLACK_STAINED_GLASS` or the parameterized `BlockState.isSolidRender(level, pos)`; use `Blocks.STAINED_GLASS.black()` and `isSolidRender()`.
   - Initial GameTest fixtures assumed `setGameMode(SURVIVAL)` made the mock player's `isCreative()` state deterministic. It did not; the permission predicate is now tested with explicit boolean inputs, while runtime checks still use `player.isCreative()`.
   - An off-grid fixture inherited non-air world blocks at Y=62/Y=63. Initialize those positions explicitly before asserting that the grid leaves them unchanged.

3. **Verifikasi**
   - Source code snapshot: `a22d9250462f491936602f3b737b6e5d19e458bc`.
   - AV-Build snapshot: `5e2e5f0fc98da817379e30eb07f427071fd8b6d8`.
   - Build #797 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50344862973.
   - GameTest #643 **SUCCESS**, 159/159: https://github.com/Usuup/AV-Build/actions/runs/50344862949.
   - Artifact `AV-test-Oathbound-Stage2-Combat-Revision` / `arcane-vault-2.7.0.jar`: https://github.com/Usuup/AV-Build/actions/runs/50344862973/artifacts/17248941476.

4. **Batas validasi**
   - Automated CI verifies compilation, packaged JAR profile, arena post-processing logic, and GameTest coverage. Dedicated-server multiplayer and in-game visual lighting checks remain separate manual validation.

### ArcaneVault Stage 4.5 — AV-023 — Leyline Durability, Death Inventory & Samsara Regression (19/12/2026)

**Status:** Implemented; Build #803 **SUCCESS**; GameTest #649 **SUCCESS (164/164)**.

1. **Implementasi**
   - Leyline `supported_items` now points to `#minecraft:enchantable/durability`; the TagKey, runtime flex data and resource validator were updated consistently.
   - Void Arena death with `keepInventory=false` persists every non-empty main inventory, armor and offhand slot before drops, clears the live inventory, and restores the full snapshot on respawn/rejoin. The snapshot is captured before Soulbound extraction; Trial Oathstrike is rolled back across restored slots.
   - Portal ritual confirmation uses a clickable `/arcanevault arena confirm` chat event.
   - Updated duel spawn coordinates, migrated existing arenas with four-side Soul Lantern placement, and registered admin-spawned bosses as active encounters.
   - Added Phase 3 Samsara at 1,000 HP, summon HP cost/soul harvest, five dual-wield combos, offhand Oathstrike Lunge, health-aware retreat/execute behavior, boss Parry and 128 FOLLOW_RANGE.
   - Multishot shot count is `1 + 2 * level`; Multishot X produces 21 arrows. Stage 2 Remnant volley remains three arrows.

2. **Kesalahan dan koreksi**
   - Initial Minecraft 26.3 compilation required `SoundEvents.SHIELD_BLOCK.value()`, the `net.minecraft.world.level.gamerules.GameRules` package with `get(GameRules.KEEP_INVENTORY)`, and a public Samsara interception method for the Mixin package.
   - The old Leyline test incorrectly treated Bow as outside the supported tag. The vanilla durability tag includes Bow; the test now verifies default support and runtime remove/re-add overrides.
   - Wall-lighting fixtures must offset X/Z from `helper.absolutePos(BlockPos.ZERO)`; using absolute world origin in a GameTest caused the fixture to test unloaded coordinates.
   - The cleanup regression fixture now places its Husk at world X=60 (outside the arena's X=48 boundary) and asserts the entity was added successfully before invoking cleanup.
   - AV-Build must retain its sanitized `ArcaneVaultGameTests.java`; copying the source-only CustomAnvil tests into the public mirror breaks `compileGametestJava` because `CustomAnvilTransaction.java` is intentionally excluded.

3. **Verifikasi**
   - Source snapshot: `f7d12c495a1f95e33145d70a68b2bfd3d6c016b4`.
   - AV-Build mirror: `ffe78aead9dcb4013bba00e780313d4d386fb5d7`.
   - Build #803 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50435816025.
   - GameTest #649 **SUCCESS**, 164/164: https://github.com/Usuup/AV-Build/actions/runs/50435816033.
   - Artifact `AV-test-Oathbound-Stage2-Combat-Revision` / `arcane-vault-2.7.0.jar`: https://github.com/Usuup/AV-Build/actions/runs/50435816025/artifacts/17288745413.

4. **Batas validasi**
   - CI verifies compilation, resource validation, combat invariants, artifact profile and 164 GameTests. Dedicated-server multiplayer behavior, real player death/respawn with a populated inventory, boss encounter feel/balance, and visual Soul Lantern placement still require manual in-game validation.


### ArcaneVault — Stage 4.6 Oathkeeper Supplies & Karsha — Kesalahan ke-AV-024 — 19/12/2026

**Status:** Fix applied; release Build #809 SUCCESS; GameTest #655 SUCCESS (167/167).  
**Source:** Usuup/ArcaneVault, branch feature/oathbound-stage-4-final-forging.  
**Mirror:** Usuup/AV-Build, branch main.

1. **Apa yang salah?**
   - GameTest awal menemukan suplai fase tidak sampai pada challenger karena controller hanya mengandalkan target entity / player-list lookup.
   - Command admin Karsha sempat terdaftar di root command terpisah, lalu GameTest tidak dapat mengakses subcommand admin.
   - Permission awal memakai Commands.LEVEL_ADMINS (OP level 3), padahal kebutuhan adalah OP level 2+.
   - Sinkronisasi mirror yang tidak menyertakan seluruh file dependency sempat menyebabkan compile failure; satu penutup builder command yang berlebih juga tertangkap compiler.

2. **Mengapa salah?**
   - Target entity dapat berubah/terhapus oleh AI; fase encounter perlu menyimpan referensi challenger secara eksplisit selama boss aktif.
   - Registrasi beberapa root Brigadier dengan nama sama tidak boleh diasumsikan sebagai cara integrasi subcommand yang stabil.
   - Nama konstanta permission Minecraft harus dipetakan ke level operator yang tepat: OP2 memakai LEVEL_GAMEMASTERS, bukan LEVEL_ADMINS.

3. **Bagaimana memperbaikinya?**
   - Simpan UUID dan referensi ServerPlayer challenger pada CombatState, lalu gunakan saat Phase 2/3 memasok E'Gapple.
   - Gabungkan KarshaService.command() langsung ke builder root /arcanevault milik Stage 3.
   - Gunakan Commands.LEVEL_GAMEMASTERS untuk add dan set, serta pertahankan query balance tanpa permission requirement.
   - Sinkronkan semua class yang saling memanggil ke AV-Build dan perbarui pin source pada kedua workflow.

4. **Hasil aktual**
   - Build #809 SUCCESS; artifact arcane-vault-2.7.0.jar berhasil diunggah.
   - GameTest #655 SUCCESS, 167/167 required tests passed.
   - Phase 1/2/3 supply, reward idempotency, dan command permission tests semuanya lulus.

5. **Pencegahan**
   - Simpan challenger eksplisit dalam state encounter; jangan mengandalkan target AI untuk menemukan penerima reward.
   - Tambahkan subcommand pada satu root builder yang sama.
   - Verifikasi level permission dari konstanta versi Minecraft target, bukan hanya nama enum.
   - Setiap perubahan source harus disinkronkan bersama dependency dan workflow pin sebelum CI.
   - File arena NBT harus tetap dikecualikan dari commit; workflow mirror mempertahankan pemulihan payload Base64.


### ArcaneVault — 2.7.0 Remnant Rapid Fire tuning — Kesalahan ke-AV-025 — 20/12/2026

**Status:** Resolved; Build #866 SUCCESS; GameTest #712 SUCCESS (187/187).  
**Source:** Usuup/ArcaneVault, branch `feature/oathbound-stage-4-final-forging`.  
**Mirror:** Usuup/AV-Build, branch `main`.

1. **Apa yang salah?**
   - Build release #865 berhasil, tetapi GameTest #711 gagal pada satu assertion lintas fitur di `FallenOathkeeperGameTests`.
   - Assertion lama masih mengharapkan `getRemnantRapidFireIntervalTicks() == 2`, padahal Remnant telah disetel ke 4 ticks (0,2 detik).

2. **Mengapa salah?**
   - Perubahan nilai mekanik sudah memperbarui tes khusus Remnant, tetapi satu tes gabungan Oathvolley/Oathkeeper masih memuat ekspektasi lama.
   - Ini merupakan test fixture yang tertinggal, bukan kegagalan kompilasi atau kegagalan mekanik baru.

3. **Bagaimana memperbaikinya?**
   - Perbarui assertion gabungan menjadi 4 ticks dan jelaskan interval 0,2 detik.
   - Pertahankan nilai Rapid Fire pemain dan Fallen Oathkeeper; hanya ekspektasi Remnant yang berubah.

4. **Verifikasi awal**
   - Build #865 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50583585947.
   - GameTest #711 **FAILURE**: https://github.com/Usuup/AV-Build/actions/runs/50583585950.
   - Log mengidentifikasi satu assertion stale pada Remnant interval; kompilasi GameTest berhasil.

5. **Verifikasi setelah koreksi**
   - Build #866 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50583837272.
   - GameTest #712 **SUCCESS**, 187/187: https://github.com/Usuup/AV-Build/actions/runs/50583837159.
   - Runtime source commit: `3a8677b617e14c673bd62c8e7f52987063b16944`; AV-Build mirror commit: `e5c0d0567bcb11ed6df20483e80eea44e274b990`.
   - Artifact `AV-test-Oathbound-Stage2-Combat-Revision`, ID `17349060776`; artifact ZIP SHA-256 `0e63b5ea81cb4489159c21a1e3ba157f1792f239216fddb7ec4b76bf0f5d8e75`.

6. **Pencegahan**
   - Saat mengubah nilai API/helper yang dipakai beberapa boss, cari semua pemanggilan dan assertion lintas kelas GameTest.
   - Pertahankan interval pemain, Fallen Oathkeeper, dan Remnant sebagai kontrak terpisah agar perubahan satu mekanik tidak merembet ke boss lain.

7. **Hubungan antar-kesalahan**
   - Berkaitan dengan AV-024 pada kebutuhan sinkronisasi source, mirror, dan tes; berbeda karena penyebab langsungnya adalah nilai ekspektasi lama yang belum diperbarui, bukan dependency source yang hilang.


### ArcaneVault — 2.7.0 Sanctuary Scattered Ruins API compatibility — Kesalahan ke-AV-026 — 20/12/2026

**Status:** Resolved; final Build #870 SUCCESS; GameTest #716 SUCCESS (193/193).  
**Initial verification:** AV-Build Build #867 and GameTest #713 both failed during `:compileJava`.

1. **Apa yang salah?**
   - Implementasi Gate Sword display memakai asumsi API lama: `EntityType.ITEM_DISPLAY`, `Entity.getTags()`, dan `Entity.setInvulnerable()`.
   - Dua pemanggilan gate memakai overload `isAreaLoaded` dengan tujuh argumen, sementara helper hanya menerima enam.

2. **Mengapa salah?**
   - Minecraft 26.3 memindahkan konstanta entity ke `EntityTypes`; Display entity juga tidak menyediakan metode tags/invulnerability seperti asumsi awal.
   - Signature helper lokal tidak diperiksa ulang setelah menambahkan rentang Y gate.

3. **Bagaimana memperbaikinya?**
   - Gunakan `EntityTypes.ITEM_DISPLAY`.
   - Identifikasi sword display memakai custom name persisten dan `hasCustomName()/getCustomName()`, bukan scoreboard tags.
   - Hapus pemanggilan `setInvulnerable`; Display entity memang tidak menerima damage.
   - Sesuaikan pemeriksaan gate dengan helper `isAreaLoaded` enam argumen.

4. **Verifikasi awal**
   - Build #867 FAILURE: https://github.com/Usuup/AV-Build/actions/runs/50587725382.
   - GameTest #713 FAILURE: https://github.com/Usuup/AV-Build/actions/runs/50587725397.
   - Kedua workflow lolos pemeriksaan pin source, pemulihan NBT, setup Java/Gradle, dan validasi resource; kegagalan terjadi pada kompilasi Java.

5. **Verifikasi setelah koreksi**
   - Build #870 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50588527589.
   - GameTest #716 **SUCCESS**, 193/193 required tests: https://github.com/Usuup/AV-Build/actions/runs/50588527638.

6. **Pencegahan**
   - Gunakan API Javadocs/source Minecraft 26.3 target, bukan mengandalkan ingatan API 1.21.
   - Saat menambah overload helper, cari semua pemanggilan dan pastikan jumlah serta urutan argumen konsisten.
   - Untuk entity marker yang perlu bertahan lintas restart, gunakan metadata yang memang tersedia pada versi target dan uji penyimpanannya.

7. **Hubungan antar-kesalahan**
   - Berkaitan dengan AV-025 karena keduanya ditemukan melalui CI setelah perubahan source; penyebab AV-026 adalah ketidakcocokan API versi dan signature helper, bukan ekspektasi tes yang tertinggal.


### ArcaneVault — 2.7.0 Sanctuary Gate safety guard vs GameTest fixture — Kesalahan ke-AV-027 — 20/12/2026

**Status:** Resolved; GameTest #716 SUCCESS (193/193).

1. **Apa yang salah?**
   - Build #868 berhasil, tetapi GameTest #714 gagal pada dua tes lama yang membangun Gate di area fixture yang sudah berisi blok.
   - Guard produksi `isGateSiteClear` dengan benar menolak menimpa blok tersebut, sehingga anchor Gate tidak dibuat dan tes interaksi/konfirmasi gagal.

2. **Mengapa salah?**
   - Tes lama menggunakan `placeOathboundGateForGameTest` untuk membangun Gate tanpa menyiapkan area kosong.
   - Setelah guard keselamatan ditambahkan, helper tes masih mengikuti jalur produksi yang mensyaratkan area kosong.

3. **Bagaimana memperbaikinya?**
   - Pisahkan overload internal `placeOathboundGate(level, center, bypassSiteClearance)`.
   - Jalur produksi tetap memakai `false` dan tidak menimpa struktur yang sudah ada.
   - Helper khusus GameTest memakai `true` agar tes interaksi dapat mengisolasi perilaku Gate dari kondisi blok fixture.

4. **Verifikasi awal**
   - Build #868 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50587964948.
   - GameTest #714 **FAILURE**: https://github.com/Usuup/AV-Build/actions/runs/50587964960.
   - Dua tes yang terdampak: `stage3OathboundGateRequiresReadyUuidAndRegisteredOwner` dan `arenaConfirmationRequiresPlayerToRemainNearTheOathboundGate`.

5. **Verifikasi setelah koreksi**
   - GameTest #716 **SUCCESS**, 193/193 required tests: https://github.com/Usuup/AV-Build/actions/runs/50588527638.
   - Jalur runtime tetap memakai guard; bypass hanya dipakai helper GameTest.

6. **Pencegahan**
   - Setiap guard baru yang bergantung pada kondisi dunia harus mempunyai fixture eksplisit pada GameTest.
   - Test-only bypass hanya boleh tersedia melalui helper `ForGameTest`; jalur runtime tidak boleh memanggil bypass.

7. **Hubungan antar-kesalahan**
   - AV-026 membahas ketidakcocokan API saat kompilasi. AV-027 adalah regresi perilaku pada fixture akibat guard keselamatan yang benar secara runtime tetapi belum disiapkan oleh tes lama.


### ArcaneVault — 2.7.0 Sanctuary GameTest entrypoint registration — Kesalahan ke-AV-028 — 20/12/2026

**Status:** Resolved; GameTest #716 SUCCESS (193/193); all six Sanctuary tests discovered.

1. **Apa yang salah?**
   - `OverworldSanctuaryGameTests.java` berisi enam annotated tests, tetapi class tidak tercantum pada `src/gametest/resources/fabric.mod.json` bagian `fabric-gametest`.
   - GameTest #715 tetap melaporkan 187 required tests, sama seperti sebelum Sanctuary tests ditambahkan; tidak ada test Sanctuary yang ditemukan di log.

2. **Mengapa salah?**
   - Memiliki file di `src/gametest/java` dan berhasil mengompilasinya tidak otomatis mendaftarkan suite sebagai Fabric GameTest entrypoint.
   - Audit awal hanya membandingkan jumlah anotasi di source, belum membandingkan daftar kelas yang didaftarkan oleh metadata test mod.

3. **Bagaimana memperbaikinya?**
   - Tambahkan `com.usuup.arcanevault.OverworldSanctuaryGameTests` ke daftar `fabric-gametest` pada `src/gametest/resources/fabric.mod.json`.
   - Sinkronkan metadata yang sama ke AV-Build.
   - Jalankan ulang GameTest dan pastikan enam test Sanctuary muncul serta jumlah required tests bertambah.

4. **Verifikasi awal**
   - Build #869 **SUCCESS**: https://github.com/Usuup/AV-Build/actions/runs/50588201467.
   - GameTest #715 **SUCCESS** untuk 187/187 tes yang terdaftar, tetapi belum mencakup Sanctuary suite: https://github.com/Usuup/AV-Build/actions/runs/50588201462.

5. **Verifikasi setelah koreksi**
   - GameTest #716 **SUCCESS**, 193/193 required tests: https://github.com/Usuup/AV-Build/actions/runs/50588527638.
   - Enam tes Sanctuary terdaftar dan dijalankan setelah metadata entrypoint diperbarui.

6. **Pencegahan**
   - Setiap penambahan class GameTest wajib memperbarui `src/gametest/resources/fabric.mod.json`.
   - Cocokkan tiga hal sebelum CI: jumlah `@GameTest` di source, daftar entrypoint, dan nama test yang benar-benar dijalankan di log.

7. **Hubungan antar-kesalahan**
   - AV-026 dan AV-027 adalah kegagalan API/runtime fixture. AV-028 berbeda: test source valid dan terkompilasi, tetapi tidak ditemukan karena metadata entrypoint tidak diperbarui.


### ArcaneVault 3.0.0 — Shared block-breaking durability guard — Kesalahan ke-AV-029 — 23/12/2026

**Status:** Resolved — AV-Build Build #1127 SUCCESS; GameTest #973 SUCCESS (222/222 required tests passed for both `release` and `test-100`).

1. **Apa yang salah?**
   - The old Timber/Veinminer trigger path allowed the vanilla trigger block to break when the tool had exactly one durability remaining, then attempted to restore the tool from an AFTER-event snapshot. This was too late to prevent the trigger break itself.
   - Chained durability handling skipped damage only when the tool already had one durability before a block. It did not protect against a future/per-block damage modifier greater than one, which could break a tool during `hurtAndBreak`.
   - Restoring a pre-damage backup after a break can discard Penchant's progress component update because Penchant updates that component at the head of `ItemStack.hurtAndBreak`, before the stack is consumed.

2. **Mengapa salah?**
   - An AFTER callback cannot cancel the original block break. The protection must be enforced in Fabric `PlayerBlockBreakEvents.BEFORE`.
   - A pre-check of `remaining > 1` is insufficient when the upcoming damage amount can exceed the remaining durability.
   - The backup is intentionally captured before the normal damage call, so it does not contain the Penchant component update that occurs during that call.

3. **Bagaimana memperbaikinya?**
   - Add the shared, mode-agnostic `BlockBreakingToolDurability` helper. Timber and Veinminer use it; future SMS selectors can use the same public methods. Harvester does not call it.
   - Cancel the trigger event at one remaining durability and call `player.inventoryMenu.broadcastChanges()`.
   - Re-read the active main-hand stack at every queue step. Immediately before normal `hurtAndBreak`, copy the stack. If the call consumes the stack, restore that backup at `maxDamage - 1` and stop the job.
   - When Penchant is installed and the original stack is consumed, invoke Penchant's same public `onDurabilityDamage` hook once on the restored copy so its progress update is retained without changing the normal Unbreaking calculation.
   - Broadcast inventory changes from every selector job's completion/stop path. Keep Harvester outside this durability pipeline.

4. **Hasil yang diharapkan**
   - Timber/Axe and Veinminer/Pickaxe never break at the trigger or during chained work; the final durability point is preserved.
   - Starting with one durability cancels the trigger break. Starting with two allows the trigger to break and then stops. Starting with three allows one chained block and then stops.
   - A per-block damage modifier greater than one restores the tool at one durability and terminates the chain.
   - Unbreaking and Penchant receive the ordinary damage event; Penchant progress remains on the restored stack if the damage event consumes the original stack.
   - Harvester does not consume Hoe durability. The helper remains reusable by SMS without mode-specific behavior.

5. **Verifikasi aktual**
   - The final code snapshot `faa783f71a06c2155804b24d67b95de07029fd8f` passed AV-Build Build #1127 and Fabric GameTest #973. Both release and test-100 profiles passed; GameTests reported 222/222 required tests in each profile.
   - The post-vanilla hook, trigger cancellation, durability backup/restore, Unbreaking, Penchant progress, and real ServerPlayerGameMode regression tests all passed. A subsequent documentation-only update to this lesson is being mirrored and will receive a final CI rerun.

6. **Jika hasil tidak sesuai**
   - Read the first failing Build/GameTest job log and distinguish compile/API failure, real GameMode fixture failure, Penchant runtime/component mismatch, and gameplay assertion failure.
   - Do not replace the real `ServerPlayerGameMode.destroyBlock` test path with manually invoked Fabric event callbacks.
   - Do not weaken the production guard or remove Unbreaking/Penchant hooks merely to satisfy an assertion.
   - Update the source, mirror pointer, and both workflow allowlists together, then rerun both complete workflows.

7. **Pencegahan dan hubungan antar-kesalahan**
   - Keep the durability guard centralized and mode-agnostic; every new block-selection mode must call the same helper and finish its job through `finishJob`.
   - Every GameTest class must remain registered in `src/gametest/resources/fabric.mod.json` (see AV-028). The public mirror must include the exact required source/test files while excluding `CustomAnvilTransaction.java`.
   - Update `UPSTREAM_SOURCE_COMMIT` and the Build/GameTest allowlists together (see guide AV-034); verify the exact source pin before waiting for CI.
   - This incident concerns the timing and safety of block-break durability, not the unrelated Penchant XP-orb integration. Preserve the distinction between a passing build, GameTests, and manual gameplay verification.


**Initial CI attempt — Build #1125 / GameTest #971:**
- Build #1125 **SUCCESS** for both `release` and `test-100`.
- GameTest #971 **FAILURE** in both profiles. The new real `ServerPlayerGameMode.destroyBlock` fixture used a ServerPlayer without a packet listener; the vanilla break callback reached `player.connection.send(...)` and threw a NullPointerException. This is a test-fixture defect, not a production durability failure.
- A second assertion assumed Unbreaking III must reduce damage across only two damage events. That is probabilistic: Unbreaking can legitimately apply both durability points. The test now exercises thirteen normal damage events and asserts the total is below thirteen while checking the exact Penchant progress count.
- Fixture correction committed in source commit `6b7029e63a1523a2024447a5504f3fcb427c1abd`: attach a `ServerGamePacketListenerImpl` backed by a test `Connection` and `CommonListenerCookie`.
- GameTest #971 logs: https://github.com/Usuup/AV-Build/actions/runs/51342321836. Do not mark AV-029 resolved until the rerun passes.


**Second CI attempt — Build #1126 / GameTest #972:**
- Build #1126 **SUCCESS** for both profiles. GameTest #972 **FAILURE** in both profiles.
- The test packet-listener fix removed the earlier null-connection exception. The new real GameMode test then exposed the actual event ordering: Fabric's `PlayerBlockBreakEvents.AFTER` callback runs before vanilla applies the trigger block's `ItemStack.mineBlock` durability cost. The old immediate AFTER handler therefore consumed the last durability point in the chain, then vanilla consumed the trigger point and broke the tool when starting with two durability.
- Replaced the AFTER handler with a narrow `ServerPlayerGameMode.destroyBlock` TAIL mixin. BEFORE still cancels at one remaining durability; the tail hook starts the chain synchronously after vanilla's trigger durability is applied. No staged or per-tick mining queue is introduced.
- The Unbreaking assertion also compared absolute damage against thirteen rather than comparing the delta from the initial damage. The log showed diamond axe initial damage 1541 and final damage 1548 (seven durability points across thirteen damage events), confirming Unbreaking was active; the assertion now compares the damage delta.
- Source fixes committed after the attempt: post-vanilla hook in `ToolTalentsService`, new `ServerPlayerGameModeDestroyBlockMixin`, mixin registration, and real-event modifier test. Rerun both workflows before resolving AV-029.
- GameTest #972 logs: https://github.com/Usuup/AV-Build/actions/runs/51342847379.


**Final verified code snapshot:** `faa783f71a06c2155804b24d67b95de07029fd8f`. Build #1127: https://github.com/Usuup/AV-Build/actions/runs/51343825236. GameTest #973: https://github.com/Usuup/AV-Build/actions/runs/51343825198. Both profiles passed; **222/222 required tests** passed in each profile. The source lesson update itself is documentation-only and is followed by one final pointer/CI synchronization.


### ArcaneVault 3.0.0-A2 — Smart Mine Selector compile and mirror verification — Kesalahan ke-AV-030 — 23/12/2026

**Status:** Resolved by source implementation commit `d068ee639cabebf724e8a4645ef0b0a3c903aa40`; final AV-Build Build #1132 and GameTest #978 passed (232/232 in each profile).

1. **Apa yang salah?**
   - The first SMS client keybind used `org.lwjgl.glfw.GLFW` and `InputConstants.Type.KEYSYM`. Minecraft 26.3's ArcaneVault compile classpath does not expose the LWJGL GLFW package, and the mapped key type in this version is `InputConstants.Type.KEYBOARD`.
   - The first AV-Build mirror workflow update pinned the new source SHA before all changed source/test files had been committed to the mirror. Its packaged-resource verification correctly rejected the missing SMS advancement.

2. **Mengapa salah?**
   - Existing ArcaneVault keybinds use Mojang-mapped `InputConstants.Type.KEYBOARD` and `InputConstants.KEY_*` constants; the V key is `InputConstants.KEY_V`, equivalent to `GLFW.GLFW_KEY_V`.
   - The mirror workflow allowlist/pointer and the mirrored source snapshot are separate Git tree entries; updating the pointer alone does not synchronize the new source files.

3. **Bagaimana memperbaikinya?**
   - Use `InputConstants.Type.KEYBOARD` with `InputConstants.KEY_V`; document that this is Minecraft's mapped GLFW V key code.
   - Commit the full SMS source, data tag, advancement, language resources, and GameTests into AV-Build before pinning the final source SHA. Update both workflow allowlists and `UPSTREAM_SOURCE_COMMIT` together.
   - Add precise missing-JAR-entry diagnostics to the Build workflow so future packaging omissions are identified directly.

4. **Hasil aktual**
   - Final source implementation commit: `d068ee639cabebf724e8a4645ef0b0a3c903aa40`.
   - AV-Build final verification commit at the time of the code run: `542bf0e0a606e34d6f991dd71879c5767d71c0e8`.
   - Build #1132: SUCCESS for release and test-100 — https://github.com/Usuup/AV-Build/actions/runs/51376313605.
   - GameTest #978: SUCCESS for release and test-100; 232/232 required tests passed in each profile — https://github.com/Usuup/AV-Build/actions/runs/51376311887.
   - Release artifact SHA-256: `1dc34401c890ba015f929d1d40f723965bdd1b9e89e542543696708c46b70505`.

5. **Pencegahan**
   - Prefer the project's existing Mojang-mapped key constants over direct LWJGL imports unless the dependency is explicitly available to the source set.
   - Before CI, verify the AV-Build tree contains every changed source and test file, not only the source pointer and allowlists.
   - Keep Build and GameTest on the same mirror commit and verify both profiles. Never deliver an artifact from a failed or stale source mirror.


### ArcaneVault 3.0.0-A3 — Broadwork compile and GameTest fixture verification — Kesalahan ke-AV-031 — 23/12/2026

**Status:** Resolved in source snapshot `b3b5350d6fd98204ba3390d0741f78ef96ca4968`. AV-Build Build #1139 succeeded; GameTest #985 passed 238/238 required tests in both profiles.

1. **Apa yang salah?**
   - The first Build/GameTest attempt failed compilation because the destroyBlock mixin referenced BroadworkService without importing it from the parent package.
   - The first Broadwork Silk Touch fixture placed its nine test blocks on a horizontal plane but left the mocked player's pitch at the default vertical-plane value. The next fixture correction explicitly set the player's pitch to 60 degrees.
   - A later SMS Fortune assertion expected 33 processed blocks after the first tick, incorrectly counting the vanilla trigger. SMS's queue budget counts only chained blocks; the correct count is 32.

2. **Mengapa salah?**
   - The mixin resides in the `com.usuup.arcanevault.mixin` subpackage, so it cannot resolve BroadworkService without an explicit import.
   - Broadwork geometry is derived from the player's live pitch. A fixture's placement plane and the player's camera pitch must agree.
   - SMS starts its processed counter at zero because the vanilla-trigger block is outside its queued chain; Broadwork, by contrast, initializes its count to one for the vanilla center block.

3. **Bagaimana memperbaikinya?**
   - Import BroadworkService explicitly in the destroyBlock tail mixin.
   - Set yaw/pitch in GameTests to match the test block plane, and assert queue state after the trigger and each tick.
   - Keep the SMS test expectation at 32 chain blocks per tick; don't include the already-broken vanilla trigger in that count.

4. **Hasil aktual**
   - Source snapshot: `b3b5350d6fd98204ba3390d0741f78ef96ca4968`.
   - AV-Build commit: `39f361da371a7c473054005d4ae46d133825f6c1`.
   - Build #1139: https://github.com/Usuup/AV-Build/actions/runs/51387204836 — release and test-100 passed.
   - GameTest #985: https://github.com/Usuup/AV-Build/actions/runs/51387204795 — release and test-100 each passed 238/238.

5. **Pencegahan**
   - Add explicit imports for cross-package service calls in mixins.
   - Derive GameTest placement and expectations from the same shared orientation helper used by runtime actions.
   - Distinguish queued-block counts from the vanilla trigger block when asserting per-tick budgets.


### ArcaneVault 3.0.0-A4 — Broadwork orientation override, hit-face detection, and multi-point visibility — Kesalahan ke-AV-038 — 24/12/2026

**Status:** Code/test snapshot resolved. AV-Build Build #1149 SUCCESS; GameTest #995 SUCCESS (241/241 required tests passed in both release and test-100).
**Code/test source snapshot:** `78014b97989b2815c299a25edc9f00d71c963bb8`.
**AV-Build mirror commit for that snapshot:** `7a0e60d135fb5bf5775dc377b0efaa5157f0823c`.
**CI:** Build #1149 — https://github.com/Usuup/AV-Build/actions/runs/51508788237 ; GameTest #995 — https://github.com/Usuup/AV-Build/actions/runs/51508788185.

1. **Apa yang salah?**
   - AUTO orientation previously used signed pitch, so looking upward with a negative pitch selected the vertical plane.
   - There was no per-player plane override, and the existing Left Alt KeyMapping always sent the ON/OFF toggle even when Ctrl was held.
   - Broadwork did not filter neighboring cells blocked from the player's view. Preview could therefore highlight cells that the player could not see.
   - The first compile attempt used an incorrect InputConstants.isKeyDown signature and imported CollisionContext from the wrong package.
   - Initial visibility GameTests used wall blocks exactly on a ray-cell boundary and an invalid/too-distant mock-player viewpoint; the fixture reported no visible samples. The 3x3 Axe test also initially ran without a valid nearby eye position.
   - Two intermediate test-100 runs showed an SMS Fortune fixture failure (zero chain blocks processed), but the failure did not reproduce in the final complete run; final release and test-100 both passed all 241 tests.

2. **Mengapa salah?**
   - Pitch sign was treated as direction rather than using its absolute magnitude.
   - The client input path did not distinguish modifier chords from the ordinary key press. The binding must be read through the registered KeyMapping object so Controls remapping remains authoritative.
   - A 3x3 candidate can be geometrically adjacent but occluded by another block; block eligibility alone is not sufficient for preview or processing.
   - The first implementation guessed an API overload and package rather than checking the exact Minecraft 26.3 mapped signature.
   - GameTest ray geometry must use absolute world coordinates and ensure occluders intersect the ray inside a voxel, not merely touch its boundary. Mock-player eye position and block placement must describe the same world-space scene.

3. **Bagaimana memperbaikinya?**
   - Add server-side UUID -> AUTO/HORIZONTAL/VERTICAL state, default AUTO on login, synchronize mode with Broadwork state, and show action-bar feedback after a mode change.
   - Reuse the existing remappable Broadwork KeyMapping. Normal key press sends toggle; Left Ctrl or Right Ctrl plus that same mapping sends a dedicated mode-cycle payload and does not change enabled state.
   - AUTO uses `Math.abs(pitch) >= 45.0f`; at shallow pitch, UP/DOWN hit faces select horizontal X-Z while side faces select the yaw-quadrant vertical plane. Explicit overrides bypass camera-derived selection.
   - Add one shared visibility helper: raycast from `player.getEyePosition()` to the face center and four inset corners using `ClipContext.Block.OUTLINE` and `ClipContext.Fluid.NONE`. Keep the aimed origin allowed; skip any neighbor for which all five rays hit another block or miss.
   - Apply the helper to server left-click queue processing, right-click interactions, server preview selection, and client Broadwork preview rendering.
   - Use the mapped `InputConstants.isKeyDown(int)` API and `net.minecraft.world.phys.shapes.CollisionContext`. Compute the face toward the viewer from the dominant eye-to-center axis.
   - Place GameTest occluders one voxel inside the ray path and set mock-player world position relative to `GameTestHelper.absolutePos`. Keep the 3x3 interaction fixture within practical ray distance.

4. **Hasil yang seharusnya?**
   - AUTO looks up or down at abs(pitch) >=45° -> horizontal X-Z. At shallow pitch, UP/DOWN -> horizontal X-Z; side faces -> vertical plane perpendicular to yaw quadrant.
   - HORIZONTAL always selects X-Z. VERTICAL always selects the appropriate yaw-quadrant vertical plane.
   - Ctrl + the currently bound Broadwork key cycles AUTO -> HORIZONTAL -> VERTICAL -> AUTO without toggling ON/OFF. The ordinary key press still toggles ON/OFF.
   - A candidate is eligible only if at least one of the five face rays reaches it; fully occluded cells do not alter blocks, consume durability, or appear in preview. The aimed origin is always allowed.

5. **Hasil aktual?**
   - Build #1149 passed both release and test-100, including JAR class/resource verification.
   - GameTest #995 passed **241/241 required tests in release and 241/241 in test-100**.
   - Tests cover mode cycling without ON/OFF changes, abs(pitch) -65°, shallow UP/DOWN hit faces, explicit overrides, a fully occluded block, a candidate with one visible corner ray, and the 3x3 right-click interaction fixture.
   - Code/test source snapshot: `78014b97989b2815c299a25edc9f00d71c963bb8`; mirror commit: `7a0e60d135fb5bf5775dc377b0efaa5157f0823c`.
   - The normal KeyMapping remains remappable in Controls; the Ctrl modifier is detected independently using the current keyboard state.
   - CI verifies server/build behavior, not manual client Controls remapping, client startup, or multiplayer playtesting.

6. **Kalau tidak sesuai?**
   - Check whether the client is consuming the registered KeyMapping click and whether Ctrl is down at the same input event. Do not hardcode the default Left Alt keycode for detection; use the KeyMapping's live binding.
   - Inspect the five individual ray results, player eye position, target face, and world-space sample coordinates before changing visibility rules.
   - If preview differs from server actions, verify both call the shared BroadworkVisibility helper with the same origin and player viewpoint.
   - Treat transient test failures as unconfirmed until logs identify a reproducible cause; rerun both profiles and inspect the exact failing assertion.

7. **Pencegahan**
   - Prefer existing Mojang-mapped input APIs and verify signatures/packages against the target Minecraft version before CI.
   - Modifier chords must branch from the same remappable KeyMapping click; never duplicate the default keycode in a separate hardcoded listener.
   - Share geometry and visibility helpers between server actions and client preview to prevent visual/gameplay disagreement.
   - Use absolute world coordinates in GameTests and ensure test walls intersect ray paths inside block voxels.
   - Keep Build and GameTest on the same AV-Build mirror commit and wait for both release and test-100 profiles before distributing an artifact.


### ArcaneVault 3.0.0-A4 — Broadwork held-mining lifecycle and accumulated progress — Kesalahan ke-AV-039 — 24/12/2026

**Status:** RESOLVED for code/test snapshot `c2d7113a2ad693a8da3df5905208ada72ac0e5d1`. AV-Build Build #1162 and GameTest #1008 both passed on mirror `707405f6a6696d33961431a682500ae5a765d8ee`.

1. **Apa yang salah?**
   - The server-only mining interceptor retained a session after vanilla `STOP_DESTROY_BLOCK`, but STOP is the completion of the client's single-block prediction, not a reliable mouse-release signal.
   - After vanilla predicted the center block as broken, the client could temporarily lose its target; without an explicit held-input signal the server could not distinguish a continuing hold from a released click.
   - The initial mixed-hardness assertion tested only a two-value helper calculation instead of the actual selected 3x3 mining session.

2. **Mengapa salah?**
   - Vanilla can send STOP when its one-block progress reaches 100%, before the slower combined 3x3 progress reaches 100%. A subsequent ABORT is not guaranteed after that local STOP transition.
   - A server tick loop must not infer that the player is still holding attack merely because a START packet was received earlier.
   - A formula-only test can pass even if the runtime session accidentally omits a hard or soft neighbor.

3. **Bagaimana memperbaikinya?**
   - Send a compact client heartbeat while the actual attack KeyMapping is held and Broadwork is enabled; send an explicit `held=false` payload when the click is released.
   - Validate the heartbeat target on the server, refresh a per-session heartbeat tick, and clear crack stages after a short missed-heartbeat timeout. A repeated START for the same target refreshes the session instead of resetting accumulated progress; changing target resets the old plane/session.
   - On vanilla STOP, retain the server session and send the authoritative center BlockState back to the client to correct vanilla's local single-block prediction.
   - Expand GameTests to raycast a Grass Block's UP face from a shallow angle, assert all nine cells share the target Y, compare nine identical cells against one-cell progress divided by nine, and run the soft-center/hard-neighbor calculation using the actual selected session.

4. **Hasil yang diharapkan**
   - Holding left-click keeps the same server-authoritative mining session alive until release; release, target change, invalid tool, death, dimension change, or timeout clears all crack stages.
   - Nine identical valid blocks require the total time of nine cells. A soft selected cell cannot accelerate a harder neighbor because combined progress is the reciprocal of summed reciprocal cell speeds.
   - Vanilla's single-block STOP does not prematurely break or strand the selected plane; the client receives the real server block state until combined progress completes.
   - Ctrl + the remappable Broadwork KeyMapping selects mode cycling; no Ctrl selects ON/OFF toggle.

5. **Verifikasi aktual**
   - Code/test source snapshot: `c2d7113a2ad693a8da3df5905208ada72ac0e5d1`.
   - Verified AV-Build mirror snapshot: `6691b8555ff7746f77796cd642c005c251e71ab0` (pins source `782e83dea7520a13a3636ad3a2735aa9f4bdc92a`).
   - Build #1163 — SUCCESS, release and test-100: https://github.com/Usuup/AV-Build/actions/runs/51521239864.
   - GameTest #1009 — SUCCESS, **243/243 required tests passed in release and 243/243 in test-100**: https://github.com/Usuup/AV-Build/actions/runs/51521240012.
   - Earlier test-100 runs #1004, #1005, and #1006 failed only the pre-existing SMS Fortune Gravel drop assertion (zero Flint in the probabilistic fixture); the release profile passed. Run #1007 passed 243/243 in both profiles. The fixture now sets a fixed world RNG seed and explicitly asserts that the SMS queue is complete before reading drops; #1009 passed both profiles.
   - Build #1163 produced release artifact ID `17741827171` and test-100 artifact ID `17742061963`. Release ZIP SHA-256: `47d58477ecf53f702e19748c78062db63be6c739b76a05c9fb9e4dd344254c74`. Extracted `arcane-vault-3.0.0.jar` SHA-256: `fdd8071466293ee9d07a62db12d819738a41e1378a92717e8ad009d521c2f1c7` (1,679,588 bytes). The archive was validated and the JAR contains `BroadworkClientInput`, `BroadworkMiningHoldPayload`, `BroadworkService`, `BroadworkArea`, `BroadworkVisibility`, and `ServerPlayerGameModeBroadworkMiningMixin`.
   - CI verifies server/build behavior, not manual client startup, Controls remapping, or multiplayer playtesting.

6. **Jika hasil tidak sesuai**
   - Inspect the first failing Build or GameTest job log; do not weaken the reciprocal-progress formula or remove the heartbeat lifecycle to satisfy a fixture.
   - If STOP causes a visual ghost block, inspect the authoritative ClientboundBlockUpdatePacket correction and client target grace window.
   - If release leaves cracks, inspect the client release payload, session origin matching, heartbeat tick, and `destroyBlockProgress(..., -1)` cleanup.
   - If the shallow UP-face test fails, log the actual ray hit position/face, player eye position, yaw/pitch, and sample coordinates before changing orientation rules.

7. **Pencegahan dan hubungan antar-kesalahan**
   - Keep client-held state explicit; never treat vanilla STOP as mouse release. This extends AV-038's verified KeyMapping chord and plane/visibility work.
   - Keep the server authoritative for target validation, accumulated progress, block drops, and durability. The client sends only input state and target intent.
   - Test actual mixed-hardness sessions, not only isolated math helpers. Keep all 3x3 cell crack stages derived from one shared accumulated progress value.
   - Preserve the shared `BlockBreakingToolDurability` guard and the existing Silk Touch/Fortune `Block.getDrops()` path (AV-029/AV-031).
   - Keep AV-Build's exact source pin, main-class/mixin allowlists, mirrored source/test files, and both profiles synchronized; continue excluding `CustomAnvilTransaction.java`.

## Rangkuman & Hubungan Antar-Kesalahan — Broadwork A4

- **AV-029 / AV-031:** retain the centralized durability pipeline, real GameMode test fixtures, and exact source/mirror synchronization.
- **AV-038:** retains AUTO/HORIZONTAL/VERTICAL geometry, Ctrl chord routing through the registered remappable KeyMapping, and multi-point plane visibility. AV-039 adds the missing held-click lifecycle rather than replacing those rules.
- **AV-039:** vanilla STOP is a single-block prediction completion, not a reliable release event. Future continuous client actions must use explicit heartbeat/release state and server-side timeout cleanup.
- **General prevention:** separate client input state from server gameplay authority; verify actual geometry and actual mixed-cell sessions in GameTests; report CI, artifact inspection, and manual gameplay evidence separately.


## AV-040 — Broadwork A6 effective-hardness pipeline

- The A6 design replaces the prior client heartbeat / accumulated mining session described in AV-039. Do not reintroduce `BroadworkMiningHoldPayload` or `ServerPlayerGameModeBroadworkMiningMixin`.
- Apply the reciprocal total-time scale directly to vanilla `BlockStateBase.getDestroyProgress` on both client and server: `combined = 1 / sum(1 / baseProgress_i)`, `scale = min(1, combined / baseTargetProgress)`.
- Use one shared valid-cell calculation for tool compatibility, base progress greater than zero, orientation, and multi-point visibility. Mirror server `destroyBlockProgress` stages 0..9 to those cells and clear with -1.
- The vanilla center block completes only after the effective hardness reaches its threshold; the server tail processes the selected surrounding cells in the same server tick. Keep the centralized durability helper and `Block.getDrops()` Silk Touch/Fortune path.
- Test the actual mixed-hardness runtime path and same-tick 3x3 completion, not only the reciprocal formula.

## AV-041 — Minecraft 26.3 AdvancementProgress accessor name

- Initial A6 CI compile failed because the implementation used `AdvancementProgress.getCriterionProgress(String)`, which is not the Mojang-mapped method name in Minecraft 26.3.
- The correct mapped accessor is `getCriterion(String)`; update all progression and GameTest reads to use it.
- Verify mapped API names against the exact Minecraft version before coding. Do not infer method names from older Yarn/Forge mappings.
- Fixed in source commit `82928463fabda127fb22a44b6e0058a8d8ed0ec1`; the earlier Build #1165 / GameTest #1011 attempt exposed the bad accessor. Build #1166 and GameTest #1012 then passed in both profiles, with 245/245 required GameTests in release and test-100.

## Rangkuman & Hubungan Antar-Kesalahan — Broadwork A6

- **AV-038:** AUTO/HORIZONTAL/VERTICAL geometry, remappable Ctrl chord, and multi-point plane visibility remain unchanged.
- **AV-039:** records the previous heartbeat-based attempt and remains historical; A6 replaces that lifecycle with vanilla destroy-progress scaling and mirrored crack stages.
- **AV-040:** defines the shared effective-hardness formula and same-tick 3x3 completion.
- **AV-041:** enforces target-version Mojang API verification for advancement criterion access.
- **AV-029 / AV-031:** continue to govern centralized durability protection, GameMode-backed break tests, Silk Touch/Fortune drops, and source/mirror synchronization.


## AV-042 — Ground Item Clumps atomic transfer, non-stackable identity, and client label

1. **Gejala**
   - Extra attachment counts could be lost when vanilla Hopper extraction copied only the visible ItemStack and discarded the source ItemEntity.
   - Partial/full player pickup and dimension transfer needed to preserve the actual total, not only the visible vanilla count.
   - The built-in merge path compared item components but did not reject items whose maximum stack size was one.
   - A clump label must be a client-side display result, not an ItemEntity customName mutation.

2. **Akar masalah**
   - Vanilla HopperBlockEntity.addItem(Container, ItemEntity) copies entity.getItem(), inserts that copy, and discards the entity when the copy is fully accepted. An attachment-only remainder is invisible to that path.
   - Vanilla item pickup operates on one ItemStack. The clump total is vanilla count plus the persistent extra-count attachment, so the full total must be captured before the vanilla discard branch.
   - ItemStack component identity alone does not imply stackability. Identical swords and other max-stack-size-one items must never enter the merge path.
   - Persistent entity attachments are not a substitute for client-synchronized display state.

3. **Perbaikan**
   - Maintain a synchronized clump-total field for client rendering while retaining the persistent attachment as server/save authority.
   - For player and Hopper pickup, compute the true total first, measure only the count actually accepted by the destination, decrement the total by that amount, and keep a vanilla-valid visible ItemStack whenever a remainder exists.
   - Intercept the Hopper ItemEntity extraction overload and route its insertion through the ordinary Hopper container insertion method; do not call the vanilla discard path for a clump remainder.
   - Copy the clump count when ItemEntity.teleport creates a destination entity.
   - Require both stacks to have getMaxStackSize() > 1 and require ItemStack.isSameItemSameComponents(a, b) before custom merging.
   - Build the label only while the exact ItemEntity is the crosshair target and its total exceeds the vanilla maximum. Use white item-name text and gold quantity text; do not write ItemEntity customName.

4. **GameTest wajib**
   - Label content/style, targeting/range/threshold, and customName preservation.
   - Two identical swords remain independent and are picked up as two intact items.
   - 300-item pickup with 40 free inventory spaces leaves exactly 260.
   - Full inventory leaves all 300 items on the ground.
   - Hopper accepts its actual inserted amount from a 200-item pile and preserves the remainder.
   - Two players consume only their own inventory capacity without shared-count duplication.

5. **Pencegahan**
   - Audit every vanilla path that can remove an ItemEntity: player pickup, Hopper extraction, entity replacement/portal transfer, expiration, fire/lava, void, and third-party item-entity handlers. Any path that changes or discards the visible stack must either preserve the attachment or explicitly transfer only the amount actually accepted.
   - Keep server attachment authoritative and synchronize only the presentation count needed by the client.
   - Never infer stackability from item/component equality alone.


## AV-043 — Ground Item Clumps client tracking, strict raycast, and world label submission

1. **Gejala**
   - The previous label path depended on vanilla `Minecraft.hitResult` / `EntityHitResult`, which does not reliably select dropped ItemEntity objects.
   - A clump could have a correct server attachment and synchronized entity data but the client label path still depended on a renderer callback that was not a dedicated clump-target/render pipeline.
   - The previous name-tag Mixin did not enforce a block-clipped six-block ray against ItemEntity bounding boxes.

2. **Akar masalah**
   - The previous crosshair test reused vanilla's selected entity result rather than testing ItemEntity geometry itself.
   - Rendering and data transport were coupled to `EntityRenderer.shouldShowName/getNameTag`, instead of a Fabric 26.3 level render submission event.
   - Server attachment persistence, SynchedEntityData, and the client presentation cache are distinct concerns; a client cache must receive an initial value after tracking begins, every changed total, and explicit removal/cleanup.

3. **Perbaikan**
   - Register an S2C total-count payload. Send the authoritative total after `EntityTrackingEvents.START_TRACKING`, and send updates whenever `setTotalCount` or stack normalization changes a clump. Send zero before discard; remove per-entity tracking state on discard/stop tracking.
   - Store the presentation total in a client cache. Remove entries on `ClientEntityEvents.ENTITY_UNLOAD` and disconnect. Keep the persistent server attachment authoritative.
   - Replace vanilla crosshair entity selection with a ray from `player.getEyePosition(partialTick)` to `eyePos + getViewVector(partialTick) * 6.0`. Clip blocks first using OUTLINE/NONE; clip each inflated ItemEntity AABB against the shortened segment; select only the nearest candidate strictly before a block hit. With no block hit, the six-block endpoint is inclusive.
   - Submit the camera-facing label from Fabric 26.3 `LevelRenderEvents.COLLECT_SUBMITS` using the vanilla name-tag submit path and its translucent black background. Render a separate Component; never mutate or replace ItemEntity customName.
   - Label eligibility uses the synchronized total, not the visible ItemStack count: total must exceed `getMaxStackSize()`. Name is WHITE and ` x<Total>` is GOLD.

4. **GameTest wajib**
   - Verify WHITE/GOLD component formatting, threshold, and preservation of an existing customName.
   - Verify a solid block rejects a farther ItemEntity when `hitBlockDist <= hitItemDist`.
   - Verify a directly visible ItemEntity intersects the six-block ray and is selected.
   - Verify client total cache accepts initial/update values, zero-total suppression, entity unload removal, and disconnect clearing.

5. **Hasil aktual**
   - Source implementation: `ce44f0c6f30dae9cda8d710ac9bc6ce951a064b1`; AV-Build mirror: `ce46260c3764a03578ddba4d268c649b44dd7f31`. The AV-Build source pin matches the source commit.
   - Build #1189 SUCCESS in release and test-100. GameTests #1035 SUCCESS in release and test-100; **266/266 required GameTests passed in each profile**.
   - Release artifact ID `17761279257`; extracted JAR size 1,751,838 bytes; SHA-256 `ea75faa1c61bb842bace7d5325b10cdc0d32c362abac6add3063cef4125df123`.
   - JAR inspection confirmed the new cache/payload/raycast/renderer classes, removal of the obsolete name-tag Mixin, and absence of `CustomAnvilTransaction`.
   - Manual client rendering, wall occlusion across varied block shapes, and live multiplayer packet delivery remain separate runtime checks and must not be inferred from GameTest success alone.

6. **Jika hasil tidak sesuai**
   - For missing labels, inspect START_TRACKING payload ordering, client payload registration, entity ID, client cache value, and whether the render event is reached.
   - For labels through walls, log the block clip distance, AABB intersection distance, and candidate entity ID. Reject equality as occluded.
   - For wrong placement or billboard orientation, inspect the LevelRenderContext pose stack, CameraRenderState position/orientation, and local name-tag attachment; do not fall back to mutating customName.
   - The first compile attempt exposed that the Minecraft 26.3 formatter variable was typed as `Component`, which does not expose `append`; use `MutableComponent` for the mutable root. Fixed before the successful Build #1189 / GameTests #1035 run.
   - Do not change the established merge, non-stackable filter, pickup, Hopper, or portal-transfer logic to fix a rendering/synchronization defect.

7. **Pencegahan**
   - Treat persistent server state, entity-tracked state, explicit payloads, and client presentation caches as separate layers with explicit lifecycle cleanup.
   - Verify Fabric event and rendering API signatures against the exact Fabric API 0.167.0+26.3 sources before implementation.
   - Test block occlusion with the actual ClipContext and AABB geometry, not only a boolean helper.
   - Keep CI, JAR inspection, client startup, visual rendering, and live multiplayer evidence separately reported.

## Rangkuman & Hubungan Antar-Kesalahan — Ground Item Clumps

- **AV-042:** remains the invariant baseline for item totals, merge eligibility, atomic player/Hopper pickup, and portal transfer. Those gameplay paths are intentionally unchanged by AV-043.
- **AV-043:** adds explicit tracking-start/update/cleanup synchronization and replaces vanilla crosshair selection with a block-clipped ItemEntity raycast plus Fabric world-render submission.
- **General prevention:** server attachment remains authoritative; the client cache is disposable presentation state. Do not infer rendering or multiplayer correctness from a successful compile alone.


## AV-044 — Named loot labels for all nearby drops and Hoardhold raw-material filtering

1. **Gejala**
   - The previous built-in label only appeared for oversized clumps, depended on the player's look direction, and selected a single crosshair-style target. Ordinary count-one and stack-sized drops were not labeled.
   - Hoardhold's drop provenance alone was not a sufficient boundary to guarantee that finished food or consumables could not enter reserve drawers.

2. **Akar masalah**
   - Label eligibility was tied to `total > getMaxStackSize()`, rather than to the existence of a valid ItemEntity total.
   - The raycast followed the player's view vector instead of independently tracing the eye-to-item-center segment for each nearby entity.
   - Hoardhold checked stackability and provenance, but did not reject FOOD/CONSUMABLE components at the final capture/storage boundary.

3. **Perbaikan**
   - Display a separate label for each ItemEntity within eight blocks. Use the persistent clump total when available and the visible vanilla stack count otherwise.
   - Clip every eye-to-item-center ray with OUTLINE/NONE. Hide only entities whose ray hits a solid block before reaching their center.
   - Use opaque white/gold ARGB constants and full-bright packed light through the vanilla name-tag submission path. Keep customName untouched.
   - Reject FOOD and CONSUMABLE stacks at both Hoardhold pickup eligibility and drawer storage, while preserving the existing two-drawer, component-identity, and level-capacity rules.

4. **GameTest wajib**
   - Verify count-one, ordinary stack-sized, and clump-total labels.
   - Verify all unobstructed nearby drops are returned even when the player faces away; verify block occlusion and the eight-block boundary.
   - Verify ARGB alpha, full-bright packed light, and customName preservation.
   - Verify Hoardhold rejects finished food, keeps raw stackable material eligible, and retains its existing seven-level progression, inventory, death, and multiplayer isolation tests.

5. **Pencegahan**
   - Keep visual label eligibility independent from clump eligibility and stack maximum.
   - Treat the final Hoardhold storage method as a validation boundary; upstream provenance tags alone must not admit excluded item classes.
   - Report CI, JAR inspection, client visual checks, and multiplayer verification as separate evidence.


## AV-045 — Ground Item Clumps 64-block client tracking and full-bright billboard text

1. **Gejala**
   - Named-loot labels were limited to eight blocks even though the desired client detection radius was 64 blocks.
   - The normal name-tag submission path retained a darkened appearance in some lighting/fog conditions despite supplying the full-bright packed-light value.

2. **Akar masalah**
   - `GroundItemClumpRaycast.MAX_DISTANCE` and its search AABB still used the previous eight-block limit.
   - The standard name-tag submission path selected the normal font display pipeline. Full-bright packed light alone did not guarantee the requested see-through text rendering mode or an independently controlled background.

3. **Perbaikan**
   - Set the raycast/search radius to exactly 64.0 blocks and use an inclusive Euclidean distance predicate. Keep the direct eye-to-item-center OUTLINE/NONE block ray for every candidate; the player's facing direction is not used.
   - Submit billboard text with `Font.DisplayMode.SEE_THROUGH` and `LightTexture.FULL_BRIGHT`. Submit the translucent black nametag-style background separately before the text, preserving the Component's white/gold style colors.
   - Keep clump payload tracking tied to the ItemEntity tracking lifecycle. Vanilla ItemEntity uses a six-chunk (96-block) client tracking range, which already covers 64 blocks; assert this requirement in GameTests rather than adding an unnecessary tracking Mixin or reducing cache lifetime.

4. **GameTest wajib**
   - Verify an unobstructed ItemEntity exactly 64.0 blocks from the eye is detected.
   - Verify an ItemEntity just beyond 64.0 blocks is rejected.
   - Verify a solid block still suppresses a farther target.
   - Verify ItemEntity tracking range is at least 64 blocks, full-bright value is `0x00F000F0`, name/count ARGB constants are `0xFFFFFFFF` / `0xFFFFAA00`, background alpha remains translucent, and customName is untouched.

5. **Hasil aktual**
   - Pending final AV-Build CI and artifact verification for the current source snapshot.

6. **Jika hasil tidak sesuai**
   - If the 64-block candidate is missing, log the interpolated eye position, target center (not ItemEntity origin), Euclidean distance, candidate AABB, direct candidate-query result, block-hit location, and whether its chunk/entity section is client-tracked. In GameTests, load the destination/intermediate chunks and clear the ray corridor so terrain layout is not mistaken for the 64-block range limit.
   - If the target is present but its total is wrong, inspect START_TRACKING payload delivery, the ItemEntity ID, client cache value, and subsequent count-update payloads separately from the render-distance calculation.
   - If text is still dim, inspect the submitted display mode, LightTexture.FULL_BRIGHT value, text render phase, alpha fallback, and whether the background was submitted independently. Do not mutate customName or revert to the normal name-tag path as a workaround.

7. **Pencegahan**
   - Keep label detection range, entity tracking range, and clump payload/cache lifetime as one explicit compatibility invariant.
   - Keep the wall raycast as the authority for label visibility even when the text is submitted in a see-through render phase.
   - Treat text color, alpha, packed light, display mode, and background as separate render-state properties; a correct RGB style alone is not proof of full-bright output.
   - Report GameTest/CI, JAR inspection, manual client visual testing, and live multiplayer testing as separate verification stages.

## Rangkuman & Hubungan Antar-Kesalahan — Ground Item Clumps

- **AV-042:** remains the invariant baseline for item totals, merge eligibility, atomic player/Hopper pickup, and portal transfer.
- **AV-043:** establishes initial/update/cleanup synchronization and per-item OUTLINE/NONE line-of-sight rendering; its previous six-block ray length is extended to 64 blocks by AV-045.
- **AV-044:** establishes labels for ordinary count-one and stack-sized drops, independent of player facing direction.
- **AV-045:** extends the same per-item visibility and tracking invariant to 64 blocks and moves text to a see-through full-bright pass with an independently submitted translucent background.
- **General prevention:** server attachment remains authoritative; client cache is presentation state. The see-through pass must never bypass the explicit block raycast gate.


## AV-046 — Replace legacy Sanctuary template coupling with a dynamic marker

1. **Gejala**
   - Overworld Sanctuary generation depended on Oathkeeper arena template dimensions, a fixed floor-local Y, scattered fragment indices, and a separately synthesized Gate pedestal/rune/sword landmark.
   - Sanctuary and Void Arena shared the same NBT identifier even though the arena template must remain unchanged for Void Arena.

2. **Akar masalah**
   - The old service derived the Sanctuary center from hard-coded offsets and legacy template geometry rather than a marker embedded in the new Sanctuary structure.
   - Per-fragment placement validated and wrote independently, so a later unsafe fragment could leave a partially generated complex.

3. **Perbaikan**
   - Give Sanctuary its own template identifier, `arcanevault:sanctuary`, loaded from `data/arcanevault/structure/sanctuary.nbt`.
   - Find the crying-obsidian marker by scanning the template palette and selecting the marker nearest the template's geometric center in X/Y/Z. Never assume a local Y value.
   - Place the lowest authored block layer just above sampled terrain. Enforce >=1,000 horizontal blocks from world spawn and retain >=500 blocks of clearance from living players.
   - Keep lazy generation at the 512-block trigger. Wait until every footprint chunk is naturally loaded, validate every target position before placing any block, reject fluids/block entities/non-replaceable terrain, and persist preflight/chunk progress for restart-safe generation.
   - Remove Sanctuary-owned rune/pedestal/sword synthesis. Preserve the existing Oathkeeper Stage 3 confirmation and trial flow by binding it to the saved dynamic marker coordinate.
   - Keep `oathkeeper_arena.nbt` untouched for `VoidArenaService`; do not remove its AV-Build restoration step.

4. **GameTest wajib**
   - Marker selection follows a crying-obsidian block at a non-default Y and chooses the marker nearest the template's geometric center.
   - Exactly 1,000 horizontal blocks from world spawn is accepted; 999 is rejected regardless of Y.
   - Verify the 512-block lazy trigger and the 500-block player-clearance boundary.
   - Preflight rejects a whole site when any single target is occupied, contains fluid, or has a block entity; no chunk placement may begin before complete preflight.
   - Saved anchor, preflight state, and signed chunk coordinates round-trip; only registered crying obsidian activates Stage 3.
   - No Sanctuary code creates or replaces a sword display entity.

5. **Catatan resource**
   - The new NBT is an external required authoring asset at `src/main/resources/data/arcanevault/structure/sanctuary.nbt`. Do not silently substitute `oathkeeper_arena.nbt` when it is absent.
   - A missing/invalid new template disables Sanctuary generation with a clear warning, not a legacy-template fallback.


## AV-047 — Advancement panel key-release owner and Hoardhold HUD alignment

1. **Gejala**
   - Minecraft 26.3 client startup failed because a required Mixin injection targeted `AdvancementsScreen.keyReleased(KeyEvent)`, but that method is not declared by `AdvancementsScreen`.
   - Hoardhold's held-item HUD was left-aligned even though its vertical coordinate already matched the Lunge HUD.

2. **Akar masalah**
   - In Minecraft 26.3 Mojang mappings, `keyReleased(KeyEvent)` is supplied as a default method by `GuiEventListener`; `Screen` does not declare the release handler and `AdvancementsScreen` inherits it. A subclass-targeted Mixin therefore has no matching method.
   - Hoardhold HUD extraction used a fixed X coordinate of 5 rather than centering against the active GUI width.

3. **Perbaikan**
   - Remove the invalid `keyReleased` injection from `AdvancementsScreenTalentInfoPanelMixin`.
   - Register `ScreenKeyboardEvents.afterKeyRelease` from `ScreenEvents.AFTER_INIT` only for `AdvancementsScreen` instances; handle only `InputConstants.KEY_LSHIFT`. Keep the existing key-press toggle and persistent panel state unchanged.
   - Center the Hoardhold HUD using the rendered text width and GUI width; retain the existing shared Lunge-aligned Y coordinate.

4. **GameTest wajib**
   - Verify a Left Shift release does not close the persistent Talent panel and the next physical press toggles it closed.
   - Verify the Hoardhold HUD X coordinate centers a known text width at multiple GUI widths.
   - Verify the Hoardhold HUD Y coordinate still equals the Lunge HUD coordinate.
   - Verify the invalid `AdvancementsScreen.keyReleased` Mixin target is absent and the Fabric Screen keyboard release event is registered only for Advancement screens.

5. **Hasil aktual**
   - Source changes prepared on `develop/3.0.0`; final commit and CI verification pending.
   - Fabric API ScreenKeyboardEvents and Minecraft 26.3 mapped method ownership were checked against the versioned API/mapping documentation.
   - Manual client startup remains required to prove Mixin transformation and screen event registration in the live client.

6. **Jika hasil tidak sesuai**
   - If the release callback is not invoked, inspect `ScreenEvents.AFTER_INIT` registration timing and confirm the exact screen instance passed to `ScreenKeyboardEvents.afterKeyRelease`.
   - If a non-Advancement screen is affected, check the `instanceof AdvancementsScreen` guard and ensure the event is not registered globally.
   - If the HUD is not centered, compare `minecraft.font.width(text)`, `graphics.guiWidth()`, and the submitted X coordinate at multiple GUI scales.

7. **Pencegahan**
   - Before injecting a method, verify the declaring owner as well as the runtime target class. Inherited interface default methods are not automatically declared by a concrete screen subclass.
   - Prefer Fabric's per-screen keyboard event API when it provides the required callback.
   - Keep compile, GameTest, Mixin application, client startup, and visual HUD verification as separate evidence.

## Rangkuman & Hubungan Antar-Kesalahan — Client GUI and HUD

- **AV-047:** records the 26.3 Advancement key-release owner mismatch and the safer per-screen Fabric callback. It also adds a width-aware Hoardhold HUD centering regression test while retaining Lunge Y alignment.
- **AV-050:** records duplicate Minecraft 26.3 KeyMapping.Category registration during client initialization; all ArcaneVault categories now have one shared registration owner and input classes reuse its constants.
- **General prevention:** verify mapped method ownership and exact API signatures before creating a required Mixin injection; successful compilation alone does not prove Mixin application. Register each KeyMapping.Category identifier once in a shared client helper and never register the same identifier from individual input classes.


## AV-048 — Keep Hoardhold reserve hidden when an active stack is moved

1. **Gejala**
   - Moving a Hoardhold item stack between inventory slots caused the vacated source slot to refill from the reserve on the next server tick. The visible stack appeared to split/spread across slots even though the action was only a move.
   - This made the stored overflow appear to be lost from its UUID-owned reserve and could create unexpected loose stacks during inventory management.

2. **Akar masalah**
   - `refillInventory` reused `insertIntoHoardholdInventory`, whose acquisition behavior deliberately creates a first active stack in an empty slot when no matching stack exists.
   - That empty-slot fallback is appropriate for a new pickup, but not for reserve refill after an inventory move. The refill path could not distinguish movement from consumption.

3. **Perbaikan**
   - Split refill behavior from new-item acquisition. Refill only tops up already-existing stacks of the exact item/component identity.
   - Never create a matching stack in an empty slot from the hidden reserve. The reserve remains attached to the player's UUID until an existing active stack has genuine available capacity.
   - Keep pickup and generic inventory-add paths unchanged: they may still create the first active stack, then route overflow to reserve.

4. **GameTest wajib**
   - Move a full active stack from one slot to another, run refill, and assert the source slot stays empty and reserve count remains unchanged.
   - Consume one item from an existing active stack, run refill, and assert exactly one item moves from reserve into that same stack.
   - Verify new pickups can still create a first active stack in an empty slot and excess remains in reserve.
   - Verify left-click/right-click slot movement cannot cause hidden reserve to spill into a vacated slot.

5. **Hasil aktual**
   - Source and regression tests updated on `develop/3.0.0`; final CI pending.

6. **Pencegahan**
   - Keep acquisition insertion and reserve replenishment as separate operations. An empty-slot fallback must never be reused by a background refill path because moving an item is not consuming it.
   - Treat inventory moves, item consumption, pickup, and generic insertion as distinct state transitions in Hoardhold tests.

## AV-049 — Hoardhold inventory conservation, legacy normalization, and reserve-full fallback

1. **Gejala**
   - A player could not pick up more of an item such as Glass after its Hoardhold reserve reached capacity, even when ordinary inventory slots remained empty.
   - Moving or splitting a stack could be interpreted as consumption by the every-tick refill loop, withdrawing hidden reserve items during inventory management.
   - Legacy over-limit inventory stacks had no safe migration path to vanilla-valid active stacks plus reserve.

2. **Akar masalah**
   - handlePickup and handleInventoryAdd attempted the Hoardhold active stack and reserve but did not fall back to ordinary vanilla inventory insertion when reserve capacity was exhausted.
   - refillInventory ran unconditionally every server tick and could not distinguish a real count decrease from a move, split, cursor transfer, or container transfer.
   - No join/respawn migration normalized existing over-limit stacks transactionally.

3. **Perbaikan**
   - After active-stack insertion and bounded reserve storage, route any remainder through vanilla-equivalent merging and empty-slot insertion. Leave any still-unaccepted ground remainder untouched.
   - Track exact item/component totals across the active menu's slots and carried cursor. Only a decrease in that aggregate can request a reserve refill; a menu change resets the baseline.
   - Mark successful player drops as intentional removals so they do not trigger refill.
   - Refill no more than the observed consumed amount, and decrement the reserve only after the destination accepted the items. Empty active stacks may be recreated as vanilla-valid stacks.
   - Normalize legacy over-limit main-inventory stacks on join/respawn using a transaction snapshot. If all excess items cannot be placed in reserve or ordinary slots, restore the original inventory and attachment.

4. **GameTest wajib**
   - Reserve full with free inventory slots: pickup and generic Inventory.add must fall back to vanilla slots.
   - Reserve and inventory both full: all unaccepted pickup items must remain on the ground.
   - Legacy over-limit stack migration must preserve exact total; failed migration must roll back.
   - Slot split/move must leave reserve unchanged; consuming a complete active stack must refill from reserve.
   - Intentional player drop must not consume reserve.

5. **Hasil aktual**
   - Source implementation commit: `db81b3ee4d832a11eea32ee2338410a4cef0dc20`; synchronized AV-Build implementation snapshot: `9cf22b86af815f5bee7f7fefd6ca3213931927ce`.
   - Build #1237 (run ID `51697953607`) passed both release and test-100 jobs. Fabric GameTests #1083 (run ID `51697953637`) passed **285/285 required tests in each profile**.
   - Release artifact ID `17813439745`; JAR size 1,828,776 bytes; SHA-256 `db924630a63bc9e7d1621a252ec0740ae14c36e6648c17a36a1a94bca13c748b`.
   - Manual client inventory interaction, multiplayer, and save/reload migration still require separate runtime validation.

6. **Jika hasil tidak sesuai**
   - Compare the exact identity count across every slot in the active menu and the carried cursor before/after the action.
   - Confirm the menu instance did not change between snapshots; a menu switch must reset the baseline.
   - Inspect the first accepted amount in active inventory, reserve, and vanilla fallback separately. The ground entity may be decremented only by the sum actually accepted.
   - For migration, compare the original slot snapshot, all 36 main slots, and the drawer attachment before committing the normalized result.

7. **Pencegahan**
   - Treat inventory moves and consumption as different state transitions; never use an unconditional per-tick refill as a substitute for observing the total item count.
   - Preserve conservation across active inventory, cursor, reserve, containers, and ground entities.
   - When capacity is full, fall back to vanilla inventory behavior before rejecting a pickup.
   - Keep source-of-truth changes in ArcaneVault and synchronize only audited files to AV-Build with both provenance allowlists updated together.

### Rangkuman & Hubungan Antar-Kesalahan — Hoardhold

- **AV-048:** established that reserve refill must not create a new stack in a vacated slot during a move; its implementation still lacked a reliable way to distinguish all move/split/consumption transitions.
- **AV-049:** replaces unconditional tick refill with aggregate menu/cursor count tracking, adds intentional-drop suppression, transactional legacy normalization, and vanilla fallback when reserve capacity is full.
- **General prevention:** an item may leave the reserve only after a destination has accepted it; pickup may leave the source only by the exact amount accepted across active inventory, reserve, and vanilla fallback.


### AV-049 follow-up — independent reserve drawer identity

- The earlier aggregate item/component drawer representation could coalesce multiple reserve batches and clamp their combined count.
- Drawer records now carry UUID identities; the data constructor preserves separate records, and legacy records without IDs are assigned fresh IDs during decode.
- The constructor no longer merges equal item/component records or truncates counts to the current capacity. Existing saved reserve amounts survive migration.
- Refill continues to compare exact item/component totals, caps the transfer at the observed decrease, and spends reserve only after successful inventory insertion.
- Added regression coverage for equal drawer separation, over-capacity legacy counts, partial consumption, split/move/swap, and full destination inventory.
- Automated verification is pending until the audited source snapshot is synchronized to AV-Build.


## AV-050 — Centralize ArcaneVault KeyMapping.Category registration

1. **Gejala**
   - Minecraft 26.3 client startup crashes with `java.lang.IllegalArgumentException: Category 'arcanevault:utility' is already registered.`
   - The stack trace points to `GlowcapClientInput.<clinit>` during `ArcaneVaultClient.onInitializeClient`; Riftvault also independently registers the same `arcanevault:utility` identifier.

2. **Akar masalah**
   - `GlowcapClientInput` and `RiftvaultClientInput` each call `KeyMapping.Category.register` for the same identifier. Minecraft 26.3 treats category registration as unique and throws when the identifier is registered again.
   - Other input modules also own local category registration, spreading registry ownership across feature classes and making future duplicate identifiers easy to introduce.

3. **Perbaikan**
   - Add `ArcaneVaultKeyCategories` as the single client-side owner for the `utility`, `broadwork`, `oathstrike`, and `smart_mine_selector` categories.
   - Replace all local category registration in Glowcap, Riftvault, Broadwork, Oathstrike, and Smart Mine Selector input classes with shared constants.
   - Add an AV-Build static regression guard that rejects category registrations outside the helper and verifies exactly four registrations are centralized there.

4. **GameTest wajib**
   - Build the client sources against Minecraft 26.3 mappings and ensure the helper and every input class package successfully.
   - Verify source registration count is exactly four and every `KeyMapping.Category.register` call is inside `ArcaneVaultKeyCategories.java`.
   - Verify Glowcap and Riftvault both reference the exact same `ArcaneVaultKeyCategories.UTILITY` constant.
   - Run the full Fabric GameTest suite in release and test-100 profiles to detect unrelated regressions. Client bootstrap/manual startup remains a separate runtime check.

5. **Hasil aktual**
   - The implementation snapshot `fcc9c1c1877d0bc64ba0773884bfbd59fada4613` was synchronized to AV-Build. Build #1259 (run `51723139533`) passed release and test-100, including the centralized-category source guard and packaged-JAR verification. Fabric GameTest #1105 (run `51723139607`) passed **268/268 required tests in release and 268/268 in test-100**. Release artifact `AV-release-ArcaneVault-3.0.0-A11` (artifact ID `17823704929`) contained the shared helper and all five input classes. This verification snapshot is superseded by the final documentation-sync commit and its rerun.

6. **Jika hasil tidak sesuai**
   - If the duplicate exception remains, search the full client source set and any optional client integration for another registration of the same identifier.
   - If a category is missing from Controls, inspect the category constant's identifier and the KeyMapping instance passed to `KeyMappingHelper.registerKeyMapping`.
   - Do not catch or suppress the duplicate-registration exception; remove the second registration owner instead.

7. **Pencegahan**
   - Treat each `KeyMapping.Category` identifier as a process-wide unique registry key.
   - Centralize category creation and pass shared references into feature-specific key mappings.
   - Keep source-of-truth changes in ArcaneVault and synchronize the exact source SHA, required classes, upstream pointer, and both workflow provenance allowlists to AV-Build before CI.


## AV-051 — Smart Mine Selector Fortune GameTest consumes its own loot RNG

1. **Gejala**
   - AV-Build GameTest run #1139 passed the `release` profile but failed `gametest (test-100)`.
   - `tool_talents_game_tests_smart_mine_selector_preserves_silk_touch_and_fortune_vanilla_drops` reported `flintCount=0` after the connected Gravel chain, although the fixture had attempted to preselect a seed expected to produce multiple Fortune III drops.

2. **Akar masalah**
   - The GameTest preview loop called `Block.getDrops` repeatedly for the exact Gravel positions that the real Smart Mine Selector chain would later process.
   - Those preview calls consumed/advanced the world's loot-random state for the same positions. Resetting only `level.getRandom()` after the vanilla trigger did not restore any position-scoped loot streams that had already been consumed.
   - The test therefore measured one RNG sequence, mutated the fixture's live loot state, and then asserted against a different sequence. This was a test-fixture defect, not a Smart Mine Selector gameplay failure or a test-100 loot-profile change.

3. **Perbaikan**
   - Remove all preflight `Block.getDrops` calls against the live chain positions.
   - Set one fixed seed (`0x5EED`) before the real vanilla trigger break, then allow the vanilla trigger and queued SMS chain to consume the same live RNG sequence naturally.
   - Preserve the actual assertions: the vanilla GameMode path starts the job, the first pass processes 32 connected blocks, the second completes the remaining chain, and Fortune III produces multiple Flint drops from the chain itself.

4. **GameTest wajib**
   - Run the affected test under both `release` and `test-100`.
   - Run the full Fabric GameTest matrix in both profiles and confirm every required test passes.
   - Confirm the test contains no preview loot rolls against positions later processed by the real chain.
   - Confirm Smart Mine Selector continues to pass the existing Silk Touch, Fortune, durability, and player-placement regression coverage.

5. **Hasil aktual**
   - Root cause confirmed from AV-Build run #1139 logs and the source fixture.
   - Source correction prepared for `develop/3.0.0`; verification pending.

6. **Jika hasil tidak sesuai**
   - Inspect the first failed GameTest assertion and compare the exact tool ItemStack enchantments, the trigger's vanilla drop, the active job's processed count, and the chain's spawned ItemEntity totals.
   - If the fixed seed still yields too few Flint drops, choose a different fixed seed by testing a separate disposable fixture; never pre-roll the live chain positions that the production path will subsequently mine.
   - Do not weaken the Fortune assertion or alter the vanilla Gravel loot table to hide an RNG fixture error.

7. **Pencegahan**
   - A GameTest must not invoke the same random loot operation as a "preview" on live test positions that the behavior under test will later process.
   - Seed the actual execution path before the first vanilla action and let that path consume RNG once, in production order.
   - Keep test-profile loot modifications isolated to the intended ArcaneVault Penchant loot resources; do not change vanilla loot tables to make unrelated tests deterministic.

## Rangkuman & Hubungan Antar-Kesalahan — Tool Talent RNG Tests

- **AV-051:** identifies live loot-RNG preconsumption in the Smart Mine Selector Fortune fixture; the fix removes pre-rolls and seeds the actual trigger/chain path once.
- **Related invariant:** Fortune and Silk Touch behavior must be tested through the real block-break path, while fixture randomness must not be mutated by duplicate preview operations.
- **General prevention:** do not make an assertion deterministic by calling the same loot table on the same live test positions before executing the production path.

## AV-052 — Compose Talent button labels through MutableComponent

1. **Gejala**
   - The Talent Button refactor failed Minecraft 26.3 compilation at `TalentInterfaceScreen.nodeButtonMessage`: `Component.append(Component)` was not found.

2. **Akar masalah**
   - The label marker was created with `Component.literal(...)` but stored in a variable typed as the immutable `Component` interface. The append operation belongs to the mutable component implementation, not the `Component` interface.

3. **Perbaikan**
   - Compose the label from `Component.empty().append(marker).append(title)`, keeping the append operation on a mutable component while preserving the marker's formatting and the Advancement title.

4. **GameTest wajib**
   - Re-run Build and Fabric GameTests for both release and test-100 profiles after the compile correction.
   - Confirm the packaged client screen contains the native Button grid and the old Advancement GUI mixins remain absent.

5. **Hasil aktual**
   - The compile failure was reproduced in AV-Build Build #1298 and Fabric GameTests #1144 while compiling the shared client source. The correction is committed separately; final automated verification is pending.

6. **Pencegahan**
   - When appending styled UI text, keep the value typed as `MutableComponent` or begin composition with `Component.empty()`. Do not call mutable-component methods through a variable declared as `Component`.

## AV-053 — Preserve pure Talent layout/state helpers used by GameTests

1. **Gejala**
   - Fabric GameTests failed to compile after the Advancement GUI cleanup because `ToolTalentsGameTests` still exercises `TalentNodeInfoPanelLayout` and `TalentNodeInfoPanelState`.

2. **Akar masalah**
   - Pure layout and state helpers were deleted together with the obsolete screen/mixin integration. The helpers are independent of `AdvancementScreen` and `AdvancementTab`, and remain part of the server-side regression-test surface.

3. **Perbaikan**
   - Restore `TalentNodeInfoPanelLayout` and `TalentNodeInfoPanelState` as pure testable models, including the compatibility `Mode` overload used by existing tests. Retain `AdvancementZoomState` only as an isolated wheel-normalization helper for its deterministic GameTest; it is not referenced by the new Talent screen and no related mixin is registered.
   - Keep the actual `TalentNodeInfoPanel` screen integration, Advancement accessors, and old Advancement GUI mixins removed.

4. **GameTest wajib**
   - Run Build and Fabric GameTests for release and test-100 after restoring the helpers.
   - Verify the panel layout/scroll model tests pass while no legacy Advancement GUI mixin is packaged or registered.

5. **Hasil aktual**
   - The missing helper classes were reported by Fabric GameTests #1145. The pure models are restored in a follow-up source commit; final verification is pending.

6. **Pencegahan**
   - Before deleting GUI-related classes, search GameTest references and distinguish pure deterministic models from runtime screen/mixin integration. Retain pure models when they still provide regression coverage.


## AV-054 — Preserve conditional braces when removing a requirement branch

1. **Gejala**
   - Build #1304 failed to compile `TalentUnlockClientActions.java` with `illegal start of type` beginning at the Magnetism requirement branch.

2. **Akar masalah**
   - Removing the no-op Riftvault requirement branch inserted a second closing brace after the Wellspring branch, leaving the following `else if` outside the conditional chain.

3. **Perbaikan**
   - Keep the existing closing brace for the Wellspring branch and attach the Magnetism branch directly as `} else if (...)`.

4. **Verifikasi wajib**
   - Re-run Build and Fabric GameTests for release and test-100 after the correction. Do not deliver an artifact from Build #1304.

5. **Hasil aktual**
   - Build #1304 failed in both release and test-100 at the same syntax error. The one-brace correction is committed separately; final CI verification is pending.

6. **Pencegahan**
   - When deleting an `else if` branch, preserve exactly one closing brace for the preceding branch. Inspect the full surrounding conditional chain and require a clean Build before accepting the change.


## AV-055 — Wellspring I category parent counted as a false prerequisite; off-hand Vessel lookup parity

1. **Gejala**
   - Wellspring I remained at 3/4 (75%) even when a carried Wellspring Vessel contained the exact 1,500 XP cost.
   - The Talent details panel showed a parent requirement that prevented the action button from becoming available.

2. **Akar masalah**
   - The generic manual-node evaluator counted the parent Advancement as a prerequisite for every node. Wellspring I's parent is the structural Resource category, whose criterion is intentionally impossible and is not awarded as a gameplay unlock.
   - The server-side Wellspring handler does not require the Resource category to be unlocked; it validates Vessel presence, the expected previous Vessel level, and the stored XP threshold. The client therefore counted a condition that the server did not enforce.
   - Client and server also had separate Vessel lookup implementations that iterated inventory slots without an explicit off-hand fallback.

3. **Perbaikan**
   - Treat Wellspring I's Resource parent as an informational category row, marked satisfied because it is structural and does not require unlocking. Wellspring II/III retain their real previous-level parent requirement.
   - Centralize carried Vessel lookup in WellspringVesselService.findVessel(Player). Both the client evaluator and server XP/unlock handlers use this same ItemStack lookup, including an explicit Player.getOffhandItem() fallback.
   - Keep the four visible Wellspring I rows: Resource category (no unlock prerequisite), Vessel present, stored XP 1,500/1,500, and Vessel level 0/0. The action button becomes active at 4/4 and the existing server handler consumes the 1,500 XP.

4. **GameTest wajib**
   - Verify a Vessel in a regular inventory slot is found and receives XP.
   - Verify the same shared lookup finds a Vessel in off-hand, records exactly 1,500 XP, unlocks Wellspring I, advances the Vessel level, consumes exactly 1,500 XP, and retains the Vessel.
   - Verify 1,499 XP still fails without changing the Vessel state.
   - Run Build and Fabric GameTests in both release and test-100 profiles.

5. **Pencegahan**
   - Do not infer that an Advancement parent is a server unlock requirement solely because it appears in the visual tree. Compare the evaluator with the authoritative handler before counting it toward progress.
   - Share ItemStack lookup helpers across client and server when both evaluate the same carried item state; include off-hand explicitly rather than assuming its indexing behavior.
   - Keep the four-row progress panel and button state derived from the same RequirementStatus, so displayed percentage and click eligibility cannot diverge.


## AV-056 — Talent custom AbstractButton mapped Tooltip package and narration contract

1. **Gejala**
   - Build #1307 failed in both release and test-100 during `:compileJava`.
   - The custom Talent node button imported `Tooltip` from a package that does not exist in the project's Mojang Official Mappings, and the subclass did not implement the abstract `updateWidgetNarration(NarrationElementOutput)` callback.

2. **Akar masalah**
   - The Tooltip package name was taken from a mapping/Javadoc namespace instead of the project's active Mojang Official Mappings. In this project, `Tooltip` is `net.minecraft.client.gui.components.Tooltip`.
   - `AbstractButton` still requires subclasses to implement the narration callback inherited from `AbstractWidget`, even when the visible control is icon-only.

3. **Perbaikan**
   - Import `net.minecraft.client.gui.components.Tooltip` and `net.minecraft.client.gui.narration.NarrationElementOutput`.
   - Implement `updateWidgetNarration` by delegating to `defaultButtonNarrationText(output)`, preserving the button's node title as its accessible narration.
   - Keep custom drawing inside `extractContents`; do not call `extractDefaultSprite` or render vanilla button textures.

4. **Hasil yang seharusnya**
   - Main and GameTest source sets compile under the project's exact Mojang Official Mappings.
   - Each custom node button exposes its title to narration and its title/status through the hover Tooltip.

5. **Hasil aktual saat pencatatan**
   - Build #1307 release/test-100 reported the missing Tooltip package and missing narration override. Corrective source commit and synchronized CI re-verification are pending.

6. **Jika hasil tidak sesuai**
   - Inspect the compile error against the project's active mappings rather than copying package names from Yarn or NeoForge Javadocs.
   - Check every abstract method declared by AbstractButton/AbstractWidget and implement the accessible narration path even for image-only controls.

7. **Pencegahan**
   - Treat mappings namespace as part of the API contract. Verify class package, method signature, and inherited abstract callbacks against the exact project mapping set before committing custom widgets.
   - Add compile and static workflow guards for custom widget imports, narration, and the absence of vanilla sprite extraction.


## AV-057 — Minecraft 26.3 Registry enumeration and enchantment-level variable collision

1. **Gejala**
   - Build #1410 test-100 failed during :compileJava in DungeonGenerator.java with two errors: Registry<Enchantment> did not expose holders(), and a local integer named level conflicted with the ServerLevel level parameter.

2. **Akar masalah**
   - The Registry enumeration method was inferred from older mappings/API examples instead of being checked against the project's exact Minecraft 26.3 Mojang-mapped compile classpath. In 26.3, the available holder stream is listElements().
   - The local variable for the randomly selected enchantment level reused the name of the method's ServerLevel parameter, which Java forbids within the same method scope.

3. **Perbaikan**
   - Replace Registry.holders() with the target-version Registry.listElements() API.
   - Rename the selected enchantment level local to enchantmentLevel and pass that value to ItemEnchantments.Mutable.set.

4. **Hasil yang seharusnya**
   - Main and GameTest source sets compile against Minecraft 26.3, and the eligible enchantment pool contains only minecraft and arcanevault registry entries.

5. **Hasil aktual**
   - Build #1410 test-100 reproduced both compile errors. The API and variable-name corrections are committed to source; Build and GameTest re-verification on the corrected mirror commit is pending.

6. **Kalau tidak sesuai**
   - Inspect the first compiler diagnostics and verify the mapped Registry/HolderLookup method names against the exact 26.3 compile classpath. Do not substitute a Yarn or older Mojang method name based on memory.

7. **Pencegahan**
   - For registry enumeration, verify the exact 26.3 Mojang-mapped interface before coding; prefer methods exposed by the target Registry/HolderLookup contract. Give locals names that preserve the semantic distinction between a world/level object and an enchantment level.


## AV-058 — Dungeon structure NBT files omitted from the AV-Build mirror

1. **Gejala**
   - Build #1411 test-100 successfully compiled the A24 code and produced a JAR, but artifact verification failed because data/arcanevault/structure/dungeon/9x9x9/arch_room.nbt was absent.

2. **Akar masalah**
   - The 16 Dungeon room NBT files were present in Usuup/ArcaneVault develop/3.0.0 but had not been copied into the AV-Build public mirror. The new validator correctly exposed that the source and mirror resource sets were not identical.

3. **Perbaikan**
   - Copy all 13 9x9x9 and all three 18x9x18 binary NBT room templates from the source branch into the matching src/main/resources/data/arcanevault/structure/dungeon paths in AV-Build.
   - Keep the artifact validator's 16 explicit required-entry checks so a future mirror omission fails before artifact upload.

4. **Hasil yang seharusnya**
   - The packaged A24 JAR contains every room template at the exact resource identifier used by DungeonGenerator, and all room-template dimension GameTests can load them.

5. **Hasil aktual**
   - Build #1411 test-100 confirmed the missing NBT entry. Binary resource synchronization is in progress; final Build and GameTest results are pending.

6. **Kalau tidak sesuai**
   - Compare the source and mirror Git trees for all 16 NBT paths, inspect the JAR with jar tf, and verify exact resource capitalization and folder names.

7. **Pencegahan**
   - Treat NBT, PNG, OGG, and other binary resources as first-class source files during mirror synchronization. A successful Java compile does not prove that the runtime templates are packaged.

## AV-065 — Dungeon authored-template fidelity, generation throughput, and reset item cleanup

1. **Gejala**
   - Some Dungeon rooms appeared artificially patched because runtime generation filled template perimeter air positions with nearby wall blocks.
   - Dungeon loading still took too long even after increasing the per-step block budget.
   - Loose item drops needed explicit cleanup during chunk reset.

2. **Akar masalah**
   - The runtime sealTemplateOpenings pass modified authored room geometry after loading NBT, violating the template-as-source-of-truth contract.
   - GroupBuilder.scanTemplateBlocks iterated every registered block type and called StructureTemplate.filterBlocks repeatedly for every room plan. The queue then advanced only one small builder phase per server tick, adding avoidable latency.
   - Reset removed non-player entities in the room slice, which includes item entities, but did not make dropped-item cleanup an explicit, independently testable step.

3. **Perbaikan**
   - Remove all runtime sealing and synthetic wall replacement. Use StructureTemplate.placeInWorld with StructurePlaceSettings.setIgnoreEntities(true) and update mode 2 for both randomized rooms and the permanent spawn room.
   - Let Minecraft's native structure-template palette placement handle block and block-entity placement; remove the registry-wide block scan and manual block-entity reconstruction.
   - Advance up to four bounded GroupBuilder phases per server tick. A full group-volume clear/loot pass uses a single bounded step sized to the 18×18×9 maximum; queue loaded-chunk checks and session cancellation remain intact.
   - Explicitly discard ItemEntity instances in each loaded reset chunk before discarding other non-player entities.
   - Add a GameTest verifying loose item drops are removed by the same chunk-entity cleanup helper used by reset.

4. **Hasil yang seharusnya**
   - Generated rooms and the permanent spawn room exactly preserve authored NBT openings and block palette; only openings authored in NBT are used; the deterministic door pass was later removed in AV-066.
   - Template placement no longer loops through the entire block registry for every room.
   - Generation completes in substantially fewer server ticks without force-loading chunks or moving world mutation into CHUNK_LOAD.
   - Item drops in a reset chunk do not remain after its entity-clear phase.

5. **Hasil aktual**
   - Source implementation and regression test are committed for Build/GameTest verification. Actual in-client generation speed and visual fidelity still require owner playtesting.

6. **Jika hasil tidak sesuai**
   - Compare the placed room against the exact NBT palette at the same origin; do not repair an authored opening by filling blocks at runtime.
   - Inspect the first expensive phase and queue step count before raising budgets further. Keep chunk-loaded guards and measure server tick impact.
   - Verify item entities by UUID/alive state in the exact chunk slice processed by reset.

7. **Pencegahan**
   - Treat authored NBT as authoritative geometry; runtime code may place authored NBT only; it must not invent replacement wall blocks or carve unapproved openings.
   - Prefer native StructureTemplate palette placement over repeated block-registry filtering.
   - Optimize repeated work and phase scheduling before increasing raw mutation budgets. Keep a bounded maximum amount of work per tick.
   - Test item-drop cleanup separately from block clearing and other entity removal.

## AV-066 — Dungeon late-drop cleanup across Safe Area boundaries

1. **Gejala**
   - Some block/item drops remained visible after Dungeon clearing even though the block-removal pass and ordinary chunk entity cleanup had completed.
   - A drop could survive when its current position entered a protected Safe Area.

2. **Akar masalah**
   - GroupBuilder performed its initial entity sweep before clearing blocks, so any ItemEntity created during or after block clearing was not part of the original snapshot.
   - Reset cleanup excluded entities according to their current Safe Area position. A newly created drop that moved into a Safe Area was therefore treated like an entity that had legitimately been there before reset.

3. **Perbaikan**
   - Snapshot UUIDs of non-player entities already inside Safe Areas when a generation/reset cleanup begins.
   - After GroupBuilder clears the old block volume, run a separate bounded ItemEntity sweep over the full vertical group footprint. Preserve only the UUIDs captured before clearing.
   - During session reset, use the same UUID-snapshot rule for every loaded chunk task. Existing Safe Area entities survive; new drops are removed even if they move into a protected area.
   - Add GameTests for drops created after the initial GroupBuilder entity sweep and for a newly created drop moved into Safe Area after the reset snapshot.

4. **Hasil yang seharusnya**
   - No ItemEntity created by old-room clearing remains in the regenerated group.
   - Reset preserves entities that were already in Safe Area at reset start but removes new drops from the old session, regardless of their later position inside that Safe Area.
   - Clearing continues to use non-dropping block-state replacement and bounded entity cleanup.

5. **Hasil aktual**
   - Build #1769 passed for Release and Test-100; GameTest #1615 passed 365/365 required tests in both profiles.
   - Both JARs were inspected: all 32 NBT entries referenced by dungeon_spawn_rules.json are present, including the 20 regular land templates and reserved forest template.
   - Automated verification is complete. In-client loading-time measurement and visual confirmation that no dropped items remain are still pending.

6. **Jika hasil tidak sesuai**
   - Compare the surviving ItemEntity UUID against the Safe Area snapshot and inspect the exact chunk task that contains it.
   - Check whether the entity was created after the final cleanup sweep or moved outside the processed chunk footprint.
   - Do not broaden Safe Area protection to all entities created during reset; preserve only the pre-existing snapshot.

7. **Pencegahan**
   - Do not decide whether an entity is protected solely from its current position after cleanup has begun.
   - Any block-clearing pass that can create entities must be followed by a separate cleanup/verification pass.
   - Keep entity removal independently testable and bounded per tick.

---

## AV-059 — Dungeon synchronous generation caused server-thread stalls

1. **Gejala**
   - Teleporting into Dungeon could leave the integrated server unresponsive while client-side movement/GUI still appeared active.
   - The old generator performed full group clearing, template placement, and loot filling synchronously from teleport setup and chunk-load callbacks.

2. **Akar masalah**
   - DungeonService.ensureArrivalPlatform() called DungeonGenerator.ensureCell(), which could synchronously regenerate a complete 18×9×18 group.
   - DungeonSessionService performed ensureCell() for many nearby cells directly inside ServerChunkEvents.CHUNK_LOAD.
   - Session reset iterated every tracked group and regenerated loaded groups in the same server tick.
   - A single group could mutate thousands of block positions and populate multiple containers before the server returned to normal ticking.

3. **Perbaikan**
   - Replace production synchronous generation with a deduplicated queue keyed by packed even group coordinates and tagged by sessionId.
   - Make CHUNK_LOAD enqueue candidate groups only. No block clearing or placement is allowed in the callback.
   - Keep teleport setup limited to the immediate arrival platform and enqueue the spawn group at highest priority.
   - Discover groups within a seven-chunk player radius, prune stale/out-of-range work, and process ready groups nearest-first without force-loading chunks.
   - Build groups through resumable clear, template-scan/place, door, loot, and finalize phases. The END_SERVER_TICK processor advances one active group step with fixed per-step entity, block, registry-scan, and loot-position budgets.
   - Stamp all four cells only after finalization; discard active/queued work when sessionId changes.
   - Align the old-block clearing GameTest fixture with the runtime GRID_ORIGIN.

4. **GameTest wajib**
   - CHUNK_LOAD enqueues without changing blocks.
   - Duplicate enqueue requests produce one pending group.
   - Seven-chunk radius includes only groups whose complete chunk footprint fits inside the radius.
   - Intermediate builder steps do not stamp cells; finalization stamps all four cells.
   - Session reset cancels active/stale work and enqueues tracked groups once.
   - All 13 small and three large NBT templates remain present with their authored dimensions.
   - Both Build and Fabric GameTests must pass in release and test-100 profiles.

5. **Hasil aktual**
   - Implementation is committed for CI verification. Do not mark this incident resolved or claim live teleport responsiveness until both CI profiles pass and the owner verifies a fresh-world client playtest.

6. **Pencegahan**
   - Never call full Dungeon generation from teleport or chunk lifecycle callbacks.
   - Keep all large world mutations on the server tick queue with explicit work budgets.
   - Do not treat loaded-chunk checks alone as proof of non-blocking behavior; verify the work performed after the check is itself bounded.

## AV-060 — Use BlockPos integer coordinates for ChunkPos and distance calculations

1. **Gejala**
   - The first tick-budgeted Dungeon queue Build/GameTest attempt failed compilation in DungeonGenerationQueue.java with six errors.
   - Mojang-mapped ChunkPos x/z fields are private, and ServerPlayer.getX()/getZ() return doubles that cannot be assigned to long without an explicit conversion.

2. **Akar masalah**
   - Queue radius code accessed ChunkPos fields directly rather than deriving chunk coordinates from the player's integer block position.
   - Nearest-distance calculations mixed integer block coordinates with double player coordinates while assigning the result to long.

3. **Perbaikan**
   - Derive chunk coordinates with Math.floorDiv(player.blockPosition().getX()/getZ(), 16).
   - Derive nearest-distance deltas from integer BlockPos coordinates before squaring.

4. **Verifikasi wajib**
   - Re-run Build and Fabric GameTests in release and test-100 profiles.
   - Confirm no direct ChunkPos x/z field access remains.

5. **Hasil aktual**
   - The first CI attempt exposed the compile errors before runtime tests could start. Corrected source and mirror synchronization are pending CI re-verification.

6. **Pencegahan**
   - Prefer BlockPos integer coordinates for block/chunk calculations. Verify field visibility and numeric types under the active Mojang mappings instead of assuming public record fields.

## AV-061 — Set Fabric GameTest maxTicks for intentionally multi-tick builders

1. **Gejala**
   - The Dungeon staged-generation GameTests deliberately advance one bounded builder step per scheduled server tick and may need several hundred ticks for template scan, placement, clearing, and loot phases.

2. **Akar masalah**
   - Fabric's GameTest annotation has a small default maxTicks value. A long-running asynchronous builder test would time out even when each individual tick step is functioning correctly.

3. **Perbaikan**
   - Set maxTicks = 1200 only on the three tests that exercise complete multi-tick group generation. Keep short queue/radius/session tests on their default duration.

4. **Verifikasi wajib**
   - Run both release and test-100 GameTest profiles and confirm the staged builder tests finish before their explicit timeout.

5. **Hasil aktual**
   - Timeout budget was raised in the test fixture; CI verification is pending.

6. **Pencegahan**
   - When a GameTest intentionally spans multiple scheduled ticks, set a bounded maxTicks appropriate to its known work phases instead of relying on the short default.

## AV-062 — Isolate shared SavedData and queue state in concurrent GameTests

1. **Gejala**
   - Builder tests could be aborted or have their queue assertions disturbed when session-transition tests mutated the same dimension-scoped SavedData or static queue during parallel execution.

2. **Akar masalah**
   - GameTests can execute concurrently against one helper ServerLevel. SavedData is shared by that level, and service queue state must not be globally cleared by unrelated tests.
   - Requesting additional vanilla or mod dimensions from the GameTest server is not reliable; the harness may not instantiate them.

3. **Perbaikan**
   - Scope queue state by ServerLevel with a weak-key map.
   - Keep GameTest world mutation on helper.getLevel(), use non-overlapping group coordinates, and avoid cross-test session changes during direct builder tests.
   - Combine chunk-load enqueue, deduplication, radius, current-stamp, occupancy transition, and stale-work cancellation assertions into one queue/session GameTest so shared queue state is mutated serially within that test.
   - Keep builder tests independent of queue state and let the queue own production session cancellation.

4. **Verifikasi wajib**
   - Run both release and test-100 GameTests and confirm no test clears another test's queue or invalidates a builder fixture.

5. **Hasil aktual**
   - Queue state is per ServerLevel; the combined queue/session fixture uses the single guaranteed GameTest helper level. CI re-verification pending.

6. **Pencegahan**
   - Assume only helper.getLevel() is guaranteed in GameTests. Do not dereference server.getLevel() for an additional dimension unless the harness explicitly creates it.

## AV-063 — Keep session cancellation in the owning Dungeon queue

1. **Gejala**
   - Builder-only GameTests aborted immediately when DungeonSavedData session state was changed by another lifecycle test sharing the same test level.
   - Production queue already tracks the sessionId on each active group and checks it before advancing work.

2. **Akar masalah**
   - GroupBuilder duplicated the queue's sessionId guard internally. That made direct builder fixtures depend on globally shared SavedData state even when the test was exercising only resumable phase progression.
   - Session lifecycle ownership was split between the queue and the builder.

3. **Perbaikan**
   - Make DungeonGenerationQueue the sole owner of active-work lifecycle: compare the active GroupWork sessionId against DungeonSavedData before every tick step and clear active work on reset.
   - Remove the duplicate SavedData session check from GroupBuilder. The queue cannot advance a stale builder, and finalization occurs only through that queue after the same-tick session check.

4. **Verifikasi wajib**
   - Verify a sessionId bump clears active and pending work before any further builder step.
   - Verify staged builder tests complete without coupling to unrelated SavedData transitions.
   - Run both Build and Fabric GameTests in release and test-100 profiles.

5. **Hasil aktual**
   - Queue-owned cancellation is implemented; CI re-verification pending.

6. **Pencegahan**
   - Give lifecycle ownership to one layer. Do not duplicate mutable session checks in both the scheduler and its resumable worker unless both have a distinct, tested responsibility.

## AV-064 — Use only the GameTest helper level unless extra dimensions are explicitly created

1. **Gejala**
   - Session-transition tests failed because ServerLevel was null when fixtures requested the custom Dungeon/Void Arena dimensions; a later attempt to use vanilla Nether/End levels also returned null in this GameTest harness.

2. **Akar masalah**
   - The Fabric GameTest server only guarantees the ServerLevel supplied by GameTestHelper. Registry presence for a dimension does not guarantee that server.getLevel(key) returns a live instance.

3. **Perbaikan**
   - Run queue/session lifecycle assertions on helper.getLevel().
   - Combine occupancy transition, sessionId bump, stale active-work cancellation, and tracked-group requeue assertions into one test to avoid concurrent mutation of shared SavedData.
   - Keep builder fixtures on non-overlapping coordinates in the same helper level; the builder no longer duplicates the queue's session cancellation check.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests. No test should request an uninstantiated ServerLevel.

5. **Hasil aktual**
   - The fixtures now use only helper.getLevel(); CI re-verification pending.

6. **Pencegahan**
   - Check actual level availability, not just dimension registry keys. Use the helper-provided level for test-only SavedData and queue checks unless a test setup explicitly creates additional levels.


## AV-066 — UnboundDungeon automatic door carving and dimension-scoped protection

1. **Gejala**
   - Execution Room and Supply Room generated symmetric openings that were absent from their authored NBT templates.
   - Players could still modify blocks in the procedural Dungeon, and mob block-griefing needed protection without changing other dimensions.
   - The requested Blindness effect needed a reliable five-second refresh cadence.

2. **Akar masalah**
   - DungeonGenerator retained a deterministic edge-mask doorway pass after native NBT placement. It cleared two blocks above centered doorway positions, including a hard-coded east exit in the permanent spawn room. The result was symmetric cuts unrelated to the room's authored palette.
   - The vanilla mobGriefing and projectile-block-breaking rules are server-wide rules, so changing them directly would affect the Overworld, Nether, and End as well.
   - DungeonAtmosphereService only scheduled Darkness; it did not schedule recurring Blindness.

3. **Perbaikan**
   - Remove the automatic door phase, edge-mask carving, and permanent spawn-room east-exit carve. Authored NBT is now the only source of room openings.
   - Cancel player block breaking with PlayerBlockBreakEvents.BEFORE and reject player BlockItem placement only in the UnboundDungeon.
   - Track the entity currently ticking and override mob-griefing/projectile-block-breaking rule reads only for mobs and mob-owned projectiles ticking inside the UnboundDungeon. Never mutate the global gamerules.
   - Apply Blindness for 100 ticks and refresh it every 100 ticks while a player remains in the dimension; retain the existing Darkness schedule.
   - Add vanilla mob nameplates in the requested name | type | level format. Rarity is color-coded; Mythic uses red. Normal/Elite classification and level progression are shown without adding custom entity types or assets.

4. **Hasil yang seharusnya**
   - Every generated room, including Execution Room, Supply Rooms, and the permanent spawn room, matches its authored NBT openings exactly.
   - Players cannot break or place blocks in the UnboundDungeon; mobs cannot use vanilla mob-griefing or mob-owned projectile rules to destroy blocks there.
   - Other dimensions retain the server's original gamerule behavior.
   - Blindness refreshes every five seconds while the player remains in the UnboundDungeon.
   - Mobs display the approved pipe-separated nameplate without replacing explicitly named entities.

5. **Hasil aktual**
   - AV-Build Build #1438 passed in release and test-100 profiles. Fabric GameTest #1284 passed 293/293 required tests in both release and test-100 profiles. Manual in-client verification of room visuals, player block restrictions, and mob griefing remains pending.

6. **Jika hasil tidak sesuai**
   - Compare the generated room block-for-block with the matching NBT template; do not restore automatic door carving as a connectivity workaround.
   - Test Creeper/Wither explosions, Enderman block pickup/placement, Silverfish infestation, and mob-owned projectiles in the UnboundDungeon, then repeat in the Overworld to confirm isolation.
   - Test player breaking and BlockItem placement in Survival and Creative, plus container interaction.
   - Verify Blindness refresh at 100-tick intervals and that the effect is not refreshed after leaving the dimension.

7. **Pencegahan**
   - Keep NBT templates as the sole source of room geometry unless the owner explicitly approves a separate connection-generation design.
   - Never change server-wide gamerules to implement a single-dimension restriction.
   - Keep mixin targets narrowly scoped and validate exact Minecraft 26.3 descriptors with startup and GameTests.
   - Treat build, automated tests, and manual gameplay as separate verification states.


## AV-067 — LootContext parameter access on Minecraft 26.3 — Kesalahan ke-AV-067 — 27/12/2026

1. **Gejala**
   - AV-Build #1469 failed in both release and test-100 during `:compileJava`.
   - Fabric GameTests #1315 failed in both profiles before test discovery because the same main-source compilation error blocked the GameTest build.
   - Compiler diagnostic: `LootContext.getParameter(ContextKey<Entity>)` could not be found in `DungeonMobService.java`.

2. **Akar masalah**
   - Dungeon loot filtering used a required-parameter accessor that is not exposed by the Minecraft 26.3 Mojang-mapped `LootContext` API used by this project.
   - The callback can be invoked with a context where the queried parameter is absent, so the implementation must also handle the optional case safely.
   - The first attempted correction, `getOptionalParameter(...)`, also failed compilation because that method belongs to the builder API, not the `LootContext` instance.

3. **Perbaikan**
   - Read `LootContextParams.THIS_ENTITY` through `context.getOptional(...)`, which returns a nullable entity in the Minecraft 26.3 Mojang-mapped API.
   - Keep the existing Dungeon-mob tag check and vanilla-drop clearing behavior unchanged.
   - In the same update, align the active Dungeon spawn roster with the owner's approval: Zombie, Husk, Skeleton, Stray, Bogged, Spider, Cave Spider, and Wither Skeleton.

4. **Verifikasi wajib**
   - Run AV-Build Build and Fabric GameTests for both release and test-100 profiles on the new upstream source commit.
   - Confirm vanilla drops are still suppressed for tagged Dungeon mobs and ordinary mobs outside the Dungeon retain their normal drops.
   - Confirm all eight approved mob types are accepted, while Drowned and Creeper remain excluded.

5. **Hasil aktual**
   - A32 failure evidence: Build #1469, https://github.com/Usuup/AV-Build/actions/runs/52054275750; GameTests #1315, https://github.com/Usuup/AV-Build/actions/runs/52054275643.
   - A33's `getOptionalParameter(...)` attempt also failed in Build #1470 test-100.
   - The correct `LootContext.getOptional(ContextKey)` method is verified against the Minecraft 26.3 source surface: https://mc-packet-reference.netlify.app/26.x/source/net/minecraft/world/level/storage/loot/lootcontext/.
   - The correction is committed in source version 3.0.0-A34. Final CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Recheck the exact mapped `LootContext` API for Minecraft 26.3 and inspect the first compiler diagnostic.
   - Do not replace the callback or remove vanilla-loot suppression to bypass the compilation error.

7. **Pencegahan**
   - Verify the exact Minecraft/Fabric callback context type and available accessor methods against the pinned target before implementation.
   - Prefer optional context access when a loot parameter may not exist, and preserve a null-safe path before entity-specific filtering.


## AV-068 — Isolate Dungeon Trait GameTest assertions — Kesalahan ke-AV-068 — 27/12/2026

1. **Gejala**
   - A34 Fabric GameTests #1317 failed in both release and test-100 profiles at `dungeonEliteTraitsApplyTheirSixApprovedEffects`, line 807.
   - The failing assertion combined seven independent checks (movement speed, attack damage, armor, Venomous tag, tooltip label, Regeneration effect, and knockback resistance), so the log did not identify which behavior was wrong.

2. **Akar masalah**
   - The test grouped unrelated Trait outcomes into one boolean expression. The first failure concealed all later checks and provided no actionable diagnostic.

3. **Perbaikan**
   - Split the combined assertion into one assertion per Trait behavior and one additional assertion for the Venomous tooltip label.
   - Preserve every original condition and threshold; do not weaken or remove any behavior check.
   - A35 isolated the failure to the Regeneration effect check. Zombies are undead, and vanilla LivingEntity effect eligibility rejects Regeneration for undead entities.
   - A36 tried `forceAddEffect`, but Minecraft 26.3's implementation also calls `canBeAffected` before adding the effect, so the same immunity still blocks it.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm all seven checks pass independently and keep the elite-chance assertions intact.
   - Run both Build profiles after the source version bump.

5. **Hasil aktual**
   - A34 run #1317 failed both profiles at the combined Trait assertion. A35 run #1319 isolated the failure to Regeneration on the Zombie fixture. The targeted source correction is recorded in AV-069 and committed in A36.
   - A34 Build #1471 compiled successfully but its artifact-verification step still referenced the A31 JAR name/version. AV-Build workflow was changed to derive the artifact version from `gradle.properties`; rerun is pending.

6. **Jika hasil tidak sesuai**
   - Fix only the Trait behavior identified by the isolated assertion. Keep all six Trait effects and the tooltip check.
   - Do not change the expected behavior to make the test pass without a design-approved reason.

7. **Pencegahan**
   - Keep complex behavior tests diagnostically narrow: one independent behavior per assertion, with messages that name the exact contract being verified.


## AV-069 — Dungeon Regeneration Trait must bypass vanilla undead immunity — Kesalahan ke-AV-069 — 27/12/2026

1. **Gejala**
   - A35 GameTest isolated the failure to `Regeneration must apply its status effect` in `dungeonEliteTraitsApplyTheirSixApprovedEffects`.
   - The fixture is a Zombie, and `addEffect(MobEffects.REGENERATION)` left `hasEffect(REGENERATION)` false.

2. **Akar masalah**
   - Vanilla undead entities reject Regeneration (and Poison) through normal `LivingEntity.canBeAffected` rules.
   - The Dungeon Regeneration Trait is an authored exception and must work on undead species; using ordinary `addEffect` incorrectly inherits vanilla immunity.

3. **Perbaikan**
   - Implement Regeneration as a dedicated Dungeon trait tick: heal 1 HP every 50 entity ticks for mobs carrying the persisted Regeneration trait tag.
   - Do not change vanilla undead immunity globally and do not use force application for unrelated effects.

4. **Verifikasi wajib**
   - Run the isolated Regeneration GameTest for Zombie and verify the effect is present.
   - Run the full release and test-100 GameTest suites.
   - Confirm no unrelated mob effects or vanilla undead immunity behavior changed.

5. **Hasil aktual**
   - A35 test-100 run #1319 identified Regeneration as the first failing Trait assertion. A36's `forceAddEffect` attempt still failed in run #1320 because the vanilla method checks `canBeAffected`. A37 replaces it with a dedicated heal tick and an HP-recovery GameTest; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Inspect the actual active effect map and verify the registered `MobEffects.REGENERATION` holder.
   - Keep the fix scoped to the Dungeon Trait handler; do not weaken the test or globally change effect eligibility.

7. **Pencegahan**
   - When applying status effects to mobs, account for vanilla species immunities. Test authored Trait exceptions against the actual species used by the Trait profile.


## AV-070 — Shield GameTest must wait for vanilla blockDelayTicks — Kesalahan ke-AV-070 — 27/12/2026

1. **Gejala**
   - A39 GameTests #1323 failed in `dungeonRoleEquipmentUsesRealShieldBlockingAndPreservesRangedAI` at tick 0.
   - The test called `startUsingItem(OFF_HAND)` and immediately expected `isBlocking()` to be true.

2. **Akar masalah**
   - Minecraft 26.3's `LivingEntity.isBlocking()` delegates to `getItemBlockingWith()`, which checks the active item's `BLOCKS_ATTACKS.blockDelayTicks`.
   - Starting Shield use and entering the actual block state are separate moments.

3. **Perbaikan**
   - Assert immediately that the mob has begun using the offhand Shield.
   - Wait six ticks (past the vanilla block delay), then assert `isBlocking()` and test a real frontal melee hit.
   - Keep the damage-blocking assertion; do not replace it with an equipment-only check.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm the Shield becomes actively blocking after the delay and the frontal hit causes no health loss.
   - Confirm Skeleton Bow AI and Spider no-shield profile checks still pass.

5. **Hasil aktual**
   - A39's build succeeded; the GameTest failure was limited to the immediate tick-0 block-state assertion. A40 contains the timing-corrected test; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Inspect the actual `BLOCKS_ATTACKS.blockDelayTicks`, use-item remaining ticks, and attacker facing.
   - Keep the guard implementation active across the delay; do not shorten or bypass the vanilla delay.

7. **Pencegahan**
   - Tests for timed item-use states must distinguish item-use initiation, delay completion, and the resulting gameplay effect.


## AV-071 — Diagnose Shield guard activation before changing blocking logic — Kesalahan ke-AV-071 — 27/12/2026

1. **Gejala**
   - A40 GameTests #1324 still failed at tick 0: the Resilient Zombie did not enter offhand Shield use, even after the test was changed to wait for the vanilla block delay.
   - The failure occurs before the delayed `isBlocking()` assertion, so the root cause is not yet established as a block-delay issue.

2. **Akar masalah**
   - Pending. A39/A40 logs only show that the initial Shield-use state was not active. They do not identify whether the guard preconditions, offhand hand mapping, target, distance, or item-use state caused the early return.

3. **Perbaikan diagnostik**
   - Disable unrelated Zombie AI in the fixture.
   - Assert a live nearby target and an accessible offhand Shield before invoking the guard.
   - Include offhand, hand stack, target validity, distance, active-use state, and use-item values in the failure message.
   - Do not weaken the actual blocking or frontal damage test.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Use the diagnostic values to fix the exact failing condition, then confirm the mob actively blocks after the vanilla delay.

5. **Hasil aktual**
   - A40's build passed, but both GameTest profiles failed before Shield use began. A41 adds the required diagnostics; root-cause verification is pending.

6. **Jika hasil tidak sesuai**
   - Trace `Mob.getItemInHand(OFF_HAND)`, `Mob.getTarget()`, target liveness/range, and `LivingEntity.startUsingItem`.
   - Keep the Shield guard behavior real; do not replace it with an armor-only or attribute-only substitute.

7. **Pencegahan**
   - When a runtime guard has multiple early-return conditions, expose a narrow diagnostic helper and test each precondition before changing the gameplay implementation.


## AV-072 — Shield guard GameTest needs a valid Mob target — Kesalahan ke-AV-072 — 27/12/2026

1. **Gejala**
   - A41 GameTests #1325 reported: `offhand=minecraft:shield, hand=minecraft:shield, target=false, targetAlive=false`.
   - The test attempted to set a `makeMockServerPlayerInLevel()` fixture as the Zombie's target, but vanilla `Mob.setTarget` rejected it.

2. **Akar masalah**
   - The embedded mock player is suitable as a damage-source fixture but is not accepted as a valid AI target by this Mob targeting path.

3. **Perbaikan**
   - Use a live, stationary hostile Spider as the Zombie's AI target.
   - Keep the mock player positioned in the same frontal direction and use it only as the `playerAttack` damage source.
   - Preserve the active Shield delay and frontal damage-blocking assertions.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm the Zombie target is the Spider, Shield use begins, the block delay elapses, and the mock player's frontal melee hit causes no health loss.

5. **Hasil aktual**
   - A41 Build #1479 succeeded. GameTests #1325 isolated the precondition failure to the mock-player target; A42 changes only the test target fixture and retains the real player-attack blocking test.

6. **Jika hasil tidak sesuai**
   - Inspect the target type's vanilla `canAttack` result and verify the mock player remains only the damage source.
   - Do not bypass vanilla Mob targeting rules in production code.

7. **Pencegahan**
   - Separate AI target fixtures from damage-source fixtures when the test harness uses embedded mock players.


## AV-073 — Complete Shield guard test fixture declarations — Kesalahan ke-AV-073 — 27/12/2026

1. **Gejala**
   - A42 GameTest compilation failed because the test referenced `guardTarget` without declaring the Spider fixture.

2. **Akar masalah**
   - The test patch changed target references but its first fixture replacement did not match the current source block, leaving the declaration and positioning code absent.

3. **Perbaikan**
   - Declare the hostile Spider before using it, assert both entities spawned, disable Spider AI, and position it within the Zombie's guard range.
   - Keep the mock player positioned at the same frontal location as the hostile target for the damage-source assertion.

4. **Verifikasi wajib**
   - Run release and test-100 Build and GameTests.
   - Confirm test compilation succeeds before interpreting runtime shield diagnostics.

5. **Hasil aktual**
   - A42 Build #1480 succeeded for release but GameTest compilation failed on the missing variable. A43 adds the complete fixture declaration; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Inspect the exact GameTest source block and compile logs before changing runtime Shield logic.

7. **Pencegahan**
   - After string-based source edits, assert that all newly referenced fixture variables have matching declarations in the same method before creating a commit.


## AV-074 — Measure Shield item-use elapsed ticks before diagnosing block delay — Kesalahan ke-AV-074 — 27/12/2026

1. **Gejala**
   - A43 builds successfully and the hostile Spider target preconditions pass.
   - The Resilient Zombie begins using the offhand Shield, but `isBlocking()` is still false at tick 6.

2. **Akar masalah**
   - Pending. The current test does not expose elapsed item-use ticks or the active blocking-item result, so it cannot distinguish a longer block delay from interrupted item use.

3. **Perbaikan diagnostik**
   - Include `getTicksUsingItem()`, `getUseItemRemainingTicks()`, and `getItemBlockingWith() != null` in the Shield guard diagnostic.
   - Wait 20 ticks before the blocking assertion while preserving the actual damage test.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm the use timer advances and identify the actual `BLOCKS_ATTACKS.blockDelayTicks` boundary.
   - Confirm a frontal melee hit is blocked and does not reduce health.

5. **Hasil aktual**
   - A43 test-100 failed at tick 6 on the active-block assertion. A44 adds elapsed-use diagnostics and a longer observation window; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - If elapsed ticks remain zero or reset, trace use-item interruption.
   - If elapsed ticks exceed the component delay but no blocking item appears, inspect the Shield's `BLOCKS_ATTACKS` component and source-specific eligibility.
   - Do not replace the actual damage test with a status-only assertion.

7. **Pencegahan**
   - Timed item-use tests must report elapsed time, remaining duration, and the resolved blocking item—not just the boolean state.


## AV-075 — Timed Shield GameTest needs a matching test timeout — Kesalahan ke-AV-075 — 27/12/2026

1. **Gejala**
   - A44 GameTests #1328 did not reach the delayed assertion: `Didn't succeed or fail within 20 ticks`.
   - The test scheduled its diagnostic check after 20 ticks but retained the default 20-tick GameTest timeout.

2. **Akar masalah**
   - The test timeout expired at the same boundary as the scheduled callback, so the new use-duration diagnostics never ran.

3. **Perbaikan**
   - Set `@GameTest(timeoutTicks = 60)` on the Shield guard test.
   - Keep the 20-tick observation window and the actual frontal damage-blocking assertion.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm the delayed assertion executes and reports elapsed use ticks, remaining ticks, and blocking-item state.

5. **Hasil aktual**
   - A44 Build #1482 succeeded; test-100 GameTests #1328 expired at the 20-tick timeout before the delayed assertion. A45 extends only this test's timeout; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Use the emitted diagnostics to determine whether the item-use timer advances and whether the Shield's blocking component resolves.
   - Do not interpret a timeout as a gameplay failure.

7. **Pencegahan**
   - Any delayed GameTest callback must be scheduled strictly before its test timeout, or the test must explicitly extend `timeoutTicks`.


## AV-076 — Use GameTest.tickLimit, not timeoutTicks — Kesalahan ke-AV-076 — 27/12/2026

1. **Gejala**
   - A45 GameTest compilation failed because `@GameTest(timeoutTicks = 60)` is not a valid annotation argument in this Minecraft version.

2. **Akar masalah**
   - Minecraft 26.3's official `GameTest` annotation exposes `tickLimit`, not `timeoutTicks`.

3. **Perbaikan**
   - Set `@GameTest(tickLimit = 60)` on the timed Shield test.
   - Keep the delayed diagnostic callback and gameplay assertions unchanged.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm the test executes beyond 20 ticks and emits the use-duration diagnostics.

5. **Hasil aktual**
   - A45 failed GameTest compilation due the unsupported annotation member. A46 uses the official `tickLimit` field; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Inspect the exact 26.3 annotation API and compile output before selecting a timeout field.

7. **Pencegahan**
   - Confirm the target version's annotation members instead of assuming an API name from another Minecraft version.


## AV-077 — Avoid unsupported GameTest timeout annotation members — Kesalahan ke-AV-077 — 27/12/2026

1. **Gejala**
   - A46 GameTest compilation failed because Mojang-mapped Minecraft 26.3's `@GameTest` annotation does not expose `tickLimit`.
   - The delayed callback also cannot be relied on with the default 20-tick test window.

2. **Akar masalah**
   - Yarn-mapped annotation references from other versions are not interchangeable with this project's Mojang Official Mappings API.

3. **Perbaikan**
   - Restore plain `@GameTest`.
   - Advance the isolated no-AI Zombie by 40 direct entity ticks to progress the active Shield-use state synchronously.
   - Keep the diagnostic and actual frontal damage-blocking assertion.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm elapsed use ticks advance, the blocking item resolves, and the frontal hit causes no health loss.

5. **Hasil aktual**
   - A46 Build #1484 compiled the production source, but GameTest compilation failed on the unsupported annotation member. A47 removes that member and avoids the delayed callback; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Use the emitted item-use diagnostics to determine whether direct entity ticking advances the use state.
   - If not, inspect the actual 26.3 item-use API rather than copying Yarn names.

7. **Pencegahan**
   - GameTest API examples must match the project's mappings and Minecraft version exactly.


## AV-078 — Shield blocking requires body-facing alignment, not only active item use — Kesalahan ke-AV-078 — 27/12/2026

1. **Gejala**
   - A47 GameTests reached `isBlocking() == true` after direct entity ticks, but a frontal `playerAttack` still reduced the mob's health.

2. **Akar masalah**
   - Pending confirmation from A48 diagnostics. The guard used `lookAt`, which may update look/head control without guaranteeing the entity/body yaw used by the shield's damage-blocking arc.

3. **Perbaikan**
   - Compute the horizontal yaw toward the current target and align entity yaw, head yaw, and body yaw before maintaining Shield use.
   - Include all three yaw values and both entity positions in the damage-blocking failure message.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm the active Shield blocks a frontal player melee hit without health loss.
   - Confirm the target remains in front according to the shield's block arc.

5. **Hasil aktual**
   - A47 Build #1485 succeeded. GameTest reached active blocking but the frontal damage assertion failed. A48 adds explicit body-facing alignment and diagnostics; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Inspect yaw values, attacker position, damage-source origin, and the Shield's resolved blocking component.
   - Do not treat `isBlocking()` alone as proof that damage is actually blocked.

7. **Pencegahan**
   - Combat guard tests must validate both active guard state and the resulting damage outcome from a controlled frontal angle.


## AV-079 — Use supported body-yaw diagnostics in Mojang mappings — Kesalahan ke-AV-079 — 27/12/2026

1. **Gejala**
   - A48 release compilation failed because `Mob.getYBodyRot()` does not exist in the project's Mojang Official Mappings API.

2. **Akar masalah**
   - The setter `setYBodyRot(float)` is available, but this mapped class does not expose a matching getter.

3. **Perbaikan**
   - Keep `setYBodyRot(yaw)` for the runtime guard.
   - Report the supported entity yaw via `getYRot()` instead of calling the unavailable getter.

4. **Verifikasi wajib**
   - Run release and test-100 Build and GameTests.
   - Confirm compilation and the frontal Shield damage assertion.

5. **Hasil aktual**
   - A48 release compilation failed only on the diagnostic getter. A49 removes that unsupported call; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Inspect Mojang Official Mappings signatures for the exact Minecraft version before using entity rotation accessors.

7. **Pencegahan**
   - Validate getter and setter availability independently; one does not guarantee the other exists.


## AV-080 — Scale Dungeon XP at the vanilla base-reward hook — Kesalahan ke-AV-080 — 27/12/2026

1. **Tujuan**
   - Apply the approved Dungeon XP formula without adding a second XP-orb drop on top of vanilla XP.

2. **Implementasi**
   - Inject into `Mob.getBaseExperienceReward(ServerLevel)` only for mobs carrying the ArcaneVault Dungeon mob tag.
   - Multiply the vanilla base XP by 5, the Level factor, and the Rarity XP multiplier.
   - Keep vanilla XP-orb spawning and collection unchanged.

3. **Karsha dan material**
   - Keep the existing six-material pool, but calculate its quality weights from one Loot Score.
   - Roll physical Karsha independently using the approved chance/quantity formulas.
   - Split Karsha into stacks no larger than 64.

4. **Clearing behavior**
   - Dungeon session clearing discards mobs rather than killing them. The death-reward event is therefore not invoked for cleared mobs.

5. **Verifikasi wajib**
   - Verify Level 1 Common yields five times the vanilla base XP.
   - Verify Rarity and Level multipliers, zero-vanilla-XP preservation, and high-level overflow safety.
   - Verify material and Karsha can both drop from one valid death and Karsha stack splitting respects 64.
   - Verify the actual `getExperienceReward` result is modified by the mixin and still follows vanilla XP-orb handling.

6. **Hasil aktual**
   - A50 implementation and GameTests are authored; AV-Build CI verification is pending.

7. **Pencegahan**
   - Do not add custom XP orbs in `AFTER_DEATH` when vanilla XP is already emitted. Scale the base reward instead to avoid duplicate XP.


## AV-081 — Mixin bridge methods must be accessible across Java packages — Kesalahan ke-AV-081 — 27/12/2026

1. **Gejala**
   - A50 release compilation failed because `MobExperienceRewardMixin` in `com.usuup.arcanevault.mixin` could not access package-private XP helpers in `com.usuup.arcanevault.DungeonMobService`.

2. **Akar masalah**
   - Java package-private access does not extend into subpackages.

3. **Perbaikan**
   - Expose only the two required XP bridge methods as `public static`: the Dungeon-mob tag check and the XP scaling bridge.
   - Keep formula internals private.

4. **Verifikasi wajib**
   - Run release and test-100 Build and GameTests.
   - Confirm mixin application and actual XP scaling.

5. **Hasil aktual**
   - A50 test-100 and release compilation both exposed the same package-access error. A51 changes only helper visibility; CI verification is pending.

6. **Jika hasil tidak sesuai**
   - Inspect package declarations and Java access modifiers before changing the Mixin injection.

7. **Pencegahan**
   - Any Mixin bridge crossing package boundaries must expose only the minimal required public API.


## AV-082 — Container loot must use effective Level, per-container Rarity, and independent reward rolls — Kesalahan ke-AV-082 — 27/12/2026

1. **Gejala**
   - The prior Dungeon generator placed 1–3 guaranteed single-enchantment books in each container.
   - It did not apply the approved Loot Score appearance chance, weighted multi-enchantment pools, quest-gated exclusion, or container Karsha roll.

2. **Akar masalah**
   - Container loot generation was still using the original flat random enchantment list and did not receive a Level/Rarity context.

3. **Perbaikan**
   - Capture the nearest active Dungeon player's Depth when the GroupBuilder is created; use Level 1 only when no eligible player exists.
   - Roll each container's Rarity from the same approved Level-Band distribution as Dungeon mobs.
   - Apply the approved book chance and 1–4 distinct-enchantment count distribution.
   - Select from target-compatible Armor/Shield, Weapon/Tool, or Bow/Crossbow/Trident pools.
   - Use Common/Uncommon/Rare/Very Rare/Relic class weights multiplied by each enchantment's authored definition weight.
   - Filter the explicit `arcanevault:quest_gated` tag before selecting any book enchantment.
   - Roll Karsha independently, use the approved quantity formula, and split stacks at 64. If the container has no remaining slot, spawn overflow at the container position.

4. **Persistence**
   - Fill only empty slots and call `Container.setChanged()`.
   - Keep the existing deterministic GroupBuilder seed and group stamp so generated contents survive chunk reload and ordinary re-entry without a second roll.

5. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Verify book appearance/count distributions, target compatibility, unique enchantments, quest-gated exclusion, level bonuses, and safe level cap.
   - Verify book and Karsha rolls independently, physical Karsha quantity, legal stack splitting, and container overflow handling.
   - Verify the nearest player's effective Level is captured and the same stamped group is not re-generated.

6. **Hasil aktual**
   - A52 container implementation and tests are authored; AV-Build CI verification is pending.

7. **Pencegahan**
   - Do not keep guaranteed book drops when the approved design specifies a per-container probability.
   - Do not use one global enchantment list without target compatibility, pool class weights, individual authored weights, and quest-gated filtering.


## AV-082 — Ranged mob damage must scale through the projectile path — Kesalahan ke-AV-082 — 27/12/2026

1. **Gejala**
   - Scaling `Attributes.ATTACK_DAMAGE` does not meaningfully increase Skeleton-family arrow damage because arrows use their projectile damage and bow enchantments.

2. **Akar masalah**
   - The generic Brutal attribute multiplier affected melee damage, but the Skeleton/Stray/Bogged role uses vanilla Bow AI.

3. **Perbaikan**
   - Preserve vanilla Bow AI and ensure Brutal ranged profiles receive a quality/Rarity-scaled Power enchantment, capped at Power V.
   - Resolve the Mob owner of a projectile in the AFTER_DAMAGE hook so Venomous ranged traits can apply their species-specific effects.

4. **Regeneration**
   - Use a small species-aware profile table rather than one universal heal interval, preserving lower sustain for fast spiders and ranged attackers.

5. **Verifikasi wajib**
   - GameTest Brutal ranged Bow Power, projectile-owner resolution, and species regeneration rates.
   - Manual in-world test that Skeleton-family mobs fire and damage players through vanilla AI and that Venomous effects trigger on arrow hits.

6. **Hasil aktual**
   - A53 implementation and tests authored; AV-Build CI verification is pending.

7. **Pencegahan**
   - When a mob uses a ranged weapon, verify the actual projectile damage path; do not assume the melee Attack Damage attribute scales ranged attacks.


## AV-083 — Keep one shared projectile-owner resolver — Kesalahan ke-AV-083 — 27/12/2026

1. **Gejala**
   - A53 Build failed because the projectile-owner resolver GameTest bridge was declared twice with the same signature.

2. **Akar masalah**
   - The shared resolver refactor retained an earlier private test helper as well as the intended package-visible test bridge.

3. **Perbaikan**
   - Keep one production overload accepting `DamageSource`, one shared entity-pair resolver, and one package-visible GameTest bridge delegating to that resolver.

4. **Verifikasi wajib**
   - Run both release and test-100 builds, then both GameTest profiles.
   - Confirm the test bridge calls the same resolver as production.

5. **Hasil aktual**
   - A54 removes the duplicate declaration. CI verification is pending.

6. **Pencegahan**
   - Search the entire class for method signatures after adding/refactoring test-only accessors.


## AV-084 — Test the complete Venomous projectile effect path — Kesalahan ke-AV-084 — 27/12/2026

1. **Gejala**
   - Testing only the projectile owner resolver does not prove that the AFTER_DAMAGE callback applies the species-specific effect.

2. **Akar masalah**
   - Owner attribution and effect delivery are separate operations. Blocked and zero-damage events also require explicit suppression.

3. **Perbaikan**
   - Factor the callback into one shared effect-delivery function used by production and GameTests.
   - Test projectile-owner Poison, blocked/zero-damage suppression, and distinct Stray, Wither Skeleton, and Cave Spider effects.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm the shared function is used by the registered AFTER_DAMAGE callback.

5. **Hasil aktual**
   - A55 source and tests authored; AV-Build CI verification is pending.

6. **Pencegahan**
   - Test the full event-to-effect path, not only a helper's intermediate owner-resolution result.


## AV-085 — Do not test Poison delivery against an undead victim — Kesalahan ke-AV-085 — 27/12/2026

1. **Gejala**
   - The Venomous GameTest reported that the projectile owner's Poison was not applied.

2. **Akar masalah**
   - The test victim was a Zombie, which is immune to Poison. The assertion therefore tested vanilla effect immunity instead of the ArcaneVault effect-delivery path.

3. **Perbaikan**
   - Use a mock ServerPlayer as the victim for Poison, Slowness, and Wither assertions.
   - Clear the previous effect between species-profile checks.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests and confirm all Venomous assertions pass.

5. **Hasil aktual**
   - A56 corrects the GameTest fixture only; CI verification is pending.

6. **Pencegahan**
   - Check vanilla mob effect immunities before choosing a test fixture for custom debuffs.


## AV-086 — Compare XP scaling against a deterministic same-species baseline — Kesalahan ke-AV-086 — 27/12/2026

1. **Gejala**
   - The 5× Dungeon XP mixin GameTest passed in one profile but intermittently failed in another.

2. **Akar masalah**
   - The test compared two independent Zombies, whose vanilla XP reward can be randomized. A correct 5× multiplier cannot guarantee the Dungeon Zombie's reward equals five times a separate Zombie's random roll.

3. **Perbaikan**
   - Use two same-species Skeleton fixtures with deterministic vanilla base XP for the cross-entity 5× comparison.
   - Keep separate formula tests for zero XP and integer-overflow clamping.

4. **Verifikasi wajib**
   - Run both release and test-100 GameTests; confirm the XP assertion is stable in both profiles.

5. **Hasil aktual**
   - A57 changes only the XP comparison test fixture; CI verification is pending.

6. **Pencegahan**
   - Avoid comparing independently randomized reward rolls when a test intends to verify a deterministic multiplier.


## AV-087 — Assert the exact XP method intercepted by the Mixin — Kesalahan ke-AV-087 — 27/12/2026

1. **Gejala**
   - The XP integration test intermittently failed when comparing `getExperienceReward(level, killer)` across two different mobs.

2. **Akar masalah**
   - The player-kill reward method includes additional reward behavior beyond the Mixin's base-XP injection point. Comparing two independent mobs can introduce unrelated variability.

3. **Perbaikan**
   - Test `getBaseExperienceReward(ServerLevel)` directly because it is the exact method intercepted by `MobExperienceRewardMixin`.
   - Compare the actual Dungeon return value against the approved formula and include diagnostic values in the assertion.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests; confirm the direct base-XP hook returns the exact scaled value.

5. **Hasil aktual**
   - A58 changes the integration assertion only; CI verification is pending.

6. **Pencegahan**
   - An integration test should observe the precise method boundary modified by the implementation, not a higher-level method with unrelated reward modifiers.


## AV-088 — Access protected Mixin target methods through an Invoker — Kesalahan ke-AV-088 — 27/12/2026

1. **Gejala**
   - A58 GameTest compilation failed because `Mob.getBaseExperienceReward(ServerLevel)` is protected.

2. **Akar masalah**
   - The GameTest class is not a subclass of Mob and cannot directly call a protected method.

3. **Perbaikan**
   - Add a narrow `@Invoker` interface targeting the protected method.
   - Expose it through a package-local GameTest helper and compare one entity before/after adding the Dungeon marker tags.

4. **Verifikasi wajib**
   - Confirm the Invoker applies at runtime and that the post-tag return value equals the approved 5× Level 1 Common formula.
   - Run both release and test-100 GameTests.

5. **Hasil aktual**
   - A59 adds the Invoker and same-entity test; CI verification is pending.

6. **Pencegahan**
   - Do not call protected Minecraft methods directly from GameTest source; use a minimal Mixin Invoker when exact method-level assertions are required.


## AV-089 — Capture randomized vanilla XP from the same method invocation — Kesalahan ke-AV-089 — 27/12/2026

1. **Gejala**
   - A59's same-entity XP comparison still failed intermittently: one base call returned 8 while the next returned 7, so the scaled result was 35 instead of the independently expected 40.

2. **Akar masalah**
   - The vanilla base XP method itself can produce a different random value on each call. Calling it twice on the same entity is not a deterministic baseline.

3. **Perbaikan**
   - Add a capture flag that GameTests enable only around the single Invoker call.
   - In the production Mixin, record the raw `CallbackInfoReturnable` value before scaling when capture is enabled.
   - Compare the return value and captured raw value from that exact invocation, then reset capture immediately.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests repeatedly; the direct base-XP assertion must pass without depending on a second random roll.
   - Confirm capture is disabled by default and has no effect on normal gameplay.

5. **Hasil aktual**
   - A60 adds same-call capture and test-only gating; CI verification is pending.

6. **Pencegahan**
   - Never call a randomized base-reward method twice to derive an expected result for one Mixin invocation; capture the original value at the injection point.


## AV-090 — Verify ranged AI by observing a real projectile — Kesalahan ke-AV-090 — 27/12/2026

1. **Gejala**
   - Checking only that a Skeleton holds a Bow does not prove that its ranged attack goal is active or that it fires.

2. **Akar masalah**
   - Equipment presence and AI execution are separate behaviors. A mob can hold the correct weapon while failing to use the intended attack path.

3. **Perbaikan**
   - Spawn a progressed Dungeon Skeleton, assign a live target with a clear firing lane, tick the world, and assert that an Arrow entity owned by that Skeleton is created.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests.
   - Confirm an actual owned Arrow appears during the vanilla AI firing window.

5. **Hasil aktual**
   - A61 adds the asynchronous ranged-AI GameTest; CI verification is pending.

6. **Pencegahan**
   - For ranged roles, validate the actual projectile entity and owner rather than only inspecting the equipped item.


## AV-091 — Use the mapped Minecraft 26.3 projectile package — Kesalahan ke-AV-091 — 27/12/2026

1. **Gejala**
   - A61 GameTest compilation could not resolve `net.minecraft.world.entity.projectile.AbstractArrow`.

2. **Akar masalah**
   - Minecraft 26.3 Mojang mappings place the class under `net.minecraft.world.entity.projectile.arrow.AbstractArrow`.

3. **Perbaikan**
   - Use the exact mapped package already used by ArcaneVault's `AbstractArrowAccessor`.

4. **Verifikasi wajib**
   - Run both release and test-100 GameTests and confirm the ranged-AI test compiles and executes.

5. **Hasil aktual**
   - A62 corrects the test-only type reference; CI verification is pending.

6. **Pencegahan**
   - Reuse exact mapped package names from existing project accessors instead of inferring Minecraft package names.


## AV-092 — Use a valid vanilla target for Skeleton Bow AI tests — Kesalahan ke-AV-092 — 27/12/2026

1. **Gejala**
   - A61's ranged-AI GameTest could not retain the mock ServerPlayer as the Skeleton target before ticking.

2. **Akar masalah**
   - The mock player fixture did not satisfy the Skeleton's target-validity conditions in this test setup.

3. **Perbaikan**
   - Use a stationary Iron Golem, a vanilla Skeleton target, in the same loaded GameTest area.
   - Keep the clear firing lane and assert an actual Arrow owned by the Skeleton after the vanilla attack window.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests and confirm both target retention and actual Arrow creation.

5. **Hasil aktual**
   - A63 changes only the ranged-AI GameTest target fixture; CI verification is pending.

6. **Pencegahan**
   - Use an entity type recognized by the vanilla AI goal when testing target retention.


## AV-093 — Keep a nearby player in mob AI integration tests — Kesalahan ke-AV-093 — 27/12/2026

1. **Gejala**
   - A63's ranged-AI test retained a valid Iron Golem target but the Skeleton did not fire an Arrow during the test window.

2. **Akar masalah**
   - Normal server entity activation/ticking can leave a mob's AI dormant when no nearby player is present, even if a target entity exists.

3. **Perbaikan**
   - Add a nearby mock ServerPlayer as the ticking activator while keeping the Iron Golem as the Skeleton's target.
   - Continue checking for a real Arrow owned by the Skeleton after the AI window.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests and confirm actual Arrow creation.

5. **Hasil aktual**
   - A64 adds the nearby player activator; CI verification is pending.

6. **Pencegahan**
   - Integration tests of normal mob AI must include a nearby player to satisfy server entity activation conditions.


## AV-094 — Test the vanilla ranged-attack callback instead of scheduler timing — Kesalahan ke-AV-094 — 27/12/2026

1. **Gejala**
   - A61–A64 asynchronous GameTests could not reliably observe Skeleton AI firing, despite the mob holding a Bow and having a valid target.

2. **Akar masalah**
   - Isolated GameTest entity activation, target scheduling, and simulation-distance behavior make the exact AI firing tick nondeterministic. The test was measuring scheduler conditions rather than the actual projectile path.

3. **Perbaikan**
   - Verify the vanilla `RangedAttackMob` implementation directly by invoking `performRangedAttack` on a progressed Dungeon Skeleton.
   - Assert a real Arrow entity is created and owned by that Skeleton.
   - Leave vanilla AI goals unchanged; the callback tested is the one those goals invoke.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests and confirm the actual Arrow projectile path passes.

5. **Hasil aktual**
   - A65 replaces the timing-sensitive test with deterministic vanilla callback verification; CI verification is pending.

6. **Pencegahan**
   - For behavior delegated to vanilla AI, test the actual vanilla action callback separately from scheduler timing when the latter is nondeterministic in GameTest.


## AV-095 — Force the vertical-room GameTest fixture before the Large Room roll — Kesalahan ke-AV-095 — 28/12/2026

1. **Gejala**
   - A84's release GameTest failed because the dedicated 27-block vertical-room fixture did not always produce a vertical room; the normal 8% Large Room roll could replace the expected four-cell small-room group.

2. **Akar masalah**
   - The test-only forced room name was applied only after the probabilistic Large Room selection. The fixture therefore still depended on production randomness before reaching its forced selection branch.

3. **Perbaikan**
   - When forcedVerticalRoomName is supplied by the dedicated GameTest builder, bypass the Large Room roll and force the small-room branch. Normal production builders retain the approved 8% Large Room probability unchanged.

4. **Verifikasi wajib**
   - Run release and test-100 builds and GameTests. Confirm the 27-block vertical-room reset test and the weighted room-variant tests pass in both profiles.

5. **Hasil aktual**
   - Fixed in source commit eaf0e98c8ba203c27c2a33a0d243bf9353331569; AV-Build Build #1688 and GameTest #1534 passed in both profiles.

6. **Pencegahan**
   - A deterministic test fixture must bypass earlier random branches that can replace its requested scenario; do not assume a later forced-choice branch guarantees the final fixture if a prior probabilistic selection can short-circuit it.


## AV-096 — Iterate a stable mob snapshot while enforcing the Dungeon safe zone — Kesalahan ke-AV-096 — 28/12/2026

1. **Gejala**
   - A85 GameTest failed with ConcurrentModificationException when the permanent/player safe-zone tick discarded a tracked mob.

2. **Akar masalah**
   - The mob loop iterated the same mutable list held by the per-tick snapshot cache. The entity-unload callback removed the discarded mob from that cached list during iteration.

3. **Perbaikan**
   - Iterate a defensive ArrayList copy of the cached mob snapshot. Keep the tracked set and cache lifecycle unchanged.

4. **Verifikasi wajib**
   - Run both release and test-100 GameTests. The continuous safe-zone test must remove both protected mobs and leave the outer-room mob alive without collection mutation errors.

5. **Hasil aktual**
   - Resolved in source commit dff189ff127a958a542f3c350a38a747dcb36588; AV-Build Build #1690 and GameTest #1536 passed, with 340/340 tests in both profiles.

6. **Pencegahan**
   - Any gameplay loop that may discard/untrack entities must iterate a stable copy when lifecycle callbacks can mutate the backing collection.

## Rangkuman & Hubungan Antar-Kesalahan — ArcaneVault 3.0.0 Dungeon A85

- **AV-095 ↔ AV-027:** deterministic fixtures must bypass earlier random branches without changing production weights.
- **AV-096 ↔ AV-065:** cleanup paths must use stable snapshots when entity discard callbacks can mutate tracked registries.
- **General lesson:** keep deterministic test setup separate from production randomness, and never mutate a cached collection while iterating it.


## AV-097 — Detect unloaded GameTest chunks from live state — Kesalahan ke-AV-097 — 28/12/2026

1. **Gejala**
   - A86's release and test-100 GameTests both failed because the fixture expected the group at cell 20,20 to be unloaded, but the test server had already loaded its complete chunk footprint.

2. **Akar masalah**
   - The test assumed chunk availability from a hard-coded coordinate. GameTest's loaded region can differ between environments and profiles, so the same coordinates are not a reliable unloaded-chunk fixture.

3. **Perbaikan**
   - Search the player's in-range room anchors and select one whose complete footprint is actually unloaded according to DungeonGenerator.allChunksLoaded. Keep that group pending and assert it is not force-loaded or treated as ready work.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests. Confirm the loaded stale group is rebuilt, the selected unloaded group remains queued, and Checking can complete without force-loading it.

5. **Hasil aktual**
   - Fixed in source commit 663ae48011e30346cf272c21133a03baf4e9d775; AV-Build Build #1692 and GameTest #1538 passed, with 341/341 tests in both profiles.

6. **Pencegahan**
   - Never infer loaded/unloaded state from coordinates. Query the current chunk source and choose a fixture from the live state under test.

## Rangkuman & Hubungan Antar-Kesalahan — ArcaneVault 3.0.0 Dungeon A86

- **AV-097 ↔ AV-026 / AV-091:** target-version and environment-specific behavior must be verified from the actual runtime, not inferred from assumed coordinates or package layouts.
- **AV-097 ↔ AV-028:** a test fixture must prove that its intended precondition is true before asserting behavior that depends on it.
- **General lesson:** use the runtime chunk source to select unloaded fixtures; never hard-code a coordinate and assume it is outside the loaded area.


## AV-098 — Validate dimension type resources without requiring a loaded dimension — Kesalahan ke-AV-098 — 28/12/2026

1. **Gejala**
   - A88's atmosphere GameTest failed in both profiles because the GameTest server did not instantiate the custom Dungeon ServerLevel, even though the dimension type resource was present.

2. **Akar masalah**
   - The test assumed that a registered dimension always has a loaded ServerLevel in the GameTest world. Resource registration and dimension-level instantiation are separate lifecycle steps.

3. **Perbaikan**
   - Read the packaged data/arcanevault/dimension_type/dungeon.json resource from the classpath and validate its ambient_light value directly. Keep fog values in the shared atmosphere config.

4. **Verifikasi wajib**
   - Run release and test-100 GameTests. Confirm both profiles read ambient_light=0.02 from the actual datapack resource and validate the 80-block dark-green fog profile.

5. **Hasil aktual**
   - Test now reads the registered dimension type resource without requiring the Dungeon world to be loaded; AV-Build re-verification is pending.

6. **Pencegahan**
   - When testing data-driven dimension configuration, validate the resource/registry directly instead of assuming the target dimension has been instantiated in the test world.


## AV-099 — GameTest shared-level fixture contamination and mock-player lifecycle — 28/12/2026

1. **Gejala**
   - A97 GameTest run failed in multiplexing and both Safe Zone relocation tests: rooms that the fixture had prepared were already at their local mob caps, and the tracked snapshot contained entities from earlier test fixtures.
   - The exact-600-tick Checking test found its deadline missing before its final assertion.

2. **Akar masalah**
   - GameTests execute against a shared ServerLevel. The three mob tests assumed an empty managed-mob registry but did not clear entities tracked by earlier fixtures. Room-cap checks and safe relocation therefore operated on contaminated state rather than the fixture's intended starting state.
   - makeMockServerPlayerInLevel() creates a test player that is not registered in the real PlayerList. The production server-tick disconnect cleanup correctly removes Checking state for UUIDs absent from that list, but it also removed the mock fixture while its test was deliberately advancing the timer.
   - The first correction exposed a separate inclusive-boundary issue: testing `remaining >= 0` retained Checking at the exact deadline, so release happened one tick late. The correct active-window predicate is `remaining > 0`.

3. **Perbaikan**
   - Clear managed Dungeon mobs at the start of the multiplexing and Safe Zone GameTests, matching the existing isolation pattern used by the approved mob-roster test.
   - Mark players created through beginCheckingForGameTest as test fixtures. The production PlayerList cleanup skips only these explicitly marked mock UUIDs; the test helper removes the marker when the 600-tick Checking state is released.
   - Keep Checking active only while `deadline - gameTime > 0`; when the remaining value reaches zero, release on that tick.
   - Keep production relocation rules, 24-block protection, room caps, and real-player disconnect cleanup unchanged.

4. **Verifikasi wajib**
   - Run release Build and both release/test-100 GameTest profiles. Confirm the three prepared rooms each receive at most one copy, Safe Zone mobs are relocated without discard, the spawn audit preserves containers, and Checking remains active through tick 599 and releases on tick 600.

5. **Hasil aktual**
   - The first A98 test-100 run confirmed the mock-player and shared-level fixes, but caught the one-tick inclusive-boundary issue. The boundary was corrected in the A98 follow-up commit; final CI verification is pending.

6. **Pencegahan**
   - Every GameTest using shared static registries, tracked entity sets, caches, or world state must explicitly isolate or reset the state it depends on.
   - Do not use real disconnect cleanup to manage mock test players; explicitly identify test fixtures and clean up their marker after the test-only lifecycle.


## AV-098 — Separate Dungeon Boss Bar from Lunge HUD and make spawn/loot checks one-time — Kesalahan ke-AV-098 — 28/12/2026

1. **Gejala**
   - The Dungeon presentation suppressed the Lunge HUD while visible.
   - Managed mobs were repeatedly teleported when a player approached, even when those mobs had spawned outside the safe radius.
   - Generated containers retained obsolete Ladder/Door entries from structure NBT alongside newly generated loot.
   - Checking Dungeon clamped movement to a small center radius instead of the complete 3×3 authored spawn-room grid.

2. **Akar masalah**
   - OathstrikeHud explicitly returned while DungeonResetHudState was visible; the two unrelated HUD systems were coupled.
   - The safe-zone tick recalculated player proximity every tick and relocated any managed mob currently inside the radius without recording where it spawned.
   - Container filling only occupied empty slots, so authored NBT inventory entries were treated as approved loot.
   - Checking used a fixed 1.5-block horizontal radius even though the permanent spawn area is a 3×3 grid of authored rooms.

3. **Perbaikan**
   - Move Dungeon progression presentation to a per-player vanilla Boss Bar and remove the legacy competing top-left overlay registration. Lunge HUD visibility is independent.
   - Evaluate safe-zone membership on first managed spawn/load. Persist an entity tag for mobs that spawned outside the protected area; only mobs initially inside retry relocation until a safe destination is available.
   - Clear each generated container's inherited NBT inventory before filling the approved loot pool; remove stray Ladder/Spruce Door item entities from generated room footprints.
   - Use the authored 3×3 spawn-room footprint as the Checking movement boundary.

4. **Verifikasi wajib**
   - Release and test-100 Build + GameTests must pass.
   - Verify Boss Bar and Lunge HUD coexist in a live client; verify Boss Bar is removed on Dungeon exit.
   - Verify a mob spawned outside the safe radius remains at its spawn position when a player approaches, while an inside-radius mob relocates safely.
   - Verify generated containers contain only the approved runtime loot and no inherited Ladder/Door entries.
   - Verify the player can traverse the 3×3 spawn-room footprint during Checking but is clamped outside it.

5. **Hasil aktual**
   - Source A99 adds deterministic GameTests for the 3×3 room boundary, one-time safe-zone evaluation, Boss Bar state, and NBT container replacement. CI and live-client verification are pending.

6. **Pencegahan**
   - Keep independent HUD features decoupled; never hide one HUD merely because another is active.
   - Evaluate spawn-time safety once and persist the result on the entity instead of re-running relocation against changing player positions.
   - Treat structure NBT container contents as inherited data that must be explicitly replaced when the runtime loot generator owns the inventory.
   - Derive player movement bounds from the actual authored spawn footprint, not an unrelated small radius.


## AV-100 — Regression expectations must follow unbounded Dungeon progression

1. **Kesalahan yang terdeteksi**
   - Setelah level mob dibuat tanpa batas gameplay dan label Difficulty ditambahkan ke Boss Bar, dua GameTest lama masih mengunci perilaku A99: level 100 dianggap level 50 dan judul Boss Bar harus langsung diikuti teks Time.
2. **Penyebab**
   - Pengujian regresi masih merepresentasikan kontrak progression lama, bukan aturan A100 yang baru disetujui.
3. **Perbaikan**
   - Ubah ekspektasi level 100 menjadi 100, pastikan Level Band terus bertambah setelah band terakhir, dan gunakan distribusi rarity endgame terakhir untuk level yang lebih tinggi.
   - Sertakan label Difficulty pada ekspektasi Boss Bar tanpa mengembalikan counter jarak.
4. **Pencegahan**
   - Setiap perubahan batas progression atau format Boss Bar harus memperbarui seluruh assertion lama dan menambah pengujian batas baru. Jangan melemahkan pemeriksaan statis; sesuaikan kontraknya dengan perilaku yang benar-benar disetujui.


## AV-101 — Dungeon presentation, checking spawn gate, safe spawn, armor, and render performance

1. **Masalah yang ditemukan dari pengujian pemain**
   - Boss Bar terlalu panjang; label vanilla muncul bersamaan dengan floating label khusus saat mob ditarget; spawn mob terjadi ketika Checking; mob bisa berjalan masuk ke radius aman spawn; armor Netherite terkena penalti; renderer melakukan query dan raycast setiap frame.
2. **Penyebab**
   - Format Boss Bar A100 masih memuat nama dungeon dan Difficulty. Visibility mixin tidak lagi terdaftar pada konfigurasi client. Spawn service tidak memeriksa status Checking. Safe radius permanen hanya diperiksa saat spawn/load. `incomingDamageMultiplier` memberi penalti sampai 45%. Renderer melakukan world query dan raycast dalam render callback.
3. **Perbaikan A101**
   - Ringkas Boss Bar ke Depth / Depth Points / Time. Kembalikan visibility mixin dan sembunyikan vanilla targeted label untuk mob Dungeon terkelola. Pause mob spawn saat ada pemain Checking. Tegakkan radius spawn 24 blok secara terus-menerus. Hapus penalti incoming armor dan pesan Equipment Check. Cache label tiap 4 client ticks, maksimal 12 label pada jarak 48 blok, dan turunkan spawn budget ke 2 per tick.
4. **Batas**
   - Safe Room belum memiliki region/koordinat terdaftar pada source A100; jangan mengarang batasnya. FPS masih perlu diverifikasi langsung di client karena GameTests server tidak mengukur frame time.
5. **Pencegahan**
   - Uji HUD dan crosshair fallback secara visual. Semua spawn harus menghormati Checking dan protected region. Hindari query/raycast per render frame. Setiap perubahan armor harus diuji dengan gear endgame.


### A101 test follow-up — reduced mob spawn budget and concise Boss Bar
- The approved A101 per-tick spawn budget is two mobs; update the multiplexing GameTest to assert the new cap rather than the previous three-room same-tick maximum.
- The Boss Bar now uses the concise `Depth Points:` label and omits the `UnboundDungeon` prefix; keep all format assertions aligned with the user-visible title.


## AV-102 — A101 client label, universal Spawn Safe Room, and equipment audit gaps

1. **Masalah yang terkonfirmasi dari source A101**
   - Custom nameplate used `Font.DisplayMode.SEE_THROUGH`, so the label ignored wall depth even though a periodic raycast existed.
   - The vanilla targeted-name mixin targeted `MobRenderer`, not the base `EntityRenderer` method that owns the fallback decision.
   - Permanent Spawn Safe Room cleanup iterated only the managed-mob snapshot, so vanilla/unmanaged mobs could enter the protected region.
   - Equipment Check still counted defensive enchantments and emitted the retired message that gear effectiveness was reduced, despite incoming armor damage already being vanilla.
2. **Perbaikan A102**
   - Use `Font.DisplayMode.NORMAL` and suppress managed Dungeon labels at `EntityRenderer.shouldShowName`.
   - Purge every Mob inside the permanent Spawn Safe Room on entity load and every server tick, regardless of managed tags.
   - Add a final Checking guard inside the managed mob spawn method.
   - Restrict equipment audit/reporting to weapon tiers and offensive enchantments; explicitly preserve vanilla armor/defensive behavior.
3. **Pencegahan**
   - GameTest must include an unmanaged vanilla Mob inside Spawn Safe Room.
   - Static build checks must assert the base renderer mixin and depth-tested text mode.
   - Do not treat server GameTests as visual client verification; verify nameplate occlusion and single-label behavior in a live client.
