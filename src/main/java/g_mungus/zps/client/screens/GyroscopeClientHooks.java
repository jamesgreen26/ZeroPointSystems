package g_mungus.zps.client.screens;

import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public class GyroscopeClientHooks {
    /** Opens the settings of the Gyroscope at {@code pos}. */
    public static void openScreen(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        if (!(minecraft.level.getBlockEntity(pos) instanceof GyroscopeBlockEntity)) return;
        minecraft.setScreen(new GyroscopeScreen(pos));
    }
}
