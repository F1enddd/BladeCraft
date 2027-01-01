package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.AnatomyMaterial;
import dev.bladecraft.anatomy.AnatomyRegion;
import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.Bounds3d;
import dev.bladecraft.anatomy.PartFrame;
import dev.bladecraft.anatomy.PartVoxels;
import dev.bladecraft.anatomy.Vec3d;
import dev.bladecraft.cut.BladeCut;
import dev.bladecraft.cut.Fragment;
import dev.bladecraft.cut.WeaponProfile;
import dev.bladecraft.cut.WeaponProfiles;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The whole path from blade movement to removed voxels, as the game drives it. */
class BladeContactsTest {
    private static final double PX = 1.0 / 16;

    /** A 4x12x4 px flesh arm, pivot at y = 0, x and z in -2..2 px; 8 x 24 x 8 voxels. */
    private static AnatomyGeometry.Part part(AnatomyRegion region, String key, double half, double height,
                                             Matrix4f pose) {
        Bounds3d box = new Bounds3d(new Vec3d(-half * PX, 0, -half * PX),
                new Vec3d(half * PX, height * PX, half * PX));
        return new AnatomyGeometry.Part(region, AnatomyMaterial.FLESH, box, List.of(), key,
                PartFrame.of(pose, new Vec3d(0, 0, 0)), List.of(box), null, 0);
    }

    private static AnatomyGeometry.Part arm() { return part(AnatomyRegion.RIGHT_ARM, "arm", 2, 12, new Matrix4f()); }

    /** The blade points along -z through the limb; the hand is well behind it. */
    private static Vec3d grip(double x, double y) { return new Vec3d(x * PX, y * PX, .5); }
    private static Vec3d tip(double x, double y) { return new Vec3d(x * PX, y * PX, -.5); }

    private static final class Fight {
        final BladeContacts contacts = new BladeContacts();
        final BodyDamage damage = new BodyDamage();
        final List<BladeCollision.Obstacle> obstacles = new ArrayList<>();
        final List<Fragment> fragments = new ArrayList<>();
        int hits;
        Vec3d grip, tip;

        Fight(AnatomyGeometry.Part... parts) {
            for (var part : parts) obstacles.add(new PartObstacle(1, part, damage));
        }

        /** A new stroke starting with the blade at (x, y) px. */
        Fight at(double x, double y) {
            contacts.clear();
            grip = BladeContactsTest.grip(x, y);
            tip = BladeContactsTest.tip(x, y);
            return this;
        }

        BladeContacts.Frame to(double x, double y, double speed, WeaponProfile weapon) {
            var frame = contacts.frame(grip, tip, BladeContactsTest.grip(x, y), BladeContactsTest.tip(x, y),
                    obstacles, new BladeContacts.Input(share -> speed, false, false, weapon, .05));
            grip = frame.grip();
            tip = frame.tip();
            frame.hits().values().forEach(hit -> {
                if (hit.started()) hits++;
                for (BladeCut.PartResult result : hit.parts()) fragments.addAll(result.fragments());
            });
            return frame;
        }

        double x() { return tip.x() / PX; }
    }

    private static Fight swing(WeaponProfile weapon, AnatomyGeometry.Part... parts) {
        Fight fight = new Fight(parts).at(-8, 6.25);
        fight.to(8, 6.25, 3, weapon);
        return fight;
    }

    @Test
    void weakBladeLeavesAPartialCutAndStaysInTheMaterial() {
        Fight fight = swing(WeaponProfiles.WOOD, arm());
        assertTrue(fight.damage.size() > 0 && fight.damage.size() < 64, "wound: " + fight.damage.size());
        assertTrue(fight.fragments.isEmpty());
        assertTrue(fight.x() < 0, "did not pass through what is left: " + fight.x());
    }

    @Test
    void strongBladeSeversTheArmAndComesOutTheOtherSide() {
        Fight fight = swing(WeaponProfiles.IRON, arm());
        assertEquals(1, fight.fragments.size());
        assertEquals(8, fight.x(), 1e-6);
    }

    @Test
    void afterASeveringCutTheWayIsFree() {
        Fight fight = swing(WeaponProfiles.IRON, arm());
        int removed = fight.damage.size();
        fight.to(-8, 6.25, 3, WeaponProfiles.IRON);
        assertEquals(-8, fight.x(), 1e-6);
        assertEquals(removed, fight.damage.size(), "nothing is cut twice");
    }

