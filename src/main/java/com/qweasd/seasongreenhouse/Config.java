package com.qweasd.seasongreenhouse;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue GLASS_PLANE_RADIUS = BUILDER
        .comment(
            "Radius scanned from each greenhouse glass block on the XOY and YOZ planes.",
            "The actual plane side length is radius * 2 + 1. Default 5 produces 11x11 planes."
        )
        .defineInRange("glassPlaneRadius", 5, 1, 15);

    static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }

    public static int glassPlaneSize() {
        return GLASS_PLANE_RADIUS.getAsInt() * 2 + 1;
    }
}