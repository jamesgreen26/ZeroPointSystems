package g_mungus.zps.block;

import net.minecraft.world.phys.Vec3;

/**
 * What one dense cable channel into a Gyroscope turns its ship about: nothing, or one of the ship's own axes either
 * way. Turning about an axis goes by the right-hand rule, so {@link #POS_Y} turns the ship anticlockwise seen from
 * above.
 */
public enum GyroscopeAxis {
    NONE("-", Vec3.ZERO),
    POS_X("+X", new Vec3(1, 0, 0)),
    NEG_X("-X", new Vec3(-1, 0, 0)),
    POS_Y("+Y", new Vec3(0, 1, 0)),
    NEG_Y("-Y", new Vec3(0, -1, 0)),
    POS_Z("+Z", new Vec3(0, 0, 1)),
    NEG_Z("-Z", new Vec3(0, 0, -1));

    private static final GyroscopeAxis[] VALUES = values();

    private final String label;
    private final Vec3 vector;

    GyroscopeAxis(String label, Vec3 vector) {
        this.label = label;
        this.vector = vector;
    }

    /** Short text for the setting, such as {@code +X}. */
    public String label() {
        return label;
    }

    /** The unit axis, in the ship's own axes; zero for {@link #NONE}. */
    public Vec3 vector() {
        return vector;
    }

    public GyroscopeAxis next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    public GyroscopeAxis previous() {
        return VALUES[(ordinal() + VALUES.length - 1) % VALUES.length];
    }

    /** The axis a saved or sent byte stands for; {@link #NONE} for one out of range. */
    public static GyroscopeAxis of(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : NONE;
    }
}
