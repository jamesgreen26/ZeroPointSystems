package g_mungus.zps.client;

import com.mojang.blaze3d.platform.InputConstants;
import g_mungus.zps.blockentity.ControllerBindings;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWGamepadState;

/**
 * Reads and names the inputs a controller channel can be bound to (see {@link ControllerBindings}).
 *
 * <p>Gamepads are read through GLFW's gamepad API, which lays every pad it has a mapping for out the
 * same way, Xbox style. Only the first one connected is read. Vanilla does nothing with gamepads, so
 * unlike keys they need no shadowing while riding.
 */
public final class ControllerInputs {
    private ControllerInputs() {}

    /** How far an axis must move before it drives its channel at all; past it, strength rises evenly to 15. */
    private static final float DEADZONE = 0.15f;

    private static final String[] BUTTON_NAMES = {
            "a", "b", "x", "y", "left_bumper", "right_bumper", "back", "start", "guide",
            "left_thumb", "right_thumb", "dpad_up", "dpad_right", "dpad_down", "dpad_left"};
    /** Each axis's name pushed positive, then pushed negative. GLFW's stick Y axes point down. */
    private static final String[][] AXIS_NAMES = {
            {"left_stick_right", "left_stick_left"}, {"left_stick_down", "left_stick_up"},
            {"right_stick_right", "right_stick_left"}, {"right_stick_down", "right_stick_up"},
            {"left_trigger", null}, {"right_trigger", null}};

    /** Every gamepad binding there is, buttons then axis directions. */
    public static final int[] ALL_GAMEPAD_BINDINGS = allGamepadBindings();

    private static final GLFWGamepadState STATE = GLFWGamepadState.create();

    private static int[] allGamepadBindings() {
        int[] all = new int[BUTTON_NAMES.length + 2 * ControllerBindings.FIRST_TRIGGER_AXIS
                + (ControllerBindings.LAST_GAMEPAD_AXIS + 1 - ControllerBindings.FIRST_TRIGGER_AXIS)];
        int n = 0;
        for (int button = 0; button <= ControllerBindings.LAST_GAMEPAD_BUTTON; button++) {
            all[n++] = ControllerBindings.gamepadButton(button);
        }
        for (int axis = 0; axis <= ControllerBindings.LAST_GAMEPAD_AXIS; axis++) {
            all[n++] = ControllerBindings.gamepadAxis(axis, false);
            if (axis < ControllerBindings.FIRST_TRIGGER_AXIS) {
                all[n++] = ControllerBindings.gamepadAxis(axis, true);
            }
        }
        return all;
    }

    /**
     * The first connected gamepad as it is now, or null if there is none. The state is shared and
     * overwritten by the next call, so read it before polling again.
     */
    public static @Nullable GLFWGamepadState pollGamepad() {
        for (int jid = GLFW.GLFW_JOYSTICK_1; jid <= GLFW.GLFW_JOYSTICK_LAST; jid++) {
            if (GLFW.glfwJoystickIsGamepad(jid) && GLFW.glfwGetGamepadState(jid, STATE)) {
                return STATE;
            }
        }
        return null;
    }

    /**
     * How far a gamepad binding is pushed, from 0 at rest to 1 all the way, before any deadzone: a
     * button is 0 or 1, a trigger counts from its resting end.
     */
    public static float amount(int binding, @Nullable GLFWGamepadState gamepad) {
        if (gamepad == null) return 0;
        if (ControllerBindings.isGamepadButton(binding)) {
            return gamepad.buttons(ControllerBindings.button(binding)) == GLFW.GLFW_PRESS ? 1 : 0;
        }
        if (ControllerBindings.isGamepadAxis(binding)) {
            int axis = ControllerBindings.axis(binding);
            float value = gamepad.axes(axis);
            if (axis >= ControllerBindings.FIRST_TRIGGER_AXIS) {
                value = (value + 1) / 2;
            } else if (ControllerBindings.isNegative(binding)) {
                value = -value;
            }
            return Mth.clamp(value, 0f, 1f);
        }
        return 0;
    }

    /** The 0-15 signal a binding gives right now: a key or button is all or nothing, an axis as far as it is pushed. */
    public static int strength(int binding, long window, @Nullable GLFWGamepadState gamepad) {
        if (ControllerBindings.isKey(binding)) {
            return InputConstants.isKeyDown(window, binding) ? 15 : 0;
        }
        if (ControllerBindings.isGamepadButton(binding)) {
            return amount(binding, gamepad) > 0 ? 15 : 0;
        }
        if (ControllerBindings.isGamepadAxis(binding)) {
            float amount = amount(binding, gamepad);
            if (amount <= DEADZONE) return 0;
            return Mth.clamp((int) Math.ceil((amount - DEADZONE) / (1 - DEADZONE) * 15), 1, 15);
        }
        return 0;
    }

    public static Component name(int binding) {
        if (ControllerBindings.isGamepadButton(binding)) {
            return Component.translatable("zps.controller.gamepad." + BUTTON_NAMES[ControllerBindings.button(binding)]);
        }
        if (ControllerBindings.isGamepadAxis(binding)) {
            String name = AXIS_NAMES[ControllerBindings.axis(binding)][ControllerBindings.isNegative(binding) ? 1 : 0];
            return Component.translatable("zps.controller.gamepad." + name);
        }
        InputConstants.Key key = ControllerBindings.isKey(binding)
                ? InputConstants.Type.KEYSYM.getOrCreate(binding)
                : InputConstants.UNKNOWN;
        return key.getDisplayName();
    }
}
