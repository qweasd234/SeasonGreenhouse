package com.qweasd.seasongreenhouse.mixin;

import com.qweasd.seasongreenhouse.greenhouse.GreenhouseCropRules;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseEnvironment;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseEnvironmentManager;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseGrowthController;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sereneseasons.init.ModFertility;

@Mixin(
    targets = "sereneseasons.season.SeasonalCropGrowthHandler",
    remap = false
)
public abstract class SeasonalCropGrowthHandlerMixin {
    @Inject(
        method = "onCropGrowth",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private static void applyGreenhouseEnvironment(
        Level level,
        BlockPos cropPos,
        BlockState cropState,
        org.spongepowered.asm.mixin.injection.callback.CallbackInfo cropGrowthCallback,
        org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci
    ) {
        if (!ModFertility.isCrop(cropState)) return;
        GreenhouseEnvironment environment = GreenhouseEnvironmentManager.find(level, cropPos);
        if (environment == null) return;
        int growthPercent = GreenhouseGrowthController.effectiveGrowthPercent(environment);
        if (!GreenhouseCropRules.canGrow(cropState, environment)
            || growthPercent <= 0
            || (growthPercent < 100 && level.getRandom().nextInt(100) >= growthPercent)) {
            cropGrowthCallback.cancel();
            ci.cancel();
        }
    }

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
        GreenhouseEnvironment environment = GreenhouseEnvironmentManager.find(level, cropPos);
        cir.setReturnValue(environment != null
            && GreenhouseCropRules.canGrow(level.getBlockState(cropPos), environment));
    }
}
