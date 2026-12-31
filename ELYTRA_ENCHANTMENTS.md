# ArcaneVault — Thermal Glide & Tailwind

**Implementation scope:** Minecraft Java 26.3 · Fabric Loader 0.20.1 · Fabric API 0.167.0+26.3 · Java 25 · Mojang Official Mappings.

This document records the implemented Elytra-enchantment prototype and its acceptance tests. It does not approve or implement Gambler, Strike, Quarry, or other candidate enchantments.

## 1. Thermal Glide

**Target:** Elytra only · **Maximum level:** I · **Rarity:** Unique · **Book source:** Nether Fortress.

While the wearer is actively gliding with an Elytra that has Thermal Glide, nearby environmental heat produces a small, repeated upward impulse.

- A thermal source must be within a 10-block spherical radius of the player.
- Recognized sources are lava, fire, soul fire, and magma blocks.
- The effect checks every 10 game ticks (0.5 seconds), not every tick.
- Each successful check adds 0.025 to vertical velocity, capped at +0.12 blocks/tick.
- One Cloud particle cue is sent on every successful Thermal Glide activation, matching the 10-tick check interval (up to twice per second). The cue is still sent when the vertical-speed cap prevents an additional upward impulse.
- It does nothing when the wearer is not actively gliding or has no Thermal Glide.
- Only already-loaded block positions are inspected. The scan skips unloaded chunks and never requests a chunk load.

The effect is intended to soften descent near a heat source and allow a controlled updraft over time. It is not a rocket boost and does not provide unrestricted flight.

## 2. Tailwind

**Target:** Elytra only · **Maximum level:** I · **Rarity:** Unique · **Book sources:** Trial Chamber rare reward chest and Wandering Trader.

Tailwind no longer uses a world-wind direction. It checks whether the player's horizontal glide movement is aligned with the player's horizontal look direction:

- Tailwind checks horizontal movement alignment every game tick while the player is gliding; the velocity impulse itself remains throttled to every five game ticks.
- The vertical component is ignored for direction alignment.
- A boost applies only when horizontal speed is at least 0.40 and below 2.15 blocks/tick, and movement is within 25 degrees of the horizontal look direction. The dot-product threshold is approximately 0.9063.
- A valid check adds a small 0.0125 horizontal velocity impulse along the player's current horizontal movement direction. It boosts the existing trajectory without steering the player toward the crosshair.
- Horizontal speed is capped at 2.15 blocks/tick.
- A Cloud cue appears every six game ticks (0.3 seconds) while the activation conditions remain valid.

Tailwind does not add vertical lift. Looking across or away from the current horizontal movement direction prevents activation. There is no world-seed offset, compass wind cycle, or scheduled wind-direction change.

### Additional Wandering Trader offer

- Every newly created Wandering Trader receives one independent 7% roll when it is first loaded into the server.
- A successful roll adds one Tailwind I enchanted-book offer with a stock of one book.
- Existing traders loaded from a world save are not rolled again. The offer list is saved with the trader by vanilla merchant data.
- The offer is added to the trader's existing vanilla offers; it does not replace or reroll the normal trade set.
- **Provisional price:** 24 emeralds. This value is a temporary implementation default because the final price has not yet been approved.

The 7% is a per-trader chance, not a 7% chance each time a player opens the trade screen. A failed roll is also remembered for that trader and cannot reroll when the entity is re-added.

## 3. Server and performance rules

- Both effects run from Fabric's end-of-world-tick event on the logical server.
- Only server players actively fall-flying with an Elytra in the chest slot are considered.
- The player-processing interval is five ticks. Thermal scanning is further throttled to ten ticks.
- Thermal scanning covers a 10-block spherical radius, checks nearby offsets first, and checks chunk availability before reading block state. The offsets are precomputed once rather than rebuilt on every scan.
- No client-only classes are referenced from the main entrypoint.
- The current implementation is server-authoritative; visual cues are sent only to the affected player.

## 4. Penchant integration

Penchant remains an optional mod dependency; ArcaneVault does not link against Penchant's Java classes.

The integration uses Penchant 0.6.2+mc26.3's data-driven interfaces:

| Resource | Purpose |
|---|---|
| `data/arcanevault/enchantment/*.json` | Native Minecraft enchantment definitions |
| `data/penchant/tags/enchantment/unique.json` | Classifies both enchantments as Unique |
| `data/penchant/tags/enchantment/no_leveling.json` | Prevents use-based leveling; both enchantments are Level I only |
| `data/arcanevault/penchant/definition/*.json` | Penchant XP cost, bookshelf requirement, and progress-cost definition |
| `data/arcanevault/penchant/loot_modification/*.json` | Appends the enchanted-book pools to the designated structure loot tables |

Each native enchantment sets both `supported_items` and `primary_items` to `minecraft:elytra`, with `slots: ["chest"]`. The definitions do not add Elytra to Penchant's global `enchantment_containers` item tag. Penchant's table checks the target item's enchantment support, while a discovered enchanted book unlocks a Unique enchantment through nearby bookshelves.

Both enchantments use an 8-level XP cost and a bookshelf requirement of 15. They do not gain levels after Level I.

**Required world setup:** use a Penchant version for Minecraft 26.3 and enable Table Rework and Bookshelf Placement. Put the found enchanted book inside a Chiseled Bookshelf within the table's accepted bookshelf area; ordinary bookshelves can contribute enchanting power/book count but do not themselves expose the stored enchanted-book entry. Loot modifications are supplied through Penchant's custom loot-modification registry. No Penchant Java dependency is required by ArcaneVault.

## 5. Acquisition and loot balance

Both additions append a separate pool to an existing loot table; they do not replace the vanilla table.

