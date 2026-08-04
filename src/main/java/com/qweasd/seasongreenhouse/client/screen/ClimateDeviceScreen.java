package com.qweasd.seasongreenhouse.client.screen;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.content.block.ClimateDeviceType;
import com.qweasd.seasongreenhouse.content.menu.ClimateDeviceMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

public final class ClimateDeviceScreen extends AbstractContainerScreen<ClimateDeviceMenu> {
    private static final int ANIMATION_SIZE = 16;
    private static final int ANIMATION_FRAMES = 4;
    private static final int ANIMATION_TEXTURE_WIDTH = ANIMATION_SIZE * ANIMATION_FRAMES;
    private static final int REMAINING_GAUGE_WIDTH = 53;
    private static final int WATER_TANK_X = 42;
    private static final int WATER_TANK_Y = 22;
    private static final int WATER_TANK_WIDTH = 10;
    private static final int WATER_TANK_HEIGHT = 31;
    private AdjustmentSlider adjustmentSlider;

    public ClimateDeviceScreen(ClimateDeviceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 177;
        inventoryLabelY = 84;
    }

    @Override
    protected void init() {
        super.init();
        adjustmentSlider = addRenderableWidget(new AdjustmentSlider(leftPos + 8, topPos + 64, 160, 18));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        adjustmentSlider.syncAdjustment(menu.adjustmentAmount());
    }

