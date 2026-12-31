# Alveus & Leyline Design — ArcaneVault 2.0.0

Status: **Stable — user confirmed Alveus works in Minecraft after the input-state correction. Release build/JAR verification and 45/45 release-profile GameTests passed. Optional Penchant runtime verification remains unconfirmed.**  
Stable source branch: `stable/2.0.0-alveus` (Minecraft Java 26.3, Java 25, Fabric Loader 0.20.1, Fabric API 0.167.0+26.3). Development work remains on the appropriate feature branch and is promoted to this stable baseline only after the required review and verification gates.

This document records the approved division of responsibilities and current Alveus behavior. It supersedes older descriptions that assign Active Repair to Leyline or refer to a separate Alveus XP currency.

## 1. System responsibilities

### Leyline — XP bank only

Leyline is responsible for equipment-wide XP accounting and the player's Leyline XP Bank:

- Vanilla player XP remains part of the normal Minecraft XP system.
- XP accounting adds to the separate Leyline Bank at a base conversion of **15 vanilla XP points : 1 Leyline Bank XP**.
- The bank is personal to each player in each world/server.
- Capacity is based on the number of Leyline-enchanted items:
  | Leyline items | Bank capacity |
  |---:|---:|
  | 1 | 2,000 |
  | 2 | 4,000 |
  | 3 | 8,000 |
  | 4 | 16,000 |
  | 5 or more | 32,000 |
- Armor and Elytra count as Leyline-enchanted items.
- If the player's capacity decreases, an existing balance above the new capacity is retained. Do not clamp, erase, or discard stored XP.
- **Leyline does not implement Active Repair.** It only owns XP accounting and bank storage.

### Alveus — the only Active Repair implementation

Alveus is a **single-level Talent**, not an enchantment. It takes over the Active Repair behavior previously attached to Leyline.

- Do not register or retain an old Alveus enchantment.
- Do not create an Alveus XP type, counter, bank, or conversion system.
- Every repair cost is deducted directly from the player's **Leyline XP Bank**.
- There must be only one Active Repair implementation: Alveus. Do not leave a second/legacy repair path in Leyline.

## 2. Alveus unlock and activation requirements

Alveus is unlocked by right-clicking its `Skill → Utility → Alveus` Advancement node while a Wellspring Vessel is in the inventory and its stored XP is at least **3,000**. The 3,000 XP is deducted from the Vessel's existing XP reserve; no separate Alveus currency is created. After Wellspring III, the Vessel continues accumulating XP for this Talent unlock.

To use Alveus:

1. The player must have unlocked **Wellspring I or higher**.
2. The player must have at least one Leyline-enchanted item somewhere in their inventory (the Main Hand target itself qualifies).
3. The repair target must be in the **Main Hand**, be damaged, and have the **Leyline enchantment**.
4. **Unbreaking is not required.**
5. The player must have at least 1 Leyline Bank XP available for a repair action.

The target item does not need to be in an anvil slot or have any custom repair material. Unbreaking is not required.

## 3. Anvil interaction and input

- Supported vanilla anvil blocks: normal Anvil, Chipped Anvil, and Damaged Anvil.
- The player must be within vanilla block interaction/reach range.
- Activation uses **Sneak (Shift) + Right Click**.
- Right Click is the execution/hold input; Shift is the required modifier.
- **Input-state requirement:** distinguish a completed tap from a continuous hold using the actual current input state, not only the initial interaction callback. A tap must be a one-shot action; it must not leave a repeating/channel task running.
- A released Right Click must be observed as released and cancel Channeling immediately. Do not infer that the button remains held from the fact that the interaction originally began.
- Main Hand is the only repair target slot.
- Items without Leyline preserve normal vanilla Anvil behavior.
- If the Main Hand item has Leyline and is treated as an Alveus repair candidate, but validation fails (for example, the item is already at full durability or the bank has insufficient XP), suppress the vanilla Anvil screen, consume no XP, change no durability, and provide one validation sound plus an Action Bar explanation.
- No custom GUI, repair material, repair penalty, or custom anvil-damage mechanic is part of this design.

## 4. Repair behavior and cost

### Single tap

- A short press/release is exactly one discrete activation: consume **1 Leyline Bank XP** and apply exactly one repair pulse.
- Releasing before the 0.5-second hold threshold commits the one-shot repair only. It must not transition into Channeling later.
- After the tap is processed, no scheduled task, repeating callback, or stale held-state flag may continue repairing.

### Hold / channeling

- Channeling starts only if the same Right Click remains physically held continuously with Shift for **0.5 seconds**.
- During Channeling, consume **1 Leyline Bank XP every 0.1 seconds** while the input is still physically held and all activation conditions remain valid.
- Releasing Right Click must stop Channeling immediately; it must not continue for another pulse or resume from a stale task/state.
- Also stop immediately when the target reaches full durability, the Leyline Bank is empty, Shift is released, the player moves out of valid Anvil range, the target/requirements cease to be valid, or the player disconnects/dies/changes dimension.
- A new press is a new activation and must not inherit the previous activation's hold timer or Channeling state.
- Do not refund a consumed Bank XP unit if its remaining repair potential cannot be fully used.

