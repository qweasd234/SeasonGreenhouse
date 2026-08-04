package com.qweasd.seasongreenhouse;

import com.qweasd.seasongreenhouse.config.Config;
import com.qweasd.seasongreenhouse.content.block.CoolerBlock;
import com.qweasd.seasongreenhouse.content.block.CreativeGreenhouseRegulatorBlock;
import com.qweasd.seasongreenhouse.content.block.DehumidifierBlock;
import com.qweasd.seasongreenhouse.content.block.FireplaceBlock;
import com.qweasd.seasongreenhouse.content.block.GreenhouseControllerBlock;
import com.qweasd.seasongreenhouse.content.block.HumidifierBlock;
import com.qweasd.seasongreenhouse.content.block.entity.ClimateDeviceBlockEntity;
import com.qweasd.seasongreenhouse.content.block.entity.GreenhouseControllerBlockEntity;
import com.qweasd.seasongreenhouse.content.menu.ClimateDeviceMenu;
import com.qweasd.seasongreenhouse.content.menu.GreenhouseControllerMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;

@Mod(SeasonGreenhouse.MODID)
public class SeasonGreenhouse {
    public static final String MODID = "seasongreenhouse";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(
        Registries.CREATIVE_MODE_TAB,
        MODID
    );
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(
        Registries.BLOCK_ENTITY_TYPE, MODID
    );
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, MODID);

    public static final DeferredBlock<GreenhouseControllerBlock> GREENHOUSE_CONTROLLER = BLOCKS.register(
        "greenhouse_controller",
        () -> new GreenhouseControllerBlock(BlockBehaviour.Properties.of().strength(3.5F).requiresCorrectToolForDrops())
    );
    public static final DeferredItem<BlockItem> GREENHOUSE_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(
        "greenhouse_controller", GREENHOUSE_CONTROLLER
    );
    public static final DeferredBlock<FireplaceBlock> FIREPLACE = BLOCKS.register(
        "fireplace",
        () -> new FireplaceBlock(BlockBehaviour.Properties.of()
            .strength(3.5F)
            .requiresCorrectToolForDrops()
            .lightLevel(state -> state.getValue(BlockStateProperties.ENABLED) ? 13 : 0))
    );
    public static final DeferredBlock<HumidifierBlock> HUMIDIFIER = BLOCKS.register(
        "humidifier",
        () -> new HumidifierBlock(BlockBehaviour.Properties.of().strength(3.5F).requiresCorrectToolForDrops())
    );
    public static final DeferredBlock<DehumidifierBlock> DEHUMIDIFIER = BLOCKS.register(
        "dehumidifier",
        () -> new DehumidifierBlock(BlockBehaviour.Properties.of().strength(3.5F).requiresCorrectToolForDrops())
    );
    public static final DeferredBlock<CoolerBlock> COOLER = BLOCKS.register(
        "cooler",
        () -> new CoolerBlock(BlockBehaviour.Properties.of().strength(3.5F).requiresCorrectToolForDrops())
    );
    public static final DeferredBlock<CreativeGreenhouseRegulatorBlock> CREATIVE_GREENHOUSE_REGULATOR = BLOCKS.register(
        "creative_greenhouse_regulator",
        () -> new CreativeGreenhouseRegulatorBlock(BlockBehaviour.Properties.of().strength(3.5F))
    );
    public static final DeferredItem<BlockItem> FIREPLACE_ITEM = ITEMS.registerSimpleBlockItem("fireplace", FIREPLACE);
    public static final DeferredItem<BlockItem> HUMIDIFIER_ITEM = ITEMS.registerSimpleBlockItem("humidifier", HUMIDIFIER);
    public static final DeferredItem<BlockItem> DEHUMIDIFIER_ITEM = ITEMS.registerSimpleBlockItem("dehumidifier", DEHUMIDIFIER);
    public static final DeferredItem<BlockItem> COOLER_ITEM = ITEMS.registerSimpleBlockItem("cooler", COOLER);
    public static final DeferredItem<BlockItem> CREATIVE_GREENHOUSE_REGULATOR_ITEM = ITEMS.registerSimpleBlockItem(
        "creative_greenhouse_regulator",
        CREATIVE_GREENHOUSE_REGULATOR
    );
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SEASON_GREENHOUSE_TAB = CREATIVE_MODE_TABS.register(
        "season_greenhouse",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.seasongreenhouse"))
            .icon(() -> new ItemStack(GREENHOUSE_CONTROLLER_ITEM.get()))
            .displayItems((parameters, output) -> {
                output.accept(GREENHOUSE_CONTROLLER_ITEM.get());
                output.accept(FIREPLACE_ITEM.get());
                output.accept(HUMIDIFIER_ITEM.get());
                output.accept(DEHUMIDIFIER_ITEM.get());
                output.accept(COOLER_ITEM.get());
                output.accept(CREATIVE_GREENHOUSE_REGULATOR_ITEM.get());
            })
            .build()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GreenhouseControllerBlockEntity>> GREENHOUSE_CONTROLLER_BLOCK_ENTITY =
        BLOCK_ENTITY_TYPES.register(
            "greenhouse_controller",
            () -> BlockEntityType.Builder.of(GreenhouseControllerBlockEntity::new, GREENHOUSE_CONTROLLER.get()).build(null)
        );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ClimateDeviceBlockEntity>> CLIMATE_DEVICE_BLOCK_ENTITY =
        BLOCK_ENTITY_TYPES.register(
            "climate_device",
            () -> BlockEntityType.Builder.of(
                ClimateDeviceBlockEntity::new,
                FIREPLACE.get(),
                HUMIDIFIER.get(),
                DEHUMIDIFIER.get(),
                COOLER.get()
            ).build(null)
        );
    public static final DeferredHolder<MenuType<?>, MenuType<GreenhouseControllerMenu>> GREENHOUSE_CONTROLLER_MENU =
        MENU_TYPES.register("greenhouse_controller", () -> IMenuTypeExtension.create(GreenhouseControllerMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<ClimateDeviceMenu>> CLIMATE_DEVICE_MENU =
        MENU_TYPES.register("climate_device", () -> IMenuTypeExtension.create(ClimateDeviceMenu::new));

    public SeasonGreenhouse(IEventBus modEventBus, ModContainer modContainer) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        MENU_TYPES.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
    }
}
