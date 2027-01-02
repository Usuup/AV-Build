package com.usuup.arcanevault;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Server-side temporary Soul Sand paths used by Iaido and Swirl. */
public final class SoulSandTrailManager {
    public static final int DURATION_TICKS = 400;
    private static final float STEP_DAMAGE = 0.5F;
    private static final int DAMAGE_INTERVAL = 4;
    private static final Map<ServerLevel, Map<BlockPos, SavedBlock>> LEVELS = new java.util.WeakHashMap<>();
    private static final Map<UUID, Long> LAST_DAMAGE = new HashMap<>();

    private SoulSandTrailManager() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerLevel level : server.getAllLevels()) tick(level);
        });
    }

    public static void createIaidoTrail(ServerLevel level, net.minecraft.world.phys.Vec3 from,
                                         net.minecraft.world.phys.Vec3 to) {
        double distance = from.distanceTo(to);
        int steps = Math.max(1, (int)Math.ceil(distance * 2.0D));
        for (int i = 0; i <= steps; i++) {
            double t = (double)i / steps;
            convertFloor(level, from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t,
                    from.z + (to.z - from.z) * t);
        }
    }

    public static void createSwirlTrail(ServerLevel level, net.minecraft.world.phys.Vec3 center, double radius) {
        int extent = Math.max(1, (int)Math.ceil(radius));
        for (int x = -extent; x <= extent; x++) {
            for (int z = -extent; z <= extent; z++) {
                if ((x * x + z * z) <= radius * radius) {
                    convertFloor(level, center.x + x, center.y, center.z + z);
                }
            }
        }
    }

    private static void convertFloor(ServerLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y - 0.01D, z);
        BlockState current = level.getBlockState(pos);
        if (current.is(Blocks.SOUL_SAND)) {
            SavedBlock saved = LEVELS.getOrDefault(level, Map.of()).get(pos);
            if (saved != null) saved.remainingTicks = DURATION_TICKS;
            return;
        }
        if (current.isAir() || !current.isSolidRender(level, pos) || current.hasBlockEntity()
                || current.is(Blocks.BEDROCK) || current.is(Blocks.END_PORTAL)
                || current.is(Blocks.NETHER_PORTAL) || current.is(Blocks.END_GATEWAY)) return;

        Map<BlockPos, SavedBlock> blocks = LEVELS.computeIfAbsent(level, ignored -> new HashMap<>());
        blocks.put(pos.immutable(), new SavedBlock(current, DURATION_TICKS));
        level.setBlock(pos, Blocks.SOUL_SAND.defaultBlockState(), 3);
    }

    private static void tick(ServerLevel level) {
        Map<BlockPos, SavedBlock> blocks = LEVELS.get(level);
        if (blocks == null || blocks.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<Map.Entry<BlockPos, SavedBlock>> iterator = blocks.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, SavedBlock> entry = iterator.next();
            BlockPos pos = entry.getKey();
            SavedBlock saved = entry.getValue();
            if (!level.getBlockState(pos).is(Blocks.SOUL_SAND)) {
                iterator.remove();
                continue;
            }
            if (--saved.remainingTicks <= 0) {
                level.setBlock(pos, saved.original, 3);
                iterator.remove();
                continue;
            }
            for (Entity entity : level.getEntities(null, new net.minecraft.world.phys.AABB(
                    pos.getX(), pos.getY() + 1.0D, pos.getZ(),
                    pos.getX() + 1.0D, pos.getY() + 2.0D, pos.getZ() + 1.0D))) {
                if (!(entity instanceof LivingEntity living) || !living.isAlive() || !living.onGround()) continue;
                long last = LAST_DAMAGE.getOrDefault(living.getUUID(), Long.MIN_VALUE / 2);
                if (now - last < DAMAGE_INTERVAL) continue;
                LAST_DAMAGE.put(living.getUUID(), now);
                living.hurtServer(level, level.damageSources().magic(), STEP_DAMAGE);
            }
        }
        if (blocks.isEmpty()) LEVELS.remove(level);
        if (LAST_DAMAGE.size() > 4096) LAST_DAMAGE.entrySet().removeIf(e -> now - e.getValue() > 1200L);
    }

    private static final class SavedBlock {
        private final BlockState original;
        private int remainingTicks;
        private SavedBlock(BlockState original, int remainingTicks) {
            this.original = original;
            this.remainingTicks = remainingTicks;
        }
    }
}
