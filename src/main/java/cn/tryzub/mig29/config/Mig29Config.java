package cn.tryzub.mig29.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * User-tunable geometry values. Distances are Minecraft blocks (one block is
 * sixteen Blockbench units). The collision volume is intentionally limited to
 * the fuselage rather than the full wingspan.
 */
public final class Mig29Config {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.DoubleValue COLLISION_HALF_LENGTH;
    public static final ForgeConfigSpec.DoubleValue COLLISION_HALF_WIDTH;
    public static final ForgeConfigSpec.DoubleValue GEAR_DOWN_HEIGHT;
    public static final ForgeConfigSpec.DoubleValue GEAR_DOWN_BOTTOM_OFFSET;
    public static final ForgeConfigSpec.DoubleValue GEAR_UP_HEIGHT;
    public static final ForgeConfigSpec.DoubleValue GEAR_UP_BOTTOM_OFFSET;
    public static final ForgeConfigSpec.DoubleValue COLLISION_TAIL_OFFSET;
    public static final ForgeConfigSpec.DoubleValue GEAR_HIDE_PROGRESS;

    public static final ForgeConfigSpec.DoubleValue MODEL_OFFSET_X;
    public static final ForgeConfigSpec.DoubleValue MODEL_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue MODEL_OFFSET_Z;
    public static final ForgeConfigSpec.DoubleValue MODEL_OFFSET_GEAR_UP_X;
    public static final ForgeConfigSpec.DoubleValue MODEL_OFFSET_GEAR_UP_Y;
    public static final ForgeConfigSpec.DoubleValue MODEL_OFFSET_GEAR_UP_Z;
    public static final ForgeConfigSpec.DoubleValue ENGINE_EFFECT_OFFSET_X;
    public static final ForgeConfigSpec.DoubleValue ENGINE_EFFECT_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue ENGINE_EFFECT_OFFSET_Z;
    public static final ForgeConfigSpec.DoubleValue ENGINE_EFFECT_HALF_SPACING;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_OFFSET_X;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_OFFSET_Z;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_ROTATION_X;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_ROTATION_Y;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_ROTATION_Z;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_SCALE;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_MODEL_OFFSET_X;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_MODEL_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue ITEM_ICON_MODEL_OFFSET_Z;
    public static final ForgeConfigSpec.DoubleValue GEAR_NOSE_RETRACTION_DEGREES;
    public static final ForgeConfigSpec.DoubleValue GEAR_MAIN_RETRACTION_DEGREES;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment(
                "MiG-29 collision and visual alignment settings.",
                "All distance values use Minecraft blocks; 0.0625 block equals one Blockbench unit.",
                "Restart the world after changing collision values."
        ).push("geometry");

        COLLISION_HALF_LENGTH = builder
                .comment("Half of the fuselage collision length. Wings are deliberately excluded.")
                .defineInRange("collisionHalfLength", 7.8D, 0.5D, 32.0D);
        COLLISION_HALF_WIDTH = builder
                .comment("Half of the fuselage collision width.")
                .defineInRange("collisionHalfWidth", 1.7D, 0.25D, 16.0D);
        COLLISION_TAIL_OFFSET = builder
                .comment("Moves the collision volume towards the tail (+) or nose (-) along the aircraft axis.")
                .defineInRange("collisionTailOffset", 0.0D, -16.0D, 16.0D);

        GEAR_DOWN_HEIGHT = builder
                .comment("Collision height while the landing gear is visible/down.")
                .defineInRange("gearDownHeight", 3.25D, 0.25D, 16.0D);
        GEAR_DOWN_BOTTOM_OFFSET = builder
                .comment("Vertical offset of the bottom of the gear-down collision volume from the entity origin.")
                .defineInRange("gearDownBottomOffset", 0.0D, -8.0D, 8.0D);
        GEAR_UP_HEIGHT = builder
                .comment("Collision height after the gear disappears. Default removes the wheel/strut section.")
                .defineInRange("gearUpHeight", 2.15D, 0.25D, 16.0D);
        GEAR_UP_BOTTOM_OFFSET = builder
                .comment("Vertical offset of the bottom of the gear-up collision volume from the entity origin.",
                        "gearUpBottomOffset + gearUpHeight normally equals gearDownBottomOffset + gearDownHeight.")
                .defineInRange("gearUpBottomOffset", 1.10D, -8.0D, 8.0D);
        GEAR_HIDE_PROGRESS = builder
                .comment("Retraction progress at which the gear model hides and the shorter collision volume activates.")
                .defineInRange("gearHideProgress", 0.78D, 0.1D, 1.0D);

        MODEL_OFFSET_X = builder
                .comment("Gear-down: moves only the rendered model right (+) / left (-) relative to its collision volume.")
                .defineInRange("modelOffsetX", 0.0D, -16.0D, 16.0D);
        MODEL_OFFSET_Y = builder
                .comment("Gear-down: moves only the rendered model up (+) / down (-) relative to its collision volume.")
                .defineInRange("modelOffsetY", -0.2D, -16.0D, 16.0D);
        MODEL_OFFSET_Z = builder
                .comment("Gear-down: moves only the rendered model towards the tail (+) / nose (-) relative to its collision volume.")
                .defineInRange("modelOffsetZ", -3.7D, -16.0D, 16.0D);

