package com.qweasd.seasongreenhouse.client;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.client.screen.ClimateDeviceScreen;
import com.qweasd.seasongreenhouse.client.screen.GreenhouseControllerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Registers client-only integrations without loading client classes on a server. */
@Mod(value = SeasonGreenhouse.MODID, dist = Dist.CLIENT)
public final class SeasonGreenhouseClient {
    public SeasonGreenhouseClient(ModContainer modContainer, IEventBus modEventBus) {
        modContainer.registerExtensionPoint(
            IConfigScreenFactory.class,
            (container, parent) -> new ConfigurationScreen(container, parent)
        );
        modEventBus.addListener(this::registerScreens);
    }

    private void registerScreens(RegisterMenuScreensEvent event) {
        event.register(SeasonGreenhouse.GREENHOUSE_CONTROLLER_MENU.get(), GreenhouseControllerScreen::new);
        event.register(SeasonGreenhouse.CLIMATE_DEVICE_MENU.get(), ClimateDeviceScreen::new);
    }
}
