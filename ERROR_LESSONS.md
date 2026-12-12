# ArcaneVault — Error Lessons

## ArcaneVault 2.0.0 — Wellspring Advancement mouse input did not activate — 12 December 2026

### 1. Symptom
Direct right-click on Wellspring Advancement nodes did not unlock them in Minecraft 26.3. The user reported that both mouse buttons appeared unresponsive and no visible error was produced.

### 2. Scope
Client input injection, vanilla Advancement widget hit-testing, optional Paginated Advancements helper classloading, and Talent background texture identifier.

### 3. Verified target API
Minecraft 26.3 exposes `AdvancementsScreen.mouseClicked(MouseButtonEvent event, boolean doubleClick): boolean` and `AdvancementsScreen.mouseReleased(MouseButtonEvent event): boolean`. The older `mouseClicked(double, double, int)` descriptor is not the target for this version.

### 4. Root-cause status
The previous implementation used the modern event record but relied on an unpinned method selector and a cached hover result. The user's report alone does not prove which runtime stage failed, so the precise runtime root cause remains unresolved pending an in-game retest.

### 5. Correction
Pin the exact 26.3 mouseClicked descriptor; log callback entry, Wellspring widget hits, and payload sends; use vanilla AdvancementTab.tick with the Advancement screen's own page origin; consume only right-clicks on Wellspring; move the compatibility helper out of the Mixin package; replace the old texture identifier.

### 6. Verification status
Source/API review completed. Build, GameTest, client startup, real mouse input, Paginated Advancements runtime, and visual texture loading are pending.

### 7. Prevention
For GUI Mixins, verify exact target descriptors/fields for the target Minecraft version, test both left/right routing, distinguish callback entry from widget hit and payload delivery, and keep non-Mixin helpers outside Mixin packages.

## Summary & cross-incident lessons
- Verify exact mapped input descriptors against the target Minecraft release.
- Build and GameTests do not prove client mouse callbacks or texture rendering.
- Keep runtime root cause unresolved until a reproducible test isolates it.