| Enchantment | Loot table | Pool chance |
|---|---|---:|
| Thermal Glide | `minecraft:chests/nether_bridge` | 1 in 20 (5%) |
| Tailwind | `minecraft:chests/trial_chambers/reward_rare` | 1 in 20 (5%) |

Each added structure-loot pool rolls once. The entries have an empty weight of 19 and an enchanted-book weight of 1. Tailwind intentionally uses the normal rare reward chest table. The Wandering Trader offer is a separate acquisition route and does not alter either structure-loot chance.

## 6. Test plan and current evidence

### Automated checks

The GitHub Actions build workflow is extended to:
1. Compile with the repository's pinned Minecraft/Fabric/Java toolchain.
2. Verify the main mod JAR, its metadata, the Elytra enchantment classes, the Tailwind trader-offer class, both Penchant definitions, both Penchant loot modifications, the Unique/No Leveling tags, and the optional dependency metadata.
3. Run `tools/validate_resources.py` against every source JSON resource and again against the resources extracted from the packaged JAR.
4. Structurally validate native enchantment costs, Penchant `Enchantment.Cost` fields, loot-modification targets/pools, tag membership, and the required `en_us.json` translations.
5. Retain the legacy callback checks for UltraVein compatibility.

The validator catches the known `per_level` versus `per_level_above_first` mismatch, but it is a project-specific structural check, not a replacement for Minecraft's runtime registry codec. World loading with Penchant enabled remains the acceptance test.

### In-game acceptance checklist

- [ ] Start a new Minecraft 26.3 world with ArcaneVault and Penchant 0.6.2+mc26.3.
- [ ] Confirm Table Rework and Bookshelf Placement are active.
- [ ] Put each enchanted book in a nearby Chiseled Bookshelf and confirm Thermal Glide/Tailwind unlock in Penchant Table Rework.
- [ ] Put an Elytra in the Penchant Table and confirm both unlocked choices are offered.
- [ ] Enchant Elytra with Thermal Glide and confirm it remains Elytra-only.
- [ ] Glide within 10 blocks of lava/fire/soul fire/magma and verify the updraft plus one Cloud particle on each 10-tick activation; confirm a source outside 10 blocks does not activate it.
- [ ] Confirm the particle cue remains visible when vertical speed is already at the +0.12 cap, while no additional upward impulse is applied.
- [ ] Repeat while away from heat, without Thermal Glide, and without actively gliding as negative controls.
- [ ] Confirm Tailwind activates when horizontal movement is aligned with horizontal look direction, including a small deviation within 25°.
- [ ] Confirm Tailwind does not activate when deviation exceeds 25° (for example 35°), or while moving crosswise/against the look direction.
- [ ] Test speeds below 0.40, from 0.40 up to but not including 2.15, and at/above 2.15 blocks/tick.
- [ ] Confirm the boost follows the current movement direction, caps horizontal speed at 2.15 blocks/tick, and emits Cloud feedback every six ticks (0.3 seconds) while valid.
- [ ] Confirm Tailwind's activation is independent of world seed, game time, and weather.
- [ ] Open Nether Fortress chests and Trial Chamber rare reward chests; verify the new enchanted books can appear while existing loot remains.
- [ ] Test newly created Wandering Traders across a reasonable sample: approximately 7% should receive one Tailwind I book offer; a successful offer costs 24 emeralds provisionally and has one use.
- [ ] Reload the world with both a trader that received the offer and one that did not; neither trader should receive a second roll, and the original offer state should persist.
- [ ] Repeat on a dedicated server with a remote client.

### Verification status

A client test on 02 December 2026 first exposed a registry error in `penchant:definition`: both Penchant definition files used the wrong `Enchantment.Cost` key. The definitions were corrected and a resource validator was added. GitHub Actions run [#163](https://github.com/Usuup/ArcaneVault/actions/runs/46838459817) passed the build and packaged-resource checks. The user subsequently confirmed entering a world with the post-codec-fix build, so world loading was verified for that earlier artifact; this does not verify Penchant GUI behavior or gameplay.

The Thermal Glide radius/feedback update is committed at [`405acb8`](https://github.com/Usuup/ArcaneVault/commit/405acb81787ff9635124cd7293a6a934f0e16a7f). GitHub Actions run [#177](https://github.com/Usuup/ArcaneVault/actions/runs/46844128700) passed the clean build, source-resource validation, JAR metadata/class/resource checks, packaged-resource validation, and artifact upload. The artifact is `ArcaneVault-1.1.0`, ID `15585553869` (archive SHA-256 digest `69bcbdd2fd9f4c2e593e3c540d7ac2bbacbba2969121b0dbd3c77768b8368550`).

The newly buffed artifact has not yet been installed for gameplay retesting. Verify the 10-block boundary, one Cloud particle per qualifying 10-tick activation, the +0.12 vertical-speed cap, and negative controls. Penchant GUI behavior, actual structure loot drops, Tailwind behavior, and dedicated-server synchronization remain separate acceptance tests.

The Wandering Trader acquisition route was added in commit [`9cc4a5e`](https://github.com/Usuup/ArcaneVault/commit/9cc4a5e787c18117da4f971e894860c76fa6ec62). GitHub Actions run [#195](https://github.com/Usuup/ArcaneVault/actions/runs/46857042073) passed the clean build, source-resource validator, JAR metadata/class checks (including `TailwindTraderTrades.class`), packaged-resource validation, and artifact upload. The resulting `ArcaneVault-1.1.0` artifact is ID `15591936782` (archive SHA-256 digest `d3bc1cb00f031b3d72aa8883b8d4c25b3560545d9776a5f7c7b64c53043bf9ff`). This verifies compilation and packaging only; the new trader offer, its 7% frequency, and save/reload persistence still require in-game testing. The 24-emerald trade price remains provisional.