    @Test
    void whatIsLeftStillCollidesAndASecondStrikeGoesDeeper() {
        Fight fight = swing(WeaponProfiles.STONE, arm());
        int first = fight.damage.size();
        double stopped = fight.x();
        assertTrue(fight.fragments.isEmpty() && stopped < 2);
        fight.to(8, 6.25, 3, WeaponProfiles.STONE); // same contact: its energy is spent
        assertEquals(first, fight.damage.size());
        assertEquals(stopped, fight.x(), 1e-6);
        fight.at(-8, 6.25).to(8, 6.25, 3, WeaponProfiles.STONE);
        assertTrue(fight.damage.size() > first);
        assertEquals(1, fight.fragments.size(), "two stone strikes sever the arm");
    }

    @Test
    void holdingStillAfterBeingStoppedGivesNoSecondContact() {
        Fight fight = swing(WeaponProfiles.WOOD, arm());
        int removed = fight.damage.size();
        for (int i = 0; i < 20; i++) fight.to(8, 6.25, 3, WeaponProfiles.WOOD);
        assertEquals(removed, fight.damage.size());
        assertEquals(1, fight.hits);
    }

    @Test
    void slowTouchNeitherCutsNorPasses() {
        Fight fight = new Fight(arm()).at(-8, 6.25);
        fight.to(8, 6.25, .5, WeaponProfiles.NETHERITE);
        assertEquals(0, fight.damage.size());
        assertTrue(fight.x() <= -2 + .1);
        assertEquals(0, fight.hits);
    }

    @Test
    void swordsFormALadder() {
        WeaponProfile[] ladder = {WeaponProfiles.WOOD, WeaponProfiles.STONE, WeaponProfiles.IRON,
                WeaponProfiles.DIAMOND, WeaponProfiles.NETHERITE};
        int[] removed = new int[ladder.length];
        for (int i = 0; i < ladder.length; i++) {
            // A thick trunk, 16 px across: none but the best goes through in one strike.
            removed[i] = swing(ladder[i], part(AnatomyRegion.TORSO, "body", 8, 12, new Matrix4f())).damage.size();
        }
        assertTrue(removed[0] > 0, "wood still wounds");
        assertTrue(removed[0] < removed[1], "wood < stone");
        assertTrue(removed[1] < removed[2], "stone < iron");
        assertTrue(removed[2] < removed[3], "iron < diamond");
        assertTrue(removed[3] < removed[4], "diamond < netherite");
    }

    @Test
    void aWeakBladeStillMarksIron() {
        Bounds3d box = new Bounds3d(new Vec3d(-.125, 0, -.125), new Vec3d(.125, .75, .125));
        var golem = new AnatomyGeometry.Part(AnatomyRegion.RIGHT_ARM, AnatomyMaterial.IRON, box, List.of(), "arm",
                PartFrame.of(new Matrix4f(), new Vec3d(0, 0, 0)), List.of(box), null, 0);
        Fight fight = swing(WeaponProfiles.WOOD, golem);
        assertEquals(1, fight.damage.size());
        assertEquals(1, fight.hits);
        assertTrue(fight.x() < 0);
    }

    @Test
    void fastStrikeAcrossSeveralBlocksSkipsNothing() {
        Fight fight = new Fight(arm()).at(-40, 6.25);
        fight.to(40, 6.25, 6, WeaponProfiles.NETHERITE);
        assertEquals(1, fight.fragments.size());
    }

    @Test
    void diagonalStrikeSevers() {
        Fight fight = new Fight(arm()).at(-8, 2);
        fight.to(8, 10, 6, WeaponProfiles.NETHERITE);
        assertEquals(1, fight.fragments.size());
        assertEquals(8, fight.x(), 1e-6);
    }

    @Test
    void headIsCut() {
        var head = part(AnatomyRegion.HEAD, "head", 4, 8, new Matrix4f());
        Fight fight = new Fight(head).at(-10, 4.25);
        fight.to(10, 4.25, 6, WeaponProfiles.NETHERITE);
        assertEquals(1, fight.fragments.size());
    }

    @Test
    void oneStrokeCutsTwoPartsWithSharedEnergy() {
        var left = part(AnatomyRegion.LEFT_ARM, "left", 2, 12, new Matrix4f().translation((float) (-4 * PX), 0, 0));
        var right = part(AnatomyRegion.RIGHT_ARM, "right", 2, 12, new Matrix4f().translation((float) (4 * PX), 0, 0));
        Fight fight = new Fight(left, right).at(-12, 6.25);
        fight.to(12, 6.25, 3, WeaponProfiles.IRON);
        assertEquals(2, fight.fragments.size());
        assertEquals(1, fight.hits, "one contact with one mob");
    }

    @Test
    void manySmallFramesCutLikeOneLongOne() {
        Fight fight = new Fight(arm()).at(-8, 6.25);
        for (int i = 1; i <= 64; i++) fight.to(-8 + i * .25, 6.25, 3, WeaponProfiles.IRON);
        assertEquals(1, fight.fragments.size());
        assertEquals(1, fight.hits);
    }