    private static double adjustmentValue(int adjustment, int maximumAdjustment) {
        return maximumAdjustment <= 0 ? 0.0D : (double) adjustment / maximumAdjustment;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(background(), leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        if (menu.deviceType() == ClimateDeviceType.HUMIDIFIER) {
            drawWaterTank(graphics);
        }
        if (!menu.isRunning()) return;

        graphics.fill(leftPos + 79, topPos + 35, leftPos + 95, topPos + 51, 0xFF091819);
        drawRemainingGauge(graphics);
        int frame = animationFrame();
        switch (menu.deviceType()) {
            case FIREPLACE -> drawVerticalProgressAnimation(graphics, frame, menu.remainingProgress());
            case HUMIDIFIER -> drawVerticalProgressAnimation(graphics, frame, menu.elapsedProgress());
            case DEHUMIDIFIER, COOLER -> drawFullAnimation(graphics, frame);
        }
    }

    private ResourceLocation background() {
        return ResourceLocation.fromNamespaceAndPath(
            SeasonGreenhouse.MODID,
            "textures/gui/container/" + menu.deviceType().getSerializedName() + ".png"
        );
    }

    private ResourceLocation animation() {
        return ResourceLocation.fromNamespaceAndPath(
            SeasonGreenhouse.MODID,
            "textures/gui/animations/" + menu.deviceType().getSerializedName() + ".png"
        );
    }

    private int animationFrame() {
        long gameTime = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0L;
        return (int) ((gameTime / 3L) % ANIMATION_FRAMES);
    }

    private void drawVerticalProgressAnimation(GuiGraphics graphics, int frame, float progress) {
        int height = Mth.clamp(Mth.ceil(progress * ANIMATION_SIZE), 1, ANIMATION_SIZE);
        int sourceY = ANIMATION_SIZE - height;
        graphics.blit(
            animation(),
            leftPos + 79,
            topPos + 35 + sourceY,
            frame * ANIMATION_SIZE,
            sourceY,
            ANIMATION_SIZE,
            height,
            ANIMATION_TEXTURE_WIDTH,
            ANIMATION_SIZE
        );
    }

    private void drawFullAnimation(GuiGraphics graphics, int frame) {
        graphics.blit(
            animation(),
            leftPos + 79,
            topPos + 35,
            frame * ANIMATION_SIZE,
            0,
            ANIMATION_SIZE,
            ANIMATION_SIZE,
            ANIMATION_TEXTURE_WIDTH,
            ANIMATION_SIZE
        );
    }

    private void drawRemainingGauge(GuiGraphics graphics) {
        int width = Mth.clamp(Mth.ceil(menu.remainingProgress() * REMAINING_GAUGE_WIDTH), 1, REMAINING_GAUGE_WIDTH);
        graphics.fill(leftPos + 109, topPos + 54, leftPos + 109 + width, topPos + 55, accentColor());
    }

    private void drawWaterTank(GuiGraphics graphics) {
        int x = leftPos + WATER_TANK_X;
        int y = topPos + WATER_TANK_Y;
        graphics.fill(x, y, x + WATER_TANK_WIDTH, y + WATER_TANK_HEIGHT, 0xFF373737);
        graphics.fill(x + 1, y + 1, x + WATER_TANK_WIDTH - 1, y + WATER_TANK_HEIGHT - 1, 0xFFC6C6C6);
        graphics.fill(x + 2, y + 2, x + WATER_TANK_WIDTH - 2, y + WATER_TANK_HEIGHT - 2, 0xFF091819);

        int innerHeight = WATER_TANK_HEIGHT - 4;
        int fillHeight = Mth.clamp(Mth.ceil(menu.waterLevel() * innerHeight), 0, innerHeight);
        if (fillHeight <= 0) return;
        int fillTop = y + WATER_TANK_HEIGHT - 2 - fillHeight;
        graphics.fill(x + 2, fillTop, x + WATER_TANK_WIDTH - 2, y + WATER_TANK_HEIGHT - 2, 0xFF278BC0);
        graphics.fill(x + 3, fillTop, x + WATER_TANK_WIDTH - 3, fillTop + 1, 0xFF8DDBF7);
    }

    private int accentColor() {
        return switch (menu.deviceType()) {
            case FIREPLACE -> 0xFFF4761E;
            case HUMIDIFIER -> 0xFF6FCCF4;
            case DEHUMIDIFIER -> 0xFF87DCB4;
            case COOLER -> 0xFFA5E7FC;
        };
    }

    private int accentTextColor() {
        return switch (menu.deviceType()) {
            case FIREPLACE -> 0xA63D18;
            case HUMIDIFIER -> 0x267BA5;
            case DEHUMIDIFIER -> 0x347D63;
            case COOLER -> 0x2D6E8D;
        };
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x404040, false);
        Component status = Component.translatable(
            menu.isRunning() ? "gui.seasongreenhouse.device.running" : "gui.seasongreenhouse.device.idle"
        );
        int color = menu.isRunning() ? accentTextColor() : 0x777777;
        graphics.drawString(font, status, 137 - font.width(status) / 2, 31, color, false);
        Component effect = effectText();
        graphics.drawString(font, effect, 137 - font.width(effect) / 2, 43, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (menu.deviceType() == ClimateDeviceType.HUMIDIFIER
            && isHovering(WATER_TANK_X, WATER_TANK_Y, WATER_TANK_WIDTH, WATER_TANK_HEIGHT, mouseX, mouseY)) {
            graphics.renderTooltip(
                font,
                Component.translatable(
                    "gui.seasongreenhouse.device.water_tank",
                    menu.waterAmount(),
                    menu.waterCapacity()
                ),
                mouseX,
                mouseY
            );
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (adjustmentSlider != null && adjustmentSlider.isMouseDragging()) {
            return adjustmentSlider.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private Component effectText() {
        int adjustment = menu.adjustmentAmount();
        if (adjustment == 0) return Component.literal("0");
        return Component.translatable(
            "gui.seasongreenhouse.device.effect." + menu.deviceType().getSerializedName(),
            adjustment
        );
    }

    private Component adjustmentText(int adjustment) {
        if (adjustment == 0) return Component.translatable("gui.seasongreenhouse.device.adjustment.off");
        return Component.translatable(
            "gui.seasongreenhouse.device.adjustment." + menu.deviceType().getSerializedName(),
            adjustment
        );
    }

    private final class AdjustmentSlider extends AbstractSliderButton {
        private int pendingAdjustment = -1;
        private boolean dragging;

        private AdjustmentSlider(int x, int y, int width, int height) {
            super(
                x,
                y,
                width,
                height,
                Component.empty(),
                adjustmentValue(menu.adjustmentAmount(), menu.maximumAdjustment())
            );
            updateMessage();
        }

        private int selectedAdjustment() {
            return Mth.clamp(
                (int) Math.round(value * menu.maximumAdjustment()),
                0,
                menu.maximumAdjustment()
            );
        }

        private boolean isMouseDragging() {
            return dragging;
        }

        private void syncAdjustment(int adjustment) {
            if (dragging) return;
            if (pendingAdjustment != -1) {
                if (adjustment == pendingAdjustment) pendingAdjustment = -1;
                else return;
            }
            if (selectedAdjustment() == adjustment) return;
            value = adjustmentValue(adjustment, menu.maximumAdjustment());
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(adjustmentText(selectedAdjustment()));
        }

        @Override
        protected void applyValue() {
            updateMessage();
            if (dragging) return;

            int adjustment = selectedAdjustment();
            value = adjustmentValue(adjustment, menu.maximumAdjustment());
            updateMessage();
            submitAdjustment(adjustment);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            dragging = true;
            super.onClick(mouseX, mouseY);
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            if (!dragging) return;
            dragging = false;
            int adjustment = selectedAdjustment();
            value = adjustmentValue(adjustment, menu.maximumAdjustment());
            updateMessage();
            submitAdjustment(adjustment);
        }

        private void submitAdjustment(int adjustment) {
            if (minecraft != null
                && minecraft.gameMode != null
                && adjustment != menu.adjustmentAmount()
                && adjustment != pendingAdjustment) {
                pendingAdjustment = adjustment;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, adjustment);
            }
        }
    }
}
