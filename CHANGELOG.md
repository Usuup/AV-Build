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
- Build, GameTest, JAR inspection, and SHA-256: pending 2.7.0 candidate CI.
- Manual multiplayer verification: pending owner checklist.

