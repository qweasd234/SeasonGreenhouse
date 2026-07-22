package com.qweasd.seasongreenhouse;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class GreenhouseControllerScreen extends AbstractContainerScreen<GreenhouseControllerMenu> {
    private Button targetSeasonButton;
    private int displayedTargetSeason;

    public GreenhouseControllerScreen(GreenhouseControllerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 193;
        inventoryLabelY = 99;
    }

    @Override
    protected void init() {
        super.init();
        displayedTargetSeason = menu.targetSeasonId();
        targetSeasonButton = addRenderableWidget(Button.builder(
            targetSeasonText(displayedTargetSeason),
            button -> {
                displayedTargetSeason = (displayedTargetSeason + 1) % 4;
                if (minecraft != null && minecraft.gameMode != null) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, displayedTargetSeason);
                }
                button.setMessage(targetSeasonText(displayedTargetSeason));
            }
        ).bounds(leftPos + 88, topPos + 16, 80, 20).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        int syncedTarget = menu.targetSeasonId();
        if (syncedTarget != displayedTargetSeason) {
            displayedTargetSeason = syncedTarget;
            targetSeasonButton.setMessage(targetSeasonText(displayedTargetSeason));
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = leftPos;
        int top = topPos;
        graphics.fill(left, top, left + imageWidth, top + imageHeight, 0xFF202A2A);
        graphics.fill(left + 4, top + 4, left + imageWidth - 4, top + 105, 0xFF30413E);
        graphics.fill(left + 7, top + 110, left + imageWidth - 7, top + 190, 0xFFC6C6C6);
        drawSlot(graphics, left + 43, top + 66);
        drawSlot(graphics, left + 115, top + 66);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) drawSlot(graphics, left + 7 + column * 18, top + 110 + row * 18);
        }
        for (int column = 0; column < 9; column++) drawSlot(graphics, left + 7 + column * 18, top + 168);
    }

    private static void drawSlot(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, 0xFF101515);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8C9996);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xE8FFF8, false);
        Component state = Component.translatable(menu.isActive()
            ? "gui.seasongreenhouse.status.active"
            : "gui.seasongreenhouse.status.inactive");
        graphics.drawString(font, state, 8, 20, menu.isActive() ? 0x66FF99 : 0xFF7777, false);
        graphics.drawString(font, Component.translatable("gui.seasongreenhouse.light", menu.lightPercent()), 8, 34, 0xFFF5C96A, false);
        graphics.drawString(font, Component.translatable("gui.seasongreenhouse.temperature", String.format("%.1f", menu.temperature())), 8, 46, 0xFFFF9A66, false);
        graphics.drawString(font, Component.translatable("gui.seasongreenhouse.humidity", String.format("%.1f", menu.humidity())), 8, 58, 0xFF75CFFF, false);
        graphics.drawString(font, Component.translatable("gui.seasongreenhouse.seasons", seasonText(menu.seasonMask())), 8, 70, 0xFFBCEB9B, false);
        graphics.drawString(font, Component.translatable("gui.seasongreenhouse.area", menu.interiorSize()), 8, 82, 0xFFD8E7E3, false);
        graphics.drawString(font, Component.translatable("gui.seasongreenhouse.heat_slot"), 33, 88, 0xFFFFAA70, false);
        graphics.drawString(font, Component.translatable("gui.seasongreenhouse.humidity_slot"), 101, 88, 0xFF85D8FF, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x303030, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private static Component seasonText(int mask) {
        if (mask == 0) return Component.translatable("gui.seasongreenhouse.season.none");
        Component result = Component.empty();
        int added = 0;
        String[] keys = {"spring", "summer", "autumn", "winter"};
        int[] values = {1, 2, 4, 8};
        for (int index = 0; index < values.length; index++) {
            if ((mask & values[index]) == 0) continue;
            if (added++ > 0) result = result.copy().append("/");
            result = result.copy().append(Component.translatable("gui.seasongreenhouse.season." + keys[index]));
        }
        return result;
    }

    private static Component targetSeasonText(int id) {
        GreenhouseTargetSeason target = GreenhouseTargetSeason.byId(id);
        return Component.translatable(
            "gui.seasongreenhouse.target_season",
            Component.translatable("gui.seasongreenhouse.season." + target.translationSuffix())
        );
    }
}
