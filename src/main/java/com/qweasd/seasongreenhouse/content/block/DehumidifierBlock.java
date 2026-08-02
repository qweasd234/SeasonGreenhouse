package com.qweasd.seasongreenhouse.content.block;

import com.mojang.serialization.MapCodec;

public final class DehumidifierBlock extends ClimateDeviceBlock {
    public static final MapCodec<DehumidifierBlock> CODEC = simpleCodec(DehumidifierBlock::new);

    public DehumidifierBlock(Properties properties) {
        super(ClimateDeviceType.DEHUMIDIFIER, properties);
    }

    @Override
    public MapCodec<DehumidifierBlock> codec() {
        return CODEC;
    }
}
