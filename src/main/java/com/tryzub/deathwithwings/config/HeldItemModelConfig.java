package com.tryzub.deathwithwings.config;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.common.ForgeConfigSpec;

/** Adjustments that apply only while a model is held in first or third person. */
public final class HeldItemModelConfig {
    public static final ForgeConfigSpec SPEC;
    public static final Values HEADGEAR;
    public static final Values BOMB;
    public static final Values BULLET;
    public static final Values MIG29;
    public static final Values MISSILE;
    public static final PositionValues FPV;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        // User-calibrated values from death-with-wings-held-models.toml (2026-08-14).
        HEADGEAR = define(builder, "remoteHeadgear", 0.05, 0.0, 0.0, 0.0, -45.0, 0.0, 0.6);
        BOMB = define(builder, "bomb", 0.2, -0.1, 0.1, -135.0, -45.0, 0.0, 1.0);
        BULLET = define(builder, "bullet", 0.0, 0.1, 0.0, 0.0, 0.0, 0.0, 0.5);
        MIG29 = define(builder, "mig29", 0.0, -0.1, -0.2, 0.0, 0.0, 0.0, 1.0);
        MISSILE = define(builder, "aircraftMissile", 0.3, -0.25, 0.1, 60.0, 45.0, 0.0, 1.5);
        FPV = definePosition(builder, "fpv", 0.1, 0.1, 0.0);
        SPEC = builder.build();
    }

    private static PositionValues definePosition(ForgeConfigSpec.Builder builder, String name,
                                                 double x, double y, double z) {
        builder.comment("Held-model position adjustment for " + name
                        + ". Inventory and dropped-item models are unaffected.")
                .push(name);
        PositionValues values = new PositionValues(
                builder.defineInRange("offsetX", x, -4.0D, 4.0D),
                builder.defineInRange("offsetY", y, -4.0D, 4.0D),
                builder.defineInRange("offsetZ", z, -4.0D, 4.0D));
        builder.pop();
        return values;
    }

    private static Values define(ForgeConfigSpec.Builder builder, String name,
                                 double x, double y, double z,
                                 double rx, double ry, double rz, double scale) {
        builder.comment("Held-model adjustment for " + name + ". Inventory and dropped-item models are unaffected.")
                .push(name);
        Values values = new Values(
                builder.defineInRange("offsetX", x, -4.0D, 4.0D),
                builder.defineInRange("offsetY", y, -4.0D, 4.0D),
                builder.defineInRange("offsetZ", z, -4.0D, 4.0D),
                builder.defineInRange("rotationX", rx, -360.0D, 360.0D),
                builder.defineInRange("rotationY", ry, -360.0D, 360.0D),
                builder.defineInRange("rotationZ", rz, -360.0D, 360.0D),
                builder.defineInRange("scaleMultiplier", scale, 0.05D, 8.0D));
        builder.pop();
        return values;
    }

    public static boolean isHeld(ItemDisplayContext context) {
        return context.firstPerson()
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    public static float apply(PoseStack pose, Values values) {
        pose.translate(values.offsetX().get(), values.offsetY().get(), values.offsetZ().get());
        pose.mulPose(Axis.XP.rotationDegrees(values.rotationX().get().floatValue()));
        pose.mulPose(Axis.YP.rotationDegrees(values.rotationY().get().floatValue()));
        pose.mulPose(Axis.ZP.rotationDegrees(values.rotationZ().get().floatValue()));
        return values.scaleMultiplier().get().floatValue();
    }

    public static void applyPosition(PoseStack pose, PositionValues values) {
        pose.translate(values.offsetX().get(), values.offsetY().get(), values.offsetZ().get());
    }

    public record Values(ForgeConfigSpec.DoubleValue offsetX, ForgeConfigSpec.DoubleValue offsetY,
                         ForgeConfigSpec.DoubleValue offsetZ, ForgeConfigSpec.DoubleValue rotationX,
                         ForgeConfigSpec.DoubleValue rotationY, ForgeConfigSpec.DoubleValue rotationZ,
                         ForgeConfigSpec.DoubleValue scaleMultiplier) {
    }

    public record PositionValues(ForgeConfigSpec.DoubleValue offsetX,
                                 ForgeConfigSpec.DoubleValue offsetY,
                                 ForgeConfigSpec.DoubleValue offsetZ) {
    }

    private HeldItemModelConfig() {
    }
}
