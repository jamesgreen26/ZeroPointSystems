package g_mungus.zps;

import g_mungus.zps.block.ComposterDirtBlock;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.block.PowderSnowCauldronScoop;
import g_mungus.zps.blockentity.AssemblerBlockEntity;
import g_mungus.zps.blockentity.CoalBurnerBlockEntity;
import g_mungus.zps.blockentity.CreativePowerCellBlockEntity;
import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import g_mungus.zps.blockentity.ImpactPistonBlockEntity;
import g_mungus.zps.blockentity.ModBlockEntities;
import g_mungus.zps.blockentity.PowerCellBlockEntity;
import g_mungus.zps.blockentity.BeamCollectorBlockEntity;
import g_mungus.zps.blockentity.RoboticArmBlockEntity;
import g_mungus.zps.blockentity.RollingMillBlockEntity;
import g_mungus.zps.blockentity.gas.AirCompressorBlockEntity;
import g_mungus.zps.blockentity.gas.CryoCondenserBlockEntity;
import g_mungus.zps.blockentity.gas.VaporizerBlockEntity;
import g_mungus.zps.blockentity.SieveBlockEntity;
import g_mungus.zps.blockentity.reactor.HeatExchangerBlockEntity;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.common.world.poi.ExtendPoiTypesEvent;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import g_mungus.zps.client.ClientSetup;
import g_mungus.zps.client.ponder.ZPSPonderPlugin;
import g_mungus.zps.client.renderer.ZPSPartialModels;
import g_mungus.zps.compat.Compat;
import g_mungus.zps.config.ZPSConfig;
import g_mungus.zps.entity.ModEntities;
import g_mungus.zps.gametest.AssemblerGameTests;
import g_mungus.zps.gametest.ComposterDirtGameTests;
import g_mungus.zps.gametest.VaporizerGameTests;
import g_mungus.zps.gametest.CryoCondenserGameTests;
import g_mungus.zps.gametest.AirCompressorGameTests;
import g_mungus.zps.gametest.BrushableBlockGameTests;
import g_mungus.zps.gametest.ImpactPistonGameTests;
import g_mungus.zps.gametest.EnumPropertyWithAliasesGameTests;
import g_mungus.zps.gametest.RoboticArmGameTests;
import g_mungus.zps.gametest.CoalBurnerGameTests;
import g_mungus.zps.gametest.RollingMillGameTests;
import g_mungus.zps.gametest.TractorBeamGameTests;
import g_mungus.zps.gametest.TractorBeamSableGameTests;
import g_mungus.zps.item.ModCreativeTabs;
import g_mungus.zps.item.ModComponents;
import g_mungus.zps.item.ModItems;
import g_mungus.zps.item.PoweredToolItem;
import g_mungus.zps.gametest.CableNetworkGameTests;
import g_mungus.zps.gametest.ControllerGameTests;
import g_mungus.zps.gas.ModGases;
import g_mungus.zps.gas.ModParticles;
import g_mungus.zps.gametest.CreativeGasGeneratorGameTests;
import g_mungus.zps.gametest.FusionReactorGameTests;
import g_mungus.zps.gametest.GridTransferGameTests;
import g_mungus.zps.gametest.PowerCellMultiblockGameTests;
import g_mungus.zps.gametest.DripstoneGameTests;
import g_mungus.zps.gametest.PowderSnowCauldronGameTests;
import g_mungus.zps.gametest.SnowGolemGameTests;
import g_mungus.zps.gametest.DuctGameTests;
import g_mungus.zps.gametest.DuctTravelGameTests;
import g_mungus.zps.gametest.DuctTravelSableGameTests;
import g_mungus.zps.gametest.GasExposureGameTests;
import g_mungus.zps.gametest.GasEdgeGameTests;
import g_mungus.zps.gametest.ReactorWallApertureGameTests;
import g_mungus.zps.gametest.VentGameTests;
import g_mungus.zps.gametest.TextDisplayGameTests;
import g_mungus.zps.menu.ModMenus;
import g_mungus.zps.networking.ZPSGamePackets;
import g_mungus.zps.recipe.ModRecipes;
import g_mungus.zps.world.AtmosphericComposition;
import g_mungus.zps.world.AtmosphericCompositionModifier;
import g_mungus.zps.world.SkyBiomeSettings;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;
import net.neoforged.neoforge.items.wrapper.ForwardingItemHandler;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ZPSMod.MOD_ID)
public final class ZPSMod {
    public static final String MOD_ID = "zps";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public ZPSMod(IEventBus modEventBus, Dist dist, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, ZPSConfig.CONFIG_SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, ZPSConfig.SERVER_CONFIG_SPEC);
        DataFixerUpper.registerAliases();

        // Register blocks and block entities
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModComponents.COMPONENTS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModRecipes.RECIPE_TYPES.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        AtmosphericCompositionModifier.SERIALIZERS.register(modEventBus);
        ModGases.register();
        modEventBus.addListener(ZPSGamePackets::register);
        modEventBus.addListener(ZPSMod::registerGameTests);
        modEventBus.addListener(ZPSMod::registerCapabilities);
        modEventBus.addListener(ZPSMod::addBrushableBlocks);
        modEventBus.addListener(ZPSMod::extendPoiTypes);
        modEventBus.addListener(ZPSMod::commonSetup);
        modEventBus.addListener(SkyBiomeSettings::register);
        modEventBus.addListener(AtmosphericComposition::register);

