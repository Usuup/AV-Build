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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.List;
import java.util.Optional;

/**
 * Builds the first playable Dungeon area from the authored room templates.
 * Room selection is deterministic per world seed, while container contents
 * are independently randomized from vanilla and ArcaneVault enchantments.
 */
public final class DungeonGenerator {
    private static final int GRID_RADIUS = 2;
    private static final int CELL_SIZE = 9;
    private static final int SMALL_ROOM_SIZE = 9;
    private static final int LARGE_ROOM_SIZE = 18;
    private static final int ROOM_HEIGHT = 9;
    private static final float LARGE_ROOM_CHANCE = 0.08F;
    private static final long SEED_SALT = 0x415243414E45564CL;

    private record RoomOption(String path, int weight) { }

    private static final List<RoomOption> SMALL_ROOMS = List.of(
            new RoomOption("normal_room", 30),
            new RoomOption("arch_room", 12),
            new RoomOption("house_room", 8),
            new RoomOption("ladder_room1", 4),
            new RoomOption("ladder_room2", 4),
            new RoomOption("ladder_room3", 4),
            new RoomOption("ladder_room4", 4),
            new RoomOption("pillar_room", 8),
            new RoomOption("supply_room1", 5),
            new RoomOption("supply_room2", 5),
            new RoomOption("supply_room3", 5),
            new RoomOption("tree_room", 5),
            new RoomOption("well_room", 6)
    );

    private static final List<RoomOption> LARGE_ROOMS = List.of(
            new RoomOption("execution_room", 2),
            new RoomOption("market_room", 3),
            new RoomOption("meeting_room", 5)
    );

    private DungeonGenerator() { }

    public static boolean generate(ServerLevel level, BlockPos centerFloor) {
        if (level == null || centerFloor == null) return false;
        RandomSource random = RandomSource.create(level.getSeed() ^ SEED_SALT);
        return generate(level, centerFloor, GRID_RADIUS, random);
    }

    private static boolean generate(ServerLevel level, BlockPos centerFloor, int radius, RandomSource random) {
        StructureTemplateManager manager = level.getServer().getStructureTemplateManager();
        boolean[][] occupied = new boolean[radius * 2 + 1][radius * 2 + 1];
        int placedRooms = 0;

        for (int cellZ = -radius; cellZ <= radius; cellZ++) {
            for (int cellX = -radius; cellX <= radius; cellX++) {
                int gridX = cellX + radius;
                int gridZ = cellZ + radius;
                if (occupied[gridZ][gridX]) continue;

                boolean isArrivalRoom = cellX == 0 && cellZ == 0;
                if (!isArrivalRoom
                        && cellX < radius
                        && cellZ < radius
                        && !largeRoomWouldCoverArrival(cellX, cellZ)
                        && random.nextFloat() < LARGE_ROOM_CHANCE) {
                    Identifier largeId = roomId("18x9x18", chooseRoom(LARGE_ROOMS, random));
                    if (placeRoom(level, manager, centerFloor, largeId, cellX, cellZ,
                            LARGE_ROOM_SIZE, random)) {
                        occupied[gridZ][gridX] = true;
                        occupied[gridZ][gridX + 1] = true;
                        occupied[gridZ + 1][gridX] = true;
                        occupied[gridZ + 1][gridX + 1] = true;
                        placedRooms++;
                        continue;
                    }
                }

                String roomName = isArrivalRoom ? "normal_room" : chooseRoom(SMALL_ROOMS, random);
                Identifier smallId = roomId("9x9x9", roomName);
                if (placeRoom(level, manager, centerFloor, smallId, cellX, cellZ,
                        SMALL_ROOM_SIZE, random)) {
                    occupied[gridZ][gridX] = true;
                    placedRooms++;
                }
            }
        }

        if (placedRooms > 0) {
            ArcaneVault.LOGGER.info("Generated {} Dungeon rooms around {}.", placedRooms, centerFloor);
        } else {
            ArcaneVault.LOGGER.error("Dungeon room generation failed: no room templates could be placed.");
        }
        return placedRooms > 0;
    }

