package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Perk;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class RapidAttackMixin {
    @Shadow
    private boolean startAttack() {
        throw new AssertionError();
    }

    @Inject(method = "continueAttack", at = @At("TAIL"))
    private void mrPinks$repeatAttack(boolean held, CallbackInfo callback) {
        var game = (Minecraft) (Object) this;
        var player = game.player;
        if (held
                && game.hitResult instanceof EntityHitResult
                && player != null
                && !player.isUsingItem()
                && !player.isSpectator()
                && Perk.RAPID_STRIKES.on(player)
                && player.getAttackStrengthScale(0) >= 1) startAttack();
    }
}
