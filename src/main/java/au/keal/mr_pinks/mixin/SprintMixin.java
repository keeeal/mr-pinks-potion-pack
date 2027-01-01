package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Perk;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ServerPlayer.class)
abstract class SprintMixin {
    @ModifyArg(
            method = "checkMovementStatistics",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;causeFoodExhaustion(F)V",
                            ordinal = 3),
            index = 0)
    private float mrPinks$sprintCost(float cost) {
        return Perk.SECOND_WIND.on((ServerPlayer) (Object) this) ? 0 : cost;
    }
}
