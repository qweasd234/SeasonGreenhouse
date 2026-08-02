package com.qweasd.seasongreenhouse.client.screen;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.content.menu.GreenhouseControllerMenu;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseAdjustment;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

public final class GreenhouseControllerScreen extends AbstractContainerScreen<GreenhouseControllerMenu> {
    private static final int CLIMATE_BAR_X = 72;
    private static final int TEMPERATURE_BAR_Y = 38;
    private static final int HUMIDITY_BAR_Y = 59;
    private static final int CLIMATE_BAR_WIDTH = 96;
    private static final int CLIMATE_BAR_HEIGHT = 5;
    private static final float MINIMUM_DISPLAY_TEMPERATURE = -10.0F;
    private static final float MAXIMUM_DISPLAY_TEMPERATURE = 45.0F;
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(
        SeasonGreenhouse.MODID,
        "textures/gui/container/greenhouse_controller.png"
    );
    private Button targetSeasonButton;
    private int displayedTargetSeason;

    public GreenhouseControllerScreen(GreenhouseControllerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 195;
        inventoryLabelY = 101;
    }

    @Override
    protected void init() {
        super.init();
        displayedTargetSeason = menu.targetSeasonId();
        targetSeasonButton = addRenderableWidget(Button.builder(
            targetSeasonText(displayedTargetSeason),
            button -> {
                displayedTargetSeason = (displayedTargetSeason + 1) % menu.targetSeasonCount();
                if (minecraft != null && minecraft.gameMode != null) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, displayedTargetSeason);
                }
                button.setMessage(targetSeasonText(displayedTargetSeason));
            }
        ).bounds(leftPos + 8, topPos + 80, 160, 20).build());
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
        graphics.blit(BACKGROUND, left, top, 0, 0, imageWidth, imageHeight, 256, 256);
        float normalizedTemperature = normalized(
            menu.temperature(),
            MINIMUM_DISPLAY_TEMPERATURE,
            MAXIMUM_DISPLAY_TEMPERATURE
        );
        drawClimateBar(
            graphics,
            left + CLIMATE_BAR_X,
            top + TEMPERATURE_BAR_Y,
            normalizedTemperature,
            temperatureColor(normalizedTemperature),
            normalized(menu.targetMinimumTemperature(), MINIMUM_DISPLAY_TEMPERATURE, MAXIMUM_DISPLAY_TEMPERATURE),
            normalized(menu.targetMaximumTemperature(), MINIMUM_DISPLAY_TEMPERATURE, MAXIMUM_DISPLAY_TEMPERATURE)
        );
        drawBaselineMarker(
            graphics,
            left + CLIMATE_BAR_X,
            top + TEMPERATURE_BAR_Y,
            normalized(menu.baselineTemperature(), MINIMUM_DISPLAY_TEMPERATURE, MAXIMUM_DISPLAY_TEMPERATURE)
        );
        drawClimateBar(
            graphics,
            left + CLIMATE_BAR_X,
            top + HUMIDITY_BAR_Y,
            normalized(menu.humidity(), 0.0F, 100.0F),
            0xFF4AACE3,
            normalized(menu.targetMinimumHumidity(), 0.0F, 100.0F),
            normalized(menu.targetMaximumHumidity(), 0.0F, 100.0F)
        );
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, Component.translatable("gui.seasongreenhouse.controller_header"), 8, 7, 0x404040, false);
        String stateKey = menu.isActive()
            ? "gui.seasongreenhouse.status.active_short"
            : menu.isSealed()
                ? "gui.seasongreenhouse.status.climate_invalid_short"
                : "gui.seasongreenhouse.status.inactive_short";
        Component state = Component.translatable(stateKey);
        graphics.fill(8, 20, 14, 26, menu.isActive() ? 0xFF55AA55 : 0xFFAA5555);
        graphics.drawString(font, state, 17, 19, menu.isActive() ? 0x3F7F3F : 0xA04040, false);
        drawFittedLine(graphics, Component.translatable("gui.seasongreenhouse.light", menu.lightPercent()), 106, 19, 0x404040);
        drawFittedLine(graphics, Component.translatable("gui.seasongreenhouse.temperature", String.format("%.1f", menu.temperature())), 8, 34, 0x404040);
        drawFittedLine(graphics, Component.translatable("gui.seasongreenhouse.humidity", String.format("%.1f", menu.humidity())), 8, 55, 0x404040);
        if (menu.isSealed()) {
            drawAdjustmentLine(graphics, adjustmentText(menu.adjustmentMask()), menu.isActive() ? 0x3F7F3F : 0xA06020);
        } else {
            drawFittedLine(
                graphics,
                Component.translatable("gui.seasongreenhouse.overview", seasonText(menu.seasonMask()), menu.interiorSize()),
                8,
                69,
                0x404040
            );
        }
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x303030, false);
    }

    private void drawAdjustmentLine(GuiGraphics graphics, Component text, int color) {
        drawFittedLine(graphics, text, 8, 69, color);
    }

    private void drawFittedLine(GuiGraphics graphics, Component text, int x, int y, int color) {
        String value = text.getString();
        int availableWidth = imageWidth - x - 8;
        if (font.width(value) > availableWidth) {
            value = font.plainSubstrByWidth(value, availableWidth);
        }
        graphics.drawString(font, value, x, y, color, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        renderClimateTooltip(graphics, mouseX, mouseY);
    }

    private void renderClimateTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (isInsideClimateBar(mouseX, mouseY, TEMPERATURE_BAR_Y)) {
            graphics.renderTooltip(
                font,
                Component.translatable(
                    "gui.seasongreenhouse.temperature_details",
                    String.format("%.1f", menu.temperature()),
                    String.format("%.1f", menu.baselineTemperature()),
                    String.format("%.1f", menu.targetMinimumTemperature()),
                    String.format("%.1f", menu.targetMaximumTemperature())
                ),
                mouseX,
                mouseY
            );
        } else if (isInsideClimateBar(mouseX, mouseY, HUMIDITY_BAR_Y)) {
            graphics.renderTooltip(
                font,
                Component.translatable(
                    "gui.seasongreenhouse.humidity_range",
                    String.format("%.1f", menu.humidity()),
                    String.format("%.1f", menu.targetMinimumHumidity()),
                    String.format("%.1f", menu.targetMaximumHumidity())
                ),
                mouseX,
                mouseY
            );
        }
    }

    private boolean isInsideClimateBar(int mouseX, int mouseY, int relativeY) {
        int x = leftPos + CLIMATE_BAR_X;
        int y = topPos + relativeY;
        return mouseX >= x && mouseX < x + CLIMATE_BAR_WIDTH
            && mouseY >= y && mouseY < y + CLIMATE_BAR_HEIGHT;
    }

    private static void drawClimateBar(
        GuiGraphics graphics,
        int x,
        int y,
        float progress,
        int fillColor,
        float targetMinimum,
        float targetMaximum
    ) {
        graphics.fill(x, y, x + CLIMATE_BAR_WIDTH, y + CLIMATE_BAR_HEIGHT, 0xFF373737);
        int innerWidth = CLIMATE_BAR_WIDTH - 2;
        graphics.fill(x + 1, y + 1, x + 1 + innerWidth, y + CLIMATE_BAR_HEIGHT - 1, 0xFF8B8B8B);
        int fillWidth = Mth.ceil(Mth.clamp(progress, 0.0F, 1.0F) * innerWidth);
        if (fillWidth > 0) {
            graphics.fill(x + 1, y + 1, x + 1 + fillWidth, y + CLIMATE_BAR_HEIGHT - 1, fillColor);
        }
        drawTargetMarker(graphics, x, y, innerWidth, targetMinimum);
        drawTargetMarker(graphics, x, y, innerWidth, targetMaximum);
    }

    private static void drawTargetMarker(GuiGraphics graphics, int x, int y, int innerWidth, float position) {
        int markerX = x + 1 + Mth.clamp(Math.round(position * (innerWidth - 1)), 0, innerWidth - 1);
        graphics.fill(markerX, y, markerX + 1, y + CLIMATE_BAR_HEIGHT, 0xFF55AA55);
    }

    private static void drawBaselineMarker(GuiGraphics graphics, int x, int y, float position) {
        int innerWidth = CLIMATE_BAR_WIDTH - 2;
        int markerX = x + 1 + Mth.clamp(Math.round(position * (innerWidth - 1)), 0, innerWidth - 1);
        graphics.fill(markerX - 1, y - 1, markerX + 2, y, 0xFFF0F0F0);
        graphics.fill(markerX, y, markerX + 1, y + CLIMATE_BAR_HEIGHT, 0xFFF0F0F0);
    }

    private static float normalized(float value, float minimum, float maximum) {
        return Mth.clamp((value - minimum) / (maximum - minimum), 0.0F, 1.0F);
    }

    private static int temperatureColor(float progress) {
        int red = Mth.lerpInt(progress, 0x4A, 0xE3);
        int green = Mth.lerpInt(progress, 0x9F, 0x6D);
        int blue = Mth.lerpInt(progress, 0xE6, 0x4F);
        return 0xFF000000 | red << 16 | green << 8 | blue;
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

    private Component targetSeasonText(int id) {
        String seasonName = menu.targetSeasonName(id);
        Component displayName = switch (seasonName.toLowerCase(Locale.ROOT)) {
            case "spring", "summer", "autumn", "winter" -> Component.translatable(
                "gui.seasongreenhouse.season." + seasonName.toLowerCase(Locale.ROOT)
            );
            default -> Component.literal(seasonName);
        };
        return Component.translatable(
            "gui.seasongreenhouse.target_season",
            displayName
        );
    }

    private static Component adjustmentText(int mask) {
        if (mask == 0) {
            return Component.translatable("gui.seasongreenhouse.adjustment.none");
        }
        Component actions = Component.empty();
        int added = 0;
        String[] keys = {"heat", "cool", "humidify", "dehumidify"};
        int[] values = {
            GreenhouseAdjustment.HEAT,
            GreenhouseAdjustment.COOL,
            GreenhouseAdjustment.HUMIDIFY,
            GreenhouseAdjustment.DEHUMIDIFY
        };
        for (int index = 0; index < values.length; index++) {
            if ((mask & values[index]) == 0) continue;
            if (added++ > 0) actions = actions.copy().append("/");
            actions = actions.copy().append(Component.translatable("gui.seasongreenhouse.adjustment." + keys[index]));
        }
        return Component.translatable("gui.seasongreenhouse.adjustment.required", actions);
    }
}
