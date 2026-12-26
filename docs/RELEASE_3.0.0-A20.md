# ArcaneVault 3.0.0-A20 — Stable Release Candidate

**Release date:** 26 December 2026  
**Status:** Stable release verified by AV-Build Build and Fabric GameTests  
**Minecraft:** Java Edition 26.3  
**Java toolchain:** 25  
**Fabric Loader:** 0.20.1  
**Fabric API:** 0.167.0+26.3  
**Gradle project version:** 3.0.0-A20  
**Development source branch:** `develop/3.0.0`

## Release declaration

ArcaneVault 3.0.0-A20 is the next stable-release candidate after the owner-approved 2.9.0 baseline. It consolidates the 3.0.0 development milestones through the latest Talent interface and Hoardhold corrections. The stable branch must be created from the exact source snapshot whose synchronized AV-Build Build and Fabric GameTests both pass.

## Included scope

### Utility progression and mining
- Harvester, Smart Mine Selector (SMS), Timber, Veinminer, and Broadwork progression and gameplay.
- Broadwork plane selection, orientation overrides, effective-hardness progress, same-tick plane completion, and tool/durability safeguards.
- Utility Talent requirements and compact requirement/progress tooltips.

### Ground item clumps and Hoardhold
- Ground Item Clumps with component-aware identity, persistent true totals, valid visible stack sizes, and compatibility delegation to the `item_clumps` mod when detected.
- Hoardhold's seven-level progression and personal reserve storage.
- Exact item/component identity preservation, independent drawer UUIDs, conservation-safe refill, reserve-full fallback, and legacy over-capacity data preservation.
- Regression GameTests for clumps, inventory conservation, refill, capacity, serialization, death handling, and UUID isolation.

### Talent interface and unlock flow
- Requirement-aware, server-authoritative unlock actions for Wellspring, Riftvault, Magnetism, Alveus, and Sword Oathstrike mastery.
- Consistent Wellspring Vessel lookup across inventory and off-hand, including the Wellspring I requirement correction.
- Compact Talent node controls, multi-column layout, hover/status feedback, panel transitions, node feedback animation, and unlock confirmation sound.
- Retained server validation and existing unlock payload contracts.

### Sanctuary
- Vanilla structure-set spawn exclusion, vanilla-style locate coordinate suggestions, dynamic template marker resolution, and per-column support generation.
- Sanctuary generation remains governed by the existing vanilla world-generation path.

## Automated verification

**Verified successful on AV-Build main commit** `6bc76464173b2196d4a5e31cb341aaf041f53a40`.

- Build run #1362: `51908504034` — both `release` and `test-100` build jobs passed; release JAR artifact uploaded.
- Fabric GameTests run #1209: `51908504007` — both `release` and `test-100` jobs passed.
- Required GameTests: 270/270 passed in each profile (540 successful test executions total).
- Source commit pinned by AV-Build: `349f814ddd087dd6e2aca9b44dd0b3371b693a2c`.
- Release artifact: `AV-release-ArcaneVault-3.0.0-A20`, artifact ID `17896288610`, SHA-256 `75c16facdd8d73252bc7cdc6d2e8139d114651212b2a8e7dbce47361c5e1500c`.

The automated checks do not claim manual client visual validation, dedicated-server soak testing, multiplayer testing, or compatibility testing.

Build success does not claim manual client visual verification, dedicated-server soak testing, multiplayer testing, or compatibility testing unless those checks are separately performed and recorded.

## Repository and preservation boundaries

- `Usuup/ArcaneVault` is the private source of truth; this release candidate is developed on `develop/3.0.0`.
- `Usuup/AV-Build` is the public build/test mirror.
- Keep `stable/2.9.0` unchanged.
- Keep GitHub Actions workflows exclusively in AV-Build.
- Keep `CustomAnvilTransaction.java` exclusively in the private ArcaneVault source repository.
- Do not modify `oathkeeper_arena.nbt` or the Soul Lantern Wall layout.
- No new weapons or armor are introduced by this release record.
