package dev.bladecraft.anatomy;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.CowModel;
import net.minecraft.client.model.CreeperModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs real vanilla models through the recorder, without a game window. Coordinates are model
 * space in blocks with Y pointing down. Mixins are not applied here, so part names are not tested.
 */
class ModelSurfaceRecorderTest {
    private static final Vec3d FORWARD = new Vec3d(0, 0, 1);

    /** Models start as young; in game the renderer sets the flag from the entity. */
    private static <M extends EntityModel<?>> M adult(M model) {
        model.young = false;
        return model;
    }

    private static AnatomyGeometry capture(Model model) {
        var recorder = new ModelSurfaceRecorder(AnatomyMaterial.FLESH, new Vec3d(0, 0, 0));
        model.renderToBuffer(new PoseStack(), recorder, 0, 0, -1);
        return recorder.build();
    }

    private static ModelPart humanoidRoot() {
        return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 64).bakeRoot();
    }

    private static double height(AnatomyGeometry geometry) {
        double top = geometry.parts().stream().mapToDouble(p -> p.bounds().min().y()).min().orElseThrow();
        double bottom = geometry.parts().stream().mapToDouble(p -> p.bounds().max().y()).max().orElseThrow();
        return bottom - top;
    }

    private static boolean hit(AnatomyGeometry geometry, double pixelX, double pixelY) {
        return geometry.raycastSurfaceOnly(new Vec3d(pixelX / 16, pixelY / 16, -3), FORWARD, 6).isPresent();
    }

    @Test
    void verticesAreScaledFromPixelsToBlocks() {
        assertEquals(2.03, height(capture(adult(new HumanoidModel<>(humanoidRoot())))), 0.05);
    }

    @Test
    void emptySpaceBesideTheHeadIsNotAHit() {
        var geometry = capture(adult(new HumanoidModel<>(humanoidRoot())));
        assertTrue(hit(geometry, 0.3, -4));
        assertFalse(hit(geometry, 6, -4), "above the arm and beside the head");
    }

    @Test
    void hiddenPartsAreNotCaptured() {
        var model = adult(new HumanoidModel<>(humanoidRoot()));
        model.head.visible = false;
        model.hat.visible = false;
        assertFalse(hit(capture(model), 0.3, -4));
    }

    @Test
    void babyProportionsComeFromTheModel() {
        var model = adult(new HumanoidModel<>(humanoidRoot()));
        double grown = height(capture(model));
        model.young = true;
        assertTrue(height(capture(model)) < grown * 0.75);
    }

    @Test
    void everyRequiredModelFamilyYieldsAPlausibleSurface() {
        Model[] models = {
                adult(new SkeletonModel<>(SkeletonModel.createBodyLayer().bakeRoot())),
                new CreeperModel<>(CreeperModel.createBodyLayer(CubeDeformation.NONE).bakeRoot()),
                adult(new CowModel<>(CowModel.createBodyLayer().bakeRoot())),
                new SpiderModel<>(SpiderModel.createSpiderBodyLayer().bakeRoot()),
                new IronGolemModel<>(IronGolemModel.createBodyLayer().bakeRoot())};
        for (Model model : models) {
            var geometry = capture(model);
            assertFalse(geometry.parts().isEmpty(), model.getClass().getSimpleName());
            assertTrue(height(geometry) > 0.4 && height(geometry) < 3.5,
                    model.getClass().getSimpleName() + " " + height(geometry));
        }
    }

    @Test
    void aBladeCannotPassAThinSkeletonArmBetweenLanes() {
        var geometry = capture(adult(new SkeletonModel<>(SkeletonModel.createBodyLayer().bakeRoot())));
        // A one-block blade moving forward across the right arm, at several offsets along the arm's width.
        for (int i = 0; i < 20; i++) {
            double start = -1.2 + i * 0.01;
            Vec3d grip = new Vec3d(start, 0.3, -1), tip = new Vec3d(start + 1, 0.3, -1);
            Vec3d movedGrip = new Vec3d(start, 0.3, 1), movedTip = new Vec3d(start + 1, 0.3, 1);
            assertTrue(AnatomySweepQuery.query(geometry, grip, tip, movedGrip, movedTip, 1,
                    AnatomySweepQuery.lanesFor(grip, tip)).isPresent(), "offset " + start);
        }
    }

    @Test
    void theHitSurfaceFollowsThePose() {
        var model = adult(new HumanoidModel<>(humanoidRoot()));
        // In front of the chest and in line with the right arm: empty while the arm hangs.
        Vec3d origin = new Vec3d(-2, 2.0 / 16, -8.0 / 16), across = new Vec3d(1, 0, 0);
        assertFalse(capture(model).raycastSurfaceOnly(origin, across, 4).isPresent());
        model.rightArm.xRot = (float) (-Math.PI / 2);
        assertTrue(capture(model).raycastSurfaceOnly(origin, across, 4).isPresent());
    }

    @Test
    void outstretchedArmsAreTouchableOutsideTheHitbox() {
        var model = adult(new HumanoidModel<>(humanoidRoot()));
        model.rightArm.xRot = (float) (-Math.PI / 2);
        var geometry = capture(model);
        // A humanoid hitbox is 0.6 wide, so it ends 0.3 in front of the centre; the hand is near 0.6.
        double pastHitbox = -0.45;
        Vec3d grip = new Vec3d(-5.0 / 16, -0.5, pastHitbox), tip = new Vec3d(-5.0 / 16, 0.5, pastHitbox);
        assertTrue(AnatomySweepQuery.queryRegions(geometry, grip, tip, grip, tip, 1, 6, true).size() > 0);
    }

    @Test
    void partNamesDecideRegionsAndUnnamedChildrenInheritThem() {
        var recorder = new ModelSurfaceRecorder(AnatomyMaterial.FLESH, new Vec3d(10, 0, 0));
        recorder.beginPart("right_hind_leg");
        recorder.beginPart("claw");
        for (float[] v : new float[][]{{0, 0, 0}, {1, 0, 0}, {1, 1, 0}, {0, 1, 0}}) recorder.addVertex(v[0], v[1], v[2]);
        recorder.endPart();
        recorder.endPart();
        var part = recorder.build().parts().get(0);
        assertEquals(AnatomyRegion.RIGHT_LEG, part.region());
        assertEquals(10, part.bounds().min().x());
        assertEquals(2, part.surface().size());
    }

    @Test
    void piglinsAreNotPigs() {
        assertEquals(AnatomyMaterial.FLESH, AnatomyMaterial.forEntity("minecraft:zombified_piglin"));
        assertEquals(AnatomyMaterial.HIDE, AnatomyMaterial.forEntity("minecraft:pig"));
    }
}
