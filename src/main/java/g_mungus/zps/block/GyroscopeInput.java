package g_mungus.zps.block;

import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

/**
 * What one face of a Gyroscope takes: nothing, or a dense cable into one of its two input sets. Every face in a set
 * feeds the same four channels, each taking the strongest of them, so the Gyroscope has eight channels at most.
 */
public enum GyroscopeInput implements StringRepresentable {
    NONE("none"),
    FIRST("first"),
    SECOND("second");

    /** The sets a face can be in, in order. */
    public static final GyroscopeInput[] SETS = {FIRST, SECOND};

    private final String name;

    GyroscopeInput(String name) {
        this.name = name;
    }

    /** The state sneaking with an empty hand turns a face to next: none, first, second, none again. */
    public GyroscopeInput next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /** 0 for the first set, 1 for the second; -1 for none. */
    public int setIndex() {
        return ordinal() - 1;
    }

    @Override
    public @NotNull String getSerializedName() {
        return name;
    }
}
