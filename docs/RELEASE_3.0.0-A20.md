# ArcaneVault 3.0.0-A20 — Stable Release Candidate

**Release date:** 26 December 2026  
**Status:** Release candidate; synchronized AV-Build CI verification required before stable promotion  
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

**Pending.** Record the final AV-Build Build and Fabric GameTest run numbers, exact mirror/source commits, required test totals, and artifact checksum here only after both workflows finish successfully on the final synchronized source snapshot.

Build success does not claim manual client visual verification, dedicated-server soak testing, multiplayer testing, or compatibility testing unless those checks are separately performed and recorded.

## Repository and preservation boundaries

- `Usuup/ArcaneVault` is the private source of truth; this release candidate is developed on `develop/3.0.0`.
- `Usuup/AV-Build` is the public build/test mirror.
- Keep `stable/2.9.0` unchanged.
- Keep GitHub Actions workflows exclusively in AV-Build.
- Keep `CustomAnvilTransaction.java` exclusively in the private ArcaneVault source repository.
- Do not modify `oathkeeper_arena.nbt` or the Soul Lantern Wall layout.
- No new weapons or armor are introduced by this release record.
