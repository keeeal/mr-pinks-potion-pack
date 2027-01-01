package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Bulldozer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class BulldozerMixin {
    @Inject(method = "move", at = @At("HEAD"))
    private void mrPinks$clearPath(MoverType type, Vec3 delta, CallbackInfo callback) {
        if (type == MoverType.PLAYER && (Object) this instanceof ServerPlayer player)
            Bulldozer.clearPath(player, delta);
    }
}
