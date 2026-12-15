package g_mungus.zps.gametest;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.block.cableNetwork.light_pipe.SerialBusBlock;
import g_mungus.zps.blockentity.light_pipe.ScriptTerminalBlockEntity;
import g_mungus.zps.blockentity.light_pipe.SerialBusBlockEntity;
import g_mungus.zps.blockentity.light_pipe.BookHolder;
import g_mungus.zps.commands.api_impl.ZPSCommands;
import g_mungus.munguscript.language.builtin.BuiltInTypes;
import g_mungus.munguscript.language.type.ScriptType;
import g_mungus.zps.commands.api_impl.ZPSScripts;
import g_mungus.zps.networking.ScriptComputerC2SPacket;
import g_mungus.zps.util.BookComponents;
import g_mungus.zps.util.BookPageTextLimiter;
import g_mungus.zps.blockentity.RoboticArmBlockEntity;
import g_mungus.zps.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Locale;

/**
 * Game tests for the ZPS script {@code value_of()} command feature.
 *
 * These tests validate end-to-end evaluation of expressions through the
 * scripts the server built at startup ({@link ZPSScripts}).
 *
 * All tests use a flat 7×4×7 stone platform. The inner expressions use the
 * {@code pos} getter which returns the block a command is aimed at, so results
 * are deterministic for any absolute placement of the template.
 */
