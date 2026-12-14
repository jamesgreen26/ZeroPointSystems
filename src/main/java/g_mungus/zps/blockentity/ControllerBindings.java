package g_mungus.zps.blockentity;

/**
 * What a controller channel can be bound to, as one int: a keyboard key, a gamepad button, or one
 * direction of a gamepad axis.
 *
 * <p>Keys are their GLFW key codes, as they always were, so bindings saved before gamepads existed
 * read the same. Gamepad inputs sit in ranges above every key code. They are GLFW's gamepad button
 * and axis numbers, kept as plain ints because the server never loads GLFW.
 *
 * <p>Each axis direction is its own input: pushing the left stick up drives one channel, down
 * another. A trigger rests at one end of its axis, so it has only the one direction, away from rest.
 */
public final class ControllerBindings {
    private ControllerBindings() {}

    /** No binding. */
    public static final int UNBOUND = -1;

    /** GLFW_KEY_LAST; key codes run from 0 to this. */
    public static final int LAST_KEY = 348;

    /** Gamepad button {@code b} is {@code GAMEPAD_BUTTON + b}. */
    public static final int GAMEPAD_BUTTON = 1000;
    /** GLFW_GAMEPAD_BUTTON_LAST. */
    public static final int LAST_GAMEPAD_BUTTON = 14;

    /** Axis {@code a} pushed positive is {@code GAMEPAD_AXIS + 2a}, pushed negative {@code GAMEPAD_AXIS + 2a + 1}. */
    public static final int GAMEPAD_AXIS = 1100;
    /** GLFW_GAMEPAD_AXIS_LAST. */
    public static final int LAST_GAMEPAD_AXIS = 5;
    /** GLFW_GAMEPAD_AXIS_LEFT_TRIGGER; it and the right trigger after it only have a positive direction. */
    public static final int FIRST_TRIGGER_AXIS = 4;

    public static boolean isKey(int binding) {
        return binding >= 0 && binding <= LAST_KEY;
    }

    public static boolean isGamepadButton(int binding) {
        return binding >= GAMEPAD_BUTTON && binding <= GAMEPAD_BUTTON + LAST_GAMEPAD_BUTTON;
    }

    public static boolean isGamepadAxis(int binding) {
        if (binding < GAMEPAD_AXIS || binding > GAMEPAD_AXIS + 2 * LAST_GAMEPAD_AXIS + 1) return false;
        return axis(binding) < FIRST_TRIGGER_AXIS || !isNegative(binding);
    }

    public static boolean isGamepad(int binding) {
        return isGamepadButton(binding) || isGamepadAxis(binding);
    }

    public static boolean isValid(int binding) {
        return isKey(binding) || isGamepad(binding);
    }

    public static int gamepadButton(int button) {
        return GAMEPAD_BUTTON + button;
    }

    public static int gamepadAxis(int axis, boolean negative) {
        return GAMEPAD_AXIS + 2 * axis + (negative ? 1 : 0);
    }

    /** The GLFW gamepad button of a {@linkplain #isGamepadButton button binding}. */
    public static int button(int binding) {
        return binding - GAMEPAD_BUTTON;
    }

    /** The GLFW gamepad axis of an {@linkplain #isGamepadAxis axis binding}. */
    public static int axis(int binding) {
        return (binding - GAMEPAD_AXIS) / 2;
    }

    /** Whether an {@linkplain #isGamepadAxis axis binding} is the axis pushed towards negative. */
    public static boolean isNegative(int binding) {
        return (binding - GAMEPAD_AXIS) % 2 == 1;
    }
}
