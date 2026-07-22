package com.qweasd.seasongreenhouse;

import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLE_FRAME_DETECTION = BUILDER
        .comment(
            "Whether a sealed greenhouse must contain glass connected to a valid frame network.",
            "When disabled, any space sealed by complete blocks can be a greenhouse."
        )
        .translation("seasongreenhouse.configuration.enableFrameDetection")
        .define("enableFrameDetection", true);

    public static final ModConfigSpec.BooleanValue REQUIRE_GROUNDED_FRAMES = BUILDER
        .comment(
            "Whether a valid frame network must have at least one frame block standing on solid ground.",
            "This option has no effect when frame detection is disabled."
        )
        .translation("seasongreenhouse.configuration.requireGroundedFrames")
        .define("requireGroundedFrames", true);

    public static final ModConfigSpec.IntValue GLASS_PLANE_RADIUS = BUILDER
        .comment(
            "Radius scanned from each greenhouse glass block on the XOY and YOZ planes.",
            "The actual plane side length is radius * 2 + 1. Default 5 produces 11x11 planes."
        )
        .translation("seasongreenhouse.configuration.glassPlaneRadius")
        .defineInRange("glassPlaneRadius", 5, 1, 15);

    public static final ModConfigSpec.IntValue FULL_LIGHT_GROWTH_PERCENT = BUILDER
        .comment(
            "Crop growth speed at 100% greenhouse light, as a percentage of normal speed.",
            "The actual multiplier scales linearly with the measured greenhouse light percentage."
        )
        .translation("seasongreenhouse.configuration.fullLightGrowthPercent")
        .defineInRange("fullLightGrowthPercent", 125, 0, 500);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> GLASS_BLOCKS = BUILDER
        .comment(
            "Block IDs or #tag IDs treated as greenhouse glass.",
            "Example: [\"minecraft:tinted_glass\", \"#modid:custom_glass\"]"
        )
        .translation("seasongreenhouse.configuration.glassBlocks")
        .defineListAllowEmpty(
            "glassBlocks",
            List.of("#c:glass_block"),
            () -> "minecraft:glass",
            Config::isValidBlockId
        );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> FRAME_BLOCKS = BUILDER
        .comment(
            "Block IDs or #tag IDs treated as greenhouse frames.",
            "Example: [\"minecraft:iron_bars\", \"#minecraft:doors\"]"
        )
        .translation("seasongreenhouse.configuration.frameBlocks")
        .defineListAllowEmpty(
            "frameBlocks",
            List.of("#seasongreenhouse:greenhouse_frames"),
            () -> "minecraft:oak_planks",
            Config::isValidBlockId
        );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> GROUND_BLOCKS = BUILDER
        .comment(
            "Block IDs or #tag IDs allowed to form the greenhouse floor.",
            "Configured ground blocks are only valid below the interior and never count as frames."
        )
        .translation("seasongreenhouse.configuration.groundBlocks")
        .defineListAllowEmpty(
            "groundBlocks",
            List.of("#minecraft:dirt", "#c:stones", "minecraft:farmland"),
            () -> "minecraft:farmland",
            Config::isValidBlockId
        );

    static final ModConfigSpec SPEC = BUILDER.build();

    private static volatile List<? extends String> cachedGlassIds = List.of();
    private static volatile BlockMatcher cachedGlassMatcher = BlockMatcher.EMPTY;
    private static volatile List<? extends String> cachedFrameIds = List.of();
    private static volatile BlockMatcher cachedFrameMatcher = BlockMatcher.EMPTY;
    private static volatile List<? extends String> cachedGroundIds = List.of();
    private static volatile BlockMatcher cachedGroundMatcher = BlockMatcher.EMPTY;

    private Config() {
    }

    public static int glassPlaneRadius() {
        return GLASS_PLANE_RADIUS.getAsInt();
    }

    public static int fullLightGrowthPercent() {
        return FULL_LIGHT_GROWTH_PERCENT.getAsInt();
    }

    public static boolean frameDetectionEnabled() {
        return ENABLE_FRAME_DETECTION.getAsBoolean();
    }

    public static boolean groundedFramesRequired() {
        return REQUIRE_GROUNDED_FRAMES.getAsBoolean();
    }

    public static boolean isGlass(BlockState state) {
        List<? extends String> ids = GLASS_BLOCKS.get();
        if (!ids.equals(cachedGlassIds)) {
            synchronized (Config.class) {
                if (!ids.equals(cachedGlassIds)) {
                    cachedGlassMatcher = resolveBlocks(ids);
                    cachedGlassIds = List.copyOf(ids);
                }
            }
        }
        return cachedGlassMatcher.matches(state);
    }

    public static boolean isFrame(BlockState state) {
        List<? extends String> ids = FRAME_BLOCKS.get();
        if (!ids.equals(cachedFrameIds)) {
            synchronized (Config.class) {
                if (!ids.equals(cachedFrameIds)) {
                    cachedFrameMatcher = resolveBlocks(ids);
                    cachedFrameIds = List.copyOf(ids);
                }
            }
        }
        return cachedFrameMatcher.matches(state);
    }

    public static boolean isGround(BlockState state) {
        List<? extends String> ids = GROUND_BLOCKS.get();
        if (!ids.equals(cachedGroundIds)) {
            synchronized (Config.class) {
                if (!ids.equals(cachedGroundIds)) {
                    cachedGroundMatcher = resolveBlocks(ids);
                    cachedGroundIds = List.copyOf(ids);
                }
            }
        }
        return cachedGroundMatcher.matches(state);
    }

    private static BlockMatcher resolveBlocks(List<? extends String> ids) {
        Set<Block> blocks = new HashSet<>();
        List<TagKey<Block>> tags = new ArrayList<>();
        for (String value : ids) {
            boolean tag = value.startsWith("#");
            ResourceLocation id = ResourceLocation.tryParse(tag ? value.substring(1) : value);
            if (id != null) {
                if (tag) {
                    tags.add(TagKey.create(Registries.BLOCK, id));
                } else {
                    BuiltInRegistries.BLOCK.getOptional(id).ifPresent(blocks::add);
                }
            }
        }
        return new BlockMatcher(Set.copyOf(blocks), List.copyOf(tags));
    }

    private static boolean isValidBlockId(Object value) {
        if (!(value instanceof String id) || id.isBlank() || id.equals("#")) {
            return false;
        }
        return ResourceLocation.tryParse(id.startsWith("#") ? id.substring(1) : id) != null;
    }

    private record BlockMatcher(Set<Block> blocks, List<TagKey<Block>> tags) {
        private static final BlockMatcher EMPTY = new BlockMatcher(Set.of(), List.of());

        private boolean matches(BlockState state) {
            if (blocks.contains(state.getBlock())) {
                return true;
            }
            for (TagKey<Block> tag : tags) {
                if (state.is(tag)) {
                    return true;
                }
            }
            return false;
        }
    }
}
