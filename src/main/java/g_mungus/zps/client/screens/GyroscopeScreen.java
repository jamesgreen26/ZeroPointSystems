package g_mungus.zps.client.screens;

import g_mungus.zps.block.GyroscopeAxis;
import g_mungus.zps.block.GyroscopeInput;
import g_mungus.zps.block.cableNetwork.core.Channels;
import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import g_mungus.zps.networking.GyroscopeSettingsC2SPacket;
import g_mungus.zps.networking.ZPSGamePackets;
import g_mungus.zps.util.NumberFormatter;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The Gyroscope's settings: the torque a full signal asks for, and what each of its eight channels, four for each
 * input set, turns the ship about. Clicking a channel steps it on through the axes, right-clicking back; the cells are
 * framed in their channels' colours.
 * <p>
 * A plain screen, as the reactor port's is: there is no inventory to hold, and every change is sent at once, so there
 * is nothing to confirm.
 */
public class GyroscopeScreen extends Screen {

    private static final Component TITLE = Component.translatable("block.zps.gyroscope");
    private static final Component MAX_TORQUE_LABEL = Component.translatable("gui.zps.gyroscope.max_torque");

    private static final int PANEL_WIDTH = 230;
    private static final int PANEL_HEIGHT = 96;
    private static final int CONTROL_HEIGHT = 20;
    private static final int TORQUE_BOX_WIDTH = 70;
    /** A set's row: its name and channel cells. */
    private static final int SET_HEIGHT = 20;
    private static final int CELL_WIDTH = 26;
    private static final int CELL_HEIGHT = 16;
    private static final int CELL_GAP = 3;
    private static final int LABEL_COLOUR = 0xA0A0A0;
    private static final int TEXT_COLOUR = 0xFFFFFF;

    /** Channel 1 to 4, as the dense cable separator's faces show them. */
    private static final int[] CHANNEL_COLOURS = {0xFF1D7A2C, 0xFF1F5E92, 0xFF8C1730, 0xFF5B2A9E};

    private final BlockPos pos;
    private boolean opened;
    private double maxTorque = GyroscopeBlockEntity.DEFAULT_MAX_TORQUE;
    private byte[] mapping = new byte[GyroscopeBlockEntity.MAPPING_SIZE];

    private int top;
    private int left;

    public GyroscopeScreen(BlockPos pos) {
        super(GameNarrator.NO_TITLE);
        this.pos = pos;
    }

    @Override
    protected void init() {
        GyroscopeBlockEntity gyroscope = gyroscope();
        if (!opened && gyroscope != null) {
            opened = true;
            maxTorque = gyroscope.maxTorque();
            mapping = gyroscope.mapping();
        }

        left = width / 2 - PANEL_WIDTH / 2;
        top = Math.max(8, height / 2 - PANEL_HEIGHT / 2);

        EditBox torqueBox = new EditBox(font, left + PANEL_WIDTH - TORQUE_BOX_WIDTH, top + 20, TORQUE_BOX_WIDTH,
                CONTROL_HEIGHT, MAX_TORQUE_LABEL);
        torqueBox.setMaxLength(9);
        torqueBox.setFilter(text -> text.matches("\\d*(\\.\\d*)?"));
        torqueBox.setValue(maxTorque == Math.rint(maxTorque) ? String.valueOf((long) maxTorque) : String.valueOf(maxTorque));
        torqueBox.setResponder(text -> {
            try {
                double value = Double.parseDouble(text);
                if (value != maxTorque && value <= GyroscopeBlockEntity.MAX_SETTABLE_TORQUE) {
                    maxTorque = value;
                    sendSettings();
                }
            } catch (NumberFormatException ignored) {
                // Half typed; nothing to send yet.
            }
        });
        addRenderableWidget(torqueBox);
    }

    private @Nullable GyroscopeBlockEntity gyroscope() {
        if (minecraft == null || minecraft.level == null) return null;
        return minecraft.level.getBlockEntity(pos) instanceof GyroscopeBlockEntity gyroscope ? gyroscope : null;
    }

