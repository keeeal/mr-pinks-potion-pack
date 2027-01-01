package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Perk;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LavaStrideMixin {
    @Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
    private void standOnLava(FluidState fluid, CallbackInfoReturnable<Boolean> result) {
        var entity = (LivingEntity) (Object) this;
        if ((fluid.is(FluidTags.LAVA) && Perk.LAVA_STRIDE.on(entity))
                || (fluid.is(FluidTags.WATER)
                        && Perk.SURFACE_TENSION.on(entity)
                        && entity.getKnownMovement().horizontalDistance() > .12))
            result.setReturnValue(true);
    }
}
