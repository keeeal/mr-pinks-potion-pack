package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Bulldozer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class SoftBlockMixin {
    @Inject(
            method =
                    "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"),
            cancellable = true)
    private void mrPinks$predictBreak(
            BlockGetter level,
            BlockPos pos,
            CollisionContext context,
            CallbackInfoReturnable<VoxelShape> result) {
        if (context instanceof EntityCollisionContext collision
                && collision.getEntity() instanceof Player player
                && player.isLocalPlayer()
                && pos.getY() + 1 > player.getY()
                && pos.getY() < player.getBoundingBox().maxY
                && Bulldozer.predict(player, pos)
                && Bulldozer.breakable((BlockState) (Object) this))
            result.setReturnValue(Shapes.empty());
    }
}
