# Riftvault & Ground Item Clumps — ArcaneVault 3.0.0

## Riftvault data layer

- Riftvault is stored on a persistent per-player Fabric attachment (riftvault_player_data) and copied on death.
- Capacity progression is nine slots per unlocked legacy talent node: I=9, II=18, III=27, IV=36, V=45, VI=54, VII=63.
- Slot contents are ordinary vanilla ItemStacks, each constrained to its own vanilla max stack size.
- Existing Hoardhold drawer records are migrated once on player join. Each old drawer count is split into valid vanilla-sized ItemStacks while preserving item components and the full item count.
- If old reserve contents exceed the currently unlocked slot count, migration retains every fragment rather than truncating items. These records remain in persistent slot data until the later inventory UI can expose the full migrated contents.
- The old per-item reserve capture hook is removed from generic inventory insertion and ground pickup routing. Ground Item Clumps no longer depends on Hoardhold progression.

## Ground Item Clumps

- Ground piles remain independent of Riftvault progression.
- Maximum true pile count remains 512.
- Visible ItemStack count remains between 1 and the item's vanilla max stack size.
- Merge identity remains exact item identity plus exact component equality (ItemStack.isSameItemSameComponents).
- Existing persistent entity attachment, pickup splitting, hopper transfer, built-in labels, and optional item_clumps compatibility remain unchanged.

## Current implementation scope

This commit implements the persistent data layer and old-save conversion only. The Riftvault menu, inventory-screen button, and Ctrl+E keybind are a later implementation stage.
