package com.qweasd.seasongreenhouse.content.block;

import com.mojang.serialization.MapCodec;

public final class FireplaceBlock extends ClimateDeviceBlock {
    public static final MapCodec<FireplaceBlock> CODEC = simpleCodec(FireplaceBlock::new);

    public FireplaceBlock(Properties properties) {
        super(ClimateDeviceType.FIREPLACE, properties);
    }

    @Override
    public MapCodec<FireplaceBlock> codec() {
        return CODEC;
    }
}
