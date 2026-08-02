package com.qweasd.seasongreenhouse.content.menu;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.config.Config;
import com.qweasd.seasongreenhouse.content.block.entity.GreenhouseControllerBlockEntity;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseSeasonProfile;
import java.util.ArrayList;
import java.util.List;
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
    private final List<GreenhouseSeasonProfile> seasons;

    public GreenhouseControllerMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, readClientOpeningData(inventory, buffer));
    }

    private GreenhouseControllerMenu(int id, Inventory inventory, ClientOpeningData opening) {
        this(id, inventory, opening.container(), opening.data(), opening.seasons());
    }

    public GreenhouseControllerMenu(int id, Inventory inventory, Container container, ContainerData data) {
        this(id, inventory, container, data, Config.customSeasons());
    }

    private GreenhouseControllerMenu(
        int id,
        Inventory inventory,
        Container container,
        ContainerData data,
        List<GreenhouseSeasonProfile> seasons
    ) {
        super(SeasonGreenhouse.GREENHOUSE_CONTROLLER_MENU.get(), id);
        checkContainerSize(container, GreenhouseControllerBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, GreenhouseControllerBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.seasons = List.copyOf(seasons);
        container.startOpen(inventory.player);

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 113 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 171));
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

    private static ClientOpeningData readClientOpeningData(Inventory inventory, RegistryFriendlyByteBuf buffer) {
        SimpleContainerData data = new SimpleContainerData(GreenhouseControllerBlockEntity.DATA_COUNT);
        int targetSeasonId = 0;
        List<GreenhouseSeasonProfile> seasons = Config.defaultCustomSeasons();
        if (buffer != null && buffer.isReadable()) {
            targetSeasonId = buffer.readVarInt();
            int seasonCount = buffer.readVarInt();
            if (seasonCount < 1 || seasonCount > 64) {
                throw new IllegalArgumentException("Invalid greenhouse season count: " + seasonCount);
            }
            List<GreenhouseSeasonProfile> receivedSeasons = new ArrayList<>(seasonCount);
            for (int index = 0; index < seasonCount; index++) {
                receivedSeasons.add(new GreenhouseSeasonProfile(
                    buffer.readUtf(GreenhouseSeasonProfile.MAX_NAME_LENGTH),
                    buffer.readInt() / 10.0F,
                    buffer.readInt() / 10.0F,
                    buffer.readInt() / 10.0F,
                    buffer.readInt() / 10.0F
                ));
            }
            seasons = List.copyOf(receivedSeasons);
        }
        targetSeasonId = Math.floorMod(targetSeasonId, seasons.size());
        GreenhouseSeasonProfile target = seasons.get(targetSeasonId);
        data.set(6, targetSeasonId);
        data.set(9, Math.round(target.minimumTemperature() * 10.0F));
        data.set(10, Math.round(target.maximumTemperature() * 10.0F));
        data.set(11, Math.round(target.minimumHumidity() * 10.0F));
        data.set(12, Math.round(target.maximumHumidity() * 10.0F));
        return new ClientOpeningData(findContainer(inventory, buffer), data, seasons);
    }

    public boolean isActive() { return data.get(0) != 0; }
    public int lightPercent() { return data.get(1); }
    public float temperature() { return data.get(2) / 10.0F; }
    public float humidity() { return data.get(3) / 10.0F; }
    public int interiorSize() { return data.get(4); }
    public int seasonMask() { return data.get(5); }
    public int targetSeasonId() { return data.get(6); }
    public boolean isSealed() { return data.get(7) != 0; }
    public int adjustmentMask() { return data.get(8); }
    public float targetMinimumTemperature() { return data.get(9) / 10.0F; }
    public float targetMaximumTemperature() { return data.get(10) / 10.0F; }
    public float targetMinimumHumidity() { return data.get(11) / 10.0F; }
    public float targetMaximumHumidity() { return data.get(12) / 10.0F; }
    public float baselineTemperature() { return data.get(13) / 10.0F; }
    public int targetSeasonCount() { return seasons.size(); }
    public String targetSeasonName(int id) { return seasons.get(Math.floorMod(id, seasons.size())).name(); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= Config.customSeasons().size()) return false;
        if (container instanceof GreenhouseControllerBlockEntity controller) {
            controller.setTargetSeasonId(id);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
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
        List<GreenhouseSeasonProfile> seasons
    ) {
    }

}
