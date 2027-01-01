package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Bulldozer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WebBlock.class)
abstract class WebMixin {
    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void mrPinks$clearWeb(
            BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo callback) {
        if (!(entity instanceof Player player) || !Bulldozer.predict(player, pos)) return;
        if (player.isLocalPlayer()
                || player instanceof ServerPlayer server && Bulldozer.destroy(server, pos))
            callback.cancel();
    }
}
