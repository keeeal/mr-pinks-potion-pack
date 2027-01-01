package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Perk;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class InertiaMixin {
    @Inject(method = "shouldDiscardFriction", at = @At("HEAD"), cancellable = true)
    private void mrPinks$slide(CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof LocalPlayer p
                && Perk.ZERO_FRICTION.on(p)
                && !p.isInWater()
                && !p.isPassenger()
                && !p.getAbilities().flying
                && !p.isSpectator()) result.setReturnValue(true);
    }
}
