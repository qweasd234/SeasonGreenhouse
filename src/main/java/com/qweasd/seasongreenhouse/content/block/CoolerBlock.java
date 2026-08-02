package com.qweasd.seasongreenhouse.content.block;

import com.mojang.serialization.MapCodec;

public final class CoolerBlock extends ClimateDeviceBlock {
    public static final MapCodec<CoolerBlock> CODEC = simpleCodec(CoolerBlock::new);

    public CoolerBlock(Properties properties) {
        super(ClimateDeviceType.COOLER, properties);
    }

    @Override
    public MapCodec<CoolerBlock> codec() {
        return CODEC;
    }
}
