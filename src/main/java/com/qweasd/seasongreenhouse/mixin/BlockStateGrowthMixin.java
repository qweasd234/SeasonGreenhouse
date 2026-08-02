package com.qweasd.seasongreenhouse.mixin;

import com.qweasd.seasongreenhouse.greenhouse.GreenhouseCropRules;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseEnvironment;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseEnvironmentManager;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseGrowthController;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sereneseasons.init.ModFertility;

/** Adds complete extra random-tick attempts for greenhouse multipliers above 100%. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateGrowthMixin {
    @Inject(method = "randomTick", at = @At("TAIL"))
    private void addGreenhouseBonusGrowth(
        ServerLevel level,
        BlockPos pos,
        RandomSource random,
        CallbackInfo ci
    ) {
        if (GreenhouseGrowthController.isBonusTick()) return;

        BlockState state = (BlockState) (Object) this;
        if (!ModFertility.isCrop(state)) return;
        GreenhouseEnvironment environment = GreenhouseEnvironmentManager.find(level, pos);
        if (environment == null || !GreenhouseCropRules.canGrow(state, environment)) return;

        int bonusPercent = GreenhouseGrowthController.effectiveGrowthPercent(environment) - 100;
        if (bonusPercent <= 0) return;
        int extraTicks = bonusPercent / 100;
        if (random.nextInt(100) < bonusPercent % 100) extraTicks++;
        if (extraTicks == 0) return;

        int attempts = extraTicks;
        GreenhouseGrowthController.runBonusTicks(() -> {
            for (int attempt = 0; attempt < attempts; attempt++) {
                BlockState currentState = level.getBlockState(pos);
                if (!ModFertility.isCrop(currentState)) break;
                currentState.randomTick(level, pos, random);
            }
        });
    }
}
