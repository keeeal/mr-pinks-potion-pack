package au.keal.mr_pinks;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;

public final class Bulldozer {
    public static boolean breakable(BlockState state) {
        return !state.hasBlockEntity()
                && (state.is(BlockTags.LEAVES)
                        || state.is(BlockTags.DIRT)
                        || state.is(BlockTags.SAND)
                        || state.is(Blocks.GLASS)
                        || state.is(Blocks.GLASS_PANE)
                        || state.is(Blocks.COBWEB));
    }

    public static boolean predict(Player player, BlockPos pos) {
        return Perk.BULLDOZER.on(player)
                && !player.isPassenger()
                && !player.isCreative()
                && !player.isSpectator()
                && player.getAbilities().mayBuild
                && PotionPack.BULLDOZE.get()
                && player.level().mayInteract(player, pos);
    }

    public static boolean destroy(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        return breakable(state)
                && state.getDestroySpeed(level, pos) >= 0
                && level.mayInteract(player, pos)
                && level.getWorldBorder().isWithinBounds(pos)
                && player.gameMode.destroyBlock(pos)
                && level.getBlockState(pos).getBlock() != state.getBlock()
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    public static void clearPath(ServerPlayer player, Vec3 delta) {
        if (!Perk.BULLDOZER.on(player)
                || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL
                || !PotionPack.BULLDOZE.get()
                || player.isPassenger()
                || delta.horizontalDistanceSqr() == 0
                || delta.lengthSqr() > 16) return;

        // Follow vanilla's Y-first movement, then the larger horizontal component.
        var box = player.getBoundingBox();
        if (delta.y != 0) {
            double y =
                    Shapes.collide(
                            Axis.Y,
                            box,
                            player.level()
                                    .getBlockCollisions(player, box.expandTowards(0, delta.y, 0)),
                            delta.y);
            box = box.move(0, y, 0);
        }
        if (Math.abs(delta.x) >= Math.abs(delta.z)) {
            box = sweep(player, box, Axis.X, delta.x);
            sweep(player, box, Axis.Z, delta.z);
        } else {
            box = sweep(player, box, Axis.Z, delta.z);
            sweep(player, box, Axis.X, delta.x);
        }
    }

    private record Hit(BlockPos pos, double distance) {}

    private static AABB sweep(ServerPlayer player, AABB box, Axis axis, double amount) {
        if (amount == 0) return box;
        var level = player.level();
        var path = box.expandTowards(Vec3.ZERO.with(axis, amount));
        var hits = new ArrayList<Hit>();
        var context = CollisionContext.of(player);
        for (var pos :
                BlockPos.betweenClosed(
                        BlockPos.containing(path.minX, path.minY, path.minZ),
                        BlockPos.containing(path.maxX, path.maxY, path.maxZ))) {
            var state = level.getBlockState(pos);
            // Cobwebs have no collision shape, but touching any part of the block counts.
            var shape =
                    state.is(Blocks.COBWEB)
                            ? Shapes.block()
                            : state.getCollisionShape(level, pos, context);
            if (shape.isEmpty()) continue;
            double distance =
                    shape.move(pos.getX(), pos.getY(), pos.getZ()).collide(axis, box, amount);
            if (distance != amount) hits.add(new Hit(pos.immutable(), distance));
        }
        hits.sort(Comparator.comparingDouble(hit -> Math.abs(hit.distance)));
        for (var hit : hits) {
            var pos = hit.pos;
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (destroy(player, pos)) continue;
            return box.move(Vec3.ZERO.with(axis, hit.distance));
        }
        return box.move(Vec3.ZERO.with(axis, amount));
    }
}