        if (dist == Dist.CLIENT) {
            ZPSPonderPlugin.registerPlugin();
            ZPSPartialModels.init();
            modEventBus.register(ClientSetup.class);
        }

        Compat.onModInit(modEventBus);
    }

    public static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void registerGameTests(RegisterGameTestsEvent event) {
        event.register(TextDisplayGameTests.class);
        event.register(CableNetworkGameTests.class);
        event.register(ControllerGameTests.class);
        event.register(EnumPropertyWithAliasesGameTests.class);
        event.register(RoboticArmGameTests.class);
        event.register(CoalBurnerGameTests.class);
        event.register(RollingMillGameTests.class);
        event.register(AssemblerGameTests.class);
        event.register(ImpactPistonGameTests.class);
        event.register(ComposterDirtGameTests.class);
        event.register(BrushableBlockGameTests.class);
        event.register(GasEdgeGameTests.class);
        event.register(DuctGameTests.class);
        event.register(VentGameTests.class);
        event.register(CreativeGasGeneratorGameTests.class);
        event.register(DuctTravelGameTests.class);
        event.register(DuctTravelSableGameTests.class);
        event.register(GasExposureGameTests.class);
        event.register(VaporizerGameTests.class);
        event.register(CryoCondenserGameTests.class);
        event.register(AirCompressorGameTests.class);
        event.register(FusionReactorGameTests.class);
        event.register(GridTransferGameTests.class);
        event.register(ReactorWallApertureGameTests.class);
        event.register(PowerCellMultiblockGameTests.class);
        event.register(TractorBeamGameTests.class);
        event.register(TractorBeamSableGameTests.class);
        event.register(DripstoneGameTests.class);
        event.register(PowderSnowCauldronGameTests.class);
        event.register(SnowGolemGameTests.class);
    }

    /**
     * Vanilla's brushable block entity only accepts the two blocks it ships with, and an invalid
     * pairing is dropped on chunk load — taking the buried loot with it.
     */
    private static void commonSetup(FMLCommonSetupEvent event) {
        // Vanilla's cauldron interaction maps are plain hash maps, but not thread-safe to fill in parallel.
        event.enqueueWork(PowderSnowCauldronScoop::register);
    }

    private static void addBrushableBlocks(BlockEntityTypeAddBlocksEvent event) {
        event.modify(BlockEntityType.BRUSHABLE_BLOCK, ModBlocks.SUSPICIOUS_RED_SAND.get());
    }

    /**
     * A dirt-filled composter is still a farmer's workstation. Sharing the vanilla composter's PoI
     * type also means the swap between the two never touches the PoI record, so a farmer keeps its
     * claim on the job site, and with it its profession and trades, across both conversions.
     */
    private static void extendPoiTypes(ExtendPoiTypesEvent event) {
        event.addBlockToPoi(PoiTypes.FARMER, ModBlocks.COMPOSTER_DIRT.get());
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // Same arrangement NeoForge gives the vanilla composter: the state is re-read on every access,
        // so a handler someone is still holding goes inert once the dirt has been taken another way.
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, blockEntity, side) ->
                new ForwardingItemHandler(() -> level.getBlockState(pos).getBlock() instanceof ComposterDirtBlock composter
                        ? new SidedInvWrapper(composter.getContainer(level.getBlockState(pos), level, pos), side)
                        : EmptyItemHandler.INSTANCE), ModBlocks.COMPOSTER_DIRT.get());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.POWER_CELL.get(), PowerCellBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.POWER_CELL.get(), PowerCellBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.BEAM_COLLECTOR.get(), BeamCollectorBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.BEAM_COLLECTOR.get(), BeamCollectorBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.CREATIVE_POWER_CELL.get(), CreativePowerCellBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.CREATIVE_POWER_CELL.get(), CreativePowerCellBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.COAL_BURNER.get(), CoalBurnerBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.COAL_BURNER.get(), CoalBurnerBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.ROBOTIC_ARM.get(), RoboticArmBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.ROLLING_MILL.get(), RollingMillBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.ROLLING_MILL.get(), RollingMillBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.ASSEMBLER.get(), AssemblerBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.ASSEMBLER.get(), AssemblerBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SIEVE.get(), SieveBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.VAPORIZER.get(), VaporizerBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.VAPORIZER.get(), VaporizerBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.CRYO_CONDENSER.get(), CryoCondenserBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.CRYO_CONDENSER.get(), CryoCondenserBlockEntity::getItemHandler);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.AIR_COMPRESSOR.get(), AirCompressorBlockEntity::getEnergyStorage);
        // The Impact Piston has no inventory: energy only.
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.IMPACT_PISTON.get(), ImpactPistonBlockEntity::getEnergyStorage);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.GYROSCOPE.get(), GyroscopeBlockEntity::getEnergyStorage);
        // The Heat Exchanger only exposes FE on its outer face; the block entity checks the side.
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.HEAT_EXCHANGER.get(), HeatExchangerBlockEntity::getEnergyStorage);
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, ignored) -> new PoweredToolItem.StackEnergyStorage(stack),
                ModItems.POWER_DRILL.get(), ModItems.CHAINSAW.get());
    }
}
