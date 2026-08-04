package com.qweasd.seasongreenhouse.content.menu;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.config.Config;
import com.qweasd.seasongreenhouse.content.block.ClimateDeviceType;
import com.qweasd.seasongreenhouse.content.block.entity.ClimateDeviceBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class ClimateDeviceMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;
    private final ClimateDeviceType deviceType;
    private final int maximumAdjustment;
    private final float baseTemperatureChange;
    private final float baseHumidityChange;

    public ClimateDeviceMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, readClientOpeningData(inventory, buffer));
    }

    private ClimateDeviceMenu(int id, Inventory inventory, ClientOpeningData opening) {
        this(
            id,
            inventory,
            opening.container(),
            opening.data(),
            opening.deviceType(),
            opening.maximumAdjustment(),
            opening.baseTemperatureChange(),
            opening.baseHumidityChange()
        );
    }

    public ClimateDeviceMenu(
        int id,
        Inventory inventory,
        Container container,
        ContainerData data,
        ClimateDeviceType deviceType
    ) {
        this(
            id,
            inventory,
            container,
            data,
            deviceType,
            Config.deviceMaximumAdjustment(deviceType),
            Config.deviceTemperatureChange(deviceType, 1),
            Config.deviceHumidityChange(deviceType, 1)
        );
    }

    private ClimateDeviceMenu(
        int id,
        Inventory inventory,
        Container container,
        ContainerData data,
        ClimateDeviceType deviceType,
        int maximumAdjustment,
        float baseTemperatureChange,
        float baseHumidityChange
    ) {
        super(SeasonGreenhouse.CLIMATE_DEVICE_MENU.get(), id);
        checkContainerSize(container, ClimateDeviceBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, ClimateDeviceBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.deviceType = deviceType;
        this.maximumAdjustment = Math.max(0, maximumAdjustment);
        this.baseTemperatureChange = baseTemperatureChange;
        this.baseHumidityChange = baseHumidityChange;
        container.startOpen(inventory.player);

        addSlot(new FilteredSlot(container, 0, 56, 35));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 95 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 153));
        }
        addDataSlots(data);
    }

    private static ClientOpeningData readClientOpeningData(Inventory inventory, RegistryFriendlyByteBuf buffer) {
        ClimateDeviceType type = ClimateDeviceType.FIREPLACE;
        int maximumAdjustment = 0;
        float baseTemperatureChange = 0.0F;
        float baseHumidityChange = 0.0F;
        int remainingTime = 0;
        int totalTime = 0;
        int adjustmentAmount = 0;
        int waterAmount = 0;
        int waterCapacity = 0;
        Container container = new SimpleContainer(ClimateDeviceBlockEntity.SLOT_COUNT);
        if (buffer != null && buffer.isReadable()) {
            type = ClimateDeviceType.byId(buffer.readVarInt());
            maximumAdjustment = Math.max(0, buffer.readVarInt());
            baseTemperatureChange = buffer.readInt() / 100.0F;
            baseHumidityChange = buffer.readInt() / 100.0F;
            remainingTime = Math.max(0, buffer.readVarInt());
            totalTime = Math.max(0, buffer.readVarInt());
            adjustmentAmount = Math.max(0, Math.min(maximumAdjustment, buffer.readVarInt()));
            waterAmount = Math.max(0, buffer.readVarInt());
            waterCapacity = Math.max(0, buffer.readVarInt());
            var blockEntity = inventory.player.level().getBlockEntity(buffer.readBlockPos());
            if (blockEntity instanceof ClimateDeviceBlockEntity device) container = device;
        }
        SimpleContainerData initialData = new SimpleContainerData(ClimateDeviceBlockEntity.DATA_COUNT);
        initialData.set(0, remainingTime);
        initialData.set(1, totalTime);
        initialData.set(2, adjustmentAmount);
        initialData.set(3, Math.min(waterAmount, waterCapacity));
        initialData.set(4, waterCapacity);
        return new ClientOpeningData(
            container,
            initialData,
            type,
            maximumAdjustment,
            baseTemperatureChange,
            baseHumidityChange
        );
    }

    public ClimateDeviceType deviceType() {
        return deviceType;
    }

    public boolean isRunning() {
        return data.get(0) > 0;
    }

    public float remainingProgress() {
        int total = data.get(1);
        return total <= 0 ? 0.0F : Math.max(0.0F, Math.min(1.0F, (float) data.get(0) / total));
    }

    public float elapsedProgress() {
        return 1.0F - remainingProgress();
    }

    public int adjustmentAmount() {
        return Math.max(0, Math.min(maximumAdjustment, data.get(2)));
    }

    public int maximumAdjustment() {
        return maximumAdjustment;
    }

    public int waterAmount() {
        return deviceType == ClimateDeviceType.HUMIDIFIER ? Math.max(0, data.get(3)) : 0;
    }

    public int waterCapacity() {
        return deviceType == ClimateDeviceType.HUMIDIFIER ? Math.max(0, data.get(4)) : 0;
    }

    public float waterLevel() {
        int capacity = waterCapacity();
        return capacity <= 0 ? 0.0F : Math.max(0.0F, Math.min(1.0F, (float) waterAmount() / capacity));
    }

    public float temperatureChange() {
        return temperatureChange(adjustmentAmount());
    }

    public float humidityChange() {
        return humidityChange(adjustmentAmount());
    }

    public float temperatureChange(int adjustmentAmount) {
        return baseTemperatureChange * Math.max(0, Math.min(maximumAdjustment, adjustmentAmount));
    }

    public float humidityChange(int adjustmentAmount) {
        return baseHumidityChange * Math.max(0, Math.min(maximumAdjustment, adjustmentAmount));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id > maximumAdjustment) return false;
        if (container instanceof ClimateDeviceBlockEntity device) {
            device.setAdjustmentAmount(id);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem();
        ItemStack copy = source.copy();
        if (index == 0) {
            if (!moveItemStackTo(source, 1, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(source, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, source);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    private record ClientOpeningData(
        Container container,
        ContainerData data,
        ClimateDeviceType deviceType,
        int maximumAdjustment,
        float baseTemperatureChange,
        float baseHumidityChange
    ) {
    }

    private static final class FilteredSlot extends Slot {
        private FilteredSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return container.canPlaceItem(getContainerSlot(), stack);
        }
    }
}
