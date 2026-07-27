package com.qweasd.seasongreenhouse;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class GreenhouseControllerBlockEntity extends BaseContainerBlockEntity {
    public static final int HEATER_SLOT = 0;
    public static final int HUMIDIFIER_SLOT = 1;
    public static final int SLOT_COUNT = 2;
    public static final int DATA_COUNT = 7;
    private static final TagKey<Item> HEAT_SOURCES = itemTag("greenhouse_heat_sources");
    private static final TagKey<Item> HUMIDITY_SOURCES = itemTag("greenhouse_humidity_sources");
    private NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private boolean initialized;
    private boolean active;
    private int lightPercent;
    private int interiorSize;
    private float temperature;
    private float humidity;
    private int targetSeasonId;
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
                case 6 -> targetSeasonId;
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
                case 6 -> targetSeasonId = GreenhouseTargetSeason.byId(value).id();
                default -> { }
            }
        }
        public int getCount() { return DATA_COUNT; }
    };

    public GreenhouseControllerBlockEntity(BlockPos pos, BlockState state) {
        super(SeasonGreenhouse.GREENHOUSE_CONTROLLER_BLOCK_ENTITY.get(), pos, state);
    }

    public void refresh(ServerLevel level) {
        Biome biome = level.getBiome(worldPosition).value();
        float baselineTemperature = clamp(biome.getBaseTemperature() * 20.0F + 5.0F, -10.0F, 45.0F);
        float baselineHumidity = clamp(biome.getModifiedClimateSettings().downfall() * 100.0F, 0.0F, 100.0F);
        if (!initialized) {
            temperature = baselineTemperature;
            humidity = baselineHumidity;
            targetSeasonId = GreenhouseTargetSeason.closestFor(temperature, humidity).id();
            initialized = true;
        }
        LongSet interior = GreenhouseDetector.detectControllerInterior(level, worldPosition);
        boolean claimed = GreenhouseEnvironmentManager.updateIfUnclaimed(level, worldPosition, interior);
        if (!claimed) {
            interior = it.unimi.dsi.fastutil.longs.LongSets.emptySet();
        }
        active = !interior.isEmpty();
        interiorSize = interior.size();
        temperature = approach(temperature, baselineTemperature, 0.10F);
        humidity = approach(humidity, baselineHumidity, 0.20F);
        if (active) {
            lightPercent = calculateLightPercent(level, interior);
            adjustEnvironmentToTarget();
        } else {
            lightPercent = 0;
        }
        setChanged();
    }

    private int calculateLightPercent(ServerLevel level, LongSet interior) {
        long total = 0L;
        for (long packedPos : interior) {
            BlockPos pos = BlockPos.of(packedPos);
            total += Math.max(level.getBrightness(LightLayer.SKY, pos), level.getBrightness(LightLayer.BLOCK, pos));
        }
        return interior.isEmpty() ? 0 : Math.round(total * 100.0F / (interior.size() * 15.0F));
    }

    private void adjustEnvironmentToTarget() {
        GreenhouseTargetSeason target = GreenhouseTargetSeason.byId(targetSeasonId);
        ItemStack heater = items.get(HEATER_SLOT);
        if (temperature < target.minimumTemperature() && heater.is(HEAT_SOURCES)) {
            heater.shrink(1);
            temperature = Math.min(45.0F, temperature + 5.0F);
        } else if (temperature > target.maximumTemperature()) {
            temperature = approach(temperature, target.maximumTemperature(), 0.50F);
        }
        ItemStack humidifier = items.get(HUMIDIFIER_SLOT);
        if (humidity < target.minimumHumidity() && humidifier.is(HUMIDITY_SOURCES)) {
            humidifier.shrink(1);
            humidity = Math.min(100.0F, humidity + 15.0F);
            if (humidifier.isEmpty()) items.set(HUMIDIFIER_SLOT, new ItemStack(Items.BUCKET));
        } else if (humidity > target.maximumHumidity()) {
            humidity = approach(humidity, target.maximumHumidity(), 0.75F);
        }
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
    public int targetSeasonId() { return targetSeasonId; }
    public void setTargetSeasonId(int id) {
        targetSeasonId = GreenhouseTargetSeason.byId(id).id();
        setChanged();
    }
    public ContainerData data() { return data; }
    protected Component getDefaultName() { return Component.translatable("container.seasongreenhouse.greenhouse_controller"); }
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new GreenhouseControllerMenu(id, inventory, this, data); }
    protected NonNullList<ItemStack> getItems() { return items; }
    protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
    public int getContainerSize() { return SLOT_COUNT; }
    public boolean canPlaceItem(int slot, ItemStack stack) { return slot == HEATER_SLOT ? stack.is(HEAT_SOURCES) : stack.is(HUMIDITY_SOURCES); }

    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        initialized = tag.getBoolean("Initialized");
        temperature = tag.getFloat("Temperature");
        humidity = tag.getFloat("Humidity");
        targetSeasonId = GreenhouseTargetSeason.byId(tag.getInt("TargetSeason")).id();
    }
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putBoolean("Initialized", initialized);
        tag.putFloat("Temperature", temperature);
        tag.putFloat("Humidity", humidity);
        tag.putInt("TargetSeason", targetSeasonId);
    }
    public void setRemoved() {
        if (level != null) GreenhouseEnvironmentManager.remove(level, worldPosition);
        super.setRemoved();
    }
    private static float approach(float value, float target, float step) { return value < target ? Math.min(value + step, target) : Math.max(value - step, target); }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
    private static TagKey<Item> itemTag(String path) { return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(SeasonGreenhouse.MODID, path)); }
}

