package com.qweasd.seasongreenhouse.content.block.entity;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.config.Config;
import com.qweasd.seasongreenhouse.content.block.ClimateDeviceBlock;
import com.qweasd.seasongreenhouse.content.menu.GreenhouseControllerMenu;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseAdjustment;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseCropRules;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseDetector;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseEnvironment;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseEnvironmentManager;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseSeasonProfile;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.client.extensions.IMenuProviderExtension;
import sereneseasons.season.SeasonHooks;

public final class GreenhouseControllerBlockEntity extends BaseContainerBlockEntity implements IMenuProviderExtension {
    public static final int SLOT_COUNT = 0;
    public static final int DATA_COUNT = 14;
    private NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private boolean initialized;
    private boolean sealed;
    private boolean active;
    private int lightPercent;
    private int interiorSize;
    private float temperature;
    private float baselineTemperature;
    private float humidity;
    private int targetSeasonId;
    private String targetSeasonName = "";
    private float appliedBlockTemperatureDelta;
    private float appliedBlockHumidityDelta;
    private float appliedBaselineTemperature = Float.NaN;
    private int adjustmentMask;
    private int tickCounter;

    private final ContainerData data = new ContainerData() {
        public int get(int index) {
            return switch (index) {
                case 0 -> active ? 1 : 0;
                case 1 -> lightPercent;
                case 2 -> Math.round(temperature * 10.0F);
                case 3 -> Math.round(humidity * 10.0F);
                case 4 -> interiorSize;
                case 5 -> GreenhouseCropRules.seasonMask(temperature, humidity);
                case 6 -> targetSeasonId();
                case 7 -> sealed ? 1 : 0;
                case 8 -> adjustmentMask;
                case 9 -> Math.round(targetSeason().minimumTemperature() * 10.0F);
                case 10 -> Math.round(targetSeason().maximumTemperature() * 10.0F);
                case 11 -> Math.round(targetSeason().minimumHumidity() * 10.0F);
                case 12 -> Math.round(targetSeason().maximumHumidity() * 10.0F);
                case 13 -> Math.round(baselineTemperature * 10.0F);
                default -> 0;
            };
        }
        public void set(int index, int value) {
            switch (index) {
                case 0 -> active = value != 0;
                case 1 -> lightPercent = value;
                case 2 -> temperature = value / 10.0F;
                case 3 -> humidity = value / 10.0F;
                case 4 -> interiorSize = value;
                case 5 -> { }
                case 6 -> selectTargetSeason(value);
                case 7 -> sealed = value != 0;
                case 8 -> adjustmentMask = value;
                case 9, 10, 11, 12, 13 -> { }
                default -> { }
            }
        }
        public int getCount() { return DATA_COUNT; }
    };

    public GreenhouseControllerBlockEntity(BlockPos pos, BlockState state) {
        super(SeasonGreenhouse.GREENHOUSE_CONTROLLER_BLOCK_ENTITY.get(), pos, state);
    }

    public void refresh(ServerLevel level) {
        var biomeHolder = level.getBiome(worldPosition);
        Biome biome = biomeHolder.value();
        baselineTemperature = clamp(
            SeasonHooks.getBiomeTemperature(level, biomeHolder, worldPosition) * 20.0F + 5.0F,
            -10.0F,
            45.0F
        );
        float baselineHumidity = clamp(biome.getModifiedClimateSettings().downfall() * 100.0F, 0.0F, 100.0F);
        if (!initialized) {
            temperature = baselineTemperature;
            humidity = baselineHumidity;
            List<GreenhouseSeasonProfile> seasons = Config.customSeasons();
            selectTargetSeason(GreenhouseSeasonProfile.closestIndex(seasons, temperature, humidity));
            initialized = true;
        }
        LongSet interior = GreenhouseDetector.detectControllerInterior(level, worldPosition);
        boolean claimed = GreenhouseEnvironmentManager.updateIfUnclaimed(level, worldPosition, interior);
        if (!claimed) {
            interior = it.unimi.dsi.fastutil.longs.LongSets.emptySet();
        }
        sealed = !interior.isEmpty();
        interiorSize = interior.size();
        if (sealed) {
            EnvironmentModifiers modifiers = calculateEnvironmentModifiers(level, interior);
            if (modifiers.creativeRegulator()) {
                lockClimateToTargetSeason(baselineTemperature, modifiers);
            } else {
                applyClimateAdjustment(baselineTemperature, baselineHumidity, modifiers);
            }
            lightPercent = calculateLightPercent(level, interior);
        } else {
            if (Config.automaticClimateAdjustmentEnabled()) {
                temperature = approach(temperature, baselineTemperature, 0.10F);
                humidity = approach(humidity, baselineHumidity, 0.20F);
                appliedBlockTemperatureDelta = 0.0F;
                appliedBlockHumidityDelta = 0.0F;
            }
            lightPercent = 0;
        }
        adjustmentMask = sealed
            ? GreenhouseAdjustment.requiredFor(targetSeason(), temperature, humidity)
            : 0;
        active = sealed && adjustmentMask == 0;
        setChanged();
    }

