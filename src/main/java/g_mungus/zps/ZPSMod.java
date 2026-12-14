package g_mungus.zps;

import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.blockentity.ModBlockEntities;
import g_mungus.zps.blockentity.PowerCellBlockEntity;
import g_mungus.zps.blockentity.BeamCollectorBlockEntity;
import g_mungus.zps.blockentity.RoboticArmBlockEntity;
import g_mungus.zps.blockentity.RollingMillBlockEntity;
import g_mungus.zps.blockentity.gas.VaporizerBlockEntity;
import g_mungus.zps.blockentity.SieveBlockEntity;
import g_mungus.zps.blockentity.reactor.HeatExchangerBlockEntity;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.entity.BlockEntityType;
import g_mungus.zps.client.ClientSetup;
import g_mungus.zps.client.ponder.ZPSPonderPlugin;
import g_mungus.zps.client.renderer.ZPSPartialModels;
import g_mungus.zps.compat.Compat;
import g_mungus.zps.compat.OptionalDataPacks;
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
import g_mungus.zps.item.ModCreativeTabs;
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
import g_mungus.zps.gametest.GasEdgeGameTests;
import g_mungus.zps.gametest.VentGameTests;
import g_mungus.zps.gametest.GasGaugeGameTests;
import g_mungus.zps.gametest.GasExposureGameTests;
import g_mungus.zps.gametest.ReactorWallApertureGameTests;
import g_mungus.zps.gametest.DuctTravelGameTests;
import g_mungus.zps.block.PowderSnowCauldronScoop;
import g_mungus.zps.gametest.TextDisplayGameTests;
import g_mungus.zps.menu.ModMenus;
import g_mungus.zps.networking.ZPSGamePackets;
import g_mungus.zps.recipe.ModRecipeBookTypes;
import g_mungus.zps.recipe.ModRecipes;
import g_mungus.zps.painting.ZPSPaintings;
import g_mungus.zps.mixin.BlockEntityTypeAccessor;
import g_mungus.zps.world.AtmosphericComposition;
import g_mungus.zps.world.AtmosphericCompositionModifier;
import g_mungus.zps.world.SkyBiomeSettings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.event.RegisterGameTestsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;

@Mod(ZPSMod.MOD_ID)
public final class ZPSMod {
    public static final String MOD_ID = "zps";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public ZPSMod(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();

        context.registerConfig(ModConfig.Type.CLIENT, ZPSConfig.CONFIG_SPEC);
        context.registerConfig(ModConfig.Type.SERVER, ZPSConfig.SERVER_CONFIG_SPEC);

        // Register blocks and block entities
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModRecipes.RECIPE_TYPES.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        AtmosphericCompositionModifier.SERIALIZERS.register(modEventBus);
        ModGases.register();
        ZPSPaintings.PAINTING_VARIANTS.register(modEventBus);

        // Register common setup event
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(ZPSMod::registerGameTests);
        // Registry aliases for in-place renames (must run during registration, before registries lock).
        modEventBus.addListener(DataFixerUpper::registerRenameAliases);

        modEventBus.addListener(SkyBiomeSettings::register);
        modEventBus.addListener(AtmosphericComposition::register);
        modEventBus.addListener(OptionalDataPacks::addPackFinders);

        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> ZPSPonderPlugin::registerPlugin);
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> ZPSPartialModels::init);

        // Force-initialise the extended vanilla RecipeBookType enum values during mod construction, so the
        // IExtensibleEnum#create hooks run before the recipe book is used.
        //noinspection ResultOfMethodCallIgnored
        ModRecipeBookTypes.ROLLING_MILL.getClass();

        Compat.onModInit(modEventBus);
    }

    public static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        ZPSGamePackets.register();
        event.enqueueWork(ZPSMod::addBrushableBlocks);
        // Vanilla's cauldron interaction maps are plain hash maps, not thread-safe to fill in parallel.
        event.enqueueWork(PowderSnowCauldronScoop::register);
    }


    /**
     * Vanilla's brushable block entity only accepts the two blocks it ships with, and an invalid
     * pairing is dropped on chunk load — taking the buried loot with it.
     */
    private static void addBrushableBlocks() {
        BlockEntityTypeAccessor accessor = (BlockEntityTypeAccessor) BlockEntityType.BRUSHABLE_BLOCK;
        Set<Block> validBlocks = new HashSet<>(accessor.zps$getValidBlocks());
        validBlocks.add(ModBlocks.SUSPICIOUS_RED_SAND.get());
        accessor.zps$setValidBlocks(Set.copyOf(validBlocks));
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
        event.register(BrushableBlockGameTests.class);
        event.register(ComposterDirtGameTests.class);
        event.register(DripstoneGameTests.class);
        event.register(PowderSnowCauldronGameTests.class);
        event.register(SnowGolemGameTests.class);
        event.register(PowerCellMultiblockGameTests.class);
        event.register(GasEdgeGameTests.class);
        event.register(DuctGameTests.class);
        event.register(VentGameTests.class);
        event.register(CreativeGasGeneratorGameTests.class);
        event.register(GasGaugeGameTests.class);
        event.register(GasExposureGameTests.class);
        event.register(VaporizerGameTests.class);
        event.register(CryoCondenserGameTests.class);
        event.register(AirCompressorGameTests.class);
        event.register(FusionReactorGameTests.class);
        event.register(GridTransferGameTests.class);
        event.register(ReactorWallApertureGameTests.class);
        event.register(TractorBeamGameTests.class);
        event.register(DuctTravelGameTests.class);
    }
}