@GameTestHolder(ZPSMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ScriptCommandGameTests {

    private static final String TEMPLATE = "gametest/flat_7x4x7";
    private static final ScriptType<Integer> INT_KEY = BuiltInTypes.INT;
    private static final ScriptType<Double> DOUBLE_KEY = BuiltInTypes.DOUBLE;
    private static final ScriptType<Boolean> BOOLEAN_KEY = BuiltInTypes.BOOLEAN;
    private static final ScriptType<String> STRING_KEY = BuiltInTypes.STRING;

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    /** What {@code value_of(innerExpression)} gives where {@code type} is wanted, aimed at {@code absPos}. */
    private static <T> T evalValueOf(GameTestHelper helper, BlockPos absPos,
                                     String innerExpression, ScriptType<T> type) {
        ServerLevel level = helper.getLevel();
        return ZPSScripts.get().evaluate(innerExpression, type,
                level.getServer().createCommandSourceStack().withLevel(level), absPos);
    }

    /**
     * Runs the command from a Serial Bus facing {@code absPos} from the south, since
     * {@code set_redstone} needs a bus to emit from.
     */
    private static int runScriptCommand(GameTestHelper helper, BlockPos absPos, String tail) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        BlockPos busPos = commandBus(absPos);
        BlockState bus = ModBlocks.SERIAL_BUS.get().defaultBlockState().setValue(SerialBusBlock.FACING, Direction.NORTH);
        if (!level.getBlockState(busPos).equals(bus)) {
            level.setBlockAndUpdate(busPos, bus);
        }
        String command = ZPSCommands.Paths.SCRIPT + " "
                + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ() + " "
                + tail;
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level)
                .withPosition(Vec3.atCenterOf(busPos)), command);
        return 1;
    }

    private static BlockPos commandBus(BlockPos absPos) {
        return absPos.south();
    }

    private static String formatCommandDouble(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static void assertStoredRedstone(GameTestHelper helper, BlockPos absPos, int expected, String context) {
        int actual = helper.getLevel().getBlockEntity(commandBus(absPos)) instanceof SerialBusBlockEntity bus
                ? bus.getRedstoneOutput() : -1;
        if (actual != expected) {
            helper.fail(context + ": expected bus redstone output " + expected + ", got " + actual);
        }
    }

    private static BlockPos prepareCommandTarget(GameTestHelper helper) {
        BlockPos relPos = new BlockPos(3, 1, 3);
        helper.setBlock(relPos, Blocks.STONE);
        return helper.absolutePos(relPos);
    }

    private static BlockPos prepareLecternCommandTarget(GameTestHelper helper) {
        BlockPos relPos = new BlockPos(3, 1, 3);
        helper.setBlock(relPos, ModBlocks.DATA_LECTERN.get());

        BlockPos absPos = helper.absolutePos(relPos);
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absPos);
        if (!(blockEntity instanceof g_mungus.zps.blockentity.light_pipe.DataLecternBlockEntity lectern)) {
            helper.fail("Expected data lectern block entity at " + absPos + ", got " + blockEntity);
            return absPos;
        }

        lectern.setBook(new ItemStack(Items.WRITABLE_BOOK));
        return absPos;
    }

    private static String getCurrentPageContents(GameTestHelper helper, BlockPos absPos) {
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absPos);
        if (!(blockEntity instanceof BookHolder holder) || !holder.zps$hasBook()) {
            helper.fail("Expected book holder with a book at " + absPos + ", got " + blockEntity);
            return "";
        }

        ItemStack book = holder.zps$getBook();
        if (book == null) {
            helper.fail("Expected non-null book at " + absPos);
            return "";
        }

        return BookComponents.getPageText(book, holder.zps$getCurrentPage(), false);
    }

    // -------------------------------------------------------------------------
    // Basic coordinate retrieval
    // -------------------------------------------------------------------------

    /**
     * {@code value_of(pos x)} should return the X coordinate of the anchor position.
     *
     * Expression: getter "pos" → BlockPos; mapper "x" → int
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_posX_returnsXCoordinate(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 1, 3));

        Integer result = evalValueOf(helper, absPos, "pos x", INT_KEY);

        if (result == null || result != absPos.getX()) {
            helper.fail("value_of(pos x): expected " + absPos.getX() + ", got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos y)} should return the Y coordinate.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_posY_returnsYCoordinate(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 2, 3));

        Integer result = evalValueOf(helper, absPos, "pos y", INT_KEY);

        if (result == null || result != absPos.getY()) {
            helper.fail("value_of(pos y): expected " + absPos.getY() + ", got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos z)} should return the Z coordinate.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_posZ_returnsZCoordinate(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 1, 5));

        Integer result = evalValueOf(helper, absPos, "pos z", INT_KEY);

        if (result == null || result != absPos.getZ()) {
            helper.fail("value_of(pos z): expected " + absPos.getZ() + ", got " + result);
            return;
        }
        helper.succeed();
    }

    // -------------------------------------------------------------------------
    // Arithmetic mapper chains inside value_of
    // -------------------------------------------------------------------------

    /**
     * {@code value_of(pos x + 10)} should return X + 10.
     *
     * Expression: getter "pos" → BlockPos; mapper "x" → int; mapper2 "+" 10 → int
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_posXPlusLiteral_returnsSum(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 1, 3));
        int expectedX = absPos.getX();

        Integer result = evalValueOf(helper, absPos, "pos x + 10", INT_KEY);

        if (result == null || result != expectedX + 10) {
            helper.fail("value_of(pos x + 10): expected " + (expectedX + 10) + ", got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos x - 1)} should return X - 1.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_posXMinusLiteral_returnsDifference(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 1, 3));
        int expectedX = absPos.getX();

        Integer result = evalValueOf(helper, absPos, "pos x - 1", INT_KEY);

        if (result == null || result != expectedX - 1) {
            helper.fail("value_of(pos x - 1): expected " + (expectedX - 1) + ", got " + result);
            return;
        }
        helper.succeed();
    }

    // -------------------------------------------------------------------------
    // Nested value_of
    // -------------------------------------------------------------------------

    /**
     * {@code value_of(pos x + value_of(pos y))} should return X + Y.
     *
     * The inner {@code value_of(pos y)} is itself evaluated recursively, in a run of its own.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_nested_returnsXPlusY(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 2, 3));
        int expectedX = absPos.getX();
        int expectedY = absPos.getY();

        Integer result = evalValueOf(helper, absPos, "pos x + value_of(pos y)", INT_KEY);

        int expected = expectedX + expectedY;
        if (result == null || result != expected) {
            helper.fail("value_of(pos x + value_of(pos y)): expected " + expected
                    + " (X=" + expectedX + " Y=" + expectedY + "), got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos x + value_of(pos x - value_of(pos y)))} — two levels of
     * nesting — should return X + (X - Y).
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_deeplyNested_correctResult(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 2, 3));
        int x = absPos.getX();
        int y = absPos.getY();

        Integer result = evalValueOf(helper, absPos,
                "pos x + value_of(pos x - value_of(pos y))", INT_KEY);

        int expected = x + (x - y);
        if (result == null || result != expected) {
            helper.fail("value_of deeply nested: expected " + expected
                    + " (X=" + x + " Y=" + y + "), got " + result);
            return;
        }
        helper.succeed();
    }

    // -------------------------------------------------------------------------
    // Double dispatcher
    // -------------------------------------------------------------------------

    /**
     * {@code value_of(pos x * 2.5)} should return X * 2.5 as a double via the
     * zps:double inner dispatcher (rounded_down back to int via outer context).
     *
     * This specifically tests that the zps:double inner dispatcher is built and
     * that {@code *} (int × double → double) works correctly.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_posXTimesDouble_returnsDouble(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));
        double expectedX = absPos.getX();

        Double result = evalValueOf(helper, absPos, "pos x * 2.5", DOUBLE_KEY);

        double expected = expectedX * 2.5;
        if (result == null || Math.abs(result - expected) > 1e-9) {
            helper.fail("value_of(pos x * 2.5): expected " + expected + ", got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos as_string <+ "Pos: ")} should prepend the literal to
     * the computed string form of the position.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_stringPrepend_returnsPrependedString(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        String result = evalValueOf(helper, absPos, "pos as_string <+ \"Pos: \"", STRING_KEY);
        String expected = "Pos: " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ();

        if (!expected.equals(result)) {
            helper.fail("value_of(pos as_string <+ \"Pos: \"): expected " + expected + ", got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos as_string + "\nalpha\n" lines)} should count line
     * breaks and preserve the trailing empty line.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_stringLines_countsLineBreaks(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        Integer result = evalValueOf(helper, absPos, "pos as_string + \"\\nalpha\\n\" lines", INT_KEY);

        if (result == null || result != 3) {
            helper.fail("value_of(pos as_string + \"\\nalpha\\n\" lines): expected 3, got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos as_string + "\nalpha\nbeta" get_line 3)} should
     * return the requested line using 1-based
     * indexing.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_stringGetLine_returnsIndexedLine(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        String result = evalValueOf(helper, absPos, "pos as_string + \"\\nalpha\\nbeta\" get_line 3", STRING_KEY);

        if (!"beta".equals(result)) {
            helper.fail("value_of(pos as_string + \"\\nalpha\\nbeta\" get_line 3): expected beta, got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos as_string + "\nalpha" get_line 5)} should return an
     * empty string when the requested index is out of bounds.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_stringGetLine_outOfBoundsReturnsEmptyString(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        String result = evalValueOf(helper, absPos, "pos as_string + \"\\nalpha\" get_line 5", STRING_KEY);

        if (!"".equals(result)) {
            helper.fail("value_of(pos as_string + \"\\nalpha\" get_line 5): expected empty string, got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos as_string + "\nalpha\nbeta" remove_line 2)} should
     * drop the requested line (1-based) and rejoin
     * the rest with line breaks.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_stringRemoveLine_removesIndexedLine(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        String result = evalValueOf(helper, absPos, "pos as_string + \"\\nalpha\\nbeta\" remove_line 2", STRING_KEY);
        String expected = absPos.getX() + " " + absPos.getY() + " " + absPos.getZ() + "\nbeta";

        if (!expected.equals(result)) {
            helper.fail("value_of(pos as_string + \"\\nalpha\\nbeta\" remove_line 2): expected " + expected + ", got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos as_string + "\nalpha" remove_line 5)} should return
     * the input unchanged when the requested index is out of bounds.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_stringRemoveLine_outOfBoundsReturnsUnchanged(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        String result = evalValueOf(helper, absPos, "pos as_string + \"\\nalpha\" remove_line 5", STRING_KEY);
        String expected = absPos.getX() + " " + absPos.getY() + " " + absPos.getZ() + "\nalpha";

        if (!expected.equals(result)) {
            helper.fail("value_of(pos as_string + \"\\nalpha\" remove_line 5): expected " + expected + ", got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos as_string split " " lines)} should replace every
     * delimiter with a line break, so the "x y z" string becomes three lines.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_stringSplit_replacesDelimiterWithNewline(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        String split = evalValueOf(helper, absPos, "pos as_string split \" \"", STRING_KEY);
        String expected = absPos.getX() + "\n" + absPos.getY() + "\n" + absPos.getZ();
        if (!expected.equals(split)) {
            helper.fail("value_of(pos as_string split \" \"): expected " + expected + ", got " + split);
            return;
        }

        Integer lines = evalValueOf(helper, absPos, "pos as_string split \" \" lines", INT_KEY);
        if (lines == null || lines != 3) {
            helper.fail("value_of(pos as_string split \" \" lines): expected 3, got " + lines);
            return;
        }
        helper.succeed();
    }

    // -------------------------------------------------------------------------
    // Boolean operators and conversions
    // -------------------------------------------------------------------------

    /**
     * {@code &&} should AND the current boolean with a literal or a
     * {@code value_of(...)} boolean argument.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_booleanAnd_combinesBothSides(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        Boolean both = evalValueOf(helper, absPos,
                "pos x == " + absPos.getX() + " && value_of(pos z == " + absPos.getZ() + ")", BOOLEAN_KEY);
        if (!Boolean.TRUE.equals(both)) {
            helper.fail("true && value_of(true): expected true, got " + both);
            return;
        }

        Boolean literalFalse = evalValueOf(helper, absPos, "pos x == " + absPos.getX() + " && false", BOOLEAN_KEY);
        if (!Boolean.FALSE.equals(literalFalse)) {
            helper.fail("true && false: expected false, got " + literalFalse);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code ||} should OR the current boolean with a literal or a
     * {@code value_of(...)} boolean argument.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_booleanOr_combinesBothSides(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        Boolean either = evalValueOf(helper, absPos,
                "pos x == " + (absPos.getX() + 1) + " || value_of(pos z == " + absPos.getZ() + ")", BOOLEAN_KEY);
        if (!Boolean.TRUE.equals(either)) {
            helper.fail("false || value_of(true): expected true, got " + either);
            return;
        }

        Boolean neither = evalValueOf(helper, absPos, "pos x == " + (absPos.getX() + 1) + " || false", BOOLEAN_KEY);
        if (!Boolean.FALSE.equals(neither)) {
            helper.fail("false || false: expected false, got " + neither);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code boolean as_string} should yield {@code "true"} / {@code "false"},
     * and {@code string as_boolean} should parse them back (case-insensitively).
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_booleanStringRoundTrip(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));

        String asString = evalValueOf(helper, absPos, "pos x == " + absPos.getX() + " as_string", STRING_KEY);
        if (!"true".equals(asString)) {
            helper.fail("true as_string: expected \"true\", got " + asString);
            return;
        }

        Boolean roundTrip = evalValueOf(helper, absPos, "pos x == " + (absPos.getX() + 1) + " as_string as_boolean", BOOLEAN_KEY);
        if (!Boolean.FALSE.equals(roundTrip)) {
            helper.fail("false as_string as_boolean: expected false, got " + roundTrip);
            return;
        }

        Boolean upperCase = evalValueOf(helper, absPos, "pos as_string <+ \"TRUE\\n\" get_line 1 as_boolean", BOOLEAN_KEY);
        if (!Boolean.TRUE.equals(upperCase)) {
            helper.fail("\"TRUE\" as_boolean: expected true, got " + upperCase);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code if <cond> && value_of(<cond>) ... else ...} should pick the branch
     * from the combined condition when run as a real script command.
     */
    /** {@code as_char} should give the character with that code, and a space for a code no character has. */
    @GameTest(template = TEMPLATE)
    public static void valueOf_asChar_writesCharacterByCode(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 1, 3));
        String offset = " - " + absPos.getX();

        String letter = evalValueOf(helper, absPos, "pos x" + offset + " + 65 as_char", STRING_KEY);
        if (!"A".equals(letter)) {
            helper.fail("65 as_char: expected A, got " + letter);
            return;
        }
        String joined = evalValueOf(helper, absPos, "pos x" + offset + " + 80 as_char + value_of(pos x" + offset + " + 95 as_char)", STRING_KEY);
        if (!"P_".equals(joined)) {
            helper.fail("80 as_char + 95 as_char: expected P_, got " + joined);
            return;
        }
        String negative = evalValueOf(helper, absPos, "pos x" + offset + " - 1 as_char", STRING_KEY);
        if (!" ".equals(negative)) {
            helper.fail("-1 as_char: expected a space, got \"" + negative + "\"");
            return;
        }
        String tooHigh = evalValueOf(helper, absPos, "pos x" + offset + " + " + (Character.MAX_CODE_POINT + 1) + " as_char", STRING_KEY);
        if (!" ".equals(tooHigh)) {
            helper.fail((Character.MAX_CODE_POINT + 1) + " as_char: expected a space, got \"" + tooHigh + "\"");
            return;
        }
        helper.succeed();
    }

    /** {@code value_of(block id)} should give the target block's id, without its properties. */
    @GameTest(template = TEMPLATE)
    public static void valueOf_blockId_returnsBlockId(GameTestHelper helper) {
        BlockPos relPos = new BlockPos(3, 1, 3);
        helper.setBlock(relPos, Blocks.PISTON);

        String result = evalValueOf(helper, helper.absolutePos(relPos), "block id", STRING_KEY);
        if (!"minecraft:piston".equals(result)) {
            helper.fail("value_of(block id): expected minecraft:piston, got " + result);
            return;
        }
        helper.succeed();
    }

    /** {@code break} reaches the arm through the script command. */
    @GameTest(template = TEMPLATE)
    public static void breakBlock_scriptCommand_breaksIntoHand(GameTestHelper helper) {
        BlockPos relPos = new BlockPos(3, 1, 3);
        BlockPos targetRel = new BlockPos(2, 1, 3);
        helper.setBlock(relPos, ModBlocks.ROBOTIC_ARM.get());
        helper.setBlock(targetRel, Blocks.STONE);
        BlockPos absPos = helper.absolutePos(relPos);
        if (!(helper.getLevel().getBlockEntity(absPos) instanceof RoboticArmBlockEntity arm)) {
            helper.fail("Expected a robotic arm at " + absPos);
            return;
        }
        var energy = arm.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).orElseThrow(IllegalStateException::new);
        energy.receiveEnergy(energy.getMaxEnergyStored(), false);

        BlockPos target = helper.absolutePos(targetRel);
        runScriptCommand(helper, absPos, "break " + target.getX() + " " + target.getY() + " " + target.getZ());

        helper.runAfterDelay(RoboticArmBlockEntity.MOVE_TIME_TICKS + 1, () -> {
            helper.assertBlockPresent(Blocks.AIR, targetRel);
            if (!arm.getHeldStack().is(Items.COBBLESTONE) || arm.getHeldStack().getCount() != 1) {
                helper.fail("break: expected 1 cobblestone in hand, got " + arm.getHeldStack());
            }
            helper.succeed();
        });
    }

    /** {@code silk_break} keeps the stone as stone. */
    @GameTest(template = TEMPLATE)
    public static void silkBreak_scriptCommand_keepsTheBlock(GameTestHelper helper) {
        BlockPos relPos = new BlockPos(3, 1, 3);
        BlockPos targetRel = new BlockPos(2, 1, 3);
        helper.setBlock(relPos, ModBlocks.ROBOTIC_ARM.get());
        helper.setBlock(targetRel, Blocks.STONE);
        BlockPos absPos = helper.absolutePos(relPos);
        if (!(helper.getLevel().getBlockEntity(absPos) instanceof RoboticArmBlockEntity arm)) {
            helper.fail("Expected a robotic arm at " + absPos);
            return;
        }
        var energy = arm.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).orElseThrow(IllegalStateException::new);
        energy.receiveEnergy(energy.getMaxEnergyStored(), false);

        BlockPos target = helper.absolutePos(targetRel);
        runScriptCommand(helper, absPos, "silk_break " + target.getX() + " " + target.getY() + " " + target.getZ());

        helper.runAfterDelay(RoboticArmBlockEntity.MOVE_TIME_TICKS + 1, () -> {
            helper.assertBlockPresent(Blocks.AIR, targetRel);
            if (!arm.getHeldStack().is(Items.STONE) || arm.getHeldStack().getCount() != 1) {
                helper.fail("silk_break: expected 1 stone in hand, got " + arm.getHeldStack());
            }
            helper.succeed();
        });
    }

    /**
     * {@code value_of(held_item id)} should give the held item's id, {@code minecraft:air} for an empty hand, and
     * compare as a string.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_heldItemId_returnsItemId(GameTestHelper helper) {
        BlockPos relPos = new BlockPos(3, 1, 3);
        helper.setBlock(relPos, ModBlocks.ROBOTIC_ARM.get());
        BlockPos absPos = helper.absolutePos(relPos);
        if (!(helper.getLevel().getBlockEntity(absPos) instanceof RoboticArmBlockEntity arm)) {
            helper.fail("Expected a robotic arm at " + absPos);
            return;
        }

        String empty = evalValueOf(helper, absPos, "held_item id", STRING_KEY);
        if (!"minecraft:air".equals(empty)) {
            helper.fail("value_of(held_item id) with an empty hand: expected minecraft:air, got " + empty);
            return;
        }

        arm.giveHeldItems(new ItemStack(ModItems.DATA_CABLE.get(), 3));
        String held = evalValueOf(helper, absPos, "held_item id", STRING_KEY);
        if (!"zps:data_cable".equals(held)) {
            helper.fail("value_of(held_item id): expected zps:data_cable, got " + held);
            return;
        }
        Boolean matches = evalValueOf(helper, absPos, "held_item id == \"zps:data_cable\"", BOOLEAN_KEY);
        Boolean differs = evalValueOf(helper, absPos, "held_item id == \"zps:cable\"", BOOLEAN_KEY);
        if (!Boolean.TRUE.equals(matches) || !Boolean.FALSE.equals(differs)) {
            helper.fail("held_item id == ...: expected true then false, got " + matches + " then " + differs);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifWithAnd_usesCombinedCondition(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);

        int result = runScriptCommand(
                helper,
                absPos,
                "if pos x == " + absPos.getX() + " && value_of(pos z == " + (absPos.getZ() + 1) + ") set_redstone 3 else set_redstone 12"
        );
        if (result != 1) {
            helper.fail("zps_script if && returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 12, "zps_script if &&");
        helper.succeed();
    }

    // -------------------------------------------------------------------------
    // Bitwise operators (regression for & and |)
    // -------------------------------------------------------------------------

    /**
     * {@code value_of(pos x & 15)} — bitwise AND — tests that {@code &} is
     * available inside a value_of inner expression.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_bitwiseAnd_returnsCorrectBits(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(3, 1, 3));
        int x = absPos.getX();

        Integer result = evalValueOf(helper, absPos, "pos x & 15", INT_KEY);

        int expected = x & 15;
        if (result == null || result != expected) {
            helper.fail("value_of(pos x & 15): expected " + expected + ", got " + result);
            return;
        }
        helper.succeed();
    }

    /**
     * {@code value_of(pos x | 1)} — bitwise OR — ensures the LSB is always set.
     */
    @GameTest(template = TEMPLATE)
    public static void valueOf_bitwiseOr_setsLSB(GameTestHelper helper) {
        BlockPos absPos = helper.absolutePos(new BlockPos(4, 1, 3));
        int x = absPos.getX();

        Integer result = evalValueOf(helper, absPos, "pos x | 1", INT_KEY);

        int expected = x | 1;
        if (result == null || result != expected) {
            helper.fail("value_of(pos x | 1): expected " + expected + ", got " + result);
            return;
        }
        helper.succeed();
    }

    // -------------------------------------------------------------------------
    // End-to-end command execution
    // -------------------------------------------------------------------------

    /**
     * The public {@code /zps_script} command should still accept literal executor
     * arguments when run through the real command dispatcher.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_literalExecutorArgument_setsRedstone(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);

        int result = runScriptCommand(helper, absPos, "set_redstone 7");
        if (result != 1) {
            helper.fail("zps_script literal set_redstone returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 7, "zps_script literal set_redstone");
        helper.succeed();
    }

    /** A {@code value_of(...)} outside 0 to 15 is brought into range, since only a literal is checked. */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_setRedstoneValueOfIsCoercedIntoRange(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);

        // "pos y & 0" is 0 wherever the test runs. Above first, so the 0 after it cannot be the
        // bus's starting output.
        runScriptCommand(helper, absPos, "set_redstone value_of(pos y & 0 + 100)");
        assertStoredRedstone(helper, absPos, 15, "zps_script value_of above range");
        runScriptCommand(helper, absPos, "set_redstone value_of(pos y & 0 - 68)");
        assertStoredRedstone(helper, absPos, 0, "zps_script value_of below range");
        helper.succeed();
    }

    /**
     * Executor arguments should accept {@code value_of(...)} in the same way they
     * do through the internal helper path.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_executorValueOfArgument_setsComputedRedstone(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        int expected = absPos.getX() & 15;

        int result = runScriptCommand(helper, absPos, "set_redstone value_of(pos x & 15)");
        if (result != 1) {
            helper.fail("zps_script executor value_of returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, expected, "zps_script executor value_of");
        helper.succeed();
    }

    /**
     * Conditional public commands should support {@code value_of(...)} inside the
     * boolean branch and then execute the correct executor branch.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseWithValueOf_usesCorrectBranch(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);

        int result = runScriptCommand(
                helper,
                absPos,
                "if pos x < value_of(pos x - 1) set_redstone 3 else set_redstone 12"
        );
        if (result != 1) {
            helper.fail("zps_script if/else returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 12, "zps_script if/else");
        helper.succeed();
    }

    /**
     * First condition false, second condition true: should execute the
     * {@code else if} branch.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIf_firstFalseSecondTrue_executesElseIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePos = absPos.offset(1, 0, 0);

        int result = runScriptCommand(
                helper,
                absPos,
                "if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 1 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 2 else set_redstone 3"
        );
        if (result != 1) {
            helper.fail("zps_script if/else if returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 2, "zps_script if/else if");
        helper.succeed();
    }

    /**
     * First condition true, second condition false: should execute the first
     * {@code if} branch.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIf_firstTrueSecondFalse_executesIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePos = absPos.offset(1, 0, 0);

        int result = runScriptCommand(
                helper,
                absPos,
                "if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 1 else if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 2 else set_redstone 3"
        );
        if (result != 1) {
            helper.fail("zps_script if/else if first-true second-false returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 1, "zps_script if/else if first-true second-false");
        helper.succeed();
    }

    /**
     * Both conditions true: should execute the first {@code if} branch.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIf_bothTrue_executesFirstIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);

        int result = runScriptCommand(
                helper,
                absPos,
                "if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 1 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 2 else set_redstone 3"
        );
        if (result != 1) {
            helper.fail("zps_script if/else if both-true returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 1, "zps_script if/else if both-true");
        helper.succeed();
    }

    /**
     * Both conditions false: should execute the {@code else} branch.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIf_bothFalse_executesElse(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePosA = absPos.offset(1, 0, 0);
        BlockPos falsePosB = absPos.offset(2, 0, 0);

        int result = runScriptCommand(
                helper,
                absPos,
                "if pos == " + falsePosA.getX() + " " + falsePosA.getY() + " " + falsePosA.getZ()
                        + " set_redstone 1 else if pos == " + falsePosB.getX() + " " + falsePosB.getY() + " " + falsePosB.getZ()
                        + " set_redstone 2 else set_redstone 3"
        );
        if (result != 1) {
            helper.fail("zps_script if/else if both-false returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 3, "zps_script if/else if both-false");
        helper.succeed();
    }

    /**
     * unless C1 A else if C2 B else C, with C1=true and C2=true: executes B.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_unlessElseIf_c1TrueC2True_executesElseIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);

        int result = runScriptCommand(
                helper,
                absPos,
                "unless pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 1 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 2 else set_redstone 3"
        );
        if (result != 1) {
            helper.fail("zps_script unless/else if c1=true c2=true returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 2, "zps_script unless/else if c1=true c2=true");
        helper.succeed();
    }

    /**
     * unless C1 A else if C2 B else C, with C1=true and C2=false: executes C.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_unlessElseIf_c1TrueC2False_executesElse(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePos = absPos.offset(1, 0, 0);

        int result = runScriptCommand(
                helper,
                absPos,
                "unless pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 1 else if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 2 else set_redstone 3"
        );
        if (result != 1) {
            helper.fail("zps_script unless/else if c1=true c2=false returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 3, "zps_script unless/else if c1=true c2=false");
        helper.succeed();
    }

    /**
     * unless C1 A else if C2 B else C, with C1=false and C2=true: executes A.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_unlessElseIf_c1FalseC2True_executesUnless(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePosA = absPos.offset(1, 0, 0);

        int result = runScriptCommand(
                helper,
                absPos,
                "unless pos == " + falsePosA.getX() + " " + falsePosA.getY() + " " + falsePosA.getZ()
                        + " set_redstone 1 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 2 else set_redstone 3"
        );
        if (result != 1) {
            helper.fail("zps_script unless/else if c1=false c2=true returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 1, "zps_script unless/else if c1=false c2=true");
        helper.succeed();
    }

    /**
     * unless C1 A else if C2 B else C, with C1=false and C2=false: executes A.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_unlessElseIf_c1FalseC2False_executesUnless(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePos = absPos.offset(1, 0, 0);

        int result = runScriptCommand(
                helper,
                absPos,
                "unless pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 1 else if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 2 else set_redstone 3"
        );
        if (result != 1) {
            helper.fail("zps_script unless/else if c1=false c2=false returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 1, "zps_script unless/else if c1=false c2=false");
        helper.succeed();
    }

    /**
     * if C1 A else if C2 B else if C3 C else D, with C1=true C2=true C3=true:
     * executes A.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIfElseIf_c1TrueC2TrueC3True_executesFirstIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        int result = runScriptCommand(helper, absPos,
                "if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 1 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 2 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 3 else set_redstone 4");
        if (result != 1) {
            helper.fail("zps_script if/else if/else if c1=true c2=true c3=true returned " + result + " instead of 1");
            return;
        }
        assertStoredRedstone(helper, absPos, 1, "zps_script if/else if/else if c1=true c2=true c3=true");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIfElseIf_c1TrueC2TrueC3False_executesFirstIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePos = absPos.offset(1, 0, 0);
        int result = runScriptCommand(helper, absPos,
                "if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 1 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 2 else if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 3 else set_redstone 4");
        if (result != 1) {
            helper.fail("zps_script if/else if/else if c1=true c2=true c3=false returned " + result + " instead of 1");
            return;
        }
        assertStoredRedstone(helper, absPos, 1, "zps_script if/else if/else if c1=true c2=true c3=false");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIfElseIf_c1TrueC2FalseC3True_executesFirstIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePos = absPos.offset(1, 0, 0);
        int result = runScriptCommand(helper, absPos,
                "if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 1 else if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 2 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 3 else set_redstone 4");
        if (result != 1) {
            helper.fail("zps_script if/else if/else if c1=true c2=false c3=true returned " + result + " instead of 1");
            return;
        }
        assertStoredRedstone(helper, absPos, 1, "zps_script if/else if/else if c1=true c2=false c3=true");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIfElseIf_c1TrueC2FalseC3False_executesFirstIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePosA = absPos.offset(1, 0, 0);
        BlockPos falsePosB = absPos.offset(2, 0, 0);
        int result = runScriptCommand(helper, absPos,
                "if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 1 else if pos == " + falsePosA.getX() + " " + falsePosA.getY() + " " + falsePosA.getZ()
                        + " set_redstone 2 else if pos == " + falsePosB.getX() + " " + falsePosB.getY() + " " + falsePosB.getZ()
                        + " set_redstone 3 else set_redstone 4");
        if (result != 1) {
            helper.fail("zps_script if/else if/else if c1=true c2=false c3=false returned " + result + " instead of 1");
            return;
        }
        assertStoredRedstone(helper, absPos, 1, "zps_script if/else if/else if c1=true c2=false c3=false");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIfElseIf_c1FalseC2TrueC3True_executesSecondIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePos = absPos.offset(1, 0, 0);
        int result = runScriptCommand(helper, absPos,
                "if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 1 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 2 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 3 else set_redstone 4");
        if (result != 1) {
            helper.fail("zps_script if/else if/else if c1=false c2=true c3=true returned " + result + " instead of 1");
            return;
        }
        assertStoredRedstone(helper, absPos, 2, "zps_script if/else if/else if c1=false c2=true c3=true");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIfElseIf_c1FalseC2TrueC3False_executesSecondIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePosA = absPos.offset(1, 0, 0);
        BlockPos falsePosB = absPos.offset(2, 0, 0);
        int result = runScriptCommand(helper, absPos,
                "if pos == " + falsePosA.getX() + " " + falsePosA.getY() + " " + falsePosA.getZ()
                        + " set_redstone 1 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 2 else if pos == " + falsePosB.getX() + " " + falsePosB.getY() + " " + falsePosB.getZ()
                        + " set_redstone 3 else set_redstone 4");
        if (result != 1) {
            helper.fail("zps_script if/else if/else if c1=false c2=true c3=false returned " + result + " instead of 1");
            return;
        }
        assertStoredRedstone(helper, absPos, 2, "zps_script if/else if/else if c1=false c2=true c3=false");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIfElseIf_c1FalseC2FalseC3True_executesThirdIf(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePos = absPos.offset(1, 0, 0);
        int result = runScriptCommand(helper, absPos,
                "if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 1 else if pos == " + falsePos.getX() + " " + falsePos.getY() + " " + falsePos.getZ()
                        + " set_redstone 2 else if pos == " + absPos.getX() + " " + absPos.getY() + " " + absPos.getZ()
                        + " set_redstone 3 else set_redstone 4");
        if (result != 1) {
            helper.fail("zps_script if/else if/else if c1=false c2=false c3=true returned " + result + " instead of 1");
            return;
        }
        assertStoredRedstone(helper, absPos, 3, "zps_script if/else if/else if c1=false c2=false c3=true");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifElseIfElseIf_c1FalseC2FalseC3False_executesElse(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        BlockPos falsePosA = absPos.offset(1, 0, 0);
        BlockPos falsePosB = absPos.offset(2, 0, 0);
        BlockPos falsePosC = absPos.offset(3, 0, 0);
        int result = runScriptCommand(helper, absPos,
                "if pos == " + falsePosA.getX() + " " + falsePosA.getY() + " " + falsePosA.getZ()
                        + " set_redstone 1 else if pos == " + falsePosB.getX() + " " + falsePosB.getY() + " " + falsePosB.getZ()
                        + " set_redstone 2 else if pos == " + falsePosC.getX() + " " + falsePosC.getY() + " " + falsePosC.getZ()
                        + " set_redstone 3 else set_redstone 4");
        if (result != 1) {
            helper.fail("zps_script if/else if/else if c1=false c2=false c3=false returned " + result + " instead of 1");
            return;
        }
        assertStoredRedstone(helper, absPos, 4, "zps_script if/else if/else if c1=false c2=false c3=false");
        helper.succeed();
    }

    /**
     * {@code if pos == value_of(pos offset_y 1 offset_y -1) set_redstone 15}
     * should evaluate to true because the nested value_of returns the original
     * position after inverse offsets.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_ifPosEqualsValueOfOffsetChain_setsRedstone15(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);

        int result = runScriptCommand(
                helper,
                absPos,
                "if pos == value_of(pos offset_y 1 offset_y -1) set_redstone 15"
        );
        if (result != 1) {
            helper.fail("zps_script if pos == value_of(pos offset_y 1 offset_y -1) returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 15, "zps_script if pos == value_of(pos offset_y 1 offset_y -1)");
        helper.succeed();
    }

    /**
     * Nested {@code value_of(...)} should work through the public command path,
     * not just the inner dispatcher helper.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_nestedValueOfInExecutor_setsComputedRedstone(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        // Masked to 0-15, since set_redstone brings anything else into range.
        int expected = (absPos.getX() + (absPos.getX() - absPos.getY())) & 15;

        int result = runScriptCommand(
                helper,
                absPos,
                "set_redstone value_of(pos x + value_of(pos x - value_of(pos y)) & 15)"
        );
        if (result != 1) {
            helper.fail("zps_script nested value_of returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, expected, "zps_script nested value_of");
        helper.succeed();
    }

    /**
     * Multiple separate {@code value_of(...)} calls in one command should each
     * evaluate independently through the real {@code /zps_script} path.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_multipleValueOfInSingleCommand_usesBothResults(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        int expected = (absPos.getZ() | 1) & 15;

        int result = runScriptCommand(
                helper,
                absPos,
                "if pos x < value_of(pos x + 200) set_redstone value_of(pos z | 1 & 15) else set_redstone 0"
        );
        if (result != 1) {
            helper.fail("zps_script multiple value_of returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, expected, "zps_script multiple value_of");
        helper.succeed();
    }

    /**
     * {@code direction_to value_of(...)} should accept an evaluated Vec3
     * argument, not just literal coordinates.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_directionToWithValueOfVecPosArgument_setsComputedRedstone(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);

        int result = runScriptCommand(
                helper,
                absPos,
                "set_redstone value_of(pos center direction_to value_of(pos center) length * 15 rounded_down)"
        );
        if (result != 1) {
            helper.fail("zps_script direction_to value_of returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 0, "zps_script direction_to value_of");
        helper.succeed();
    }

    /**
     * {@code dot value_of(...)} should accept an evaluated Vec3 direction
     * argument, not just literal coordinates.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_dotWithValueOfVecDirArgument_setsComputedRedstone(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        double targetX = absPos.getX() + 10.5;
        double targetY = absPos.getY() + 0.5;
        double targetZ = absPos.getZ() + 0.5;
        String formattedTargetX = formatCommandDouble(targetX);
        String formattedTargetY = formatCommandDouble(targetY);
        String formattedTargetZ = formatCommandDouble(targetZ);

        int result = runScriptCommand(
                helper,
                absPos,
                "set_redstone value_of(pos center direction_to "
                        + formattedTargetX + " " + formattedTargetY + " " + formattedTargetZ
                        + " dot value_of(pos center direction_to "
                        + formattedTargetX + " " + formattedTargetY + " " + formattedTargetZ
                        + ") * 15 rounded_down)"
        );
        if (result != 1) {
            helper.fail("zps_script dot value_of returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 15, "zps_script dot value_of");
        helper.succeed();
    }

    /**
     * Each vector written out with {@code as_string} reads back with its {@code as_*} mapper: a direction three
     * east, a position ten east, and a size two wide.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_vectorsRoundTripThroughText(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        String target = formatCommandDouble(absPos.getX() + 10.5) + " " + formatCommandDouble(absPos.getY() + 0.5)
                + " " + formatCommandDouble(absPos.getZ() + 0.5);
        String east = "pos center direction_to " + target;
        String[][] cases = {
                {east + " scale 3 as_string as_vec_dir length * 4 rounded_down", "12"},
                {"pos center as_string as_vec_pos distance_to " + target + " rounded_down", "10"},
                {east + " scale 2 as_string as_vec_box x * 5 rounded_down", "10"},
        };
        for (String[] check : cases) {
            int result = runScriptCommand(helper, absPos, "set_redstone value_of(" + check[0] + ")");
            if (result != 1) {
                helper.fail("zps_script " + check[0] + " returned " + result + " instead of 1");
                return;
            }
            assertStoredRedstone(helper, absPos, Integer.parseInt(check[1]), "zps_script " + check[0]);
        }
        helper.succeed();
    }

    /** {@code add} sums two directions: east plus up is the square root of two long. */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_addVecDir_sumsTheVectors(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        String target = formatCommandDouble(absPos.getX() + 10.5) + " " + formatCommandDouble(absPos.getY() + 0.5)
                + " " + formatCommandDouble(absPos.getZ() + 0.5);

        int result = runScriptCommand(
                helper,
                absPos,
                "set_redstone value_of(pos center direction_to " + target + " add 0 1 0 length * 10 rounded_down)"
        );
        if (result != 1) {
            helper.fail("zps_script add returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 14, "zps_script add");
        helper.succeed();
    }

    /** {@code scale} multiplies a direction by a number: a unit direction scaled by 2.5 is 2.5 long. */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_scaleVecDir_multipliesItsLength(GameTestHelper helper) {
        BlockPos absPos = prepareCommandTarget(helper);
        String target = formatCommandDouble(absPos.getX() + 10.5) + " " + formatCommandDouble(absPos.getY() + 0.5)
                + " " + formatCommandDouble(absPos.getZ() + 0.5);

        int result = runScriptCommand(
                helper,
                absPos,
                "set_redstone value_of(pos center direction_to " + target + " scale 2.5 length * 4 rounded_down)"
        );
        if (result != 1) {
            helper.fail("zps_script scale returned " + result + " instead of 1");
            return;
        }

        assertStoredRedstone(helper, absPos, 10, "zps_script scale");
        helper.succeed();
    }

    /**
     * {@code write_page value_of(dimension as_string + "(")} should evaluate the
     * string expression through the public command path and write the result to
     * the current data lectern page.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_writePageWithValueOfDimensionString_writesComputedPage(GameTestHelper helper) {
        BlockPos absPos = prepareLecternCommandTarget(helper);
        String expected = helper.getLevel().dimension().location() + "(";

        int result = runScriptCommand(
                helper,
                absPos,
                "write_page value_of(dimension as_string + \"(\")"
        );
        if (result != 1) {
            helper.fail("zps_script write_page value_of returned " + result + " instead of 1");
            return;
        }

        helper.succeedWhen(() -> {
            String actual = getCurrentPageContents(helper, absPos);
            if (!expected.equals(actual)) {
                helper.fail("zps_script write_page value_of: expected page \"" + expected + "\", got \"" + actual + "\"");
            }
        });
    }

    /**
     * {@code write_page} should enforce the same visible-page limit used by the
     * data transcriber when the input text is longer than a writable page can
     * display.
     */
    @GameTest(template = TEMPLATE)
    public static void zpsScript_writePage_truncatesOverlongTextToBookDisplayLimit(GameTestHelper helper) {
        BlockPos absPos = prepareLecternCommandTarget(helper);
        String longText = "a".repeat(600);
        String expected = BookPageTextLimiter.truncateToDisplayableLength(longText);

        int result = runScriptCommand(
                helper,
                absPos,
                "write_page " + longText
        );
        if (result != 1) {
            helper.fail("zps_script write_page overlong returned " + result + " instead of 1");
            return;
        }

        helper.succeedWhen(() -> {
            String actual = getCurrentPageContents(helper, absPos);
            if (!expected.equals(actual)) {
                helper.fail("zps_script write_page overlong: expected length "
                        + expected.length() + ", got length " + actual.length());
            }
        });
    }

    // -------------------------------------------------------------------------
    // load_script
    // -------------------------------------------------------------------------

    /** A Script Terminal at the command target, holding {@code script} on 2t, impulse. */
    private static ScriptTerminalBlockEntity prepareTerminalCommandTarget(GameTestHelper helper, String script) {
        BlockPos relPos = new BlockPos(3, 1, 3);
        helper.setBlock(relPos, ModBlocks.SCRIPT_TERMINAL.get());
        if (!(helper.getBlockEntity(relPos) instanceof ScriptTerminalBlockEntity terminal)) {
            helper.fail("Expected a script terminal at " + relPos);
            return null;
        }
        terminal.acceptUpdatePacket(new ScriptComputerC2SPacket(terminal.getPos(), false, 2, script));
        return terminal;
    }

    private static void assertTerminal(GameTestHelper helper, ScriptTerminalBlockEntity terminal,
                                       String script, boolean loop, int delay, String context) {
        if (!terminal.getValue().equals(script) || terminal.getLoop() != loop || terminal.getDelay() != delay) {
            helper.fail(context + ": expected \"" + script + "\" " + delay + "t loop=" + loop + ", got \""
                    + terminal.getValue() + "\" " + terminal.getDelay() + "t loop=" + terminal.getLoop());
        }
    }

    /**
     * A literal script keeps its quotes, brackets and comments, breaks lines at {@code \n}, and its
     * header sets the terminal's delay and mode.
     */
    @GameTest(template = TEMPLATE)
    public static void loadScript_literalWithHeader_setsScriptAndSettings(GameTestHelper helper) {
        ScriptTerminalBlockEntity terminal = prepareTerminalCommandTarget(helper, "set_redstone 1");
        if (terminal == null) return;

        runScriptCommand(helper, terminal.getPos(),
                "load_script \"# 4t REPEAT\\nwrite_page \\\"hi (there)\\\"\\n# note (inner)\"");

        assertTerminal(helper, terminal, "write_page \"hi (there)\"\n# note (inner)", true, 4, "load_script literal");
        helper.succeed();
    }

    /**
     * Without a header the settings stay; a header delay the terminal has no setting for keeps the
     * current one.
     */
    @GameTest(template = TEMPLATE)
    public static void loadScript_missingOrUnknownHeaderKeepsSettings(GameTestHelper helper) {
        ScriptTerminalBlockEntity terminal = prepareTerminalCommandTarget(helper, "");
        if (terminal == null) return;

        runScriptCommand(helper, terminal.getPos(), "load_script \"set_redstone 3\"");
        assertTerminal(helper, terminal, "set_redstone 3", false, 2, "load_script without header");

        runScriptCommand(helper, terminal.getPos(), "load_script \"# 5t REPEAT\\nset_redstone 4\"");
        assertTerminal(helper, terminal, "set_redstone 4", true, 2, "load_script with 5t header");
        helper.succeed();
    }

    /** A script longer than the terminal holds is refused and the terminal left alone. */
    @GameTest(template = TEMPLATE)
    public static void loadScript_tooLongIsRefused(GameTestHelper helper) {
        ScriptTerminalBlockEntity terminal = prepareTerminalCommandTarget(helper, "set_redstone 1");
        if (terminal == null) return;

        if (terminal.loadScript("x".repeat(ScriptTerminalBlockEntity.MAX_SCRIPT_LENGTH + 1))) {
            helper.fail("Expected an over-long script to be refused");
        }
        assertTerminal(helper, terminal, "set_redstone 1", false, 2, "load_script too long");
        helper.succeed();
    }

    /** {@code script_contents} gives the script header first, as {@code load_script} takes it. */
    @GameTest(template = TEMPLATE)
    public static void scriptContents_givesHeaderAndScript(GameTestHelper helper) {
        ScriptTerminalBlockEntity terminal = prepareTerminalCommandTarget(helper, "write_page \"hi (there)\"\n# note");
        if (terminal == null) return;
        terminal.loadScript("# 8t REPEAT\n" + terminal.getValue());

        String contents = evalValueOf(helper, terminal.getPos(), "script_contents", STRING_KEY);
        String expected = "# 8t REPEAT\nwrite_page \"hi (there)\"\n# note";
        if (!expected.equals(contents)) {
            helper.fail("Expected script_contents \"" + expected + "\", got \"" + contents + "\"");
        }
        helper.succeed();
    }

    /** Writing a page's own contents back leaves it as it was, line breaks and backslashes included. */
    @GameTest(template = TEMPLATE)
    public static void writePage_ownContentsLeavesPageUnchanged(GameTestHelper helper) {
        BlockPos absPos = prepareLecternCommandTarget(helper);
        if (!(helper.getLevel().getBlockEntity(absPos) instanceof BookHolder holder) || holder.zps$getBook() == null) {
            helper.fail("Expected a lectern with a book at " + absPos);
            return;
        }
        String page = "line one\nline \\n two";
        BookComponents.setWritablePage(holder.zps$getBook(), 0, page);

        runScriptCommand(helper, absPos, "write_page value_of(page_contents)");
        helper.runAfterDelay(2, () -> {
            String actual = getCurrentPageContents(helper, absPos);
            if (!page.equals(actual)) {
                helper.fail("Expected the page to stay \"" + page + "\", got \"" + actual + "\"");
                return;
            }
            helper.succeed();
        });
    }
}