    private static boolean largeRoomWouldCoverArrival(int cellX, int cellZ) {
        return cellX <= 0 && cellX + 1 >= 0 && cellZ <= 0 && cellZ + 1 >= 0;
    }

    private static String chooseRoom(List<RoomOption> options, RandomSource random) {
        int totalWeight = options.stream().mapToInt(RoomOption::weight).sum();
        int roll = random.nextInt(totalWeight);
        for (RoomOption option : options) {
            if (roll < option.weight()) return option.path();
            roll -= option.weight();
        }
        return options.get(options.size() - 1).path();
    }

    private static Identifier roomId(String sizeFolder, String roomName) {
        return Identifier.fromNamespaceAndPath(
                ArcaneVault.MOD_ID, "dungeon/" + sizeFolder + "/" + roomName);
    }

    private static boolean placeRoom(ServerLevel level, StructureTemplateManager manager,
                                     BlockPos centerFloor, Identifier id, int cellX, int cellZ,
                                     int expectedWidth, RandomSource random) {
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

        BlockPos origin = centerFloor.offset(
                cellX * CELL_SIZE - CELL_SIZE / 2,
                0,
                cellZ * CELL_SIZE - CELL_SIZE / 2
        );
        boolean placed = template.placeInWorld(
                level, origin, origin, new StructurePlaceSettings(), random, 3);
        if (placed) fillContainers(level, origin, size, random);
        return placed;
    }

    private static void fillContainers(ServerLevel level, BlockPos origin, Vec3i size, RandomSource random) {
        BlockPos max = origin.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1);
        for (BlockPos position : BlockPos.betweenClosed(origin, max)) {
            BlockEntity blockEntity = level.getBlockEntity(position);
            if (blockEntity instanceof Container container) {
                fillContainer(level, container, random);
            }
        }
    }

    private static int fillContainer(ServerLevel level, Container container, RandomSource random) {
        int slots = container.getContainerSize();
        if (slots <= 0) return 0;

        int targetBooks = 1 + random.nextInt(Math.min(3, slots));
        int placedBooks = 0;
        for (int attempt = 0; attempt < slots * 2 && placedBooks < targetBooks; attempt++) {
            int slot = random.nextInt(slots);
            if (!container.getItem(slot).isEmpty()) continue;

            ItemStack book = createRandomEnchantedBook(level, random);
            if (book.isEmpty()) break;
            container.setItem(slot, book);
            placedBooks++;
        }
        if (placedBooks > 0) container.setChanged();
        return placedBooks;
    }

    private static ItemStack createRandomEnchantedBook(ServerLevel level, RandomSource random) {
        List<Holder.Reference<Enchantment>> eligible = level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .listElements()
                .filter(holder -> holder.unwrapKey().map(key -> {
                    String namespace = key.identifier().getNamespace();
                    return namespace.equals("minecraft") || namespace.equals(ArcaneVault.MOD_ID);
                }).orElse(false))
                .toList();
        if (eligible.isEmpty()) return ItemStack.EMPTY;

        Holder<Enchantment> selected = eligible.get(random.nextInt(eligible.size()));
        int minimum = Math.max(1, selected.value().getMinLevel());
        int maximum = Math.max(minimum, selected.value().getMaxLevel());
        int enchantmentLevel = minimum + random.nextInt(maximum - minimum + 1);

        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(selected, enchantmentLevel);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }

    static boolean generateForGameTest(ServerLevel level, BlockPos centerFloor) {
        return generate(level, centerFloor, 0, RandomSource.create(0xD06E0A23L));
    }

    static int fillContainerForGameTest(ServerLevel level, BlockPos position, RandomSource random) {
        BlockEntity blockEntity = level.getBlockEntity(position);
        return blockEntity instanceof Container container ? fillContainer(level, container, random) : 0;
    }

    static ItemStack createRandomEnchantedBookForGameTest(ServerLevel level, RandomSource random) {
        return createRandomEnchantedBook(level, random);
    }

    static List<String> smallRoomNamesForGameTest() {
        return SMALL_ROOMS.stream().map(RoomOption::path).toList();
    }

    static List<String> largeRoomNamesForGameTest() {
        return LARGE_ROOMS.stream().map(RoomOption::path).toList();
    }
}
