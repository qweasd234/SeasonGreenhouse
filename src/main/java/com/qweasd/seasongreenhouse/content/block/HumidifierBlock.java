package com.qweasd.seasongreenhouse.content.block;

import com.mojang.serialization.MapCodec;

public final class HumidifierBlock extends ClimateDeviceBlock {
    public static final MapCodec<HumidifierBlock> CODEC = simpleCodec(HumidifierBlock::new);

    public HumidifierBlock(Properties properties) {
        super(ClimateDeviceType.HUMIDIFIER, properties);
    }

    @Override
    public MapCodec<HumidifierBlock> codec() {
        return CODEC;
    }
}
