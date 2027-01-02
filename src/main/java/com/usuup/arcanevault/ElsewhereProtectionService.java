package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Persistent block ownership and non-destructive per-Ruin region barriers. */
public final class ElsewhereProtectionService {
    private static final SavedDataType<ProtectionData> DATA_TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere_protection"),
            ProtectionData::new,
            Codec.STRING.listOf().xmap(ProtectionData::fromEncoded, ProtectionData::encode),
            null
    );

    private ElsewhereProtectionService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ElsewhereProtectionService::enforceRegionBarriers);
    }

    public static void onPlayerEntered(ServerPlayer player, BlockPos ruinPos) {
        get(player.level().getServer()).setRegion(player.getUUID(), ruinPos.getX() >> 4, ruinPos.getZ() >> 4);
    }

    public static void onPlayerReturned(ServerPlayer player) {
        get(player.level().getServer()).clearRegion(player.getUUID());
    }

    public static void onBlockPlaced(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (level.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            get(level.getServer()).setOwner(pos, player.getUUID());
        }
    }

    public static boolean mayBreak(ServerPlayer player, BlockPos pos) {
        if (!player.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) return true;
        return mayBreak(player.level().getServer(), player.getUUID(), pos);
    }

    public static boolean mayBreak(MinecraftServer server, UUID playerId, BlockPos pos) {
        return playerId.equals(get(server).owner(pos));
    }

    /** Shared ownership gate used by the BucketItem pickup redirect and GameTests. */
    public static ItemStack pickupBucket(BucketPickup pickup, LivingEntity user, LevelAccessor level,
                                         BlockPos pos, BlockState state) {
        if (user instanceof ServerPlayer player && level instanceof ServerLevel serverLevel
                && serverLevel.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)
                && !mayBreak(serverLevel.getServer(), player.getUUID(), pos)) {
            return ItemStack.EMPTY;
        }

        // Never pass a state from a protected/system block (for example the
        // virtual region barrier) into a liquid pickup implementation. LiquidBlock
        // reads its LEVEL property and would otherwise throw on an unrelated block.
        if (state.getBlock() != pickup) return ItemStack.EMPTY;

        ItemStack result = pickup.pickupBlock(user, level, pos, state);
        if (!result.isEmpty() && user instanceof ServerPlayer player && level instanceof ServerLevel serverLevel
                && serverLevel.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            onBlockBroken(player, pos, true);
        }
        return result;
    }

    public static void onBlockBroken(ServerPlayer player, BlockPos pos, boolean success) {
        if (success && player.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)
                && player.level() instanceof ServerLevel elsewhere
                && get(elsewhere.getServer()).removeOwner(pos, player.getUUID())) {
            ElsewhereReplicationService.onElsewherePlayerBlockRemoved(elsewhere, pos);
        }
    }

    public static void onSystemBlockRemoved(ServerLevel level, BlockPos pos) {
        if (level.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            get(level.getServer()).clearOwner(pos);
        }
    }

    public static void recordOwner(MinecraftServer server, BlockPos pos, UUID owner) {
        get(server).setOwner(pos, owner);
    }

    public static boolean isPlayerOwned(MinecraftServer server, BlockPos pos) {
        return get(server).owner(pos) != null;
    }

    public static boolean isInsideRegion(double x, double z, int centerChunkX, int centerChunkZ) {
        double minX = ((centerChunkX - 8) << 4) + 0.35D;
        double minZ = ((centerChunkZ - 8) << 4) + 0.35D;
        double maxX = ((centerChunkX + 9) << 4) - 0.35D;
        double maxZ = ((centerChunkZ + 9) << 4) - 0.35D;
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    private static ProtectionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DATA_TYPE);
    }

    private static void enforceRegionBarriers(MinecraftServer server) {
        ServerLevel elsewhere = server.getLevel(ElsewhereContent.ELSEWHERE_KEY);
        if (elsewhere == null) return;
        ProtectionData data = get(server);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) continue;
            Region region = data.region(player.getUUID());
            if (region == null) continue;
            if (isInsideRegion(player.getX(), player.getZ(), region.centerChunkX, region.centerChunkZ)) continue;

            double minX = ((region.centerChunkX - 8) << 4) + 0.35D;
            double minZ = ((region.centerChunkZ - 8) << 4) + 0.35D;
            double maxX = ((region.centerChunkX + 9) << 4) - 0.35D;
            double maxZ = ((region.centerChunkZ + 9) << 4) - 0.35D;
            double clampedX = Math.max(minX, Math.min(maxX, player.getX()));
            double clampedZ = Math.max(minZ, Math.min(maxZ, player.getZ()));
            player.teleportTo(elsewhere, clampedX, player.getY(), clampedZ,
                    Set.of(), player.getYRot(), player.getXRot(), false);
            elsewhere.sendParticles(ParticleTypes.PORTAL, clampedX, player.getY() + 1.0D,
                    clampedZ, 4, 0.18D, 0.25D, 0.18D, 0.0D);
        }
    }

    private record Region(int centerChunkX, int centerChunkZ) {}

    public static final class ProtectionData extends SavedData {
        private final Map<Long, UUID> blockOwners = new HashMap<>();
        private final Map<UUID, Region> playerRegions = new HashMap<>();

        public ProtectionData() {}

        public static ProtectionData fromEncoded(List<String> entries) {
            ProtectionData data = new ProtectionData();
            for (String entry : entries) {
                try {
                    String[] parts = entry.split("\\|");
                    if (parts.length == 3 && parts[0].equals("B")) {
                        data.blockOwners.put(Long.parseLong(parts[1]), UUID.fromString(parts[2]));
                    } else if (parts.length == 4 && parts[0].equals("P")) {
                        data.playerRegions.put(UUID.fromString(parts[1]),
                                new Region(Integer.parseInt(parts[2]), Integer.parseInt(parts[3])));
                    }
                } catch (RuntimeException exception) {
                    ArcaneVault.LOGGER.warn("[ArcaneVault/Elsewhere] ignored_invalid_protection_record value={}", entry);
                }
            }
            return data;
        }

        public List<String> encode() {
            List<String> entries = new ArrayList<>(blockOwners.size() + playerRegions.size());
            blockOwners.forEach((pos, owner) -> entries.add("B|" + pos + "|" + owner));
            playerRegions.forEach((player, region) -> entries.add(
                    "P|" + player + "|" + region.centerChunkX + "|" + region.centerChunkZ));
            return entries;
        }

        public UUID owner(BlockPos pos) {
            return blockOwners.get(pos.asLong());
        }

        public void setOwner(BlockPos pos, UUID owner) {
            UUID previous = blockOwners.put(pos.asLong(), owner);
            if (!owner.equals(previous)) setDirty();
        }

        public boolean removeOwner(BlockPos pos, UUID expectedOwner) {
            boolean removed = blockOwners.remove(pos.asLong(), expectedOwner);
            if (removed) setDirty();
            return removed;
        }

        public void clearOwner(BlockPos pos) {
            if (blockOwners.remove(pos.asLong()) != null) setDirty();
        }

        private Region region(UUID player) {
            return playerRegions.get(player);
        }

        private void setRegion(UUID player, int centerChunkX, int centerChunkZ) {
            Region next = new Region(centerChunkX, centerChunkZ);
            if (!next.equals(playerRegions.put(player, next))) setDirty();
        }

        private void clearRegion(UUID player) {
            if (playerRegions.remove(player) != null) setDirty();
        }
    }
}