    private EnvironmentModifiers calculateEnvironmentModifiers(ServerLevel level, LongSet interior) {
        LongSet checked = new LongOpenHashSet();
        float totalHeating = 0.0F;
        float totalCooling = 0.0F;
        float totalHumidifying = 0.0F;
        float totalDehumidifying = 0.0F;
        boolean creativeRegulator = false;
        BlockPos.MutableBlockPos candidate = new BlockPos.MutableBlockPos();

        for (long packedPos : interior) {
            BlockPos interiorPos = BlockPos.of(packedPos);
            for (Direction direction : Direction.values()) {
                candidate.setWithOffset(interiorPos, direction);
                if (!checked.add(candidate.asLong()) || !level.isLoaded(candidate)) continue;
                BlockState state = level.getBlockState(candidate);
                if (state.is(SeasonGreenhouse.CREATIVE_GREENHOUSE_REGULATOR.get())) {
                    creativeRegulator = true;
                }
                EnvironmentModifiers effect = climateEffect(level, candidate, state);
                totalHeating += Math.max(0.0F, effect.temperatureDelta());
                totalCooling += Math.max(0.0F, -effect.temperatureDelta());
                totalHumidifying += Math.max(0.0F, effect.humidityDelta());
                totalDehumidifying += Math.max(0.0F, -effect.humidityDelta());
            }

            if (!checked.add(packedPos)) continue;
            BlockState state = level.getBlockState(interiorPos);
            if (state.is(SeasonGreenhouse.CREATIVE_GREENHOUSE_REGULATOR.get())) {
                creativeRegulator = true;
            }
            EnvironmentModifiers effect = climateEffect(level, interiorPos, state);
            totalHeating += Math.max(0.0F, effect.temperatureDelta());
            totalCooling += Math.max(0.0F, -effect.temperatureDelta());
            totalHumidifying += Math.max(0.0F, effect.humidityDelta());
            totalDehumidifying += Math.max(0.0F, -effect.humidityDelta());
        }

        return new EnvironmentModifiers(
            totalHeating - totalCooling,
            totalHumidifying - totalDehumidifying,
            creativeRegulator
        );
    }

    private void lockClimateToTargetSeason(float baselineTemperature, EnvironmentModifiers modifiers) {
        GreenhouseSeasonProfile target = targetSeason();
        temperature = (target.minimumTemperature() + target.maximumTemperature()) * 0.5F;
        humidity = (target.minimumHumidity() + target.maximumHumidity()) * 0.5F;
        appliedBlockTemperatureDelta = modifiers.temperatureDelta();
        appliedBlockHumidityDelta = modifiers.humidityDelta();
        appliedBaselineTemperature = baselineTemperature;
    }

    private void applyClimateAdjustment(
        float baselineTemperature,
        float baselineHumidity,
        EnvironmentModifiers modifiers
    ) {
        if (Config.automaticClimateAdjustmentEnabled()) {
            temperature = approach(temperature, baselineTemperature + modifiers.temperatureDelta(), 0.10F);
            humidity = approach(
                humidity,
                clamp(baselineHumidity + modifiers.humidityDelta(), 0.0F, 100.0F),
                0.20F
            );
        } else {
            if (!Float.isFinite(appliedBaselineTemperature)) appliedBaselineTemperature = baselineTemperature;
            temperature += baselineTemperature - appliedBaselineTemperature
                + modifiers.temperatureDelta() - appliedBlockTemperatureDelta;
            humidity = clamp(
                humidity + modifiers.humidityDelta() - appliedBlockHumidityDelta,
                0.0F,
                100.0F
            );
        }
        appliedBlockTemperatureDelta = modifiers.temperatureDelta();
        appliedBlockHumidityDelta = modifiers.humidityDelta();
        appliedBaselineTemperature = baselineTemperature;
    }

