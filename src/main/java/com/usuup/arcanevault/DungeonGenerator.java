package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.List;
import java.util.Optional;

/** Deterministic, unbounded 9-block Dungeon grid with session-scoped regeneration. */
public final class DungeonGenerator {
    private static final int CELL_SIZE = 9;
    private static final int ROOM_HEIGHT = 9;
    private static final int LARGE_SIZE = 18;
    private static final float LARGE_ROOM_CHANCE = 0.08F;
    private static final long GRID_SALT = 0x415243414E45564CL;
    private static final int NORTH = 1, EAST = 2, SOUTH = 4, WEST = 8;

    private record RoomOption(String path, int weight) { }

    private static final List<RoomOption> SMALL_ROOMS = List.of(
            new RoomOption("normal_room", 30), new RoomOption("arch_room", 12),
            new RoomOption("house_room", 8), new RoomOption("ladder_room1", 4),
            new RoomOption("ladder_room2", 4), new RoomOption("ladder_room3", 4),
            new RoomOption("ladder_room4", 4), new RoomOption("pillar_room", 8),
            new RoomOption("supply_room1", 5), new RoomOption("supply_room2", 5),
            new RoomOption("supply_room3", 5), new RoomOption("tree_room", 5),
            new RoomOption("well_room", 6)
    );
    private static final List<RoomOption> LARGE_ROOMS = List.of(
            new RoomOption("execution_room", 2), new RoomOption("market_room", 3),
            new RoomOption("meeting_room", 5)
    );

    private DungeonGenerator() { }

    public static boolean generate(ServerLevel level, BlockPos centerFloor) {
        if (level == null || centerFloor == null) return false;
        return ensureCell(level, 0, 0, DungeonSavedData.get(level), centerFloor);
    }

    public static boolean ensureCell(ServerLevel level, int cellX, int cellZ, DungeonSavedData state) {
        return ensureCell(level, cellX, cellZ, state, new BlockPos(0, 63, 0));
    }

