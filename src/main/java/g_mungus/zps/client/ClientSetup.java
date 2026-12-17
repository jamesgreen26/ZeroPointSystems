package g_mungus.zps.client;

import g_mungus.zps.block.gas.ThrusterBlock;

import net.minecraft.world.item.DyeColor;

import g_mungus.zps.client.exhaust.ExhaustLayer;
import g_mungus.zps.client.exhaust.ExhaustParticles;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.blockentity.ModBlockEntities;
import g_mungus.zps.client.model.connected.ConnectedModelLoader;
import g_mungus.zps.compat.ClutterNoMoreClientCompat;
import g_mungus.zps.client.model.connected.ConnectedTextureMeta;
import g_mungus.zps.client.model.connected.PiecedTileSource;
import g_mungus.zps.client.recipebook.ModRecipeBookCategories;
import g_mungus.zps.config.ZPSConfig;
import g_mungus.zps.recipe.ModRecipeBookTypes;
import g_mungus.zps.recipe.ModRecipes;
import net.createmod.catnip.config.ui.BaseConfigScreen;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterRecipeBookCategoriesEvent;
import java.util.List;
import java.util.Objects;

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
import g_mungus.zps.client.screens.RollingMillScreen;
import g_mungus.zps.client.screens.SieveScreen;
import g_mungus.zps.client.screens.CryoCondenserScreen;
import g_mungus.zps.client.screens.VaporizerScreen;
import g_mungus.zps.client.screens.BeamCollectorScreen;
import g_mungus.zps.client.tractor.TractorBeamRenderer;
import g_mungus.zps.block.BeamCollectorBlock;
import g_mungus.zps.commands.content.arguments.AssemblerRecipeArgument;
import g_mungus.zps.entity.ModEntities;
import g_mungus.zps.item.AddressPadClientHooks;
import g_mungus.zps.menu.ModMenus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import g_mungus.zps.client.reactor.WallCoats;
import g_mungus.zps.item.ModItems;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import java.io.IOException;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import g_mungus.zps.client.tooltip.ClientItemIconsTooltip;
import g_mungus.zps.client.tooltip.ItemIconsTooltip;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(value = Dist.CLIENT, modid = ZPSMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientSetup {
    private static final ModelResourceLocation ADDRESS_PAD_BER_MODEL =
            new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "address_pad_ber"), "inventory");
    private static final ModelResourceLocation ROBOTIC_ARM_SEGMENT_BER_MODEL =
            new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "robotic_arm_segment"), "inventory");
    private static final ModelResourceLocation ROBOTIC_ARM_SWIVEL_BASE_BER_MODEL =
            new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "robotic_arm_swivel_base"), "inventory");
    private static final ModelResourceLocation POWER_CELL_DIVIDER_BER_MODEL =
            new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(ZPSMod.MOD_ID, "power_cell_divider"), "inventory");
    private static final ModelResourceLocation POWER_DRILL_MODEL =
            new ModelResourceLocation(ZPSMod.resource("power_drill"), "inventory");
    private static final ModelResourceLocation CHAINSAW_MODEL =
            new ModelResourceLocation(ZPSMod.resource("chainsaw"), "inventory");

    @SubscribeEvent
    public static void onRegisterTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(ItemIconsTooltip.class, ClientItemIconsTooltip::new);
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
    public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        // Above the hotbar rather than over it: the player is still in the world while inside a duct.
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "duct_travel", DuctTravelOverlay.INSTANCE);
        // Under the whole HUD: the black takes the world away, while the hotbar, health and hunger
        // stay in view across the crawl, as they would on any other ride.
        event.registerBelowAll("duct_travel_fade", DuctTravelFade.INSTANCE);
        // Where the experience bar is, which it stands in for while the player is in a vent.
        event.registerAbove(VanillaGuiOverlay.EXPERIENCE_BAR.id(), "duct_travel_progress", DuctTravelProgressBar.INSTANCE);
    }

    @SubscribeEvent
    public static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ConnectedModelLoader.NAME, ConnectedModelLoader.INSTANCE);
    }

    static {
        // Registered as the class loads, at mod construction, before any atlas is stitched.
        Objects.requireNonNull(PiecedTileSource.TYPE);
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
            if (dye == null) {
                return -1;
            }
            float[] rgb = dye.getTextureDiffuseColors();
            return (int) (rgb[0] * 255) << 16 | (int) (rgb[1] * 255) << 8 | (int) (rgb[2] * 255);
        }, ModBlocks.THRUSTER.get());
    }

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ADDRESS_PAD_BER_MODEL);
        event.register(ROBOTIC_ARM_SEGMENT_BER_MODEL);
        event.register(ROBOTIC_ARM_SWIVEL_BASE_BER_MODEL);
        event.register(POWER_CELL_DIVIDER_BER_MODEL);
        event.register(ZPSMod.resource("block/power_cell_divider_2x2"));
        event.register(ZPSMod.resource("block/power_cell_divider_3x3"));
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

    /**
     * Registers the rolling mill's custom recipe book tab categories with Forge, so the vanilla recipe
     * book can build tabs for our {@link ModRecipeBookTypes#ROLLING_MILL} type (without this the tab list
     * is empty and opening the book throws). This also referencing {@link ModRecipeBookCategories} forces
     * its extended enum values to be created.
     */
    @SubscribeEvent
    public static void onRegisterRecipeBookCategories(RegisterRecipeBookCategoriesEvent event) {
        event.registerBookCategories(ModRecipeBookTypes.ROLLING_MILL,
                List.of(ModRecipeBookCategories.ROLLING_MILL_SEARCH, ModRecipeBookCategories.ROLLING_MILL));
        event.registerAggregateCategory(ModRecipeBookCategories.ROLLING_MILL_SEARCH,
                List.of(ModRecipeBookCategories.ROLLING_MILL));
        event.registerRecipeCategoryFinder(ModRecipes.ROLLING_TYPE.get(),
                recipe -> ModRecipeBookCategories.ROLLING_MILL);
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

    @SuppressWarnings("removal")
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            EntityRenderers.register(ModEntities.OCTO_MOUNTING.get(), OctoMountingRenderer::new);
            EntityRenderers.register(ModEntities.DODECA_MOUNTING.get(), DodecaMountingRenderer::new);
            EntityRenderers.register(ModEntities.DUCT_TRAVEL.get(), DuctTravelRenderer::new);
            MenuScreens.register(ModMenus.COAL_BURNER.get(), CoalBurnerScreen::new);
            MenuScreens.register(ModMenus.POWER_CELL.get(), PowerCellScreen::new);
            MenuScreens.register(ModMenus.ROLLING_MILL.get(), RollingMillScreen::new);
            MenuScreens.register(ModMenus.ASSEMBLER.get(), AssemblerScreen::new);
            MenuScreens.register(ModMenus.SIEVE.get(), SieveScreen::new);
            MenuScreens.register(ModMenus.VAPORIZER.get(), VaporizerScreen::new);
            MenuScreens.register(ModMenus.CRYO_CONDENSER.get(), CryoCondenserScreen::new);
            MenuScreens.register(ModMenus.BEAM_COLLECTOR.get(), BeamCollectorScreen::new);
            MenuScreens.register(ModMenus.AIR_COMPRESSOR.get(), AirCompressorScreen::new);
            // The set_recipe argument suggests recipe ids client-side (script terminal) against the synced level.
            AssemblerRecipeArgument.setClientLevelSupplier(() -> net.minecraft.client.Minecraft.getInstance().level);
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

            MinecraftForge.EVENT_BUS.addListener(AddressPadClientHooks::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(LaunchPlatformOutline::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(GasPressureOverlay::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(GasPressureOverlay::onPlayerTick);
            MinecraftForge.EVENT_BUS.addListener(ClientReactors::onChunkLoad);
            MinecraftForge.EVENT_BUS.addListener(ClientReactors::onChunkUnload);
            MinecraftForge.EVENT_BUS.addListener(ClientReactors::onLevelUnload);
            MinecraftForge.EVENT_BUS.addListener(ClientReactors::onLoggingOut);
            MinecraftForge.EVENT_BUS.addListener(ClientReactors::onClientTick);
            MinecraftForge.EVENT_BUS.addListener(ClientReactors::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(ExhaustParticles::onLevelUnload);
            MinecraftForge.EVENT_BUS.addListener(ExhaustParticles::onLoggingOut);
            MinecraftForge.EVENT_BUS.addListener(ExhaustParticles::onChunkLoad);
            MinecraftForge.EVENT_BUS.addListener(ExhaustLayer::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(ReactorGlowPreviews::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(TractorBeamRenderer::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(ReactorGlowPreviews::onLoggingOut);
            MinecraftForge.EVENT_BUS.addListener(ReactorGlowElement::onLoggingOut);
            MinecraftForge.EVENT_BUS.addListener(DuctTravelClientHooks::onRenderPlayer);
            MinecraftForge.EVENT_BUS.addListener(DuctTravelClientHooks::onRenderHand);
            MinecraftForge.EVENT_BUS.addListener(DuctTravelClientHooks::onPlayerTick);
            MinecraftForge.EVENT_BUS.addListener(DuctTravelProgressBar::onRenderGuiOverlay);
            MinecraftForge.EVENT_BUS.addListener(DuctTravelSounds::onPlaySound);
            MinecraftForge.EVENT_BUS.addListener(ControllerClientHooks::onClientTick);
            MinecraftForge.EVENT_BUS.addListener(ControllerClientHooks::onInteraction);
        });
    }

    @SubscribeEvent
    public static void loadCompleted(FMLLoadCompleteEvent event) {

        ModContainer modContainer = ModList.get()
                .getModContainerById(ZPSMod.MOD_ID)
                .orElseThrow(() -> new IllegalStateException("ZPS Mod Container missing after loadCompleted"));

        modContainer.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (mc, previousScreen) -> new BaseConfigScreen(previousScreen, ZPSMod.MOD_ID)));

        BaseConfigScreen.setDefaultActionFor(ZPSMod.MOD_ID, base -> base
                .withButtonLabels("Client Settings", null, "Server Settings")
                .withSpecs(ZPSConfig.CONFIG_SPEC, null, ZPSConfig.SERVER_CONFIG_SPEC)
        );
    }
} 
