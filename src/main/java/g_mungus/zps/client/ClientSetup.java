package g_mungus.zps.client;

import g_mungus.zps.block.gas.ThrusterBlock;

import net.minecraft.world.item.DyeColor;

import g_mungus.zps.client.exhaust.ExhaustLayer;
import g_mungus.zps.client.exhaust.ExhaustParticles;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.BeamCollectorBlock;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.blockentity.ModBlockEntities;
import g_mungus.zps.client.tooltip.ClientItemIconsTooltip;
import g_mungus.zps.client.tooltip.ItemIconsTooltip;
import g_mungus.zps.client.model.connected.ConnectedModelLoader;
import g_mungus.zps.compat.ClutterNoMoreClientCompat;
import g_mungus.zps.client.reactor.WallCoats;
import g_mungus.zps.client.model.connected.ConnectedTextureMeta;
import g_mungus.zps.client.model.connected.PiecedTileSource;
import g_mungus.zps.client.recipebook.ModRecipeBookCategories;
import g_mungus.zps.client.renderer.*;
import g_mungus.zps.client.screens.AirCompressorScreen;
import g_mungus.zps.client.screens.AssemblerScreen;
import g_mungus.zps.client.screens.CoalBurnerScreen;
import g_mungus.zps.client.screens.ControllerClientHooks;
import g_mungus.zps.client.debug.GasPressureOverlay;
import g_mungus.zps.client.ponder.api.ReactorGlowElement;
import g_mungus.zps.client.particle.GasParticle;
import g_mungus.zps.client.reactor.ClientReactors;
import g_mungus.zps.client.reactor.ReactorGlowPreviews;
import g_mungus.zps.client.reactor.ReactorGlowRenderer;
import g_mungus.zps.client.reactor.ReactorWallOverlayRenderer;
import g_mungus.zps.client.reactor.ReactorWallOverlayVisual;
import g_mungus.zps.client.reactor.ReactorWallOverlays;
import g_mungus.zps.gas.ModParticles;
import g_mungus.zps.client.screens.PowerCellScreen;
import g_mungus.zps.client.screens.BeamCollectorScreen;
import g_mungus.zps.client.tractor.TractorBeamRenderer;
import g_mungus.zps.client.screens.RollingMillScreen;
import g_mungus.zps.client.screens.SieveScreen;
import g_mungus.zps.client.screens.CryoCondenserScreen;
import g_mungus.zps.client.screens.VaporizerScreen;
import g_mungus.zps.config.ZPSConfig;
import g_mungus.zps.entity.ModEntities;
import g_mungus.zps.item.AddressPadClientHooks;
import g_mungus.zps.item.ModItems;
import g_mungus.zps.menu.ModMenus;
import g_mungus.zps.recipe.ModRecipeBookTypes;
import g_mungus.zps.recipe.ModRecipes;
import net.createmod.catnip.config.ui.BaseConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import g_mungus.zps.commands.content.arguments.AssemblerRecipeArgument;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RegisterRecipeBookCategoriesEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.util.List;
import java.util.function.Supplier;

