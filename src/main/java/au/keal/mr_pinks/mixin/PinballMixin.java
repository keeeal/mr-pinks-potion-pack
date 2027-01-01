package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Perk;
import au.keal.mr_pinks.PotionPack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class PinballMixin {
    @Shadow private int autoJumpTime;

    @Inject(method = "move", at = @At("RETURN"))
    private void mrPinks$reflect(MoverType type, Vec3 incoming, CallbackInfo callback) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (type != MoverType.SELF
                || !player.horizontalCollision
                || !Perk.ELASTIC_COLLISION.on(player)
                || (player.input.shiftKeyDown && Perk.DAMPENING.on(player))) return;

        // Vanilla zeroes blocked axes. Reflect the actual incoming velocity before friction.
        Vec3 after = player.getDeltaMovement();
        double x = after.x == 0 ? -incoming.x : incoming.x;
        double z = after.z == 0 ? -incoming.z : incoming.z;
        if (x != 0 || z != 0) {
            autoJumpTime = 0;
            player.setData(PotionPack.PENDING_BOUNCE, PotionPack.Bounce.reflected(x, z));
        }
    }
}