    @Test
    void cutFollowsAPosedPart() {
        // The arm is raised level along z and moved aside: the same cut in its own coordinates.
        var pose = new Matrix4f().translation((float) (3 * PX), (float) (6 * PX), 0).rotateX((float) (Math.PI / 2))
                .translate(0, (float) (-6 * PX), 0);
        var posed = part(AnatomyRegion.RIGHT_ARM, "arm", 2, 12, pose);
        var damage = new BodyDamage();
        var contacts = new BladeContacts();
        // A blade along x, pushed down through the level arm.
        Vec3d grip = new Vec3d(-.5, 12 * PX, .25 * PX), tip = new Vec3d(.5, 12 * PX, .25 * PX);
        var down = new Vec3d(0, -12 * PX, 0);
        var frame = contacts.frame(grip, tip, grip.add(down), tip.add(down),
                List.of(new PartObstacle(1, posed, damage)),
                new BladeContacts.Input(share -> 3, false, false, WeaponProfiles.NETHERITE, .05));
        assertEquals(1, frame.hits().get(1).parts().get(0).fragments().size());
        for (long voxel : damage.voxels("arm")) {
            assertTrue(Math.abs(PartVoxels.x(voxel)) <= 4 && PartVoxels.y(voxel) >= 0 && PartVoxels.y(voxel) < 24);
        }
    }

    @Test
    void shallowContactDoesNotTakeTheLimb() {
        Fight fight = new Fight(arm()).at(-8, 6.25);
        fight.to(-1.4, 6.25, 3, WeaponProfiles.NETHERITE);
        assertTrue(fight.damage.size() > 0 && fight.damage.size() <= 16, "scratch: " + fight.damage.size());
        assertTrue(fight.fragments.isEmpty());
    }

    @Test
    void hitboxOfAMobWithoutAModelStopsTheBlade() {
        var box = new BoxObstacle(2, new Bounds3d(new Vec3d(-.3, 0, -.3), new Vec3d(.3, 1, .3)));
        Fight slow = new Fight().at(-16, 6);
        slow.obstacles.add(box);
        slow.to(16, 6, .5, WeaponProfiles.IRON);
        assertTrue(slow.tip.x() <= -.29, "stopped: " + slow.tip.x());
        assertEquals(0, slow.hits);
        Fight fast = new Fight().at(-16, 6);
        fast.obstacles.add(box);
        var frame = fast.to(16, 6, 3, WeaponProfiles.IRON);
        assertTrue(frame.hits().get(2).box());
        assertEquals(16, fast.x(), 1e-6);
    }

    @Test
    void aStoppedBladeCanAlwaysBeDrawnBack() {
        Fight fight = swing(WeaponProfiles.WOOD, arm());
        fight.to(-8, 6.25, 3, WeaponProfiles.WOOD);
        assertEquals(-8, fight.x(), 1e-6);
    }

    @Test
    void aBodyMovingIntoARestingBladePushesItBackWithoutDamage() {
        Fight fight = new Fight().at(-4, 6.25);
        var moved = part(AnatomyRegion.RIGHT_ARM, "arm", 2, 12, new Matrix4f().translation((float) (-4 * PX), 0, 0));
        fight.obstacles.add(new PartObstacle(1, moved, fight.damage));
        fight.to(-4, 6.25, 0, WeaponProfiles.IRON);
        assertEquals(0, fight.damage.size());
        assertTrue(fight.tip.z() >= 2 * PX - 1e-3, "pushed back to the surface: " + fight.tip.z() / PX);
    }

    /** Whatever the path, sword and speed: the blade never ends a frame inside material it did not cut. */
    @Test
    void randomPathsNeverLeaveTheBladeInsideMaterial() {
        WeaponProfile[] weapons = {WeaponProfiles.WOOD, WeaponProfiles.STONE, WeaponProfiles.IRON,
                WeaponProfiles.NETHERITE};
        var random = new java.util.Random(42);
        for (int run = 0; run < 200; run++) {
            Fight fight = new Fight(arm(), part(AnatomyRegion.TORSO, "body", 4, 12,
                    new Matrix4f().translation((float) (6 * PX), 0, 0))).at(-16, 6);
            for (int frame = 0; frame < 12; frame++) {
                fight.to(random.nextDouble() * 32 - 16, random.nextDouble() * 16 - 2,
                        random.nextDouble() * 6, weapons[run % weapons.length]);
                for (var obstacle : fight.obstacles) {
                    assertNull(obstacle.probe(fight.grip, fight.tip, fight.grip, fight.tip, -1.0e-3),
                            "run " + run + " frame " + frame);
                }
            }
        }
    }
}
