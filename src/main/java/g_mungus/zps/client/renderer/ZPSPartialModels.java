package g_mungus.zps.client.renderer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import g_mungus.zps.ZPSMod;

public final class ZPSPartialModels {
    public static final PartialModel ROBOTIC_ARM_SEGMENT =
            PartialModel.of(ZPSMod.resource("block/robotic_arm_segment"));
    public static final PartialModel ROBOTIC_ARM_SWIVEL_BASE =
            PartialModel.of(ZPSMod.resource("block/robotic_arm_swivel_base"));
    public static final PartialModel ROLLING_MILL_ROLLER =
            PartialModel.of(ZPSMod.resource("block/rolling_mill_roller"));
    public static final PartialModel IMPACT_PISTON_ROD =
            PartialModel.of(ZPSMod.resource("block/impact_piston_rod"));
    public static final PartialModel THRUSTER_NOZZLE =
            PartialModel.of(ZPSMod.resource("block/thruster_nozzle"));
    public static final PartialModel GYROSCOPE_CORE =
            PartialModel.of(ZPSMod.resource("block/gyroscope_core"));

    private ZPSPartialModels() {
    }

    /// Forces classloading so the partials exist before Flywheel registers them for baking.
    public static void init() {
    }
}