    private static boolean ensureCell(ServerLevel level, int cellX, int cellZ,
                                      DungeonSavedData state, BlockPos centerFloor) {
        int anchorX = Math.floorDiv(cellX, 2) * 2;
        int anchorZ = Math.floorDiv(cellZ, 2) * 2;
        boolean stale = false;
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
            if (state.cellStamp(anchorX + dx, anchorZ + dz) != state.sessionId()) stale = true;
        }
        if (!stale) return true;
        if (!allChunksLoaded(level, centerFloor, anchorX, anchorZ)) return false;
        return regenerateGroup(level, centerFloor, anchorX, anchorZ, state);
    }

    public static boolean allChunksLoaded(ServerLevel level, BlockPos centerFloor, int anchorX, int anchorZ) {
        int minX = centerFloor.getX() + anchorX * CELL_SIZE - 4;
        int minZ = centerFloor.getZ() + anchorZ * CELL_SIZE - 4;
        int maxX = minX + LARGE_SIZE - 1;
        int maxZ = minZ + LARGE_SIZE - 1;
        for (int cx = Math.floorDiv(minX, 16); cx <= Math.floorDiv(maxX, 16); cx++) {
            for (int cz = Math.floorDiv(minZ, 16); cz <= Math.floorDiv(maxZ, 16); cz++) {
                if (!level.getChunkSource().hasChunk(cx, cz)) return false;
            }
        }
        return true;
    }

    public static boolean regenerateGroup(ServerLevel level, BlockPos centerFloor,
                                          int anchorX, int anchorZ, DungeonSavedData state) {
        if (!allChunksLoaded(level, centerFloor, anchorX, anchorZ)) return false;
        BlockPos origin = cellOrigin(centerFloor, anchorX, anchorZ);
        clearArea(level, origin, LARGE_SIZE, ROOM_HEIGHT);
        StructureTemplateManager manager = level.getServer().getStructureTemplateManager();
        long seed = mix64(state.sessionSeed() ^ GRID_SALT ^ ((long) anchorX * 0x9E3779B97F4A7C15L)
                ^ ((long) anchorZ * 0xC2B2AE3D27D4EB4FL));
        RandomSource groupRandom = RandomSource.create(seed);
        boolean large = !containsArrival(anchorX, anchorZ) && groupRandom.nextFloat() < LARGE_ROOM_CHANCE;
        boolean placed = true;

        if (large) {
            Identifier id = roomId("18x9x18", chooseRoom(LARGE_ROOMS, groupRandom));
            placed = placeTemplate(level, manager, origin, id, LARGE_SIZE, groupRandom);
            if (placed) carveLargeRoomDoors(level, centerFloor, anchorX, anchorZ, state.sessionSeed());
        } else {
            for (int dx = 0; dx < 2 && placed; dx++) {
                for (int dz = 0; dz < 2 && placed; dz++) {
                    int x = anchorX + dx, z = anchorZ + dz;
                    long cellSeed = mix64(state.sessionSeed() ^ GRID_SALT
                            ^ ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) z * 0xC2B2AE3D27D4EB4FL));
                    RandomSource random = RandomSource.create(cellSeed);
                    String room = x == 0 && z == 0 ? "normal_room" : chooseRoom(SMALL_ROOMS, random);
                    BlockPos cellOrigin = cellOrigin(centerFloor, x, z);
                    placed = placeTemplate(level, manager, cellOrigin, roomId("9x9x9", room), CELL_SIZE, random);
                    if (placed) carveCellDoors(level, cellOrigin, x, z, state.sessionSeed());
                }
            }
        }
        if (!placed) return false;
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) state.stampCell(anchorX + dx, anchorZ + dz);
        return true;
    }

    private static boolean containsArrival(int anchorX, int anchorZ) {
        return anchorX <= 0 && anchorX + 1 >= 0 && anchorZ <= 0 && anchorZ + 1 >= 0;
    }

    private static BlockPos cellOrigin(BlockPos centerFloor, int cellX, int cellZ) {
        return centerFloor.offset(cellX * CELL_SIZE - 4, 0, cellZ * CELL_SIZE - 4);
    }

    private static void clearArea(ServerLevel level, BlockPos origin, int width, int height) {
        BlockPos max = origin.offset(width - 1, height - 1, width - 1);
        AABB box = new AABB(origin.getX(), origin.getY(), origin.getZ(),
                max.getX() + 1.0D, max.getY() + 1.0D, max.getZ() + 1.0D);
        for (Entity entity : level.getEntities((Entity) null, box, entity -> !(entity instanceof Player))) {
            entity.discard();
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin, max)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Container container) container.clearContent();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private static boolean placeTemplate(ServerLevel level, StructureTemplateManager manager,
                                         BlockPos origin, Identifier id, int expectedWidth, RandomSource random) {
        Optional<StructureTemplate> optional = manager.get(id);
        if (optional.isEmpty()) {
            ArcaneVault.LOGGER.warn("Dungeon room template {} is missing.", id);
            return false;
        }
        StructureTemplate template = optional.get();
        Vec3i size = template.getSize();
        if (size.getX() != expectedWidth || size.getY() != ROOM_HEIGHT || size.getZ() != expectedWidth) {
            ArcaneVault.LOGGER.warn("Ignoring Dungeon room {} with unexpected size {}.", id, size);
            return false;
        }
        boolean placed = template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), random, 3);
        if (placed) fillContainers(level, origin, size, random);
        return placed;
    }

    private static void carveCellDoors(ServerLevel level, BlockPos origin, int cellX, int cellZ, long seed) {
        if (edgeOpen(seed, cellX, cellZ, 0)) carveDoor(level, origin.getX() + 4, origin.getY(), origin.getZ());
        if (edgeOpen(seed, cellX + 1, cellZ, 1)) carveDoor(level, origin.getX() + 8, origin.getY(), origin.getZ() + 4);
        if (edgeOpen(seed, cellX, cellZ + 1, 0)) carveDoor(level, origin.getX() + 4, origin.getY(), origin.getZ() + 8);
        if (edgeOpen(seed, cellX, cellZ, 1)) carveDoor(level, origin.getX(), origin.getY(), origin.getZ() + 4);
    }

    private static void carveLargeRoomDoors(ServerLevel level, BlockPos center, int ax, int az, long seed) {
        for (int dx = 0; dx < 2; dx++) {
            int x = ax + dx;
            BlockPos cell = cellOrigin(center, x, az);
            if (edgeOpen(seed, x, az, 0)) carveDoor(level, cell.getX() + 4, cell.getY(), cell.getZ());
            cell = cellOrigin(center, x, az + 1);
            if (edgeOpen(seed, x, az + 2, 0)) carveDoor(level, cell.getX() + 4, cell.getY(), cell.getZ() + 8);
        }
        for (int dz = 0; dz < 2; dz++) {
            int z = az + dz;
            BlockPos cell = cellOrigin(center, ax + 1, z);
            if (edgeOpen(seed, ax + 2, z, 1)) carveDoor(level, cell.getX() + 8, cell.getY(), cell.getZ() + 4);
            cell = cellOrigin(center, ax, z);
            if (edgeOpen(seed, ax, z, 1)) carveDoor(level, cell.getX(), cell.getY(), cell.getZ() + 4);
        }
    }

    /** axis 0 is a horizontal boundary (north/south); axis 1 is vertical (east/west). */
    public static boolean edgeOpen(long seed, int edgeX, int edgeZ, int axis) {
        long edgeSeed = mix64(seed ^ GRID_SALT ^ ((long) edgeX * 0x9E3779B97F4A7C15L)
                ^ ((long) edgeZ * 0xC2B2AE3D27D4EB4FL) ^ (axis == 0 ? 0x165667B19E3779F9L : 0x85EBCA77C2B2AE63L));
        return RandomSource.create(edgeSeed).nextBoolean();
    }

    public static int edgeMask(long seed, int cellX, int cellZ) {
        int mask = 0;
        if (edgeOpen(seed, cellX, cellZ, 0)) mask |= NORTH;
        if (edgeOpen(seed, cellX + 1, cellZ, 1)) mask |= EAST;
        if (edgeOpen(seed, cellX, cellZ + 1, 0)) mask |= SOUTH;
        if (edgeOpen(seed, cellX, cellZ, 1)) mask |= WEST;
        return mask;
    }

    private static void carveDoor(ServerLevel level, int x, int floorY, int z) {
        for (int y = 1; y <= 3; y++) level.setBlock(new BlockPos(x, floorY + y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
    }

    private static String chooseRoom(List<RoomOption> options, RandomSource random) {
        int total = options.stream().mapToInt(RoomOption::weight).sum();
        int roll = random.nextInt(total);
        for (RoomOption option : options) {
            if (roll < option.weight()) return option.path();
            roll -= option.weight();
        }
        return options.get(options.size() - 1).path();
    }

    private static Identifier roomId(String size, String room) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon/" + size + "/" + room);
    }

    private static void fillContainers(ServerLevel level, BlockPos origin, Vec3i size, RandomSource random) {
        BlockPos max = origin.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1);
        for (BlockPos pos : BlockPos.betweenClosed(origin, max)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Container container) fillContainer(level, container, random);
        }
    }

    private static int fillContainer(ServerLevel level, Container container, RandomSource random) {
        int slots = container.getContainerSize();
        if (slots <= 0) return 0;
        int target = 1 + random.nextInt(Math.min(3, slots));
        int placed = 0;
        for (int attempt = 0; attempt < slots * 2 && placed < target; attempt++) {
            int slot = random.nextInt(slots);
            if (!container.getItem(slot).isEmpty()) continue;
            ItemStack book = createRandomEnchantedBook(level, random);
            if (book.isEmpty()) break;
            container.setItem(slot, book);
            placed++;
        }
        if (placed > 0) container.setChanged();
        return placed;
    }

    private static ItemStack createRandomEnchantedBook(ServerLevel level, RandomSource random) {
        List<Holder.Reference<Enchantment>> eligible = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .listElements().filter(holder -> holder.unwrapKey().map(key -> {
                    String namespace = key.identifier().getNamespace();
                    return namespace.equals("minecraft") || namespace.equals(ArcaneVault.MOD_ID);
                }).orElse(false)).toList();
        if (eligible.isEmpty()) return ItemStack.EMPTY;
        Holder<Enchantment> selected = eligible.get(random.nextInt(eligible.size()));
        int min = Math.max(1, selected.value().getMinLevel());
        int max = Math.max(min, selected.value().getMaxLevel());
        int levelValue = min + random.nextInt(max - min + 1);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(selected, levelValue);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    static boolean generateForGameTest(ServerLevel level, BlockPos centerFloor) {
        int minX = centerFloor.getX() - 4, minZ = centerFloor.getZ() - 4;
        int maxX = minX + LARGE_SIZE - 1, maxZ = minZ + LARGE_SIZE - 1;
        for (int cx = Math.floorDiv(minX, 16); cx <= Math.floorDiv(maxX, 16); cx++)
            for (int cz = Math.floorDiv(minZ, 16); cz <= Math.floorDiv(maxZ, 16); cz++) level.getChunk(cx, cz);
        return ensureCell(level, 0, 0, DungeonSavedData.get(level), centerFloor);
    }

    static boolean ensureCellForGameTest(ServerLevel level, int cellX, int cellZ) {
        int ax = Math.floorDiv(cellX, 2) * 2, az = Math.floorDiv(cellZ, 2) * 2;
        BlockPos origin = new BlockPos(0, 63, 0).offset(ax * CELL_SIZE - 4, 0, az * CELL_SIZE - 4);
        int maxX = origin.getX() + LARGE_SIZE - 1, maxZ = origin.getZ() + LARGE_SIZE - 1;
        for (int cx = Math.floorDiv(origin.getX(), 16); cx <= Math.floorDiv(maxX, 16); cx++)
            for (int cz = Math.floorDiv(origin.getZ(), 16); cz <= Math.floorDiv(maxZ, 16); cz++) level.getChunk(cx, cz);
        return ensureCell(level, cellX, cellZ, DungeonSavedData.get(level));
    }

    static void clearAreaForGameTest(ServerLevel level, BlockPos origin, int width, int height) {
        clearArea(level, origin, width, height);
    }

    static int countContainerItemsForGameTest(ServerLevel level, BlockPos origin, int width, int height) {
        int count = 0;
        BlockPos max = origin.offset(width - 1, height - 1, width - 1);
        for (BlockPos pos : BlockPos.betweenClosed(origin, max)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Container container) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    if (!container.getItem(slot).isEmpty()) count++;
                }
            }
        }
        return count;
    }
    static int fillContainerForGameTest(ServerLevel level, BlockPos position, RandomSource random) {
        BlockEntity be = level.getBlockEntity(position);
        return be instanceof Container container ? fillContainer(level, container, random) : 0;
    }
    static ItemStack createRandomEnchantedBookForGameTest(ServerLevel level, RandomSource random) {
        return createRandomEnchantedBook(level, random);
    }
    static List<String> smallRoomNamesForGameTest() { return SMALL_ROOMS.stream().map(RoomOption::path).toList(); }
    static List<String> largeRoomNamesForGameTest() { return LARGE_ROOMS.stream().map(RoomOption::path).toList(); }
}
