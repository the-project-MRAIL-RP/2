package ru.mrail.railclimbing;

import net.minecraft.client.model.ModelPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHandSide;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Player model that raises the gripping arms and stops the walk cycle while climbing. */
@SideOnly(Side.CLIENT)
public class ClimbModelPlayer extends ModelPlayer {
    public ClimbModelPlayer(float size, boolean smallArms) {
        super(size, smallArms);
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
                                  float netHeadYaw, float headPitch, float scaleFactor, Entity entityIn) {
        ClimbState s = entityIn instanceof EntityPlayer ? ClimbState.client((EntityPlayer) entityIn) : null;
        if (s == null || !s.attached) {
            super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor, entityIn);
            return;
        }
        // Train speed would otherwise drive the walking animation.
        super.setRotationAngles(0.0F, 0.0F, ageInTicks, netHeadYaw, headPitch, scaleFactor, entityIn);

        EntityPlayer p = (EntityPlayer) entityIn;
        boolean mainIsRight = p.getPrimaryHand() == EnumHandSide.RIGHT;
        boolean rightGrip = mainIsRight ? s.mainHand : s.offHand;
        boolean leftGrip = mainIsRight ? s.offHand : s.mainHand;

        bipedRightArm.rotateAngleY = 0.0F;
        bipedLeftArm.rotateAngleY = 0.0F;
        bipedRightArm.rotateAngleX = rightGrip ? -2.9F : 0.15F;
        bipedLeftArm.rotateAngleX = leftGrip ? -2.9F : 0.15F;
        bipedRightArm.rotateAngleZ = rightGrip ? 0.12F : 0.08F;
        bipedLeftArm.rotateAngleZ = leftGrip ? -0.12F : -0.08F;
        bipedRightLeg.rotateAngleX = 0.0F;
        bipedLeftLeg.rotateAngleX = 0.0F;
        bipedRightLeg.rotateAngleY = 0.0F;
        bipedLeftLeg.rotateAngleY = 0.0F;

        // Lying on the roof: lift the head so the face looks along the car.
        double prone = ClimbPlacement.blend(s, 0.0F);
        prone = 1.0 - prone * prone * (3.0 - 2.0 * prone);
        bipedHead.rotateAngleX = headPitch * 0.017453292F - (float) (prone * 1.1);

        copyModelAngles(bipedHead, bipedHeadwear);
        copyModelAngles(bipedBody, bipedBodyWear);
        copyModelAngles(bipedLeftArm, bipedLeftArmwear);
        copyModelAngles(bipedRightArm, bipedRightArmwear);
        copyModelAngles(bipedLeftLeg, bipedLeftLegwear);
        copyModelAngles(bipedRightLeg, bipedRightLegwear);
    }
}
