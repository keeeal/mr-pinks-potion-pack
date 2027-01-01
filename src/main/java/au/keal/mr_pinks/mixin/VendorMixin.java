package au.keal.mr_pinks.mixin;

import au.keal.mr_pinks.Vendor;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Villager.class)
abstract class VendorMixin {
    @Inject(
            method = {"updateSpecialPrices", "restock", "catchUpDemand"},
            at = @At("HEAD"),
            cancellable = true)
    private void keepFixedOffer(CallbackInfo callback) {
        if (Vendor.isVendor((Villager) (Object) this)) callback.cancel();
    }

    @Inject(method = "canRestock", at = @At("HEAD"), cancellable = true)
    private void disableWorkstationRestock(CallbackInfoReturnable<Boolean> callback) {
        if (Vendor.isVendor((Villager) (Object) this)) callback.setReturnValue(false);
    }
}
