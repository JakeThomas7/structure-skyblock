package com.jacobthomas.structureskyblock.mixin.client;

import com.jacobthomas.structureskyblock.client.GliderRiderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Empty hands reach up to hold the glider's lines; legs hang still. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Unique
    private static final float REACH = (float) Math.PI * 0.92F;
    @Unique
    private static final float SPREAD = 0.25F;

    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void structureskyblock$holdLines(HumanoidRenderState state, CallbackInfo callback) {
        if (((GliderRiderState) state).structureskyblock$glider().isEmpty()) return;
        if (state.rightArmPose == HumanoidModel.ArmPose.EMPTY) {
            this.rightArm.xRot = -REACH;
            this.rightArm.yRot = 0;
            this.rightArm.zRot = SPREAD;
        }
        if (state.leftArmPose == HumanoidModel.ArmPose.EMPTY) {
            this.leftArm.xRot = -REACH;
            this.leftArm.yRot = 0;
            this.leftArm.zRot = -SPREAD;
        }
        this.rightLeg.xRot = 0.1F;
        this.leftLeg.xRot = -0.05F;
    }
}
