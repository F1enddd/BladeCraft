package dev.bladecraft.anatomy;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ChickenModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Damage in the part lattice, on real vanilla cubes and poses. Mixins are not applied in unit
 * tests, so {@link #capture} feeds the recorder what ModelPartMixin would: name, pose and cubes.
 * Model space is in blocks with Y pointing down.
 */
class PartDamageTest {
    private static final Vec3d ORIGIN = new Vec3d(0, 0, 0);

    private static ModelPart humanoid() {
        return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 64).bakeRoot();
    }

    private static AnatomyGeometry capture(ModelPart root, AnatomyProfile profile, PoseStack stack, Vec3d camera) {
        Map<String, List<ModelPart.Cube>> cubes = new LinkedHashMap<>();
        Map<String, PoseStack.Pose> poses = new LinkedHashMap<>();
        root.visit(stack, (pose, path, index, cube) -> {
            cubes.computeIfAbsent(path, key -> new ArrayList<>()).add(cube);
            poses.putIfAbsent(path, pose.copy());
        });
        var recorder = new ModelSurfaceRecorder(profile, camera);
        cubes.forEach((path, list) -> {
            String[] names = path.substring(1).split("/");
            for (String name : names) recorder.beginPart(name);
            recorder.partPose(poses.get(path), list);
            for (ModelPart.Cube cube : list) cube.compile(poses.get(path), recorder, 0, 0, -1);
            for (int i = 0; i < names.length; i++) recorder.endPart();
        });
        return recorder.build();
    }

    private static AnatomyGeometry capture(ModelPart root) {
        return capture(root, AnatomyProfiles.forEntity("minecraft:zombie"), new PoseStack(), ORIGIN);
    }

    private static AnatomyGeometry.Part part(AnatomyGeometry geometry, String key) {
        return geometry.parts().stream().filter(p -> p.key().equals(key)).findFirst().orElseThrow();
    }

    /** A horizontal blade from x0 to x1 pushed from front to back at height y (model pixels). */
    private static Map<String, Set<Long>> slash(AnatomyGeometry geometry, double x0, double x1, double y, Vec3d shift) {
        Vec3d a = new Vec3d(x0 / 16, y / 16, -1).add(shift), b = new Vec3d(x1 / 16, y / 16, -1).add(shift);
        Vec3d c = new Vec3d(x0 / 16, y / 16, 1).add(shift), d = new Vec3d(x1 / 16, y / 16, 1).add(shift);
        Map<String, Set<Long>> found = new LinkedHashMap<>();
        for (var part : geometry.parts()) {
            Set<Long> voxels = PartVoxels.swept(part, a, b, c, d);
            if (!voxels.isEmpty()) found.put(part.key(), voxels);
        }
        return found;
    }

    @Test
    void onlyThePartUnderTheBladeIsMarkedAndOnlyAlongItsPath() {
        var geometry = capture(humanoid());
        // Height 8 px crosses the arm; x stays left of the torso, which begins at -4 px.
        var found = slash(geometry, -10, -5, 8.2, ORIGIN);
        assertEquals(Set.of("right_arm"), found.keySet());
        var arm = part(geometry, "right_arm");
        for (long voxel : found.get("right_arm")) {
            double y = arm.frame().toWorld(PartVoxels.center(voxel)).y();
            assertEquals(8.2 / 16, y, PartVoxels.SIZE, "a voxel away from the blade plane");
        }
        // 3 px of blade inside a 4 px deep arm at two voxels per pixel: a thin slab, not the whole arm.
        assertEquals(6 * 8, found.get("right_arm").size(), 16);
    }

    @Test
    void emptySpaceMarksNothing() {
        assertTrue(slash(capture(humanoid()), -12, -9, -4, ORIGIN).isEmpty());
    }

    @Test
    void theInteriorIsCutToo() {
        var geometry = capture(humanoid());
        var torso = part(geometry, "body");
        // A blade wholly inside the chest touches no surface triangle, but there is flesh there.
        var inside = PartVoxels.swept(torso, new Vec3d(-.1, .3, 0), new Vec3d(.1, .3, 0),
                new Vec3d(-.1, .35, 0), new Vec3d(.1, .35, 0));
        assertFalse(inside.isEmpty());
    }

    @Test
    void voxelsStayOnTheLimbWhenTheMobMovesTurnsAndRaisesTheArm() {
        ModelPart root = humanoid();
        var before = capture(root);
        var cut = slash(before, -10, -5, 8.2, ORIGIN).get("right_arm");

        root.getChild("right_arm").xRot = -1.3f;
        var stack = new PoseStack();
        stack.translate(.5f, -.25f, 1.5f);
        stack.mulPose(new org.joml.Quaternionf().rotationY(2.1f));
        var after = capture(root, AnatomyProfiles.forEntity("minecraft:zombie"), stack, new Vec3d(100, 64, -30));

        var oldArm = part(before, "right_arm");
        var newArm = part(after, "right_arm");
        for (long voxel : cut) {
            // Same place in the part, different place in the world, and still inside the arm.
            Vec3d moved = newArm.frame().toWorld(PartVoxels.center(voxel));
            assertTrue(moved.subtract(oldArm.frame().toWorld(PartVoxels.center(voxel))).length() > 1);
            assertTrue(newArm.bounds().contains(moved));
            Vec3d back = newArm.frame().toLocal(moved);
            assertEquals(PartVoxels.center(voxel).x(), back.x(), 1e-6);
            assertEquals(PartVoxels.center(voxel).y(), back.y(), 1e-6);
        }
    }

    @Test
    void aRepeatedCutFindsACavityButTheRunningContactDoesNot() {
        var geometry = capture(humanoid());
        var first = slash(geometry, -10, -5, 8.2, ORIGIN).get("right_arm");
        var damage = new BodyDamage();
        int contact = damage.beginContact();
        assertEquals(first.size(), damage.remove("right_arm", first));
        assertEquals(0, damage.remove("right_arm", first), "stored once");
        assertEquals(first, damage.voxels("right_arm"));
        assertTrue(first.stream().allMatch(v -> damage.intact("right_arm", v, contact)));
        assertTrue(first.stream().noneMatch(v -> damage.intact("right_arm", v, BodyDamage.NEW_CONTACT)));
        var lower = slash(geometry, -10, -5, 9.2, ORIGIN).get("right_arm");
        assertTrue(lower.stream().allMatch(v -> damage.intact("right_arm", v, BodyDamage.NEW_CONTACT)));
        assertTrue(damage.intact("body", first.iterator().next(), BodyDamage.NEW_CONTACT), "parts are separate");
    }

    @Test
    void aBladeAtRestIsItsOwnSegment() {
        var arm = part(capture(humanoid()), "right_arm");
        Vec3d grip = new Vec3d(-10.0 / 16, 8.2 / 16, 0), tip = new Vec3d(-5.0 / 16, 8.2 / 16, 0);
        var found = PartVoxels.swept(arm, grip, tip, grip, tip);
        assertEquals(6, found.size(), 2);
    }

    @Test
    void aThinSkeletonArmCannotBeSteppedOver() {
        var root = net.minecraft.client.model.SkeletonModel.createBodyLayer().bakeRoot();
        var arm = part(capture(root), "right_arm");
        for (int i = 0; i < 40; i++) {
            double x = -6.0 / 16 + i * .002;
            assertFalse(PartVoxels.swept(arm, new Vec3d(x, -.5, -1), new Vec3d(x, 1, -1),
                    new Vec3d(x, -.5, 1), new Vec3d(x, 1, 1)).isEmpty(), "x " + x);
        }
    }

    @Test
    void limbsHaveABoneCore() {
        var arm = part(capture(humanoid()), "right_arm");
        // The arm cube spans x -3..1, y -2..10, z -2..2 px around its own pivot.
        assertEquals(AnatomyMaterial.BONE, arm.materialAt(new Vec3d(-1.0 / 16, .3, 0)));
        assertEquals(AnatomyMaterial.FLESH, arm.materialAt(new Vec3d(-2.8 / 16, .3, 0)));
        assertEquals(AnatomyMaterial.FLESH, part(capture(humanoid()), "head").materialAt(new Vec3d(0, -.25, 0)));
    }

    @Test
    void spiderLegsAreSeparateAndTheAbdomenIsNotATorso() {
        var geometry = capture(SpiderModel.createSpiderBodyLayer().bakeRoot(),
                AnatomyProfiles.forEntity("minecraft:spider"), new PoseStack(), ORIGIN);
        assertEquals(AnatomyRegion.ABDOMEN, part(geometry, "body1").region());
        assertEquals(AnatomyRegion.CEPHALOTHORAX, part(geometry, "body0").region());
        assertEquals(AnatomyMaterial.CHITIN, part(geometry, "body1").material());
        assertEquals(8, geometry.parts().stream().filter(p -> p.key().endsWith("_leg")).count());
    }

    @Test
    void materialCanDifferWithinOneCreature() {
        var geometry = capture(ChickenModel.createBodyLayer().bakeRoot(),
                AnatomyProfiles.forEntity("minecraft:chicken"), new PoseStack(), ORIGIN);
        assertEquals(AnatomyMaterial.BONE, part(geometry, "beak").material());
        assertEquals(AnatomyMaterial.FLESH, part(geometry, "body").material());
    }

    @Test
    void damageStoreForgetsTheLongestUntouchedMob() {
        var store = new DamageStore();
        UUID first = new UUID(0, 0);
        var wound = store.of(first);
        for (int i = 1; i < DamageStore.MAX_MOBS; i++) store.of(new UUID(0, i));
        assertSame(wound, store.of(first));
        store.of(new UUID(1, 0));
        assertTrue(store.find(first).isPresent());
        assertTrue(store.find(new UUID(0, 1)).isEmpty());
    }

    @Test
    void anotherWorldStartsWithoutWounds() {
        var store = new DamageStore();
        Object world = new Object();
        assertTrue(store.enter(world));
        store.of(new UUID(0, 0));
        assertFalse(store.enter(world));
        assertEquals(1, store.size());
        assertTrue(store.enter(new Object()));
        assertEquals(0, store.size());
    }

    @Test
    void voxelKeysRoundTripBelowZero() {
        long key = PartVoxels.key(-17, 5, -1);
        assertEquals(-17, PartVoxels.x(key));
        assertEquals(5, PartVoxels.y(key));
        assertEquals(-1, PartVoxels.z(key));
    }
}
