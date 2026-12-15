package g_mungus.zps.blockentity;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.blockentity.gas.CreativeGasGeneratorBlockEntity;
import g_mungus.zps.blockentity.gas.DuctBlockEntity;
import g_mungus.zps.blockentity.gas.GasGaugeBlockEntity;
import g_mungus.zps.blockentity.gas.ThrusterBlockEntity;
import g_mungus.zps.blockentity.gas.VentBlockEntity;
import g_mungus.zps.blockentity.gas.AirCompressorBlockEntity;
import g_mungus.zps.blockentity.gas.CryoCondenserBlockEntity;
import g_mungus.zps.blockentity.gas.VaporizerBlockEntity;
import g_mungus.zps.blockentity.reactor.HeatExchangerBlockEntity;
import g_mungus.zps.blockentity.reactor.ReactorPortBlockEntity;
import g_mungus.zps.blockentity.gas.GasFilterBlockEntity;
import g_mungus.zps.blockentity.light_pipe.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@SuppressWarnings("ConstantConditions")
public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ZPSMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<DenseCableCompressorBlockEntity>> DENSE_CABLE_COMPRESSOR =
        BLOCK_ENTITIES.register("dense_cable_compressor",
            () -> BlockEntityType.Builder.of(DenseCableCompressorBlockEntity::new,
                ModBlocks.DENSE_CABLE_COMPRESSOR.get()).build(null));

    public static final RegistryObject<BlockEntityType<RedstoneConverterBlockEntity>> REDSTONE_CONVERTER = 
        BLOCK_ENTITIES.register("redstone_converter",
            () -> BlockEntityType.Builder.of(RedstoneConverterBlockEntity::new, 
                ModBlocks.REDSTONE_CONVERTER.get()).build(null));

    public static final RegistryObject<BlockEntityType<StepUpTransformerBlockEntity>> STEPUP_TRANSFORMER = 
        BLOCK_ENTITIES.register("stepup_transformer",
            () -> BlockEntityType.Builder.of(StepUpTransformerBlockEntity::new, 
                ModBlocks.STEPUP_TRANSFORMER.get()).build(null));

    public static final RegistryObject<BlockEntityType<StepDownTransformerBlockEntity>> STEPDOWN_TRANSFORMER = 
        BLOCK_ENTITIES.register("stepdown_transformer",
            () -> BlockEntityType.Builder.of(StepDownTransformerBlockEntity::new, 
                ModBlocks.STEPDOWN_TRANSFORMER.get()).build(null));

    public static final RegistryObject<BlockEntityType<OctoControllerBlockEntity>> OCTO_CONTROLLER =
        BLOCK_ENTITIES.register("octo_controller",
            () -> BlockEntityType.Builder.of(OctoControllerBlockEntity::new,
                ModBlocks.OCTO_CONTROLLER.get()).build(null));

    public static final RegistryObject<BlockEntityType<DodecaControllerBlockEntity>> DODECA_CONTROLLER =
        BLOCK_ENTITIES.register("dodeca_controller",
            () -> BlockEntityType.Builder.of(DodecaControllerBlockEntity::new,
                ModBlocks.DODECA_CONTROLLER.get()).build(null));

    public static final RegistryObject<BlockEntityType<SwitchPanelBlockEntity>> SWITCH_PANEL =
            BLOCK_ENTITIES.register("switch_panel",
                    () -> BlockEntityType.Builder.of(SwitchPanelBlockEntity::new,
                            ModBlocks.SWITCH_PANEL.get()).build(null));

    public static final RegistryObject<BlockEntityType<GraduatedLeverBlockEntity>> GRADUATED_LEVER =
            BLOCK_ENTITIES.register("graduated_lever",
                    () -> BlockEntityType.Builder.of(GraduatedLeverBlockEntity::new,
                            ModBlocks.GRADUATED_LEVER.get()).build(null));

    public static final RegistryObject<BlockEntityType<DataLecternBlockEntity>> DATA_LECTERN =
        BLOCK_ENTITIES.register("data_lectern",
            () -> BlockEntityType.Builder.of(DataLecternBlockEntity::new,
                ModBlocks.DATA_LECTERN.get()).build(null));

    public static final RegistryObject<BlockEntityType<TextDisplayBlockEntity>> TEXT_DISPLAY =
            BLOCK_ENTITIES.register("text_display",
                    () -> BlockEntityType.Builder.of(TextDisplayBlockEntity::new,
                            ModBlocks.TEXT_DISPLAY.get()).build(null));

    public static final RegistryObject<BlockEntityType<DataTranscriberBlockEntity>> DATA_TRANSCRIBER =
            BLOCK_ENTITIES.register("data_transcriber",
                    () -> BlockEntityType.Builder.of(DataTranscriberBlockEntity::new,
                            ModBlocks.DATA_TRANSCRIBER.get()).build(null));

    public static final RegistryObject<BlockEntityType<RadioTransmitterBlockEntity>> RADIO_TRANSMITTER =
            BLOCK_ENTITIES.register("radio_transmitter",
                    () -> BlockEntityType.Builder.of(RadioTransmitterBlockEntity::new,
                            ModBlocks.RADIO_TRANSMITTER.get()).build(null));

    public static final RegistryObject<BlockEntityType<RadioReceiverBlockEntity>> RADIO_RECEIVER =
            BLOCK_ENTITIES.register("radio_receiver",
                    () -> BlockEntityType.Builder.of(RadioReceiverBlockEntity::new,
                            ModBlocks.RADIO_RECEIVER.get()).build(null));

    public static final RegistryObject<BlockEntityType<DataComparatorBlockEntity>> DATA_COMPARATOR =
            BLOCK_ENTITIES.register("data_comparator",
                    () -> BlockEntityType.Builder.of(DataComparatorBlockEntity::new,
                            ModBlocks.DATA_COMPARATOR.get()).build(null));

    public static final RegistryObject<BlockEntityType<DataCombinatorBlockEntity>> DATA_COMBINATOR =
            BLOCK_ENTITIES.register("data_combinator",
                    () -> BlockEntityType.Builder.of(DataCombinatorBlockEntity::new,
                            ModBlocks.DATA_COMBINATOR.get()).build(null));

    public static final RegistryObject<BlockEntityType<SerialBusBlockEntity>> SERIAL_BUS =
            BLOCK_ENTITIES.register("serial_bus",
                    () -> BlockEntityType.Builder.of(SerialBusBlockEntity::new,
                            ModBlocks.SERIAL_BUS.get()).build(null));

    public static final RegistryObject<BlockEntityType<ScriptTerminalBlockEntity>> SCRIPT_TERMINAL =
            BLOCK_ENTITIES.register("script_terminal",
                    () -> BlockEntityType.Builder.of(ScriptTerminalBlockEntity::new,
                            ModBlocks.SCRIPT_TERMINAL.get()).build(null));

    public static final RegistryObject<BlockEntityType<LoudspeakerBlockEntity>> LOUDSPEAKER =
            BLOCK_ENTITIES.register("loudspeaker",
                    () -> BlockEntityType.Builder.of(LoudspeakerBlockEntity::new,
                            ModBlocks.LOUDSPEAKER.get()).build(null));

    public static final RegistryObject<BlockEntityType<RoboticArmBlockEntity>> ROBOTIC_ARM =
            BLOCK_ENTITIES.register("robotic_arm",
                    () -> BlockEntityType.Builder.of(RoboticArmBlockEntity::new,
                            ModBlocks.ROBOTIC_ARM.get()).build(null));

    public static final RegistryObject<BlockEntityType<CreativePowerCellBlockEntity>> CREATIVE_POWER_CELL =
            BLOCK_ENTITIES.register("creative_power_cell",
                    () -> BlockEntityType.Builder.of(CreativePowerCellBlockEntity::new,
                            ModBlocks.CREATIVE_POWER_CELL.get()).build(null));

    public static final RegistryObject<BlockEntityType<PowerCellBlockEntity>> POWER_CELL =
            BLOCK_ENTITIES.register("power_cell",
                    () -> BlockEntityType.Builder.of(PowerCellBlockEntity::new,
                            ModBlocks.POWER_CELL.get()).build(null));

    public static final RegistryObject<BlockEntityType<CoalBurnerBlockEntity>> COAL_BURNER =
            BLOCK_ENTITIES.register("coal_burner",
                    () -> BlockEntityType.Builder.of(CoalBurnerBlockEntity::new,
                            ModBlocks.COAL_BURNER.get()).build(null));

    public static final RegistryObject<BlockEntityType<RollingMillBlockEntity>> ROLLING_MILL =
            BLOCK_ENTITIES.register("rolling_mill",
                    () -> BlockEntityType.Builder.of(RollingMillBlockEntity::new,
                            ModBlocks.ROLLING_MILL.get()).build(null));

    public static final RegistryObject<BlockEntityType<LargeSpaceDoorBlockEntity>> LARGE_SPACE_DOOR =
            BLOCK_ENTITIES.register("large_space_door",
                    () -> BlockEntityType.Builder.of(LargeSpaceDoorBlockEntity::new,
                            ModBlocks.LARGE_SPACE_DOOR.get()).build(null));

    public static final RegistryObject<BlockEntityType<AssemblerBlockEntity>> ASSEMBLER =
            BLOCK_ENTITIES.register("assembler",
                    () -> BlockEntityType.Builder.of(AssemblerBlockEntity::new,
                            ModBlocks.ASSEMBLER.get()).build(null));

    public static final RegistryObject<BlockEntityType<ImpactPistonBlockEntity>> IMPACT_PISTON =
            BLOCK_ENTITIES.register("impact_piston",
                    () -> BlockEntityType.Builder.of(ImpactPistonBlockEntity::new,
                            ModBlocks.IMPACT_PISTON.get()).build(null));

    public static final RegistryObject<BlockEntityType<GyroscopeBlockEntity>> GYROSCOPE =
            BLOCK_ENTITIES.register("gyroscope",
                    () -> BlockEntityType.Builder.of(GyroscopeBlockEntity::new,
                            ModBlocks.GYROSCOPE.get()).build(null));

    public static final RegistryObject<BlockEntityType<ThrusterBlockEntity>> THRUSTER =
            BLOCK_ENTITIES.register("thruster",
                    () -> BlockEntityType.Builder.of(ThrusterBlockEntity::new,
                            ModBlocks.THRUSTER.get()).build(null));

    public static final RegistryObject<BlockEntityType<SieveBlockEntity>> SIEVE =
            BLOCK_ENTITIES.register("sieve",
                    () -> BlockEntityType.Builder.of(SieveBlockEntity::new,
                            ModBlocks.SIEVE.get()).build(null));


    public static final RegistryObject<BlockEntityType<VentBlockEntity>> VENT =
        BLOCK_ENTITIES.register("vent",
            () -> BlockEntityType.Builder.of(VentBlockEntity::new,
                ModBlocks.VENT.get()).build(null));

    public static final RegistryObject<BlockEntityType<GasGaugeBlockEntity>> GAS_GAUGE =
        BLOCK_ENTITIES.register("gas_gauge",
            () -> BlockEntityType.Builder.of(GasGaugeBlockEntity::new,
                ModBlocks.GAS_GAUGE.get()).build(null));

    public static final RegistryObject<BlockEntityType<DuctBlockEntity>> DUCT =
        BLOCK_ENTITIES.register("duct",
            () -> BlockEntityType.Builder.of(DuctBlockEntity::new,
                ModBlocks.GAS_DUCT.get()).build(null));

    public static final RegistryObject<BlockEntityType<GasFilterBlockEntity>> GAS_FILTER =
        BLOCK_ENTITIES.register("gas_filter",
            () -> BlockEntityType.Builder.of(GasFilterBlockEntity::new,
                ModBlocks.GAS_FILTER.get()).build(null));

    public static final RegistryObject<BlockEntityType<CreativeGasGeneratorBlockEntity>> CREATIVE_GAS_GENERATOR =
        BLOCK_ENTITIES.register("creative_gas_generator",
            () -> BlockEntityType.Builder.of(CreativeGasGeneratorBlockEntity::new,
                ModBlocks.CREATIVE_GAS_GENERATOR.get()).build(null));

    public static final RegistryObject<BlockEntityType<VaporizerBlockEntity>> VAPORIZER =
            BLOCK_ENTITIES.register("vaporizer",
                    () -> BlockEntityType.Builder.of(VaporizerBlockEntity::new,
                            ModBlocks.VAPORIZER.get()).build(null));

    public static final RegistryObject<BlockEntityType<CryoCondenserBlockEntity>> CRYO_CONDENSER =
            BLOCK_ENTITIES.register("cryo_condenser",
                    () -> BlockEntityType.Builder.of(CryoCondenserBlockEntity::new,
                            ModBlocks.CRYO_CONDENSER.get()).build(null));

    public static final RegistryObject<BlockEntityType<ReactorPortBlockEntity>> REACTOR_PORT =
        BLOCK_ENTITIES.register("reactor_port",
            () -> BlockEntityType.Builder.of(ReactorPortBlockEntity::new,
                ModBlocks.REACTOR_PORT.get()).build(null));

    public static final RegistryObject<BlockEntityType<HeatExchangerBlockEntity>> HEAT_EXCHANGER =
        BLOCK_ENTITIES.register("heat_exchanger",
            () -> BlockEntityType.Builder.of(HeatExchangerBlockEntity::new,
                ModBlocks.HEAT_EXCHANGER.get()).build(null));

    public static final RegistryObject<BlockEntityType<BeamCollectorBlockEntity>> BEAM_COLLECTOR =
            BLOCK_ENTITIES.register("beam_collector",
                    () -> BlockEntityType.Builder.of(BeamCollectorBlockEntity::new,
                            ModBlocks.BEAM_COLLECTOR.get()).build(null));

    public static final RegistryObject<BlockEntityType<AirCompressorBlockEntity>> AIR_COMPRESSOR =
            BLOCK_ENTITIES.register("air_compressor",
                    () -> BlockEntityType.Builder.of(AirCompressorBlockEntity::new,
                            ModBlocks.AIR_COMPRESSOR.get()).build(null));
}
