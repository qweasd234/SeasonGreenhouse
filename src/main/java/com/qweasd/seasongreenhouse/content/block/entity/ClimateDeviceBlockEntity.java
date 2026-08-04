package com.qweasd.seasongreenhouse.content.block.entity;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.config.Config;
import com.qweasd.seasongreenhouse.content.block.ClimateDeviceBlock;
import com.qweasd.seasongreenhouse.content.block.ClimateDeviceType;
import com.qweasd.seasongreenhouse.content.menu.ClimateDeviceMenu;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseEnvironmentManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.extensions.IMenuProviderExtension;

public final class ClimateDeviceBlockEntity extends BaseContainerBlockEntity implements IMenuProviderExtension {
    public static final int SLOT_COUNT = 1;
    public static final int DATA_COUNT = 5;
    private static final long CONSUMPTION_PRECISION = 1_000_000L;
    private static final int WATER_BUCKET_VOLUME = 1_000;

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private int remainingTime;
    private int totalTime;
    private int adjustmentAmount = 1;
    private long consumptionAccumulator;
    private int waterAmount;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> remainingTime;
                case 1 -> totalTime;
                case 2 -> adjustmentAmount;
                case 3 -> deviceType() == ClimateDeviceType.HUMIDIFIER ? waterAmount : 0;
                case 4 -> deviceType() == ClimateDeviceType.HUMIDIFIER ? Config.humidifierTankCapacity() : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) remainingTime = value;
            if (index == 1) totalTime = value;
            if (index == 2) adjustmentAmount = clampAdjustment(value);
            if (index == 3) waterAmount = Math.max(0, value);
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public ClimateDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(SeasonGreenhouse.CLIMATE_DEVICE_BLOCK_ENTITY.get(), pos, state);
    }

    public ClimateDeviceType deviceType() {
        return getBlockState().getBlock() instanceof ClimateDeviceBlock device
            ? device.deviceType()
            : ClimateDeviceType.FIREPLACE;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ClimateDeviceBlockEntity device) {
        device.adjustmentAmount = device.clampAdjustment(device.adjustmentAmount);
        device.fillHumidifierTank();
        if (!GreenhouseEnvironmentManager.isInsideRegisteredGreenhouse(level, pos)) {
            if (state.getValue(BlockStateProperties.ENABLED)) {
                level.setBlock(pos, state.setValue(BlockStateProperties.ENABLED, false), Block.UPDATE_ALL);
            }
            return;
        }
        boolean wasRunning = device.remainingTime > 0 && device.adjustmentAmount > 0;
        if (wasRunning) {
            double multiplier = Config.deviceConsumptionMultiplier(device.deviceType(), device.adjustmentAmount);
            device.consumptionAccumulator += Math.round(multiplier * CONSUMPTION_PRECISION);
            long consumedTime = device.consumptionAccumulator / CONSUMPTION_PRECISION;
            device.consumptionAccumulator %= CONSUMPTION_PRECISION;
            device.remainingTime = (int) Math.max(0L, device.remainingTime - consumedTime);
        }
        if (device.remainingTime <= 0 && device.adjustmentAmount > 0) {
            device.tryStart();
        }
        boolean running = device.remainingTime > 0 && device.adjustmentAmount > 0;
        if (running != wasRunning || running != state.getValue(BlockStateProperties.ENABLED)) {
            level.setBlock(pos, state.setValue(BlockStateProperties.ENABLED, running), Block.UPDATE_ALL);
        }
        if (wasRunning || running) device.setChanged();
    }

    private void tryStart() {
        if (deviceType() == ClimateDeviceType.HUMIDIFIER && tryStartFromTank()) {
            return;
        }

        ItemStack source = items.getFirst();
        int duration = operationDuration(source);
        if (duration <= 0) return;

        ItemStack remainder = operationRemainder(source);
        source.shrink(1);
        if (source.isEmpty() && !remainder.isEmpty()) {
            items.set(0, remainder);
        }
        remainingTime = duration;
        totalTime = duration;
        consumptionAccumulator = 0;
        setChanged();
    }

    private void fillHumidifierTank() {
        if (deviceType() != ClimateDeviceType.HUMIDIFIER) return;

        int capacity = Config.humidifierTankCapacity();
        waterAmount = Math.min(waterAmount, capacity);
        ItemStack source = items.getFirst();
        if (!source.is(Items.WATER_BUCKET) || capacity - waterAmount < WATER_BUCKET_VOLUME) return;

        ItemStack remainder = source.getCraftingRemainingItem();
        source.shrink(1);
        if (source.isEmpty() && !remainder.isEmpty()) {
            items.set(0, remainder);
        }
        waterAmount += WATER_BUCKET_VOLUME;
        setChanged();
    }

    private boolean tryStartFromTank() {
        if (waterAmount <= 0) return false;

        int durationPerBucket = Config.deviceOperationDuration(
            ClimateDeviceType.HUMIDIFIER,
            new ItemStack(Items.WATER_BUCKET)
        );
        if (durationPerBucket <= 0) return false;

        int consumedWater = Math.min(WATER_BUCKET_VOLUME, waterAmount);
        waterAmount -= consumedWater;
        remainingTime = Math.max(1, (int) Math.round(durationPerBucket * consumedWater / (double) WATER_BUCKET_VOLUME));
        totalTime = remainingTime;
        consumptionAccumulator = 0;
        setChanged();
        return true;
    }

    private int operationDuration(ItemStack stack) {
        return Config.deviceOperationDuration(deviceType(), stack);
    }

    private ItemStack operationRemainder(ItemStack stack) {
        return stack.getCraftingRemainingItem();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0 && (operationDuration(stack) > 0
            || deviceType() == ClimateDeviceType.HUMIDIFIER && stack.is(Items.WATER_BUCKET));
    }

    public ContainerData data() {
        return data;
    }

    public int adjustmentAmount() {
        return adjustmentAmount;
    }

    public void setAdjustmentAmount(int adjustmentAmount) {
        this.adjustmentAmount = clampAdjustment(adjustmentAmount);
        setChanged();
    }

    public float temperatureChange() {
        return Config.deviceTemperatureChange(deviceType(), adjustmentAmount);
    }

    public float humidityChange() {
        return Config.deviceHumidityChange(deviceType(), adjustmentAmount);
    }

    private int clampAdjustment(int adjustmentAmount) {
        return Math.max(0, Math.min(Config.deviceMaximumAdjustment(deviceType()), adjustmentAmount));
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(deviceType().ordinal());
        buffer.writeVarInt(Config.deviceMaximumAdjustment(deviceType()));
        buffer.writeInt(Math.round(Config.deviceTemperatureChange(deviceType(), 1) * 100.0F));
        buffer.writeInt(Math.round(Config.deviceHumidityChange(deviceType(), 1) * 100.0F));
        buffer.writeVarInt(remainingTime);
        buffer.writeVarInt(totalTime);
        buffer.writeVarInt(adjustmentAmount);
        buffer.writeVarInt(waterAmount);
        buffer.writeVarInt(deviceType() == ClimateDeviceType.HUMIDIFIER ? Config.humidifierTankCapacity() : 0);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.seasongreenhouse." + deviceType().getSerializedName());
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new ClimateDeviceMenu(id, inventory, this, data, deviceType());
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        remainingTime = tag.getInt("RemainingTime");
        totalTime = tag.getInt("TotalTime");
        waterAmount = Math.max(0, Math.min(Config.humidifierTankCapacity(), tag.getInt("WaterAmount")));
        if (tag.contains("ConsumptionAccumulatorMicros")) {
            consumptionAccumulator = Math.max(0L, tag.getLong("ConsumptionAccumulatorMicros"));
        } else {
            int oldAccumulator = Math.max(0, tag.getInt("ConsumptionAccumulator"));
            int oldDenominator = Config.deviceNormalConsumptionAdjustment(deviceType());
            consumptionAccumulator = Math.round(
                (double) oldAccumulator / oldDenominator * CONSUMPTION_PRECISION
            );
        }
        consumptionAccumulator %= CONSUMPTION_PRECISION;
        int savedAdjustment = tag.contains("AdjustmentAmount")
            ? tag.getInt("AdjustmentAmount")
            : tag.contains("Strength") ? tag.getInt("Strength") : 1;
        adjustmentAmount = clampAdjustment(savedAdjustment);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("RemainingTime", remainingTime);
        tag.putInt("TotalTime", totalTime);
        tag.putLong("ConsumptionAccumulatorMicros", consumptionAccumulator);
        tag.putInt("AdjustmentAmount", adjustmentAmount);
        tag.putInt("WaterAmount", waterAmount);
    }
}
