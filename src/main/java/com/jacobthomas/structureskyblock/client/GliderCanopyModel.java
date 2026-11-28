package com.jacobthomas.structureskyblock.client;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** A paraglider canopy arched over the rider's head, with lines down to the hands or torso. Units are model pixels, y down. */
public final class GliderCanopyModel extends EntityModel<LivingEntityRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
        Identifier.fromNamespaceAndPath(StructureSkyblock.MODID, "glider_canopy"), "main");
    public static final ModelLayerLocation CREEPER_LAYER = new ModelLayerLocation(
        Identifier.fromNamespaceAndPath(StructureSkyblock.MODID, "glider_creeper_canopy"), "main");

    private static final int PANELS = 5;
    private static final float PANEL_STEP = (float) Math.toRadians(24);
    private static final float ARC_RADIUS = 30;
    private static final float ARC_TOP = -46;
    private static final float PANEL_HALF_WIDTH = 6;
    private static final float PANEL_HALF_DEPTH = 9;
    private static final float LINE_Z = 7;

    public GliderCanopyModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createLayer() {
        // Humanoid hands sit near (±6, -8).
        return createLayer(6, -8);
    }

    public static LayerDefinition createCreeperLayer() {
        // Creeper body top/sides sit near (±4, 8) in creeper model space.
        return createLayer(4, 8);
    }

    private static LayerDefinition createLayer(float handX, float handY) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        float centerY = ARC_TOP + ARC_RADIUS;
        CubeListBuilder panel = CubeListBuilder.create().texOffs(0, 0)
            .addBox(-PANEL_HALF_WIDTH, -1, -PANEL_HALF_DEPTH, PANEL_HALF_WIDTH * 2, 2, PANEL_HALF_DEPTH * 2);
        for (int i = 0; i < PANELS; i++) {
            float angle = (i - PANELS / 2) * PANEL_STEP;
            float x = ARC_RADIUS * (float) Math.sin(angle);
            float y = centerY - ARC_RADIUS * (float) Math.cos(angle);
            root.addOrReplaceChild("panel_" + i, panel, PartPose.offsetAndRotation(x, y, 0, 0, 0, angle));

            if (i == PANELS / 2) continue;
            // Lines meet the outer edge of each side panel.
            float side = Math.signum(angle);
            float edgeX = x + side * PANEL_HALF_WIDTH * (float) Math.cos(angle);
            float edgeY = y + side * PANEL_HALF_WIDTH * (float) Math.sin(angle);
            for (int end = -1; end <= 1; end += 2) {
                line(root, "line_" + i + "_" + end, side * handX, handY, 0, edgeX, edgeY, end * LINE_Z);
            }
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** A thin box from the start point to the end point. It is built pointing up, then turned onto the line. */
    private static void line(PartDefinition root, String name, float x0, float y0, float z0, float x1, float y1, float z1) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float xRot = (float) Math.asin(-dz / length);
        float zRot = (float) Math.atan2(dx, -dy);
        root.addOrReplaceChild(name,
            CubeListBuilder.create().texOffs(0, 24).addBox(-0.5F, -length, -0.5F, 1, length, 1, new CubeDeformation(-0.25F)),
            PartPose.offsetAndRotation(x0, y0, z0, xRot, 0, zRot));
    }
}
