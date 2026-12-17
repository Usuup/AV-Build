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
| AV-009 | Validator masih mewajibkan max_level 10 | Fixed; Build #442 resource validation passed | Validator harus mengikuti keputusan cap terbaru dan memeriksa node yang harus absen. |
| AV-010 | Required-entry list masih meminta oathstrike_10.json | Fixed; Build #444/#445 passed | Audit seluruh daftar file yang wajib dan dilarang setelah menghapus resource. |
| AV-011 | Package Zombie dan EntityTypes berubah pada Minecraft 26.3 | Fixed; GameTest #293 (70/70) | Gunakan Mojang mappings untuk versi target, jangan menyalin package lama. |
| AV-012 | Client mixin membatalkan serangan vanilla pada jarak dekat | Fixed; Build #448, GameTest #294 (70/70) | Periksa kondisi penolakan di client sebelum mengintersep input; tetap validasi ulang di server. |
| AV-013 | Targeted Lunge terlalu jauh/tanpa block LOS dan fall damage penuh | Resolved in 2.5.0; Build #461 and GameTest #307 passed (81/81) | Pisahkan target acquisition dari gap-closer range, lakukan block raycast server-side, dan batasi mitigasi jatuh pada landing/window tertentu. |

- **Pelajaran umum:** klasifikasikan kegagalan berdasarkan tahap pertama yang gagal. Error Java compiler, resource validation, artifact verification, dan perilaku runtime adalah kategori berbeda.
- **Pencegahan lintas insiden:** baca pesan error lengkap dan file/baris penyebab sebelum memperbaiki. Setelah perubahan source, sinkronkan pointer source dan seluruh SHA guard Build/GameTest secara atomik.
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
