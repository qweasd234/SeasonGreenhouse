package com.qweasd.seasongreenhouse.mixin;

import com.qweasd.seasongreenhouse.GreenhouseDetector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
    targets = "sereneseasons.season.SeasonalCropGrowthHandler",
    remap = false
)
public abstract class SeasonalCropGrowthHandlerMixin {
    @Inject(
        method = "isGlassAboveBlock",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private static void useSealedGreenhouseDetection(
        Level level,
        BlockPos cropPos,
        CallbackInfoReturnable<Boolean> cir
    ) {
        cir.setReturnValue(GreenhouseDetector.isGreenhouse(level, cropPos));
    }
}