public class ClientSetup {
    private static final ModelResourceLocation ADDRESS_PAD_BER_MODEL =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "item/address_pad_ber"));
    private static final ModelResourceLocation ROBOTIC_ARM_SEGMENT_BER_MODEL =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "item/robotic_arm_segment"));
    private static final ModelResourceLocation ROBOTIC_ARM_SWIVEL_BASE_BER_MODEL =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "item/robotic_arm_swivel_base"));
    private static final ModelResourceLocation POWER_CELL_DIVIDER_BER_MODEL =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "item/power_cell_divider"));
    private static final ModelResourceLocation POWER_CELL_DIVIDER_2X2_BER_MODEL =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "block/power_cell_divider_2x2"));
    private static final ModelResourceLocation POWER_CELL_DIVIDER_3X3_BER_MODEL =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "block/power_cell_divider_3x3"));
    private static final ModelResourceLocation POWER_DRILL_MODEL =
            new ModelResourceLocation(ZPSMod.resource("power_drill"), "inventory");
    private static final ModelResourceLocation CHAINSAW_MODEL =
            new ModelResourceLocation(ZPSMod.resource("chainsaw"), "inventory");

    @SubscribeEvent
    public static void onRegisterTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(ItemIconsTooltip.class, ClientItemIconsTooltip::new);
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        // Above the hotbar rather than over it: the player is still in the world while inside a duct.
        event.registerAbove(VanillaGuiLayers.HOTBAR, ZPSMod.resource("duct_travel"),
                DuctTravelOverlay.INSTANCE);
        // Under the whole HUD: the black takes the world away, while the hotbar, health and hunger
        // stay in view across the crawl, as they would on any other ride.
        event.registerBelowAll(ZPSMod.resource("duct_travel_fade"), DuctTravelFade.INSTANCE);
        // Where the experience bar is, which it stands in for while the player is in a vent.
        event.registerAbove(VanillaGuiLayers.EXPERIENCE_BAR, ZPSMod.resource("duct_travel_progress"),
                DuctTravelProgressBar.INSTANCE);
    }

    @SubscribeEvent
    public static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ConnectedModelLoader.ID, ConnectedModelLoader.INSTANCE);
    }

    @SubscribeEvent
    public static void onRegisterSpriteSourceTypes(RegisterSpriteSourceTypesEvent event) {
        event.register(ZPSMod.resource("pieced_tiles"), PiecedTileSource.TYPE);
    }

    /** Core shaders: the reactor glow, the tractor beam, and the exhaust layer's depth copy and composite. */
    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
        ReactorGlowRenderer.onRegisterShaders(event);
        TractorBeamRenderer.onRegisterShaders(event);
        ExhaustLayer.onRegisterShaders(event);
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        // Connected-texture metadata is cached at bake time; drop it on reload so it is re-read.
        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> ConnectedTextureMeta.clear());
        // The exhaust simulation's own shaders are read from resources.
        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> ExhaustParticles.onResourcesReloaded());
        // Wall coats are built from baked models, which a reload replaces, and the glow meshes from them.
        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> {
            WallCoats.clear();
            ClientReactors.invalidateMeshes();
            ReactorGlowElement.releaseAll();
        });
    }

    /** The item models carry the face overlay on tint index 0, shown in its unpowered colour. */
    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> tintIndex == 0 ? 0xFF000000 | ReactorWallOverlays.OFF_COLOR : -1,
                ModItems.REACTOR_PORT.get());
        event.register((stack, tintIndex) -> tintIndex == 0 ? BeamCollectorBlock.lampColor(0) : -1,
                ModItems.BEAM_COLLECTOR.get());
    }

    /** The Beam Collector's lamps sit on tint index 0 and take their colour from the redstone signal. */
    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> tintIndex == 0
                        ? BeamCollectorBlock.lampColor(state.getValue(BeamCollectorBlock.POWER)) : -1,
                ModBlocks.BEAM_COLLECTOR.get());
        // A dyed thruster's band sits on tint index 0, in its dye's colour.
        event.register((state, level, pos, tintIndex) -> {
            DyeColor dye = tintIndex == 0 ? state.getValue(ThrusterBlock.COLOR).dye() : null;
            return dye == null ? -1 : dye.getTextureDiffuseColor();
        }, ModBlocks.THRUSTER.get());
    }

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ADDRESS_PAD_BER_MODEL);
        event.register(ROBOTIC_ARM_SEGMENT_BER_MODEL);
        event.register(ROBOTIC_ARM_SWIVEL_BASE_BER_MODEL);
        event.register(POWER_CELL_DIVIDER_BER_MODEL);
        event.register(POWER_CELL_DIVIDER_2X2_BER_MODEL);
        event.register(POWER_CELL_DIVIDER_3X3_BER_MODEL);
        event.register(PoweredToolItemRenderer.BASE_MODEL);
        event.register(PoweredToolItemRenderer.HEAD_MODEL);
        event.register(ChainsawItemRenderer.BLADE_MODEL);
        event.register(RollingMillBlockEntityRenderer.ROLLER_MODEL);
        event.register(ImpactPistonBlockEntityRenderer.ROD_MODEL);
        event.register(ThrusterNozzleRenderer.NOZZLE_MODEL);
        event.register(GyroscopeCoreRenderer.CORE_MODEL);
        event.register(GasGaugeBlockEntityRenderer.NEEDLE_MODEL);
        event.register(GasGaugeBlockEntityRenderer.PRESSURE_NEEDLE_MODEL);
        event.register(LargeSpaceDoorBlockEntityRenderer.LEFT_MODEL);
        event.register(LargeSpaceDoorBlockEntityRenderer.RIGHT_MODEL);
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        BakedModel powerDrillModel = event.getModels().get(POWER_DRILL_MODEL);
        if (powerDrillModel != null) {
            event.getModels().put(POWER_DRILL_MODEL, new CustomRendererItemModel(powerDrillModel));
        }
        BakedModel chainsawModel = event.getModels().get(CHAINSAW_MODEL);
        if (chainsawModel != null) {
            event.getModels().put(CHAINSAW_MODEL, new CustomRendererItemModel(chainsawModel));
        }
        if (ModList.get().isLoaded("clutternomore")) {
            ClutterNoMoreClientCompat.wrapShapeModels(event.getModels());
        }
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        // Kelvin's own gas particle renderer, driven by our sprite set.
        event.registerSpriteSet(ModParticles.FLUX.get(), GasParticle.Provider::new);
        event.registerSpriteSet(ModParticles.AETHER.get(), GasParticle.Provider::new);
        event.registerSpriteSet(ModParticles.STEAM.get(), GasParticle.Provider::new);
        event.registerSpriteSet(ModParticles.STELLANE.get(), GasParticle.Provider::new);
    }

    @SubscribeEvent
    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.COAL_BURNER.get(), CoalBurnerScreen::new);
        event.register(ModMenus.POWER_CELL.get(), PowerCellScreen::new);
        event.register(ModMenus.BEAM_COLLECTOR.get(), BeamCollectorScreen::new);
        event.register(ModMenus.ROLLING_MILL.get(), RollingMillScreen::new);
        event.register(ModMenus.ASSEMBLER.get(), AssemblerScreen::new);
        event.register(ModMenus.SIEVE.get(), SieveScreen::new);
        event.register(ModMenus.VAPORIZER.get(), VaporizerScreen::new);
        event.register(ModMenus.CRYO_CONDENSER.get(), CryoCondenserScreen::new);
        event.register(ModMenus.AIR_COMPRESSOR.get(), AirCompressorScreen::new);
    }

    @SubscribeEvent
    public static void onRegisterRecipeBookCategories(RegisterRecipeBookCategoriesEvent event) {
        event.registerAggregateCategory(ModRecipeBookCategories.ROLLING_MILL_SEARCH, List.of(ModRecipeBookCategories.ROLLING_MILL));
        event.registerBookCategories(ModRecipeBookTypes.ROLLING_MILL,
                List.of(ModRecipeBookCategories.ROLLING_MILL_SEARCH, ModRecipeBookCategories.ROLLING_MILL));
        event.registerRecipeCategoryFinder(ModRecipes.ROLLING_TYPE.get(), recipe -> ModRecipeBookCategories.ROLLING_MILL);
    }

    @SuppressWarnings({"deprecation", "removal"})
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // Lets the (common-side) recipe argument reach the client's synced recipe manager for suggestions.
            AssemblerRecipeArgument.setClientLevelSupplier(() -> Minecraft.getInstance().level);
            EntityRenderers.register(ModEntities.OCTO_MOUNTING.get(), OctoMountingRenderer::new);
            EntityRenderers.register(ModEntities.DODECA_MOUNTING.get(), DodecaMountingRenderer::new);
            EntityRenderers.register(ModEntities.DUCT_TRAVEL.get(), DuctTravelRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.GRADUATED_LEVER.get(), GraduatedLeverBlockEntityRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.DATA_LECTERN.get(), DataLecternBlockEntityRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.SCRIPT_TERMINAL.get(), ScriptTerminalBlockEntityRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.TEXT_DISPLAY.get(), TextDisplayBlockEntityRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.RADIO_TRANSMITTER.get(), RadioTransmitterBlockEntityRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.RADIO_RECEIVER.get(), RadioReceiverBlockEntityRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.ROBOTIC_ARM.get(), RoboticArmBlockEntityRenderer::new);
            SimpleBlockEntityVisualizer.builder(ModBlockEntities.ROBOTIC_ARM.get())
                    .factory(RoboticArmVisual::new)
                    // The BER keeps rendering the held item, debug overlays, and the on-ship fallback
                    .neverSkipVanillaRender()
                    .apply();
            BlockEntityRenderers.register(ModBlockEntities.ROLLING_MILL.get(), RollingMillBlockEntityRenderer::new);
            SimpleBlockEntityVisualizer.builder(ModBlockEntities.ROLLING_MILL.get())
                    .factory(RollingMillVisual::new)
                    // The BER draws the rollers as a fallback when Flywheel's backend is unavailable.
                    .neverSkipVanillaRender()
                    .apply();
            BlockEntityRenderers.register(ModBlockEntities.IMPACT_PISTON.get(), ImpactPistonBlockEntityRenderer::new);
            SimpleBlockEntityVisualizer.builder(ModBlockEntities.IMPACT_PISTON.get())
                    .factory(ImpactPistonVisual::new)
                    // The BER draws the rod as a fallback when Flywheel's backend is unavailable.
                    .neverSkipVanillaRender()
                    .apply();
            BlockEntityRenderers.register(ModBlockEntities.THRUSTER.get(), ThrusterNozzleRenderer::new);
            SimpleBlockEntityVisualizer.builder(ModBlockEntities.THRUSTER.get())
                    .factory(ThrusterNozzleVisual::new)
                    // The BER draws the nozzle as a fallback when Flywheel's backend is unavailable.
                    .neverSkipVanillaRender()
                    .apply();
            BlockEntityRenderers.register(ModBlockEntities.GYROSCOPE.get(), GyroscopeCoreRenderer::new);
            SimpleBlockEntityVisualizer.builder(ModBlockEntities.GYROSCOPE.get())
                    .factory(GyroscopeCoreVisual::new)
                    // The BER draws the wheel as a fallback when Flywheel's backend is unavailable.
                    .neverSkipVanillaRender()
                    .apply();
            BlockEntityRenderers.register(ModBlockEntities.REACTOR_PORT.get(), ReactorWallOverlayRenderer::new);
            SimpleBlockEntityVisualizer.builder(ModBlockEntities.REACTOR_PORT.get())
                    .factory(ReactorWallOverlayVisual::new)
                    // The BER draws the overlay as a fallback when Flywheel's backend is unavailable.
                    .neverSkipVanillaRender()
                    .apply();
            BlockEntityRenderers.register(ModBlockEntities.SERIAL_BUS.get(), RedstoneBandRenderer::new);
            SimpleBlockEntityVisualizer.builder(ModBlockEntities.SERIAL_BUS.get())
                    .factory(RedstoneBandVisual::new)
                    // The BER draws the band as a fallback when Flywheel's backend is unavailable.
                    .neverSkipVanillaRender()
                    .apply();
            BlockEntityRenderers.register(ModBlockEntities.REDSTONE_CONVERTER.get(), RedstoneBandRenderer::new);
            SimpleBlockEntityVisualizer.builder(ModBlockEntities.REDSTONE_CONVERTER.get())
                    .factory(RedstoneBandVisual::new)
                    .neverSkipVanillaRender()
                    .apply();
            BlockEntityRenderers.register(ModBlockEntities.POWER_CELL.get(), PowerCellBlockEntityRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.GAS_GAUGE.get(), GasGaugeBlockEntityRenderer::new);
            BlockEntityRenderers.register(ModBlockEntities.LARGE_SPACE_DOOR.get(), LargeSpaceDoorBlockEntityRenderer::new);
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.DENSE_CABLE_SEPARATOR.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.DENSE_CABLE_COMPRESSOR.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.GYROSCOPE.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.DATA_CABLE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SERIAL_BUS.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.RADIO_ANTENNA.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.DATA_TRANSCRIBER.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.REINFORCED_GLASS.get(), RenderType.translucent());

            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SPACE_SCAFFOLD.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SPACE_METAL_LADDER.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SPACE_TRUSS.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SPACE_GRATING_BLOCK.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.CATWALK_STAIRS.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.CATWALK.get(), RenderType.cutout());

            NeoForge.EVENT_BUS.addListener(AddressPadClientHooks::onRenderLevelStage);
            NeoForge.EVENT_BUS.addListener(LaunchPlatformOutline::onRenderLevelStage);
            NeoForge.EVENT_BUS.addListener(GasPressureOverlay::onRenderLevelStage);
            NeoForge.EVENT_BUS.addListener(GasPressureOverlay::onPlayerTick);
            NeoForge.EVENT_BUS.addListener(ClientReactors::onChunkLoad);
            NeoForge.EVENT_BUS.addListener(ClientReactors::onChunkUnload);
            NeoForge.EVENT_BUS.addListener(ClientReactors::onLevelUnload);
            NeoForge.EVENT_BUS.addListener(ClientReactors::onLoggingOut);
            NeoForge.EVENT_BUS.addListener(ClientReactors::onClientTick);
            NeoForge.EVENT_BUS.addListener(ClientReactors::onRenderLevelStage);
            NeoForge.EVENT_BUS.addListener(ExhaustParticles::onClientTick);
            NeoForge.EVENT_BUS.addListener(ExhaustParticles::onLevelUnload);
            NeoForge.EVENT_BUS.addListener(ExhaustParticles::onLoggingOut);
            NeoForge.EVENT_BUS.addListener(ExhaustParticles::onChunkLoad);
            NeoForge.EVENT_BUS.addListener(ExhaustLayer::onRenderLevelStage);
            NeoForge.EVENT_BUS.addListener(ReactorGlowPreviews::onRenderLevelStage);
            NeoForge.EVENT_BUS.addListener(TractorBeamRenderer::onRenderLevelStage);
            NeoForge.EVENT_BUS.addListener(ReactorGlowPreviews::onLoggingOut);
            NeoForge.EVENT_BUS.addListener(ReactorGlowElement::onLoggingOut);
            NeoForge.EVENT_BUS.addListener(DuctTravelClientHooks::onRenderPlayer);
            NeoForge.EVENT_BUS.addListener(DuctTravelClientHooks::onRenderHand);
            NeoForge.EVENT_BUS.addListener(DuctTravelClientHooks::onPlayerTick);
            NeoForge.EVENT_BUS.addListener(DuctTravelProgressBar::onRenderGuiLayer);
            NeoForge.EVENT_BUS.addListener(DuctTravelSounds::onPlaySound);
            NeoForge.EVENT_BUS.addListener(ControllerClientHooks::onClientTick);
            NeoForge.EVENT_BUS.addListener(ControllerClientHooks::onInteraction);
        });
    }

    @SubscribeEvent
    public static void loadCompleted(FMLLoadCompleteEvent event) {

        ModContainer modContainer = ModList.get()
                .getModContainerById(ZPSMod.MOD_ID)
                .orElseThrow(() -> new IllegalStateException("ZPS Mod Container missing after loadCompleted"));

        Supplier<IConfigScreenFactory> configScreen = () ->
                (mc, previousScreen) -> new BaseConfigScreen(previousScreen, ZPSMod.MOD_ID);
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, configScreen);

        BaseConfigScreen.setDefaultActionFor(ZPSMod.MOD_ID, base -> base
                .withButtonLabels("Client Settings", null, "Server Settings")
                .withSpecs(ZPSConfig.CONFIG_SPEC, null, ZPSConfig.SERVER_CONFIG_SPEC)
        );
    }
} 
