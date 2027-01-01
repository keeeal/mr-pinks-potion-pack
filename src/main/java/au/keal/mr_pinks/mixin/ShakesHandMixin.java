package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Perk;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ShakesHandMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void mrPinks$shakeHands(
            float partialTick,
            PoseStack pose,
            MultiBufferSource.BufferSource buffers,
            LocalPlayer player,
            int light,
            CallbackInfo callback) {
        pose.pushPose();
        var instance = player.getEffect(Perk.SHAKES.effect);
        if (instance == null) return;

        double time = (player.tickCount + partialTick) * 2.0;
        double amplitude = Math.clamp(0.24 * instance.getAmplifier(), 0.10, 1.44);
        float yaw =
                (float)
                        (Math.sin(time * 2.71) * amplitude
                                + Math.sin(time * 4.13 + 1.7) * amplitude * 0.35);
        float pitch =
                (float)
                        (Math.sin(time * 3.37 + 0.8) * amplitude
                                + Math.sin(time * 5.21) * amplitude * 0.28);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees((float) (Math.sin(time * 2.23) * amplitude * 0.35)));
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void mrPinks$restorePose(
            float partialTick,
            PoseStack pose,
            MultiBufferSource.BufferSource buffers,
            LocalPlayer player,
            int light,
            CallbackInfo callback) {
        pose.popPose();
    }
}
