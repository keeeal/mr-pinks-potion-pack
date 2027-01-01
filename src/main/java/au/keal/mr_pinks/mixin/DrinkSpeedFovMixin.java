package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Mix;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractClientPlayer.class)
abstract class DrinkSpeedFovMixin {
    @Redirect(
            method = "getFieldOfViewModifier",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/AbstractClientPlayer;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double mrPinks$ignoreDrinkSpeed(
            AbstractClientPlayer player, Holder<Attribute> attribute) {
        double speed = player.getAttributeValue(attribute);
        var boost = player.getEffect(MobEffects.MOVEMENT_SPEED);
        if (attribute != Attributes.MOVEMENT_SPEED
                || boost == null
                || !boost.isAmbient()
                || boost.isVisible()
                || Mix.active(player) == null) return speed;
        return speed / (1 + .2 * (boost.getAmplifier() + 1));
    }
}