### Repair efficiency

For each consumed Leyline Bank XP unit:

`durability repaired = 2 × (15 + N)`

- `N` is the number of Leyline-enchanted items counted for the player's repair efficiency, capped at 5.
- Armor and Elytra are included.
- Therefore, the current range is 32–40 durability per Bank XP unit (`N=1` through `N=5`).
- Recalculate `N` for each repair unit/channel pulse so equipment changes are reflected.

### Channel feedback

- During Channeling, provide feedback every 0.1 seconds.
- Intended feedback: `minecraft:block.anvil.use` sound and `minecraft:lava` particles.
- Feedback and repair pulses must be driven by the active held state; neither may continue after release.

## 5. Penchant optional integration — XP Orb progress

Penchant remains an **optional companion mod**, not a required dependency for ArcaneVault's core functionality.

At each player's login, check once whether the optional mod ID `penchant` is loaded. Resolve the progress method reflectively at that time so ArcaneVault has no compile-time Penchant dependency. Keep the result for that player's current session and clear it on disconnect.

When that player absorbs an XP Orb and Penchant was available at login:

- Award **+2 progress to every levelable Penchant enchantment** on each eligible equipped item.
- Process these six equipment slots: Main Hand, Off Hand, Head, Chest, Legs, and Feet.
- Penchant's own `EnchantmentProgress.addToProgress(ItemStack, int, LivingEntity)` method handles the enchantment eligibility rules (including its `NO_LEVELING` tag) and level-up effects.
- Do not randomly select enchantments. Do not award progress to only one enchantment per item.
- Award +2 once per absorbed orb, regardless of the orb's XP value. An orb worth 7 vanilla XP still grants +2, **not +14**.
- Do not multiply Penchant progress by Wellspring XP bonuses.
- If Penchant is absent, skip the integration entirely. If the optional method cannot be resolved or invoked, disable the integration safely rather than crashing ArcaneVault.

## 6. Acceptance checklist

- [x] Leyline only accounts for XP and stores the Leyline Bank; no Leyline Active Repair remains in source.
- [x] Alveus is one Talent level and is the sole Active Repair implementation in source.
- [x] No legacy Alveus enchantment or separate Alveus XP currency remains.
- [x] Repair target is Main Hand + damaged + Leyline; Unbreaking is not required in source.
- [x] Wellspring I+ and at least one Leyline item in inventory are required for Alveus activation.
- [x] Shift + Right Click uses client-held state tracking and a 0.5-second channel threshold; user confirmed the corrected Alveus behavior works in Minecraft.
- [x] A short tap performs one immediate repair pulse and leaves only a dormant session; it does not activate repeating repair without hold confirmation. Dormant sessions expire if no confirmation arrives.
- [x] Channeling requires continuous client-held input, periodic heartbeats, server-side Shift/target/range validation, and immediate release handling; a four-tick heartbeat timeout is the fallback if a release packet is lost.
- [x] New tap/hold/release regression GameTest passed as part of the 45/45 release-profile GameTests in AV-Build workflow [#104](https://github.com/Usuup/AV-Build/actions/runs/48983096376).
- [x] Release-profile build, packaged class/resource/profile verification, and artifact upload passed in AV-Build workflow [#251](https://github.com/Usuup/AV-Build/actions/runs/48983096345).
- [x] Final artifact `AV-test-Alveus-Channel-Hold-2.0.0` was rebuilt; metadata name, mod ID/version, release profile, and Alveus/Penchant classes were independently inspected. JAR SHA-256: `1eca4005c35e55f17d050de81f424484bc53fbf7d5368612a0b54072ccb580bc`.
- [x] User confirmed Alveus works in Minecraft after the hold-state correction.
- [ ] Optional Penchant runtime compatibility with Penchant installed has not been separately confirmed.
- [x] Repair efficiency follows `2 × (15 + N)`, with `N` capped at 5 and recalculated per unit.
- [x] Invalid Leyline repair candidates suppress the vanilla Anvil screen and consume no resources in source.
- [x] Penchant availability is checked once at each player's login; when available, every levelable Penchant enchantment on all six equipment slots receives +2 per absorbed XP Orb in source.
- [x] Resource validation and release JAR assembly passed in AV-Build (Java 25, Minecraft 26.3, Fabric Loader 0.20.1, Fabric API 0.167.0+26.3).
- [x] Release-profile GameTests executed in AV-Build: 45/45 required tests passed.
- [x] User confirmed manual in-game Alveus functionality.
- [ ] Optional Penchant runtime compatibility has not been separately confirmed.

## 7. UI follow-up (not part of the stable Alveus behavior)

- The user reported that the Alveus Advancement tooltip is excessively tall and occupies too much screen space.
- For a future UI polish update, consider positioning the tooltip toward the upper-left and/or constraining its dimensions and wrapping. Preserve the current tooltip content unless separately approved.
- No UI code change is included in this stable milestone.

## 8. Historical terminology cleanup

Older notes may mention "Alveus enchantment", "Alveus XP", or describe Active Repair as part of Leyline. Those descriptions are obsolete. Update them to the division in this document when encountered; do not preserve the old currency or duplicate repair implementation.
