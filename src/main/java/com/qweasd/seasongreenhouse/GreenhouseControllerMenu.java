package com.qweasd.seasongreenhouse;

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

public final class GreenhouseControllerMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;

    public GreenhouseControllerMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, findContainer(inventory, buffer), new SimpleContainerData(GreenhouseControllerBlockEntity.DATA_COUNT));
    }

    public GreenhouseControllerMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(SeasonGreenhouse.GREENHOUSE_CONTROLLER_MENU.get(), id);
        checkContainerSize(container, GreenhouseControllerBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, GreenhouseControllerBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        container.startOpen(inventory.player);

        addSlot(new FilteredSlot(container, 0, 44, 67));
        addSlot(new FilteredSlot(container, 1, 116, 67));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 111 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 169));
        }
        addDataSlots(data);
    }

    private static Container findContainer(Inventory inventory, RegistryFriendlyByteBuf buffer) {
        if (buffer != null) {
            var blockEntity = inventory.player.level().getBlockEntity(buffer.readBlockPos());
            if (blockEntity instanceof GreenhouseControllerBlockEntity controller) return controller;
        }
        return new SimpleContainer(GreenhouseControllerBlockEntity.SLOT_COUNT);
    }

    public boolean isActive() { return data.get(0) != 0; }
    public int lightPercent() { return data.get(1); }
    public float temperature() { return data.get(2) / 10.0F; }
    public float humidity() { return data.get(3) / 10.0F; }
    public int interiorSize() { return data.get(4); }
    public int seasonMask() { return data.get(5); }
    public int targetSeasonId() { return data.get(6); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id > 3) return false;
        if (container instanceof GreenhouseControllerBlockEntity controller) {
            controller.setTargetSeasonId(id);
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
        if (index < GreenhouseControllerBlockEntity.SLOT_COUNT) {
            if (!moveItemStackTo(source, GreenhouseControllerBlockEntity.SLOT_COUNT, slots.size(), true)) return ItemStack.EMPTY;
        } else if (container.canPlaceItem(0, source)) {
            if (!moveItemStackTo(source, 0, 1, false)) return ItemStack.EMPTY;
        } else if (container.canPlaceItem(1, source)) {
            if (!moveItemStackTo(source, 1, 2, false)) return ItemStack.EMPTY;
        } else {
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

    private static final class FilteredSlot extends Slot {
        private FilteredSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(getContainerSlot(), stack); }
    }
}
