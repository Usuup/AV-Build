# ArcaneVault v2.7.0 Stable — Stage 2 Final

**Release status:** Stage 2 stable candidate verified by the public build mirror.  
**Stable code source SHA:** `2bc21ce47c023628b741f8fea772b8ab5ad44bb9`  
**AV-Build validation snapshot:** `7ebcc34d0e96e0eac2cdaa439421bc668041613e`  
**Target:** Minecraft 26.3 · Fabric Loader 0.20.1 · Fabric API 0.167.0+26.3 · Java 25.

## Final Parry counter behavior

On a successful player Hold Parry, the living attacker receives:

- **Blindness:** 30 ticks (1.5 seconds).
- **Parry Vulnerable:** 30 ticks (1.5 seconds).
- **Incoming damage multiplier:** 1.5× while the vulnerability window is active.

The vulnerability is applied in the existing `LivingEntityOathstrikeMixin` damage path, after the existing fall mitigation and Strike Critical calculations. It scales positive damage received by the vulnerable target; it does not modify the player's outgoing damage.

The counter buff is player-Hold-Parry-only. Boss/non-player parry resolution does not grant Blindness or Parry Vulnerable to its attacker.

### Preserved constraints

- No Slowness is applied by Parry.
- No `MOVEMENT_SPEED` attribute modifier is added.
- Existing knockback, projectile deflection, Parry cooldown and attribution behavior remain intact.
- Stage 1 stable `v2.6.0` and Stage 2 quest requirements/UUID identity are unchanged.
- No Stage 3 boss entity or encounter logic is included in this release.

## Regression coverage

`OathstrikeGameTests` verifies the exact 30-tick Blindness duration, the active 1.5× damage calculation, absence of Slowness and movement-speed modification, and that non-player parry resolution does not receive the player-only counter buff.

## Automated verification

- **Build #595:** SUCCESS — [run 50189478700](https://github.com/Usuup/AV-Build/actions/runs/50189478700).
- **GameTest #441:** SUCCESS — **122/122 required tests passed**, [run 50189478743](https://github.com/Usuup/AV-Build/actions/runs/50189478743).
- **Artifact:** `AV-test-Oathbound-Stage2-Combat-Revision`, 309,187 bytes.
- **Artifact SHA-256 digest:** `acd9d700d95550e503851b086a68f0c207b3180787f57eff8d967f12768c8927`.
- The Build workflow completed release-profile resource validation, compilation, JAR content/profile inspection and artifact upload.

## Verification boundary

This is automated CI verification of the exact source snapshot above. Manual in-game visual, survival and multiplayer playtesting remains a separate check. The stable release marker is intended to point at the verified code source SHA, not at a later documentation-only commit.
