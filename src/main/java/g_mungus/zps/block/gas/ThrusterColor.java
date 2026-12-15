package g_mungus.zps.block.gas;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The dye a thruster wears, {@link #NONE} for none. Thrusters of one colour on one ship push as one, see
 * {@link g_mungus.zps.blockentity.gas.ThrusterGroups}.
 * <p>
 * Every vanilla dye and every dye Dye Depot adds has a value here whether or not Dye Depot is loaded, so the block's
 * states, and the worlds that hold them, never change with the mods present. Dye Depot adds its dyes to
 * {@link DyeColor} itself, so a colour here finds its dye by name.
 */
public enum ThrusterColor implements StringRepresentable {
    NONE,
    WHITE, ORANGE, MAGENTA, LIGHT_BLUE, YELLOW, LIME, PINK, GRAY, LIGHT_GRAY, CYAN, PURPLE, BLUE, BROWN, GREEN, RED,
    BLACK,
    // Dye Depot's, as g_mungus.zps.block.datagen.BlockDataGenerator.DYE_DEPOT_COLOURS lists them.
    MAROON, ROSE, CORAL, GINGER, TAN, BEIGE, AMBER, OLIVE, FOREST, VERDANT, TEAL, MINT, AQUA, SLATE, NAVY, INDIGO;

    private final String serializedName = name().toLowerCase(Locale.ROOT);

    @Override
    public @NotNull String getSerializedName() {
        return serializedName;
    }

    /** The dye of this colour; null for {@link #NONE}, or a Dye Depot colour while Dye Depot is not loaded. */
    public @Nullable DyeColor dye() {
        return this == NONE ? null : DyeColor.byName(serializedName, null);
    }

    /** The colour a dye paints a thruster; null for a dye with no colour here. */
    public static @Nullable ThrusterColor of(DyeColor dye) {
        String name = dye.getName();
        for (ThrusterColor color : values()) {
            if (color != NONE && color.serializedName.equals(name)) {
                return color;
            }
        }
        return null;
    }
}
