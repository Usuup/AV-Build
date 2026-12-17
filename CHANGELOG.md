## 2.7.0 — Oathbound Stage 2: The Five Oaths

### Included
- Add five parallel UUID-bound quests: Defender of the Realm (5 Raid victories), Slayer's Duty (500 hostile melee kills), Shield of the Realm (100 successful blocks with Preservation III Shield offhand and Oathbound Sword mainhand), Guardian of the Village (100 AbstractIllager kills), and A Cure for the Plague (50 successful Zombie Villager cures).
- Award multiplayer Raid progress to eligible players in the Raid's vanilla participant area, idempotently keyed by dimension + Raid ID.
- Credit Illager final blows to Slayer's Duty and Guardian of the Village at most once per death. Illusioner is included through AbstractIllager; Witch and Ravager are excluded from Guardian.
- Capture the Sword UUID when Zombie Villager curing starts and credit the cure only after successful conversion, even if the initiating player logs out.
- Persist quest progress, Raid idempotency keys, and cure contexts in OathboundSavedData with backward-compatible codec defaults.
- Add server-authoritative Sword tooltip sync and five Advancement milestones. No item or XP rewards are added.
- Expose a server-side Stage 3 gate that validates all five counters against the same registered Sword UUID and current ownership. Stage 3 and Stage 4 are not implemented.

### Verification
- **Build #493:** passed on AV-Build (run `49774685931`), release profile, resource validation, packaged-JAR validation and upload passed.
- **GameTest #339:** **117/117 required tests passed** (run `49774685859`).
- **JAR:** `arcane-vault-2.7.0.jar`, 281,332 bytes; SHA-256 `cc5d23d6d2bd541178cac6ff324f784e1e2d99bcf94ee1555ff4f504e872be64`.
- **JAR inspection:** mod ID `arcanevault`, version `2.7.0`, Java 25 / Minecraft 26.3 / Fabric Loader 0.20.1 / Fabric API 0.167.0+26.3, release profile; all Stage 2 quest classes, mixins and five Advancement JSON files are present.
- **Source runtime commit:** `0d932578446290e01d084ecd8e6ea5804f0c3de6`; **mirror runtime commit:** `8f8e5511c174829f3b5f4534b747ed8e1ec1d220`.
- Manual multiplayer verification remains pending; CI does not replace a live two-player server test.



## 2.7.0 — Stage 2 combat update (17 December 2026)
- Remnant now uses Oathstrike V and switches between its sword and backup crossbow through an internal single-hand loadout; offhand remains empty.
- Parry sound event volume increased to 1.45 while retaining the existing sound asset.
- Stage 3 and Stage 4 remain out of scope.


## 2.7.0 — Oathvolley & Remnant final tuning
- Added Oathvolley I–III for crossbows, with server-authoritative Rapid Fire, predictive aiming, Skyfall Volley, Pinning Bolt, cooldown/charge HUD sync, and dedicated keybinds.
- Added directional ZZZ-style Oathstrike attack telegraph, short Glowing/FLASH feedback, and targeted high-pitch chime.
- Tuned The Oathbound Remnant to Oathstrike V + Oathvolley III, 1.5x boss ability scaling, phase-based boss bar, strafing/ranged retreat, melee strafe, and return-to-spawn behavior.
- Kept Stage 3 and Stage 4 out of scope.


## 2.7.0 — Stage 2 combat implementation snapshot (17 December 2026)
- Task 2 source update: Rapid Fire uses 3.15F velocity / 0.25F inaccuracy, predictive aiming, Multishot, Piercing, Flame and Quick Charge handling; Skyfall and Pinning cooldown/trajectory values updated.
- Task 3 source update: target-only forced END_ROD / SOUL_FIRE_FLAME telegraph particles, attacker Glowing and anvil chime.
- Task 4 source update: Mob goal-selector accessor, vanilla goal removal, 34-block player acquisition, 1,000-tick idle return timer, two-layer 120-point territory ring, phase-two death XP reward.
- Task 5 adds regression GameTests for selector removal, Rapid Fire tuning, enchantment timing and uncharged Crossbow behavior.
- Stage 3 and Stage 4 remain untouched. Build and GameTest verification for this snapshot are pending CI.


## 2.7.0 — Stage 2 combat follow-up verification (17 December 2026)
- Source snapshot: `7248af3921f38803b0d41e267d8126de9c7eec48`.
- Added a real three-server-tick ZZZ telegraph queue; each tick sends one forced target-only particle batch.
- Added Sharpness V, HurtBy retaliation tracking with 2× melee/Whirlwind damage, 85% low-health player Lunge in the 7–20 block window, and SavedData persistence for home/aggro/phase/cooldown state.
- Added regression GameTests for telegraph tick progression, SavedData state round-trip, 1,000-tick return threshold, +20 XP levels, Sharpness V and low-health Lunge odds.
- CI verification for this exact source snapshot is pending.

- Compile correction for the new Remnant XP regression fixture: added its missing `ServerPlayer` import; source snapshot advanced to `305f8ec8ceb1ce29391d0defbc22662ed5ee344d`.


### Final follow-up verification
- Upstream source commit: `305f8ec8ceb1ce29391d0defbc22662ed5ee344d`.
- **Build #555:** SUCCESS — [workflow run 50027263958](https://github.com/Usuup/AV-Build/actions/runs/50027263958).
- **GameTest #401:** SUCCESS — **141/141 required tests passed** — [workflow run 50027263967](https://github.com/Usuup/AV-Build/actions/runs/50027263967).
- Artifact `AV-test-Oathbound-Stage2-Five-Oaths`: 310,328 bytes; release resource and packaged-JAR validation passed.
- The earlier #553/#399 and #554/#400 attempts are retained in Actions history; the final verified pair is #555/#401.

- Full Remnant AI persistence now also includes internal Lunge charges, last-use tick and next recharge tick; source snapshot: `2cfe22aa904e3be37a98b76e87ee0477c7b1eb8d`.


### Final persistence completion verification
- Upstream source: `2cfe22aa904e3be37a98b76e87ee0477c7b1eb8d`.
- **Build #557:** SUCCESS — [run 50028213407](https://github.com/Usuup/AV-Build/actions/runs/50028213407).
- **GameTest #403:** SUCCESS — **142/142 required tests passed** — [run 50028213275](https://github.com/Usuup/AV-Build/actions/runs/50028213275).
- Release artifact `AV-test-Oathbound-Stage2-Five-Oaths`: 311,991 bytes; packaged-JAR validation and upload passed.

- HurtBy mob retaliation now forces melee pursuit with the 2× multiplier until the attacker dies; regression coverage added. Upstream source: `929702df848a8d29a687c481bc7f9108983ccc5a`.


### Final HurtBy retaliation verification
- Upstream source: `929702df848a8d29a687c481bc7f9108983ccc5a`.
- **Build #559:** SUCCESS — [run 50029092971](https://github.com/Usuup/AV-Build/actions/runs/50029092971).
- **GameTest #405:** SUCCESS — **143/143 required tests passed** — [run 50029092961](https://github.com/Usuup/AV-Build/actions/runs/50029092961).
- Release artifact `AV-test-Oathbound-Stage2-Five-Oaths`: 312,181 bytes; resource validation, JAR inspection and upload passed.
