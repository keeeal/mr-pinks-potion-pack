package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Perk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class RapidMiningMixin {
    @Shadow private int destroyDelay;

    @Inject(method = "continueDestroyBlock", at = @At("HEAD"))
    private void mrPinks$shortenDelay(
            BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> result) {
        var player = Minecraft.getInstance().player;
        // Vanilla consumes one tick of the delay immediately after this hook.
        if (destroyDelay > 0 && player != null)
            destroyDelay = Math.max(0, destroyDelay - (Perk.strikeMultiplier(player) - 1));
    }
}
