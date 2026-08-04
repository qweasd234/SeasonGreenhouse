package com.qweasd.seasongreenhouse.config;

import com.qweasd.seasongreenhouse.content.block.ClimateDeviceType;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseSeasonProfile;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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

    public static final ModConfigSpec.BooleanValue ENABLE_AUTOMATIC_CLIMATE_ADJUSTMENT = BUILDER
        .comment(
            "Whether greenhouse temperature and humidity naturally approach the biome climate.",
            "When disabled, seasonal baseline temperature changes still apply, but only configured blocks and running devices provide additional adjustment."
        )
        .translation("seasongreenhouse.configuration.enableAutomaticClimateAdjustment")
        .define("enableAutomaticClimateAdjustment", true);

    private static final List<String> DEFAULT_CUSTOM_SEASONS = List.of(
        "spring=10.0,24.0,45.0,90.0",
        "summer=22.0,45.0,30.0,85.0",
        "autumn=8.0,25.0,30.0,75.0",
        "winter=-10.0,12.0,20.0,80.0"
    );
    private static final List<GreenhouseSeasonProfile> DEFAULT_SEASON_PROFILES = resolveSeasonProfiles(
        DEFAULT_CUSTOM_SEASONS
    );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> CUSTOM_SEASONS = BUILDER
        .comment(
            "Custom greenhouse seasons formatted as name=min_temperature,max_temperature,min_humidity,max_humidity.",
            "Names must be unique. The built-in spring, summer, autumn and winter names retain localized labels and crop mappings.",
            "Example: [\"spring=10,24,45,90\", \"monsoon=24,34,75,100\"]"
        )
        .translation("seasongreenhouse.configuration.customSeasons")
        .defineListAllowEmpty(
            "customSeasons",
            DEFAULT_CUSTOM_SEASONS,
            () -> "custom=10.0,25.0,40.0,80.0",
            Config::isValidSeasonProfile
        );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> HEATING_BLOCKS = blockEffectList(
        "heatingBlocks",
        "Blocks that increase greenhouse temperature, formatted as block_or_#tag=degrees.",
        "seasongreenhouse.configuration.heatingBlocks",
        List.of(
            "minecraft:lava=4.0",
            "minecraft:magma_block=2.0",
            "minecraft:campfire=2.0",
            "minecraft:soul_campfire=2.0",
            "minecraft:fire=1.0",
            "minecraft:soul_fire=1.0"
        )
    );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> COOLING_BLOCKS = blockEffectList(
        "coolingBlocks",
        "Blocks that decrease greenhouse temperature, formatted as block_or_#tag=degrees.",
        "seasongreenhouse.configuration.coolingBlocks",
        List.of(
            "minecraft:ice=1.0",
            "minecraft:packed_ice=2.0",
            "minecraft:blue_ice=3.0",
            "minecraft:snow_block=1.0",
            "minecraft:powder_snow=1.0"
        )
    );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> HUMIDIFYING_BLOCKS = blockEffectList(
        "humidifyingBlocks",
        "Blocks that increase greenhouse humidity, formatted as block_or_#tag=percentage_points.",
        "seasongreenhouse.configuration.humidifyingBlocks",
        List.of(
            "minecraft:water=5.0",
            "minecraft:wet_sponge=10.0"
        )
    );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> DEHUMIDIFYING_BLOCKS = blockEffectList(
        "dehumidifyingBlocks",
        "Blocks that decrease greenhouse humidity, formatted as block_or_#tag=percentage_points.",
        "seasongreenhouse.configuration.dehumidifyingBlocks",
        List.of("minecraft:sponge=10.0")
    );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> FIREPLACE_CONSUMABLES = itemDurationList(
        "fireplaceConsumables",
        "Items consumed by the fireplace, formatted as item_or_#tag=base_duration_ticks.",
        "seasongreenhouse.configuration.fireplaceConsumables",
        List.of(
            "minecraft:coal=1600",
            "minecraft:charcoal=1600",
            "minecraft:blaze_rod=2400",
            "minecraft:dried_kelp_block=4000"
        )
    );
    public static final ModConfigSpec.IntValue FIREPLACE_TEMPERATURE_CHANGE = deviceEffect(
        "fireplaceTemperatureChange", 32, "seasongreenhouse.configuration.fireplaceTemperatureChange"
    );
    public static final ModConfigSpec.IntValue FIREPLACE_NORMAL_CONSUMPTION_ADJUSTMENT = consumptionBaseline(
        "fireplaceNormalConsumptionAdjustment",
        "seasongreenhouse.configuration.fireplaceNormalConsumptionAdjustment"
    );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> HUMIDIFIER_CONSUMABLES = itemDurationList(
        "humidifierConsumables",
        "Humidifier water duration, formatted as item_or_#tag=base_duration_ticks. The water-bucket entry controls how long each 1000 mB lasts.",
        "seasongreenhouse.configuration.humidifierConsumables",
        List.of("minecraft:water_bucket=1200")
    );
    public static final ModConfigSpec.IntValue HUMIDIFIER_TANK_CAPACITY = BUILDER
        .comment("Humidifier internal water-tank capacity in millibuckets. One water bucket contains 1000 mB.")
        .translation("seasongreenhouse.configuration.humidifierTankCapacity")
        .defineInRange("humidifierTankCapacity", 4000, 1000, 1_000_000);
    public static final ModConfigSpec.IntValue HUMIDIFIER_HUMIDITY_CHANGE = deviceEffect(
        "humidifierHumidityChange", 32, "seasongreenhouse.configuration.humidifierHumidityChange"
    );
    public static final ModConfigSpec.IntValue HUMIDIFIER_NORMAL_CONSUMPTION_ADJUSTMENT = consumptionBaseline(
        "humidifierNormalConsumptionAdjustment",
        "seasongreenhouse.configuration.humidifierNormalConsumptionAdjustment"
    );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> DEHUMIDIFIER_CONSUMABLES = itemDurationList(
        "dehumidifierConsumables",
        "Items consumed by the dehumidifier, formatted as item_or_#tag=base_duration_ticks.",
        "seasongreenhouse.configuration.dehumidifierConsumables",
        List.of(
            "minecraft:coal=1600",
            "minecraft:charcoal=1600",
            "minecraft:blaze_rod=2400",
            "minecraft:dried_kelp_block=4000"
        )
    );
    public static final ModConfigSpec.IntValue DEHUMIDIFIER_HUMIDITY_CHANGE = deviceEffect(
        "dehumidifierHumidityChange", 32, "seasongreenhouse.configuration.dehumidifierHumidityChange"
    );
    public static final ModConfigSpec.IntValue DEHUMIDIFIER_NORMAL_CONSUMPTION_ADJUSTMENT = consumptionBaseline(
        "dehumidifierNormalConsumptionAdjustment",
        "seasongreenhouse.configuration.dehumidifierNormalConsumptionAdjustment"
    );

    public static final ModConfigSpec.ConfigValue<List<? extends String>> COOLER_CONSUMABLES = itemDurationList(
        "coolerConsumables",
        "Items consumed by the cooler, formatted as item_or_#tag=base_duration_ticks.",
        "seasongreenhouse.configuration.coolerConsumables",
        List.of(
            "minecraft:snow_block=600",
            "minecraft:ice=1200",
            "minecraft:powder_snow_bucket=1200",
            "minecraft:packed_ice=2400",
            "minecraft:blue_ice=4800"
        )
    );
    public static final ModConfigSpec.IntValue COOLER_TEMPERATURE_CHANGE = deviceEffect(
        "coolerTemperatureChange", 32, "seasongreenhouse.configuration.coolerTemperatureChange"
    );
    public static final ModConfigSpec.IntValue COOLER_NORMAL_CONSUMPTION_ADJUSTMENT = consumptionBaseline(
        "coolerNormalConsumptionAdjustment",
        "seasongreenhouse.configuration.coolerNormalConsumptionAdjustment"
    );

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

    public static final ModConfigSpec SPEC = BUILDER.build();

    private static volatile List<? extends String> cachedGlassIds = List.of();
    private static volatile BlockMatcher cachedGlassMatcher = BlockMatcher.EMPTY;
    private static volatile List<? extends String> cachedFrameIds = List.of();
    private static volatile BlockMatcher cachedFrameMatcher = BlockMatcher.EMPTY;
    private static volatile List<? extends String> cachedGroundIds = List.of();
    private static volatile BlockMatcher cachedGroundMatcher = BlockMatcher.EMPTY;
    private static volatile List<? extends String> cachedHeatingBlocks = List.of();
    private static volatile BlockEffectMatcher cachedHeatingMatcher = BlockEffectMatcher.EMPTY;
    private static volatile List<? extends String> cachedCoolingBlocks = List.of();
    private static volatile BlockEffectMatcher cachedCoolingMatcher = BlockEffectMatcher.EMPTY;
    private static volatile List<? extends String> cachedHumidifyingBlocks = List.of();
    private static volatile BlockEffectMatcher cachedHumidifyingMatcher = BlockEffectMatcher.EMPTY;
    private static volatile List<? extends String> cachedDehumidifyingBlocks = List.of();
    private static volatile BlockEffectMatcher cachedDehumidifyingMatcher = BlockEffectMatcher.EMPTY;
    private static volatile List<? extends String> cachedCustomSeasonEntries = List.of();
    private static volatile List<GreenhouseSeasonProfile> cachedCustomSeasons = List.of();

    private Config() {
    }

    public static int glassPlaneRadius() {
        return GLASS_PLANE_RADIUS.getAsInt();
    }

    public static int fullLightGrowthPercent() {
        return FULL_LIGHT_GROWTH_PERCENT.getAsInt();
    }

    public static boolean automaticClimateAdjustmentEnabled() {
        return ENABLE_AUTOMATIC_CLIMATE_ADJUSTMENT.getAsBoolean();
    }

    public static int deviceOperationDuration(ClimateDeviceType type, ItemStack stack) {
        List<? extends String> entries = switch (type) {
            case FIREPLACE -> FIREPLACE_CONSUMABLES.get();
            case HUMIDIFIER -> HUMIDIFIER_CONSUMABLES.get();
            case DEHUMIDIFIER -> DEHUMIDIFIER_CONSUMABLES.get();
            case COOLER -> COOLER_CONSUMABLES.get();
        };
        for (String entry : entries) {
            ParsedItemDuration parsed = parseItemDuration(entry);
            if (parsed == null || parsed.tag()) continue;
            Item item = BuiltInRegistries.ITEM.getOptional(parsed.id()).orElse(null);
            if (item != null && stack.is(item)) return parsed.duration();
        }
        for (String entry : entries) {
            ParsedItemDuration parsed = parseItemDuration(entry);
            if (parsed != null
                && parsed.tag()
                && stack.is(TagKey.create(Registries.ITEM, parsed.id()))) {
                return parsed.duration();
            }
        }
        return 0;
    }

    public static int deviceMaximumAdjustment(ClimateDeviceType type) {
        return deviceAdjustmentLimit(type);
    }

    public static int humidifierTankCapacity() {
        return HUMIDIFIER_TANK_CAPACITY.getAsInt();
    }

    public static int deviceNormalConsumptionAdjustment(ClimateDeviceType type) {
        return switch (type) {
            case FIREPLACE -> FIREPLACE_NORMAL_CONSUMPTION_ADJUSTMENT.getAsInt();
            case HUMIDIFIER -> HUMIDIFIER_NORMAL_CONSUMPTION_ADJUSTMENT.getAsInt();
            case DEHUMIDIFIER -> DEHUMIDIFIER_NORMAL_CONSUMPTION_ADJUSTMENT.getAsInt();
            case COOLER -> COOLER_NORMAL_CONSUMPTION_ADJUSTMENT.getAsInt();
        };
    }

    public static double deviceConsumptionMultiplier(ClimateDeviceType type, int adjustment) {
        if (adjustment <= 0) {
            return 0.0D;
        }

        double ratio = (double) adjustment / deviceNormalConsumptionAdjustment(type);
        return Math.min(16.0D, 0.25D + 0.75D * Math.pow(ratio, 1.5D));
    }

    public static float deviceTemperatureChange(ClimateDeviceType type, int adjustment) {
        int magnitude = clampedAdjustment(type, adjustment);
        return switch (type) {
            case FIREPLACE -> magnitude;
            case COOLER -> -magnitude;
            case HUMIDIFIER, DEHUMIDIFIER -> 0.0F;
        };
    }

    public static float deviceHumidityChange(ClimateDeviceType type, int adjustment) {
        int magnitude = clampedAdjustment(type, adjustment);
        return switch (type) {
            case HUMIDIFIER -> magnitude;
            case DEHUMIDIFIER -> -magnitude;
            case FIREPLACE, COOLER -> 0.0F;
        };
    }

    private static int deviceAdjustmentLimit(ClimateDeviceType type) {
        return switch (type) {
            case FIREPLACE -> FIREPLACE_TEMPERATURE_CHANGE.getAsInt();
            case HUMIDIFIER -> HUMIDIFIER_HUMIDITY_CHANGE.getAsInt();
            case DEHUMIDIFIER -> DEHUMIDIFIER_HUMIDITY_CHANGE.getAsInt();
            case COOLER -> COOLER_TEMPERATURE_CHANGE.getAsInt();
        };
    }

    private static int clampedAdjustment(ClimateDeviceType type, int adjustment) {
        return Math.max(0, Math.min(deviceAdjustmentLimit(type), adjustment));
    }

    public static List<GreenhouseSeasonProfile> customSeasons() {
        List<? extends String> entries = CUSTOM_SEASONS.get();
        if (!entries.equals(cachedCustomSeasonEntries)) {
            synchronized (Config.class) {
                if (!entries.equals(cachedCustomSeasonEntries)) {
                    cachedCustomSeasons = resolveSeasonProfiles(entries);
                    cachedCustomSeasonEntries = List.copyOf(entries);
                }
            }
        }
        return cachedCustomSeasons.isEmpty() ? DEFAULT_SEASON_PROFILES : cachedCustomSeasons;
    }

    public static List<GreenhouseSeasonProfile> defaultCustomSeasons() { return DEFAULT_SEASON_PROFILES; }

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

    public static float heatingEffect(BlockState state) {
        return effectFor(state, HEATING_BLOCKS.get(), EffectType.HEATING);
    }

    public static float coolingEffect(BlockState state) {
        return effectFor(state, COOLING_BLOCKS.get(), EffectType.COOLING);
    }

    public static float humidifyingEffect(BlockState state) {
        return effectFor(state, HUMIDIFYING_BLOCKS.get(), EffectType.HUMIDIFYING);
    }

    public static float dehumidifyingEffect(BlockState state) {
        return effectFor(state, DEHUMIDIFYING_BLOCKS.get(), EffectType.DEHUMIDIFYING);
    }

    private static float effectFor(BlockState state, List<? extends String> entries, EffectType type) {
        BlockEffectMatcher matcher = type.matcher(entries);
        return matcher.effect(state);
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

    private static ModConfigSpec.ConfigValue<List<? extends String>> blockEffectList(
        String name,
        String comment,
        String translation,
        List<String> defaults
    ) {
        return BUILDER
            .comment(comment, "Example: [\"minecraft:lava=4.0\", \"#modid:heaters=2.5\"]")
            .translation(translation)
            .defineListAllowEmpty(name, defaults, () -> "minecraft:stone=1.0", Config::isValidBlockEffect);
    }

    private static ModConfigSpec.ConfigValue<List<? extends String>> itemDurationList(
        String name,
        String comment,
        String translation,
        List<String> defaults
    ) {
        return BUILDER
            .comment(comment, "Duration is the real running time when the device is set to its configured normal-consumption adjustment.")
            .translation(translation)
            .defineListAllowEmpty(name, defaults, () -> "minecraft:coal=1600", Config::isValidItemDuration);
    }

    private static ModConfigSpec.IntValue deviceEffect(String name, int defaultValue, String translation) {
        return BUILDER
            .comment("Maximum climate adjustment selectable in the device GUI. The slider ranges from 0 to this whole number.")
            .translation(translation)
            .defineInRange(name, defaultValue, 0, 100);
    }

    private static ModConfigSpec.IntValue consumptionBaseline(String name, String translation) {
        return BUILDER
            .comment(
                "Adjustment value whose item-consumption multiplier is 1.0.",
                "Multiplier = 0.25 + 0.75 * (selected adjustment / this value)^1.5, capped at 16.",
                "A selected adjustment of 0 pauses the device and consumes nothing."
            )
            .translation(translation)
            .defineInRange(name, 8, 1, 100);
    }

    private static boolean isValidSeasonProfile(Object value) {
        return parseSeasonProfile(value) != null;
    }

    private static GreenhouseSeasonProfile parseSeasonProfile(Object value) {
        if (!(value instanceof String entry)) return null;
        int separator = entry.indexOf('=');
        if (separator <= 0 || separator == entry.length() - 1) return null;
        String name = entry.substring(0, separator).trim();
        if (name.isEmpty() || name.length() > GreenhouseSeasonProfile.MAX_NAME_LENGTH) return null;
        String[] range = entry.substring(separator + 1).split(",", -1);
        if (range.length != 4) return null;
        try {
            float minimumTemperature = Float.parseFloat(range[0].trim());
            float maximumTemperature = Float.parseFloat(range[1].trim());
            float minimumHumidity = Float.parseFloat(range[2].trim());
            float maximumHumidity = Float.parseFloat(range[3].trim());
            if (!isValidTemperature(minimumTemperature) || !isValidTemperature(maximumTemperature)
                || !isValidHumidity(minimumHumidity) || !isValidHumidity(maximumHumidity)) {
                return null;
            }
            return new GreenhouseSeasonProfile(
                name,
                minimumTemperature,
                maximumTemperature,
                minimumHumidity,
                maximumHumidity
            );
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static List<GreenhouseSeasonProfile> resolveSeasonProfiles(List<? extends String> entries) {
        List<GreenhouseSeasonProfile> profiles = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (String entry : entries) {
            GreenhouseSeasonProfile profile = parseSeasonProfile(entry);
            if (profile == null || !names.add(profile.normalizedName())) continue;
            profiles.add(profile);
            if (profiles.size() >= 64) break;
        }
        return List.copyOf(profiles);
    }

    private static boolean isValidTemperature(float value) {
        return Float.isFinite(value) && value >= -100.0F && value <= 100.0F;
    }

    private static boolean isValidHumidity(float value) {
        return Float.isFinite(value) && value >= 0.0F && value <= 100.0F;
    }

    private static boolean isValidBlockEffect(Object value) {
        return parseBlockEffect(value) != null;
    }

    private static boolean isValidItemDuration(Object value) {
        return parseItemDuration(value) != null;
    }

    private static ParsedItemDuration parseItemDuration(Object value) {
        if (!(value instanceof String entry)) return null;
        int separator = entry.lastIndexOf('=');
        if (separator <= 0 || separator == entry.length() - 1) return null;
        String itemId = entry.substring(0, separator).trim();
        boolean tag = itemId.startsWith("#");
        ResourceLocation id = ResourceLocation.tryParse(tag ? itemId.substring(1) : itemId);
        if (id == null) return null;
        try {
            int duration = Integer.parseInt(entry.substring(separator + 1).trim());
            return duration >= 1 && duration <= 7_200_000
                ? new ParsedItemDuration(tag, id, duration)
                : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static ParsedBlockEffect parseBlockEffect(Object value) {
        if (!(value instanceof String entry)) return null;
        int separator = entry.lastIndexOf('=');
        if (separator <= 0 || separator == entry.length() - 1) return null;
        String blockId = entry.substring(0, separator).trim();
        String amountText = entry.substring(separator + 1).trim();
        boolean tag = blockId.startsWith("#");
        ResourceLocation id = ResourceLocation.tryParse(tag ? blockId.substring(1) : blockId);
        if (id == null) return null;
        try {
            float amount = Float.parseFloat(amountText);
            if (!Float.isFinite(amount) || amount < 0.0F || amount > 1000.0F) return null;
            return new ParsedBlockEffect(tag, id, amount);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static BlockEffectMatcher resolveBlockEffects(List<? extends String> entries) {
        Map<Block, Float> blocks = new HashMap<>();
        List<TaggedBlockEffect> tags = new ArrayList<>();
        for (String entry : entries) {
            ParsedBlockEffect parsed = parseBlockEffect(entry);
            if (parsed == null) continue;
            if (parsed.tag()) {
                tags.add(new TaggedBlockEffect(TagKey.create(Registries.BLOCK, parsed.id()), parsed.amount()));
            } else {
                BuiltInRegistries.BLOCK.getOptional(parsed.id()).ifPresent(block -> blocks.put(block, parsed.amount()));
            }
        }
        return new BlockEffectMatcher(Map.copyOf(blocks), List.copyOf(tags));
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

    private record ParsedBlockEffect(boolean tag, ResourceLocation id, float amount) {
    }

    private record ParsedItemDuration(boolean tag, ResourceLocation id, int duration) {
    }

    private record TaggedBlockEffect(TagKey<Block> tag, float amount) {
    }

    private record BlockEffectMatcher(Map<Block, Float> blocks, List<TaggedBlockEffect> tags) {
        private static final BlockEffectMatcher EMPTY = new BlockEffectMatcher(Map.of(), List.of());

        private float effect(BlockState state) {
            Float exactEffect = blocks.get(state.getBlock());
            if (exactEffect != null) return exactEffect;
            for (TaggedBlockEffect taggedEffect : tags) {
                if (state.is(taggedEffect.tag())) return taggedEffect.amount();
            }
            return 0.0F;
        }
    }

    private enum EffectType {
        HEATING,
        COOLING,
        HUMIDIFYING,
        DEHUMIDIFYING;

        private BlockEffectMatcher matcher(List<? extends String> entries) {
            BlockEffectMatcher cachedMatcher = switch (this) {
                case HEATING -> cachedHeatingMatcher;
                case COOLING -> cachedCoolingMatcher;
                case HUMIDIFYING -> cachedHumidifyingMatcher;
                case DEHUMIDIFYING -> cachedDehumidifyingMatcher;
            };
            List<? extends String> cachedEntries = switch (this) {
                case HEATING -> cachedHeatingBlocks;
                case COOLING -> cachedCoolingBlocks;
                case HUMIDIFYING -> cachedHumidifyingBlocks;
                case DEHUMIDIFYING -> cachedDehumidifyingBlocks;
            };
            if (entries.equals(cachedEntries)) return cachedMatcher;
            synchronized (Config.class) {
                cachedMatcher = resolveBlockEffects(entries);
                List<? extends String> snapshot = List.copyOf(entries);
                switch (this) {
                    case HEATING -> { cachedHeatingMatcher = cachedMatcher; cachedHeatingBlocks = snapshot; }
                    case COOLING -> { cachedCoolingMatcher = cachedMatcher; cachedCoolingBlocks = snapshot; }
                    case HUMIDIFYING -> { cachedHumidifyingMatcher = cachedMatcher; cachedHumidifyingBlocks = snapshot; }
                    case DEHUMIDIFYING -> { cachedDehumidifyingMatcher = cachedMatcher; cachedDehumidifyingBlocks = snapshot; }
                }
                return cachedMatcher;
            }
        }
    }
}
