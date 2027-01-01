package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Perk;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class RapidSwingMixin {
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void mrPinks$swingDuration(CallbackInfoReturnable<Integer> result) {
        if (!((Object) this instanceof Player player)) return;
        int multiplier = Perk.strikeMultiplier(player);
        if (multiplier > 1)
            result.setReturnValue(
                    Math.max(1, Math.round((float) result.getReturnValueI() / multiplier)));
    }

    // Vanilla interpolates between two zeroes when a swing finishes in one tick.
    @Inject(method = "getAttackAnim", at = @At("HEAD"), cancellable = true)
    private void mrPinks$animateFastSwing(float partialTick, CallbackInfoReturnable<Float> result) {
        if ((Object) this instanceof Player player
                && player.swinging
                && Perk.RAPID_STRIKES.on(player)
                && player.getCurrentSwingDuration() == 1) result.setReturnValue(partialTick);
    }
}
