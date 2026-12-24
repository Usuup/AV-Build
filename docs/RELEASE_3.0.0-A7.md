# ArcaneVault 3.0.0-A7 — Stable Baseline

**Status: OWNER-APPROVED BASELINE.** This record freezes the ArcaneVault development branch before the ground-item clump and Hoardhold additions. The stable release branch `stable/2.9.0` remains untouched.

## Baseline scope

- Five tool-utility Talents: **Harvester**, **Smart Mine Selector (SMS)**, **Timber**, **Veinminer**, and **Broadwork**.
- Their gameplay behavior and progression requirements are carried forward unchanged from the preceding verified source snapshot.
- Every Talent Tree node uses the compact hover tooltip: title, `[Left Shift] Deskripsi lengkap`, and `[Left Ctrl] Persyaratan & progres`.
- Holding Left Shift or Left Ctrl displays the corresponding content in the scrollable information panel anchored to the **lower-right corner** of the inner Advancement canvas.
- The panel uses a fixed normal viewport of 168 × 96 GUI pixels, wraps content to its viewport, clips overflow, and supports mouse-wheel scrolling.
- No new weapons or armor are part of this baseline.

## Baseline source snapshot

- Branch: `develop/3.0.0`
- Pre-version-bump source snapshot: `d2c77518f7a4c549a26d95e8422da2171892d21b`
- Baseline mod version: `3.0.0-A7`
- Minecraft: 26.3
- Java: 25
- Fabric Loader: 0.20.1
- Fabric API: 0.167.0+26.3
- Mappings: Mojang Official

The source snapshot above already contains the five utility Talents and the universal tooltip/panel implementation. This baseline record does not imply that any later ground-item clump or Hoardhold code has been implemented.

## Preservation boundaries

- Do not modify `stable/2.9.0`.
- Keep GitHub Actions workflow files exclusively in `Usuup/AV-Build`.
- Keep `CustomAnvilTransaction.java` exclusively in the private ArcaneVault source repository.
- Do not modify `oathkeeper_arena.nbt` or the Soul Lantern Wall layout.

## A7 candidate additions after the frozen baseline snapshot

The snapshot above records the approved five-Talent/UI baseline before the new work. The current `3.0.0-A7` candidate extends it with persistent ground-item clumps and the seven-level Hoardhold Utility node. Their behavior, storage invariants, compatibility behavior, and test coverage are documented in [HOARDHOLD_AND_GROUND_ITEM_CLUMPS.md](HOARDHOLD_AND_GROUND_ITEM_CLUMPS.md).
