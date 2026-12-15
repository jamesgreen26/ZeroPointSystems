package g_mungus.zps.item;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.multiblock.MultiblockBlockItem;
import g_mungus.zps.block.BeamCollectorBlockItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.*;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = 
        DeferredRegister.create(ForgeRegistries.ITEMS, ZPSMod.MOD_ID);

    public static final List<RegistryObject<Item>> DYNAMIC_ITEMS = new ArrayList<>();

    public static final RegistryObject<Item> OCTO_CONTROLLER = ITEMS.register("octo_controller",
            () -> new BlockItem(ModBlocks.OCTO_CONTROLLER.get(), new Item.Properties()));

    public static final RegistryObject<Item> DODECA_CONTROLLER = ITEMS.register("dodeca_controller",
            () -> new BlockItem(ModBlocks.DODECA_CONTROLLER.get(), new Item.Properties()));

    public static final RegistryObject<Item> DENSE_CABLE_SEPARATOR = ITEMS.register("dense_cable_separator",
            () -> new BlockItem(ModBlocks.DENSE_CABLE_SEPARATOR.get(), new Item.Properties()));
    public static final RegistryObject<Item> DENSE_CABLE_COMPRESSOR = ITEMS.register("dense_cable_compressor",
            () -> new BlockItem(ModBlocks.DENSE_CABLE_COMPRESSOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> CABLE_INSULATION = ITEMS.register("cable_insulation",
            () -> new BlockItem(ModBlocks.CABLE_INSULATION.get(), new Item.Properties()));

    public static final RegistryObject<Item> STEPUP_TRANSFORMER = ITEMS.register("stepup_transformer",
            () -> new BlockItem(ModBlocks.STEPUP_TRANSFORMER.get(), new Item.Properties()));

    public static final RegistryObject<Item> STEPDOWN_TRANSFORMER = ITEMS.register("stepdown_transformer",
            () -> new BlockItem(ModBlocks.STEPDOWN_TRANSFORMER.get(), new Item.Properties()));

    public static final RegistryObject<Item> REDSTONE_CONVERTER = ITEMS.register("redstone_converter",
            () -> new BlockItem(ModBlocks.REDSTONE_CONVERTER.get(), new Item.Properties()));

    public static final RegistryObject<Item> DENSE_CABLES = ITEMS.register("dense_cables",
            () -> new BlockItem(ModBlocks.DENSE_CABLES.get(), new Item.Properties()));

    public static final RegistryObject<Item> SWITCH_PANEL = ITEMS.register("switch_panel",
            () -> new BlockItem(ModBlocks.SWITCH_PANEL.get(), new Item.Properties()));

    public static final RegistryObject<Item> GRADUATED_LEVER = ITEMS.register("graduated_lever",
            () -> new BlockItem(ModBlocks.GRADUATED_LEVER.get(), new Item.Properties()));

    public static final RegistryObject<Item> CABLE = ITEMS.register("cable",
            () -> new BlockItem(ModBlocks.CABLE.get(), new Item.Properties()));

    public static final RegistryObject<Item> DATA_CABLE = ITEMS.register("data_cable",
            () -> new BlockItem(ModBlocks.DATA_CABLE.get(), new Item.Properties()));

    public static final RegistryObject<Item> SERIAL_BUS = ITEMS.register("serial_bus",
            () -> new BlockItem(ModBlocks.SERIAL_BUS.get(), new Item.Properties()));

    public static final RegistryObject<Item> SCRIPT_TERMINAL = ITEMS.register("script_terminal",
            () -> new BlockItem(ModBlocks.SCRIPT_TERMINAL.get(), new Item.Properties()));

    public static final RegistryObject<Item> DATA_LECTERN = ITEMS.register("data_lectern",
            () -> new BlockItem(ModBlocks.DATA_LECTERN.get(), new Item.Properties()));

    public static final RegistryObject<Item> DATA_TRANSCRIBER = ITEMS.register("data_transcriber",
            () -> new BlockItem(ModBlocks.DATA_TRANSCRIBER.get(), new Item.Properties()));

    public static final RegistryObject<Item> DATA_COMPARATOR = ITEMS.register("data_comparator",
            () -> new BlockItem(ModBlocks.DATA_COMPARATOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> DATA_COMBINATOR = ITEMS.register("data_combinator",
            () -> new BlockItem(ModBlocks.DATA_COMBINATOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> TEXT_DISPLAY = ITEMS.register("text_display",
            () -> new BlockItem(ModBlocks.TEXT_DISPLAY.get(), new Item.Properties()));

    public static final RegistryObject<Item> LOUDSPEAKER = ITEMS.register("loudspeaker",
            () -> new BlockItem(ModBlocks.LOUDSPEAKER.get(), new Item.Properties()));

    public static final RegistryObject<Item> RADIO_TRANSMITTER = ITEMS.register("radio_transmitter",
            () -> new BlockItem(ModBlocks.RADIO_TRANSMITTER.get(), new Item.Properties()));

    public static final RegistryObject<Item> RADIO_RECEIVER = ITEMS.register("radio_receiver",
            () -> new BlockItem(ModBlocks.RADIO_RECEIVER.get(), new Item.Properties()));

    public static final RegistryObject<Item> RADIO_ANTENNA = ITEMS.register("radio_antenna",
            () -> new RadioAntennaBlockItem(ModBlocks.RADIO_ANTENNA.get(), new Item.Properties()));

    public static final RegistryObject<Item> ROBOTIC_ARM = ITEMS.register("robotic_arm",
            () -> new BlockItem(ModBlocks.ROBOTIC_ARM.get(), new Item.Properties()));

    public static final RegistryObject<Item> INCOMPLETE_ROBOTIC_ARM_0 = ITEMS.register("incomplete_robotic_arm_0",
            () -> new IncompleteRoboticArmBlockItem(ModBlocks.INCOMPLETE_ROBOTIC_ARM_0.get(), new Item.Properties(), 0));

    public static final RegistryObject<Item> INCOMPLETE_ROBOTIC_ARM_1 = ITEMS.register("incomplete_robotic_arm_1",
            () -> new IncompleteRoboticArmBlockItem(ModBlocks.INCOMPLETE_ROBOTIC_ARM_1.get(), new Item.Properties(), 1));

    public static final RegistryObject<Item> INCOMPLETE_ROBOTIC_ARM_2 = ITEMS.register("incomplete_robotic_arm_2",
            () -> new IncompleteRoboticArmBlockItem(ModBlocks.INCOMPLETE_ROBOTIC_ARM_2.get(), new Item.Properties(), 2));

    public static final RegistryObject<Item> ROBOTIC_ARM_SEGMENT = ITEMS.register("robotic_arm_segment",
            () -> new RoboticArmSegmentItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> CREATIVE_POWER_CELL = ITEMS.register("creative_power_cell",
            () -> new BlockItem(ModBlocks.CREATIVE_POWER_CELL.get(), new Item.Properties().rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> POWER_CELL = ITEMS.register("power_cell",
            () -> new MultiblockBlockItem(ModBlocks.POWER_CELL.get(), new Item.Properties()));

    public static final RegistryObject<Item> COAL_BURNER = ITEMS.register("coal_burner",
            () -> new BlockItem(ModBlocks.COAL_BURNER.get(), new Item.Properties()));

    public static final RegistryObject<Item> ROLLING_MILL = ITEMS.register("rolling_mill",
            () -> new BlockItem(ModBlocks.ROLLING_MILL.get(), new Item.Properties()));

    public static final RegistryObject<Item> ASSEMBLER = ITEMS.register("assembler",
            () -> new BlockItem(ModBlocks.ASSEMBLER.get(), new Item.Properties()));

    public static final RegistryObject<Item> IMPACT_PISTON = ITEMS.register("impact_piston",
            () -> new BlockItem(ModBlocks.IMPACT_PISTON.get(), new Item.Properties()));

    public static final RegistryObject<Item> BEAM_COLLECTOR = ITEMS.register("beam_collector",
            () -> new BeamCollectorBlockItem(ModBlocks.BEAM_COLLECTOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> LAUNCH_PLATFORM = ITEMS.register("launch_platform",
            () -> new BlockItem(ModBlocks.LAUNCH_PLATFORM.get(), new Item.Properties()));

    public static final RegistryObject<Item> GYROSCOPE = ITEMS.register("gyroscope",
            () -> new BlockItem(ModBlocks.GYROSCOPE.get(), new Item.Properties()));

    public static final RegistryObject<Item> THRUSTER = ITEMS.register("thruster",
            () -> new BlockItem(ModBlocks.THRUSTER.get(), new Item.Properties()));

    public static final RegistryObject<Item> VAPORIZER = ITEMS.register("vaporizer",
            () -> new BlockItem(ModBlocks.VAPORIZER.get(), new Item.Properties()));

    public static final RegistryObject<Item> CRYO_CONDENSER = ITEMS.register("cryo_condenser",
            () -> new BlockItem(ModBlocks.CRYO_CONDENSER.get(), new Item.Properties()));

    public static final RegistryObject<Item> AIR_COMPRESSOR = ITEMS.register("air_compressor",
            () -> new BlockItem(ModBlocks.AIR_COMPRESSOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> VENT = ITEMS.register("vent",
            () -> new BlockItem(ModBlocks.VENT.get(), new Item.Properties()));

    public static final RegistryObject<Item> GAS_GAUGE = ITEMS.register("gas_gauge",
            () -> new BlockItem(ModBlocks.GAS_GAUGE.get(), new Item.Properties()));

    public static final RegistryObject<Item> GAS_DUCT = ITEMS.register("gas_duct",
            () -> new BlockItem(ModBlocks.GAS_DUCT.get(), new Item.Properties()));
    public static final RegistryObject<Item> GAS_FILTER = ITEMS.register("gas_filter",
            () -> new BlockItem(ModBlocks.GAS_FILTER.get(), new Item.Properties()));

    public static final RegistryObject<Item> CREATIVE_GAS_GENERATOR = ITEMS.register("creative_gas_generator",
            () -> new BlockItem(ModBlocks.CREATIVE_GAS_GENERATOR.get(), new Item.Properties().rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> REINFORCED_PLATING = ITEMS.register("reinforced_plating",
            () -> new BlockItem(ModBlocks.REINFORCED_PLATING.get(), new Item.Properties()));

    public static final RegistryObject<Item> REINFORCED_GLASS = ITEMS.register("reinforced_glass",
            () -> new BlockItem(ModBlocks.REINFORCED_GLASS.get(), new Item.Properties()));

    public static final RegistryObject<Item> REACTOR_PORT = ITEMS.register("reactor_port",
            () -> new BlockItem(ModBlocks.REACTOR_PORT.get(), new Item.Properties()));

    public static final RegistryObject<Item> HEAT_EXCHANGER = ITEMS.register("heat_exchanger",
            () -> new BlockItem(ModBlocks.HEAT_EXCHANGER.get(), new Item.Properties()));

    public static final RegistryObject<Item> SCRIPT_BOOK = ITEMS.register("script_book",
            () -> new ScriptBookItem(new Item.Properties().rarity(Rarity.RARE)));

    public static final RegistryObject<Item> SIEVE = ITEMS.register("sieve",
            () -> new BlockItem(ModBlocks.SIEVE.get(), new Item.Properties()));

    public static final RegistryObject<Item> SUSPICIOUS_RED_SAND = ITEMS.register("suspicious_red_sand",
            () -> new BlockItem(ModBlocks.SUSPICIOUS_RED_SAND.get(), new Item.Properties()));

    public static final RegistryObject<Item> ENERGY_STORAGE_MODULE = ITEMS.register("energy_storage_module",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<PowerDrillItem> POWER_DRILL = ITEMS.register("power_drill",
            () -> new PowerDrillItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<ChainsawItem> CHAINSAW = ITEMS.register("chainsaw",
            () -> new ChainsawItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SPACE_METAL_INGOT = ITEMS.register("space_metal_ingot",
        () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPACE_METAL_PLATE = ITEMS.register("space_metal_plate",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPACE_METAL_MESH = ITEMS.register("space_metal_mesh",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPACE_METAL_ROD = ITEMS.register("space_metal_rod",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPACE_METAL_PIPE = ITEMS.register("space_metal_pipe",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPACE_METAL_SCREW = ITEMS.register("space_metal_screw",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPACE_METAL_BOLT = ITEMS.register("space_metal_bolt",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPACE_METAL_SPRING = ITEMS.register("space_metal_spring",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> BAUXITE = ITEMS.register("bauxite",
            () -> new BlockItem(ModBlocks.BAUXITE.get(), new Item.Properties()));
    public static final RegistryObject<Item> LITHIUM_ORE = ITEMS.register("lithium_ore",
            () -> new BlockItem(ModBlocks.LITHIUM_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Item> DEEPSLATE_LITHIUM_ORE = ITEMS.register("deepslate_lithium_ore",
            () -> new BlockItem(ModBlocks.DEEPSLATE_LITHIUM_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_INGOT = ITEMS.register("aluminum_ingot",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_NUGGET = ITEMS.register("aluminum_nugget",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_NUGGET = ITEMS.register("copper_nugget",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_BLOCK = ITEMS.register("aluminum_block",
            () -> new BlockItem(ModBlocks.ALUMINUM_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> RAW_LITHIUM = ITEMS.register("raw_lithium",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> LITHIUM_INGOT = ITEMS.register("lithium_ingot",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> LITHIUM_NUGGET = ITEMS.register("lithium_nugget",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> LITHIUM_BLOCK = ITEMS.register("lithium_block",
            () -> new BlockItem(ModBlocks.LITHIUM_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> RAW_LITHIUM_BLOCK = ITEMS.register("raw_lithium_block",
            () -> new BlockItem(ModBlocks.RAW_LITHIUM_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> CAPACITOR = ITEMS.register("capacitor",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TRANSISTOR = ITEMS.register("transistor",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> MODULATOR = ITEMS.register("modulator",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> COPPER_MAGNETRON = ITEMS.register("copper_magnetron",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_MAGNETRON = ITEMS.register("gold_magnetron",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> COPPER_WIRE = ITEMS.register("copper_wire",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_WIRE = ITEMS.register("gold_wire",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALUMINUM_WIRE = ITEMS.register("aluminum_wire",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> VERDITE_WIRE = ITEMS.register("verdite_wire",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> EMPTY_SPOOL = ITEMS.register("empty_spool",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_SPOOL = ITEMS.register("copper_spool",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_SPOOL = ITEMS.register("gold_spool",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> VERDITE_SPOOL = ITEMS.register("verdite_spool",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<AddressPadItem> ADDRESS_PAD = ITEMS.register("address_pad",
            () -> new AddressPadItem(new Item.Properties().stacksTo(1)));

/// DECOR ITEMS

    public static final RegistryObject<Item> SPACE_TRUSS = ITEMS.register("space_truss",
        () -> new BlockItem(ModBlocks.SPACE_TRUSS.get(), new Item.Properties()));

    public static final RegistryObject<Item> SPACE_SCAFFOLD = ITEMS.register("space_scaffold",
            () -> new BlockItem(ModBlocks.SPACE_SCAFFOLD.get(), new Item.Properties()));

    public static final RegistryObject<Item> SPACE_GRATING_BLOCK = ITEMS.register("space_grating_block",
            () -> new BlockItem(ModBlocks.SPACE_GRATING_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> SPACE_MESH_BLOCK = ITEMS.register("space_mesh_block",
            () -> new BlockItem(ModBlocks.SPACE_MESH_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> SPACE_METAL_LADDER = ITEMS.register("space_metal_ladder",
            () -> new BlockItem(ModBlocks.SPACE_METAL_LADDER.get(), new Item.Properties()));

    public static final RegistryObject<Item> SPACE_DOOR = ITEMS.register("space_door",
            () -> new DoubleHighBlockItem(ModBlocks.SPACE_DOOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> LARGE_SPACE_DOOR = ITEMS.register("large_space_door",
            () -> new BlockItem(ModBlocks.LARGE_SPACE_DOOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> CATWALK = ITEMS.register("catwalk",
            () -> new CatwalkBlockItem(ModBlocks.CATWALK.get(), new Item.Properties()));

    public static final RegistryObject<Item> CATWALK_STAIRS = ITEMS.register("catwalk_stairs",
            () -> new CatwalkStairBlockItem(ModBlocks.CATWALK_STAIRS.get(), new Item.Properties()));

    public static final RegistryObject<Item> SMALL_INDUSTRIAL_LIGHT = ITEMS.register("small_industrial_light",
            () -> new BlockItem(ModBlocks.SMALL_INDUSTRIAL_LIGHT.get(), new Item.Properties()));

    public static final RegistryObject<Item> INDUSTRIAL_LIGHT = ITEMS.register("industrial_light",
            () -> new BlockItem(ModBlocks.INDUSTRIAL_LIGHT.get(), new Item.Properties()));

    public static final RegistryObject<Item> LARGE_INDUSTRIAL_LIGHT = ITEMS.register("large_industrial_light",
            () -> new BlockItem(ModBlocks.LARGE_INDUSTRIAL_LIGHT.get(), new Item.Properties()));

    public static final RegistryObject<Item> CAUTION_BLOCK = ITEMS.register("caution_block",
            () -> new BlockItem(ModBlocks.CAUTION_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> RADIATION_CAUTION_BLOCK = ITEMS.register("radiation_caution_block",
            () -> new BlockItem(ModBlocks.RADIATION_CAUTION_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> VOID_CAUTION_BLOCK = ITEMS.register("void_caution_block",
            () -> new BlockItem(ModBlocks.VOID_CAUTION_BLOCK.get(), new Item.Properties()));
} 