    private static float heatingEffect(BlockState state) {
        if (state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT)) {
            return 0.0F;
        }
        return Config.heatingEffect(state);
    }

    private static EnvironmentModifiers climateEffect(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(SeasonGreenhouse.CREATIVE_GREENHOUSE_REGULATOR.get())) {
            return EnvironmentModifiers.NONE;
        }
        if (state.getBlock() instanceof ClimateDeviceBlock) {
            if (!state.getValue(BlockStateProperties.ENABLED)) return EnvironmentModifiers.NONE;
            if (level.getBlockEntity(pos) instanceof ClimateDeviceBlockEntity device) {
                return new EnvironmentModifiers(device.temperatureChange(), device.humidityChange(), false);
            }
            return EnvironmentModifiers.NONE;
        }
        return new EnvironmentModifiers(
            heatingEffect(state) - Config.coolingEffect(state),
            Config.humidifyingEffect(state) - Config.dehumidifyingEffect(state),
            false
        );
    }

    private int calculateLightPercent(ServerLevel level, LongSet interior) {
        long total = 0L;
        for (long packedPos : interior) {
            BlockPos pos = BlockPos.of(packedPos);
            total += Math.max(level.getBrightness(LightLayer.SKY, pos), level.getBrightness(LightLayer.BLOCK, pos));
        }
        return interior.isEmpty() ? 0 : Math.round(total * 100.0F / (interior.size() * 15.0F));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GreenhouseControllerBlockEntity controller) {
        if (!(level instanceof ServerLevel serverLevel) || ++controller.tickCounter < 20) return;
        controller.tickCounter = 0;
        controller.refresh(serverLevel);
        BlockState currentState = level.getBlockState(pos);
        if (currentState.is(SeasonGreenhouse.GREENHOUSE_CONTROLLER.get())
            && currentState.getValue(BlockStateProperties.ENABLED) != controller.active) {
            level.setBlock(pos, currentState.setValue(BlockStateProperties.ENABLED, controller.active), Block.UPDATE_ALL);
        }
    }

    public GreenhouseEnvironment environment() { return new GreenhouseEnvironment(lightPercent, temperature, humidity); }
    public boolean isActive() { return active; }
    public boolean isSealed() { return sealed; }
    public int targetSeasonId() { targetSeason(); return targetSeasonId; }
    public void setTargetSeasonId(int id) {
        selectTargetSeason(id);
        setChanged();
    }
    public ContainerData data() { return data; }
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        List<GreenhouseSeasonProfile> seasons = Config.customSeasons();
        targetSeason();
        buffer.writeVarInt(targetSeasonId);
        buffer.writeVarInt(seasons.size());
        for (GreenhouseSeasonProfile season : seasons) {
            buffer.writeUtf(season.name(), GreenhouseSeasonProfile.MAX_NAME_LENGTH);
            buffer.writeInt(Math.round(season.minimumTemperature() * 10.0F));
            buffer.writeInt(Math.round(season.maximumTemperature() * 10.0F));
            buffer.writeInt(Math.round(season.minimumHumidity() * 10.0F));
            buffer.writeInt(Math.round(season.maximumHumidity() * 10.0F));
        }
    }
    protected Component getDefaultName() { return Component.translatable("container.seasongreenhouse.greenhouse_controller"); }
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new GreenhouseControllerMenu(id, inventory, this, data); }
    protected NonNullList<ItemStack> getItems() { return items; }
    protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
    public int getContainerSize() { return SLOT_COUNT; }
    public boolean canPlaceItem(int slot, ItemStack stack) { return false; }

    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        initialized = tag.getBoolean("Initialized");
        temperature = tag.getFloat("Temperature");
        humidity = tag.getFloat("Humidity");
        targetSeasonId = tag.getInt("TargetSeason");
        targetSeasonName = tag.getString("TargetSeasonName");
        targetSeason();
        appliedBlockTemperatureDelta = tag.getFloat("AppliedBlockTemperatureDelta");
        appliedBlockHumidityDelta = tag.getFloat("AppliedBlockHumidityDelta");
        appliedBaselineTemperature = tag.contains("AppliedBaselineTemperature")
            ? tag.getFloat("AppliedBaselineTemperature")
            : Float.NaN;
    }
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Initialized", initialized);
        tag.putFloat("Temperature", temperature);
        tag.putFloat("Humidity", humidity);
        GreenhouseSeasonProfile selectedSeason = targetSeason();
        tag.putInt("TargetSeason", targetSeasonId);
        tag.putString("TargetSeasonName", selectedSeason.name());
        tag.putFloat("AppliedBlockTemperatureDelta", appliedBlockTemperatureDelta);
        tag.putFloat("AppliedBlockHumidityDelta", appliedBlockHumidityDelta);
        if (Float.isFinite(appliedBaselineTemperature)) {
            tag.putFloat("AppliedBaselineTemperature", appliedBaselineTemperature);
        }
    }
    public void setRemoved() {
        if (level != null) GreenhouseEnvironmentManager.remove(level, worldPosition);
        super.setRemoved();
    }
    private static float approach(float value, float target, float step) { return value < target ? Math.min(value + step, target) : Math.max(value - step, target); }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
    private GreenhouseSeasonProfile targetSeason() {
        List<GreenhouseSeasonProfile> seasons = Config.customSeasons();
        if (!targetSeasonName.isBlank()) {
            for (int index = 0; index < seasons.size(); index++) {
                if (seasons.get(index).name().equalsIgnoreCase(targetSeasonName)) {
                    targetSeasonId = index;
                    return seasons.get(index);
                }
            }
        }
        selectTargetSeason(targetSeasonId);
        return seasons.get(targetSeasonId);
    }

    private void selectTargetSeason(int id) {
        List<GreenhouseSeasonProfile> seasons = Config.customSeasons();
        targetSeasonId = Math.floorMod(id, seasons.size());
        targetSeasonName = seasons.get(targetSeasonId).name();
    }

    private record EnvironmentModifiers(float temperatureDelta, float humidityDelta, boolean creativeRegulator) {
        private static final EnvironmentModifiers NONE = new EnvironmentModifiers(0.0F, 0.0F, false);
    }
}

