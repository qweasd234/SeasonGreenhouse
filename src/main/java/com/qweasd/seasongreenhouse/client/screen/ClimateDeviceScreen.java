package com.qweasd.seasongreenhouse.client.screen;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.content.block.ClimateDeviceType;
import com.qweasd.seasongreenhouse.content.menu.ClimateDeviceMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

public final class ClimateDeviceScreen extends AbstractContainerScreen<ClimateDeviceMenu> {
    private static final ResourceLocation FLAME = ResourceLocation.withDefaultNamespace(
        "container/blast_furnace/lit_progress"
    );
    private static final ResourceLocation DROPLET = ResourceLocation.fromNamespaceAndPath(
        SeasonGreenhouse.MODID,
        "container/climate_device/humidifier_progress"
    );
    private StrengthSlider strengthSlider;

    public ClimateDeviceScreen(ClimateDeviceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 177;
        inventoryLabelY = 84;
    }

    @Override
    protected void init() {
        super.init();
        strengthSlider = addRenderableWidget(new StrengthSlider(leftPos + 8, topPos + 64, 160, 18));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        strengthSlider.syncStrength(menu.strength());
    }

    private static Component strengthText(int strength) {
        return Component.translatable("gui.seasongreenhouse.device.strength", strength);
    }

    private static double strengthValue(int strength, int maximumStrength) {
        return maximumStrength <= 1 ? 0.0D : (double) (strength - 1) / (maximumStrength - 1);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(background(), leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        if (!menu.isRunning()) return;

        switch (menu.deviceType()) {
            case FIREPLACE -> drawFlame(graphics);
            case HUMIDIFIER -> drawDroplet(graphics);
            case DEHUMIDIFIER -> drawDryingWaves(graphics);
            case COOLER -> drawCoolingFan(graphics);
        }
    }

    private ResourceLocation background() {
        return ResourceLocation.fromNamespaceAndPath(
            SeasonGreenhouse.MODID,
            "textures/gui/container/" + menu.deviceType().getSerializedName() + ".png"
        );
    }

    private void drawFlame(GuiGraphics graphics) {
        int height = Mth.ceil(menu.remainingProgress() * 13.0F) + 1;
        graphics.blitSprite(FLAME, 14, 14, 0, 14 - height, leftPos + 79, topPos + 35 + 14 - height, 14, height);
    }

    private void drawDroplet(GuiGraphics graphics) {
        int height = Mth.ceil(menu.elapsedProgress() * 13.0F) + 1;
        graphics.blitSprite(DROPLET, 14, 14, 0, 0, leftPos + 79, topPos + 35, 14, height);
    }

    private void drawDryingWaves(GuiGraphics graphics) {
        int phase = (int) (menu.elapsedProgress() * 12.0F) % 4;
        for (int row = 0; row < 3; row++) {
            int width = 8 + Math.floorMod(phase + row, 4);
            int x = leftPos + 86 - width / 2;
            int y = topPos + 36 + row * 4;
            graphics.fill(x, y, x + width, y + 2, 0xFFB8D7D1);
            graphics.fill(x + 1, y, x + width - 1, y + 1, 0xFFE5F4EC);
        }
    }

    private void drawCoolingFan(GuiGraphics graphics) {
        int phase = (int) (menu.elapsedProgress() * 32.0F) & 3;
        int centerX = leftPos + 86;
        int centerY = topPos + 42;
        graphics.fill(centerX - 1, centerY - 1, centerX + 2, centerY + 2, 0xFFE9FBFF);
        if ((phase & 1) == 0) {
            graphics.fill(centerX - 1, centerY - 7, centerX + 2, centerY - 1, 0xFF79CDE7);
            graphics.fill(centerX - 1, centerY + 2, centerX + 2, centerY + 8, 0xFF79CDE7);
            graphics.fill(centerX - 7, centerY - 1, centerX - 1, centerY + 2, 0xFF79CDE7);
            graphics.fill(centerX + 2, centerY - 1, centerX + 8, centerY + 2, 0xFF79CDE7);
        } else {
            graphics.fill(centerX - 6, centerY - 6, centerX - 1, centerY - 1, 0xFF79CDE7);
            graphics.fill(centerX + 2, centerY + 2, centerX + 7, centerY + 7, 0xFF79CDE7);
            graphics.fill(centerX + 2, centerY - 6, centerX + 7, centerY - 1, 0xFF79CDE7);
            graphics.fill(centerX - 6, centerY + 2, centerX - 1, centerY + 7, 0xFF79CDE7);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x404040, false);
        Component status = Component.translatable(
            menu.isRunning() ? "gui.seasongreenhouse.device.running" : "gui.seasongreenhouse.device.idle"
        );
        int color = menu.isRunning() ? 0x3F7F3F : 0x777777;
        graphics.drawString(font, status, 137 - font.width(status) / 2, 31, color, false);
        Component effect = effectText();
        graphics.drawString(font, effect, 137 - font.width(effect) / 2, 43, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private Component effectText() {
        float temperature = menu.temperatureChange();
        if (temperature != 0.0F) {
            return Component.literal(String.format(Locale.ROOT, "%+.1f°C", temperature));
        }
        return Component.literal(String.format(Locale.ROOT, "%+.1f%%", menu.humidityChange()));
    }

    private final class StrengthSlider extends AbstractSliderButton {
        private int pendingStrength = -1;

        private StrengthSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), strengthValue(menu.strength(), menu.maximumStrength()));
            updateMessage();
        }

        private int selectedStrength() {
            return menu.maximumStrength() <= 1
                ? 1
                : Mth.clamp((int) Math.round(value * (menu.maximumStrength() - 1)) + 1, 1, menu.maximumStrength());
        }

        private void syncStrength(int strength) {
            if (pendingStrength != -1) {
                if (strength == pendingStrength) pendingStrength = -1;
                else return;
            }
            if (selectedStrength() == strength) return;
            value = strengthValue(strength, menu.maximumStrength());
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(strengthText(selectedStrength()));
        }

        @Override
        protected void applyValue() {
            int strength = selectedStrength();
            value = strengthValue(strength, menu.maximumStrength());
            updateMessage();
            if (minecraft != null
                && minecraft.gameMode != null
                && strength != menu.strength()
                && strength != pendingStrength) {
                pendingStrength = strength;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, strength);
            }
        }
    }
}
