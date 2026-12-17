# Public Build Mirror Test Scope

The public `AV-Build` repository intentionally excludes `CustomAnvilTransaction.java`.
Its implementation is not part of the public build mirror.

For that reason, the four GameTests in the upstream `ArcaneVaultGameTests` class that directly invoke `CustomAnvilTransaction` are omitted from this mirror's test source:

- `customAnvilTierOneChargesThirtyLevelsAndConsumesOneCatalyst`
- `customAnvilTierTwoChargesThirtyFiveLevelsAndConsumesOneCatalyst`
- `customAnvilRejectsUnmarkedCatalystWithoutChangingInputs`
- `customAnvilEnforcesThirtyAndThirtyFiveLevelBoundaries`

These tests remain in the private upstream `Usuup/ArcaneVault` source. Their omission here is a build-mirror boundary, not a claim that the feature is tested or that the upstream tests were removed.

All other mirrored GameTests remain included. The mirror's CI result therefore validates the public build snapshot and the tests available within that snapshot, not the excluded private Custom Anvil implementation.
