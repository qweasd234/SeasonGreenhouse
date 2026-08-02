package com.qweasd.seasongreenhouse.greenhouse;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Maps greenhouse temperature and humidity to Serene Seasons crop tags. */
public final class GreenhouseCropRules {
    public static final int SPRING = 1;
    public static final int SUMMER = 2;
    public static final int AUTUMN = 4;
    public static final int WINTER = 8;
    private static final TagKey<Block> SPRING_CROPS = seasonTag("spring_crops");
    private static final TagKey<Block> SUMMER_CROPS = seasonTag("summer_crops");
    private static final TagKey<Block> AUTUMN_CROPS = seasonTag("autumn_crops");
    private static final TagKey<Block> WINTER_CROPS = seasonTag("winter_crops");
    private static final TagKey<Block> YEAR_ROUND_CROPS = seasonTag("year_round_crops");

    private GreenhouseCropRules() {
    }

    public static boolean canGrow(BlockState crop, GreenhouseEnvironment environment) {
        if (crop.is(YEAR_ROUND_CROPS)) return true;
        int mask = seasonMask(environment.temperature(), environment.humidity());
        boolean seasonal = false;
        if (crop.is(SPRING_CROPS)) { seasonal = true; if ((mask & SPRING) != 0) return true; }
        if (crop.is(SUMMER_CROPS)) { seasonal = true; if ((mask & SUMMER) != 0) return true; }
        if (crop.is(AUTUMN_CROPS)) { seasonal = true; if ((mask & AUTUMN) != 0) return true; }
        if (crop.is(WINTER_CROPS)) { seasonal = true; if ((mask & WINTER) != 0) return true; }
        return !seasonal;
    }

    public static int seasonMask(float temperature, float humidity) {
        int mask = 0;
        for (GreenhouseTargetSeason season : GreenhouseTargetSeason.values()) {
            if (season.accepts(temperature, humidity)) mask |= season.mask();
        }
        return mask;
    }

    private static TagKey<Block> seasonTag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("sereneseasons", path));
    }
}
