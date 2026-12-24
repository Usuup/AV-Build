package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/** Five-point OUTLINE ray test shared by Broadwork server actions and client preview. */
public final class BroadworkVisibility {
    private static final double INSET = 0.04D;
    private BroadworkVisibility() {}

    public static boolean isVisible(Level level, Entity viewer, BlockPos origin, BlockPos candidate) {
        return origin.equals(candidate) || visibleSampleCount(level, viewer, candidate) > 0;
    }

    /** Number of center/four inset face-corner rays that reach the candidate. */
    public static int visibleSampleCount(Level level, Entity viewer, BlockPos candidate) {
        if (level == null || viewer == null || candidate == null || !level.hasChunkAt(candidate)) return 0;
        Vec3 eye = viewer.getEyePosition();
        Vec3 center = Vec3.atCenterOf(candidate);
        double dx = eye.x - center.x, dy = eye.y - center.y, dz = eye.z - center.z;
        double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
        Direction face = ax >= ay && ax >= az ? (dx < 0.0D ? Direction.WEST : Direction.EAST)
                : ay >= az ? (dy < 0.0D ? Direction.DOWN : Direction.UP)
                : (dz < 0.0D ? Direction.NORTH : Direction.SOUTH);
        int visible = 0;
        for (Vec3 sample : samplePoints(candidate, face)) {
            BlockHitResult hit = level.clip(new ClipContext(eye, sample,
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.of(viewer)));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(candidate)) visible++;
        }
        return visible;
    }

    private static List<Vec3> samplePoints(BlockPos p, Direction face) {
        double x0=p.getX()+INSET, x1=p.getX()+1.0-INSET;
        double y0=p.getY()+INSET, y1=p.getY()+1.0-INSET;
        double z0=p.getZ()+INSET, z1=p.getZ()+1.0-INSET;
        double xm=(x0+x1)*0.5D, ym=(y0+y1)*0.5D, zm=(z0+z1)*0.5D;
        return switch (face) {
            case DOWN -> List.of(new Vec3(xm,y0,zm),new Vec3(x0,y0,z0),new Vec3(x1,y0,z0),new Vec3(x1,y0,z1),new Vec3(x0,y0,z1));
            case UP -> List.of(new Vec3(xm,y1,zm),new Vec3(x0,y1,z0),new Vec3(x1,y1,z0),new Vec3(x1,y1,z1),new Vec3(x0,y1,z1));
            case NORTH -> List.of(new Vec3(xm,ym,z0),new Vec3(x0,y0,z0),new Vec3(x1,y0,z0),new Vec3(x1,y1,z0),new Vec3(x0,y1,z0));
            case SOUTH -> List.of(new Vec3(xm,ym,z1),new Vec3(x0,y0,z1),new Vec3(x1,y0,z1),new Vec3(x1,y1,z1),new Vec3(x0,y1,z1));
            case WEST -> List.of(new Vec3(x0,ym,zm),new Vec3(x0,y0,z0),new Vec3(x0,y0,z1),new Vec3(x0,y1,z1),new Vec3(x0,y1,z0));
            case EAST -> List.of(new Vec3(x1,ym,zm),new Vec3(x1,y0,z0),new Vec3(x1,y0,z1),new Vec3(x1,y1,z1),new Vec3(x1,y1,z0));
        };
    }
}
