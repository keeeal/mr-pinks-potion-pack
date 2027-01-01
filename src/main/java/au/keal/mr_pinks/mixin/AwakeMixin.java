package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Combat;
import au.keal.mr_pinks.Perk;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class AwakeMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void highlightTargets(Entity entity, CallbackInfoReturnable<Boolean> result) {
        var player = Minecraft.getInstance().player;
        if (player != null
                && Combat.isTarget(player, entity)
                && player.distanceToSqr(entity) <= 24 * 24
                && Perk.ENEMY_SENSE.on(player)) {
            result.setReturnValue(true);
        }
    }
}