        MODEL_OFFSET_GEAR_UP_X = builder
                .comment("Gear-up: moves only the rendered model right (+) / left (-) relative to its collision volume.")
                .defineInRange("modelOffsetGearUpX", 0.0D, -16.0D, 16.0D);
        MODEL_OFFSET_GEAR_UP_Y = builder
                .comment("Gear-up: moves only the rendered model up (+) / down (-) relative to its collision volume.")
                .defineInRange("modelOffsetGearUpY", 0.0D, -16.0D, 16.0D);
        MODEL_OFFSET_GEAR_UP_Z = builder
                .comment("Gear-up: moves only the rendered model towards the tail (+) / nose (-) relative to its collision volume.")
                .defineInRange("modelOffsetGearUpZ", -3.7D, -16.0D, 16.0D);

        ENGINE_EFFECT_OFFSET_X = builder
                .comment("Moves both engine flame/smoke emitters right (+) / left (-) in aircraft-local blocks.")
                .defineInRange("engineEffectOffsetX", 0.0D, -4.0D, 4.0D);
        ENGINE_EFFECT_OFFSET_Y = builder
                .comment("Moves both engine flame/smoke emitters up (+) / down (-).",
                        "Default 0.4 is the user-calibrated nozzle height.")
                .defineInRange("engineEffectOffsetY", 0.4D, -4.0D, 4.0D);
        ENGINE_EFFECT_OFFSET_Z = builder
                .comment("Moves both engine flame/smoke emitters towards the tail (+) / nose (-).",
                        "Default 3.5 is the user-calibrated rearward position.")
                .defineInRange("engineEffectOffsetZ", 3.5D, -4.0D, 4.0D);
        ENGINE_EFFECT_HALF_SPACING = builder
                .comment("Distance from the aircraft centreline to each engine effect emitter.")
                .defineInRange("engineEffectHalfSpacing", 1.1D, 0.1D, 4.0D);

        ITEM_ICON_OFFSET_X = builder
                .comment("Inventory icon: moves the rendered aircraft right (+) / left (-) inside the item slot.")
                .defineInRange("itemIconOffsetX", 0.75D, -4.0D, 4.0D);
        ITEM_ICON_OFFSET_Y = builder
                .comment("Inventory icon: moves the rendered aircraft up (+) / down (-) inside the item slot.")
                .defineInRange("itemIconOffsetY", 0.58D, -4.0D, 4.0D);
        ITEM_ICON_OFFSET_Z = builder
                .comment("Inventory icon: depth offset for the rendered aircraft.")
                .defineInRange("itemIconOffsetZ", 0.0D, -4.0D, 4.0D);
        ITEM_ICON_ROTATION_X = builder
                .comment("Inventory icon: X-axis rotation in degrees.")
                .defineInRange("itemIconRotationX", 45.0D, -360.0D, 360.0D);
        ITEM_ICON_ROTATION_Y = builder
                .comment("Inventory icon: Y-axis rotation in degrees.")
                .defineInRange("itemIconRotationY", -30.0D, -360.0D, 360.0D);
        ITEM_ICON_ROTATION_Z = builder
                .comment("Inventory icon: Z-axis rotation in degrees.")
                .defineInRange("itemIconRotationZ", 0.0D, -360.0D, 360.0D);
        ITEM_ICON_SCALE = builder
                .comment("Inventory icon: final model scale. Increase slowly; the aircraft mesh is very large.")
                .defineInRange("itemIconScale", 0.0045D, 0.0001D, 0.1D);
        ITEM_ICON_MODEL_OFFSET_X = builder
                .comment("Inventory icon: fine model-space X offset applied after scale and rotations.")
                .defineInRange("itemIconModelOffsetX", 10.0D, -128.0D, 128.0D);
        ITEM_ICON_MODEL_OFFSET_Y = builder
                .comment("Inventory icon: fine model-space Y offset applied after scale and rotations.")
                .defineInRange("itemIconModelOffsetY", 0.0D, -128.0D, 128.0D);
        ITEM_ICON_MODEL_OFFSET_Z = builder
                .comment("Inventory icon: fine model-space Z offset applied after scale and rotations.")
                .defineInRange("itemIconModelOffsetZ", 10.0D, -128.0D, 128.0D);

        GEAR_NOSE_RETRACTION_DEGREES = builder
                .comment("Visual landing gear animation: nose gear retraction rotation in degrees.")
                .defineInRange("gearNoseRetractionDegrees", -11.5D, -180.0D, 180.0D);
        GEAR_MAIN_RETRACTION_DEGREES = builder
                .comment("Visual landing gear animation: left/right main gear retraction rotation in degrees.")
                .defineInRange("gearMainRetractionDegrees", -11.5D, -180.0D, 180.0D);

        builder.pop();
        SPEC = builder.build();
    }

    private Mig29Config() {
    }
}
