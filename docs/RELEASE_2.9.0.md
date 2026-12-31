# ArcaneVault 2.9.0 — Stable Release

**Release date:** 22 December 2026  
**Status:** Stable; owner-approved baseline  
**Minecraft:** Java Edition 26.3  
**Java toolchain:** 25  
**Fabric Loader:** 0.20.1  
**Fabric API:** 0.167.0+26.3  
**Gradle project version:** 2.9.0

## Release declaration

ArcaneVault 2.9.0 is the stable baseline for the project. The next major development line is 3.0.0. Feature work for 3.0.0 must proceed separately and must not silently rewrite this stable snapshot.

## Included scope

- Completed Oathbound Gen 1 progression and Oathstrike I–V.
- Glowcap I and Echolocator I, following the approved vanilla-style enchantment direction.
- Bastion I–V with the approved percentages:
  - Level I: 25%
  - Level II: 30%
  - Level III: 45%
  - Level IV: 55%
  - Level V: 75%
- Magnetism Talent and its associated crafting/progression content.
  - Components: Crimson Crystal and Azure Crystal.
  - Crafted item: Magnet.
- Existing Oathbound, Sanctuary, arena, and world data remain part of the carried-forward baseline.

## Protected boundaries

- `Usuup/ArcaneVault` is the private source of truth.
- `Usuup/AV-Build` is the public build/test mirror, not the development source.
- Workflow files remain exclusive to AV-Build.
- `CustomAnvilTransaction.java` remains source-only and must not be mirrored.
- Do not alter `oathkeeper_arena.nbt` or the established Soul Lantern wall layout.
- Preserve existing gameplay behavior unless a separately approved 3.0.0 task explicitly changes it.

## Automated verification record

- AV-Build mirror commit: `bae8268195af6fa6271b595b6d45e168af7e318f`.
- Build workflow **#980: SUCCESS**.
- Fabric GameTest workflow **#826: SUCCESS**.

The above is the recorded automated verification status for the 2.9.0 stable baseline. A successful build and GameTest run do not by themselves prove manual client startup, dedicated-server soak behavior, or live multiplayer behavior; those remain separate verification claims and should only be marked complete when directly tested.

## Future development

The next major release target is **ArcaneVault 3.0.0**. Create or use a separate development branch from this stable baseline. Keep the 2.9.0 release branch unchanged except for an explicitly approved critical hotfix.
