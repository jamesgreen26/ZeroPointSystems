package g_mungus.zps.commands.content;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import g_mungus.munguscript.language.builtin.BuiltInTypes;
import g_mungus.zps.ZPSMod;
import g_mungus.zps.blockentity.RoboticArmBlockEntity;
import g_mungus.zps.blockentity.light_pipe.RadioBlockEntity;
import g_mungus.zps.commands.api.BlockApplicability;
import g_mungus.zps.commands.api.RegisterScriptCommandsEvent;
import g_mungus.zps.commands.api.ZPSNodes;
import g_mungus.zps.commands.api.ZPSScriptTypes;
import g_mungus.zps.commands.content.arguments.AssemblerRecipeArgument;
import g_mungus.zps.commands.content.executors.AssemblerRecipeCommand;
import g_mungus.zps.commands.content.executors.LoadScriptCommand;
import g_mungus.zps.commands.content.executors.PhysTickCommand;
import g_mungus.zps.commands.content.executors.RoboticArmItemCommand;
import g_mungus.zps.commands.content.executors.SetFrequencyCommand;
import g_mungus.zps.commands.content.executors.SetPageCommand;
import g_mungus.zps.commands.content.executors.RequestValueCommand;
import g_mungus.zps.commands.content.executors.SetRedstoneCommand;
import g_mungus.zps.commands.phystick.PhysTickProgram;
import g_mungus.zps.commands.phystick.PhysTickProgrammableTarget;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ZPSMod.MOD_ID)
public class ZPSScriptExecutors {

    @SubscribeEvent
    public static void onRegisterEvent(RegisterScriptCommandsEvent event) {
        event.register(ZPSNodes.executor("set_redstone", BuiltInTypes.INT, IntegerArgumentType.integer(0, 15),
                (power, context) -> {
                    return SetRedstoneCommand.setRedstone(context, power);
                }));

        // Any value is usable as a string, so this takes whatever it is given.
        event.register(ZPSNodes.executor("request_value", BuiltInTypes.STRING,
                (value, context) -> RequestValueCommand.answer(context, value)));

        BlockApplicability lecterns = BlockApplicability.of("zps:data_lectern", "minecraft:lectern");

        event.register(ZPSNodes.executor("set_page", BuiltInTypes.INT, IntegerArgumentType.integer(1, 100),
                (page, context) -> SetPageCommand.setPage(context.level(), context.pos(), page))
                .withApplicability(lecterns));

        event.register(ZPSNodes.executor("write_page", BuiltInTypes.STRING,
                (text, context) -> SetPageCommand.writeToCurrentPage(context.level(), context.pos(), text))
                .withApplicability(lecterns));

        // A "# 4t REPEAT" first line sets the terminal's delay and mode.
        event.register(ZPSNodes.executor("load_script", BuiltInTypes.STRING,
                (script, context) -> LoadScriptCommand.load(context.level(), context.pos(), script))
                .withApplicability(BlockApplicability.of("zps:script_terminal")));

        event.register(ZPSNodes.executor("set_frequency", BuiltInTypes.INT,
                IntegerArgumentType.integer(RadioBlockEntity.MIN_FREQUENCY, RadioBlockEntity.MAX_FREQUENCY),
                (frequency, context) -> SetFrequencyCommand.setFrequency(context.level(), context.pos(), frequency))
                .withApplicability(BlockApplicability.of("zps:radio_transmitter", "zps:radio_receiver")));

        BlockApplicability roboticArm = BlockApplicability.of("zps:robotic_arm");

        event.register(ZPSNodes.executor("take_items", ZPSScriptTypes.BLOCK_POS,
                (target, context) -> RoboticArmItemCommand.takeItems(context.level(), context.pos(), target))
                .withApplicability(roboticArm));

        event.register(ZPSNodes.executor("put_items", ZPSScriptTypes.BLOCK_POS,
                (target, context) -> RoboticArmItemCommand.putItems(context.level(), context.pos(), target))
                .withApplicability(roboticArm));

        event.register(ZPSNodes.executor("use", ZPSScriptTypes.BLOCK_POS,
                (target, context) -> RoboticArmItemCommand.useItem(context.level(), context.pos(), target))
                .withApplicability(roboticArm));

        event.register(ZPSNodes.executor("shift_use", ZPSScriptTypes.BLOCK_POS,
                (target, context) -> RoboticArmItemCommand.shiftUseItem(context.level(), context.pos(), target))
                .withApplicability(roboticArm));

        event.register(ZPSNodes.executor("drop_items", ZPSScriptTypes.BLOCK_POS,
                (target, context) -> RoboticArmItemCommand.dropItems(context.level(), context.pos(), target))
                .withApplicability(roboticArm));

        event.register(ZPSNodes.executor("break", ZPSScriptTypes.BLOCK_POS,
                (target, context) -> RoboticArmItemCommand.breakBlock(context.level(), context.pos(), target))
                .withApplicability(roboticArm));

        event.register(ZPSNodes.executor("silk_break", ZPSScriptTypes.BLOCK_POS,
                (target, context) -> RoboticArmItemCommand.silkBreakBlock(context.level(), context.pos(), target))
                .withApplicability(roboticArm));

        event.register(ZPSNodes.executor("set_transfer_count", BuiltInTypes.INT,
                IntegerArgumentType.integer(RoboticArmBlockEntity.MIN_RETRIEVE_AMOUNT, RoboticArmBlockEntity.MAX_RETRIEVE_AMOUNT),
                (count, context) -> RoboticArmItemCommand.setTransferCount(context.level(), context.pos(), count))
                .withApplicability(roboticArm));

        event.register(ZPSNodes.executor("set_recipe", BuiltInTypes.STRING,
                AssemblerRecipeArgument.recipe(), ResourceLocation.class, (id, context) -> id.toString(),
                (recipeId, context) -> AssemblerRecipeCommand.setRecipe(context.level(), context.pos(), recipeId))
                .withApplicability(BlockApplicability.of("zps:assembler")));

        // Runs the command in command(...) in every physics step of the target's ship, until it is replaced or
        // not sent again for a few ticks (PhysTickProgram).
        event.register(ZPSNodes.commandExecutor(PhysTickProgram.ON_PHYS_TICK, PhysTickCommand::onPhysTick)
                .withApplicability(PhysTickProgrammableTarget.INSTANCE));

        // Fires a thruster at a share of its full burn for the physics step it runs in, in place of its redstone
        // signal; only inside on_phys_tick.
        event.registerPhysTickExecutor(ZPSNodes.executor("thrust", BuiltInTypes.DOUBLE,
                DoubleArgumentType.doubleArg(0, 1), PhysTickCommand::thrust)
                .withApplicability(BlockApplicability.of("zps:thruster")));

        // As thrust, the push given as a vector in the ship's own axes, its length the throttle; the nozzle gimbals
        // to follow it up to 45 degrees off its axis.
        event.registerPhysTickExecutor(ZPSNodes.executor("thrust_vec", ZPSScriptTypes.VEC_DIR,
                PhysTickCommand::thrustVec)
                .withApplicability(BlockApplicability.of("zps:thruster")));

        // Turns the ship with a Gyroscope for the physics step it runs in, about a vector in the ship's own axes, its
        // length the share of the Gyroscope's set maximum torque; in place of its redstone.
        event.registerPhysTickExecutor(ZPSNodes.executor("torque", ZPSScriptTypes.VEC_DIR,
                PhysTickCommand::torque)
                .withApplicability(BlockApplicability.of("zps:gyroscope")));
    }
}
