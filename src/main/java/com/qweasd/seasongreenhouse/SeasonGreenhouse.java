package com.qweasd.seasongreenhouse;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SeasonGreenhouse.MODID)
public class SeasonGreenhouse {
    public static final String MODID = "seasongreenhouse";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final DeferredBlock<GreenhouseControllerBlock> GREENHOUSE_CONTROLLER = BLOCKS.register(
        "greenhouse_controller",
        () -> new GreenhouseControllerBlock(BlockBehaviour.Properties.of().strength(3.5F).requiresCorrectToolForDrops())
    );
    public static final DeferredItem<BlockItem> GREENHOUSE_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(
        "greenhouse_controller", GREENHOUSE_CONTROLLER
    );

    public SeasonGreenhouse(IEventBus modEventBus, ModContainer modContainer) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        modEventBus.addListener(this::addCreative);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(GREENHOUSE_CONTROLLER_ITEM);
        }
    }
}