    private void sendSettings() {
        ZPSGamePackets.sendToServer(new GyroscopeSettingsC2SPacket(pos, maxTorque, mapping.clone()));
    }

    // --- layout ---------------------------------------------------------------------------------

    private int setsTop() {
        return top + 20 + CONTROL_HEIGHT + 22;
    }

    private int cellX(int quad) {
        return left + PANEL_WIDTH - 4 * CELL_WIDTH - 3 * CELL_GAP + (quad - Channels.QUAD_1) * (CELL_WIDTH + CELL_GAP);
    }

    private int setY(GyroscopeInput set) {
        return setsTop() + set.setIndex() * SET_HEIGHT;
    }

    private boolean inCell(double mouseX, double mouseY, GyroscopeInput set, int quad) {
        int x = cellX(quad);
        int y = setY(set);
        return mouseX >= x && mouseX < x + CELL_WIDTH && mouseY >= y && mouseY < y + CELL_HEIGHT;
    }

    // --- input ----------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            for (GyroscopeInput set : GyroscopeInput.SETS) {
                for (int quad = Channels.QUAD_1; quad <= Channels.QUAD_4; quad++) {
                    if (inCell(mouseX, mouseY, set, quad)) {
                        int index = GyroscopeBlockEntity.mappingIndex(set, quad);
                        GyroscopeAxis axis = GyroscopeAxis.of(mapping[index]);
                        mapping[index] = (byte) (button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? axis.next() : axis.previous())
                                .ordinal();
                        sendSettings();
                        if (minecraft != null) {
                            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                        }
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // --- drawing --------------------------------------------------------------------------------

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, TITLE, width / 2, top, TEXT_COLOUR);
        graphics.drawString(font, MAX_TORQUE_LABEL, left, top + 20 + (CONTROL_HEIGHT - font.lineHeight) / 2 + 1,
                LABEL_COLOUR);

        int energyY = top + 20 + CONTROL_HEIGHT + 8;
        GyroscopeBlockEntity gyroscope = gyroscope();
        if (gyroscope != null) {
            graphics.drawString(font, Component.translatable("gui.zps.gyroscope.energy",
                    NumberFormatter.formatInt(gyroscope.energyStored()),
                    NumberFormatter.formatInt(gyroscope.energyCapacity())), left, energyY, LABEL_COLOUR);
        }

        for (GyroscopeInput set : GyroscopeInput.SETS) {
            int y = setY(set);
            graphics.drawString(font, Component.translatable("gui.zps.gyroscope.set." + set.getSerializedName()),
                    left, y + (CELL_HEIGHT - font.lineHeight) / 2 + 1, TEXT_COLOUR);
            for (int quad = Channels.QUAD_1; quad <= Channels.QUAD_4; quad++) {
                GyroscopeAxis axis = GyroscopeAxis.of(mapping[GyroscopeBlockEntity.mappingIndex(set, quad)]);
                drawCell(graphics, cellX(quad), y, CHANNEL_COLOURS[quad - Channels.QUAD_1], axis,
                        inCell(mouseX, mouseY, set, quad));
            }
        }
    }

    /** A channel's setting: a dark well framed in the channel's colour, brighter under the cursor. */
    private void drawCell(GuiGraphics graphics, int x, int y, int colour, GyroscopeAxis axis, boolean over) {
        graphics.fill(x, y, x + CELL_WIDTH, y + CELL_HEIGHT, colour);
        graphics.fill(x + 1, y + 1, x + CELL_WIDTH - 1, y + CELL_HEIGHT - 1, over ? 0xFF3A3A48 : 0xFF1C1C24);
        int textColour = axis == GyroscopeAxis.NONE ? 0x707070 : TEXT_COLOUR;
        graphics.drawCenteredString(font, axis.label(), x + CELL_WIDTH / 2, y + (CELL_HEIGHT - font.lineHeight) / 2 + 1,
                textColour);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
