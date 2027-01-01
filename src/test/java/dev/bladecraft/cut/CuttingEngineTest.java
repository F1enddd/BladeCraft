package dev.bladecraft.cut;

import dev.bladecraft.anatomy.*;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The part is a limb hanging from its pivot: x and z in -2..2 pixels, y in 0..12 pixels. */
class CuttingEngineTest {
    private static final double PX = 1.0 / 16;
    private static final int WHOLE = 8 * 24 * 8;
    private static final Vec3d ZERO = new Vec3d(0, 0, 0);

    private static Bounds3d box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new Bounds3d(new Vec3d(x0 * PX, y0 * PX, z0 * PX), new Vec3d(x1 * PX, y1 * PX, z1 * PX));
    }

    private static final Bounds3d LIMB = box(-2, 0, -2, 2, 12, 2);

    private static AnatomyGeometry.Part part(AnatomyMaterial material, Bounds3d... solids) {
        return new AnatomyGeometry.Part(AnatomyRegion.RIGHT_ARM, material, solids[0], List.of(), "arm",
                PartFrame.of(new Matrix4f(), ZERO), List.of(solids), null, 0);
    }

    private static AnatomyGeometry.Part flesh() { return part(AnatomyMaterial.FLESH, LIMB); }

    /** A blade along x at height y (pixels), pushed from z0 to z1 (pixels). */
    private static CuttingEngine.Result slash(BodyDamage damage, AnatomyGeometry.Part part, double y, double z0,
                                              double z1, double energy) {
        damage.beginContact();
        return step(damage, part, y, z0, z1, new Strike(energy));
    }

    private static CuttingEngine.Result step(BodyDamage damage, AnatomyGeometry.Part part, double y, double z0,
                                             double z1, Strike strike) {
        Vec3d a = new Vec3d(-4 * PX, y * PX, z0 * PX), b = new Vec3d(4 * PX, y * PX, z0 * PX);
        Vec3d c = new Vec3d(-4 * PX, y * PX, z1 * PX), d = new Vec3d(4 * PX, y * PX, z1 * PX);
        var swept = PartVoxels.swept(part, a, b, d, c);
        return CuttingEngine.apply(damage, part, swept, new CuttingEngine.Sweep(a, b, c, d, .05), strike);
    }

    @Test
    void shallowStrikeLeavesANotchAndNoFragment() {
        BodyDamage damage = new BodyDamage();
        var result = slash(damage, flesh(), 6.25, -3, -1, 10_000);
        assertEquals(8 * 3, result.removed(), "rows from the front face to where the blade stopped");
        assertFalse(result.planeCut());
        assertTrue(result.fragments().isEmpty());
    }

    @Test
    void deepStrikeFinishesTheCutAndDropsTheFarHalf() {
        BodyDamage damage = new BodyDamage();
        var result = slash(damage, flesh(), 6.25, -3, .75, 10_000);
        assertTrue(result.planeCut());
        assertEquals(1, result.fragments().size());
        Fragment fragment = result.fragments().get(0);
        assertEquals(64 * 11, fragment.voxels().size(), "everything below the layer at 6..6.5 px");
        assertTrue(fragment.center().y() > 6 * PX, "the piece away from the pivot comes off");
        assertEquals(WHOLE, damage.size() + 8 * 12 * 8, "the upper 6 px stay");
        assertTrue(fragment.mass() > 0 && fragment.velocity().z() > 0);
    }

    @Test
    void strikeWithoutEnergyStopsPartWay() {
        BodyDamage damage = new BodyDamage();
        var result = slash(damage, flesh(), 6.25, -3, 3, 20);
        assertEquals(20, result.removed());
        assertTrue(result.fragments().isEmpty());
    }

    @Test
    void boneResistsWhatCutsFlesh() {
        var fleshy = slash(new BodyDamage(), flesh(), 6.25, -3, 3, 100);
        var bony = slash(new BodyDamage(), part(AnatomyMaterial.BONE, LIMB), 6.25, -3, 3, 100);
        assertEquals(1, fleshy.fragments().size());
        assertTrue(bony.fragments().isEmpty());
        assertEquals(33, bony.removed());
    }

    @Test
    void twoWeakStrikesAddUpToASeveredLimb() {
        BodyDamage damage = new BodyDamage();
        assertTrue(slash(damage, flesh(), 6.25, -3, 3, 32).fragments().isEmpty());
        assertEquals(1, slash(damage, flesh(), 6.25, -3, 3, 32).fragments().size());
    }

    @Test
    void oneContactSpreadOverFramesSharesItsEnergy() {
        BodyDamage damage = new BodyDamage();
        damage.beginContact();
        Strike strike = new Strike(1000);
        assertFalse(step(damage, flesh(), 6.25, -3, -1, strike).planeCut());
        assertEquals(1, step(damage, flesh(), 6.25, -1, .75, strike).fragments().size());
        assertEquals(1000 - 64, strike.energy(), 1e-9);
    }

    @Test
    void severedMaterialCannotBeHitAgainButTheStumpCan() {
        BodyDamage damage = new BodyDamage();
        slash(damage, flesh(), 6.25, -3, 3, 10_000);
        assertEquals(0, slash(damage, flesh(), 9.25, -3, 3, 10_000).removed());
        var again = slash(damage, flesh(), 3.25, -3, 3, 10_000);
        assertEquals(1, again.fragments().size());
        assertEquals(64 * 5, again.fragments().get(0).voxels().size());
    }

    @Test
    void obliqueCutStillSeparates() {
        BodyDamage damage = new BodyDamage();
        damage.beginContact();
        Vec3d a = new Vec3d(-4 * PX, 3 * PX, -3 * PX), b = new Vec3d(4 * PX, 9 * PX, -3 * PX);
        Vec3d c = new Vec3d(-4 * PX, 4 * PX, 3 * PX), d = new Vec3d(4 * PX, 10 * PX, 3 * PX);
        var part = flesh();
        var result = CuttingEngine.apply(damage, part, PartVoxels.swept(part, a, b, d, c),
                new CuttingEngine.Sweep(a, b, c, d, .05), new Strike(100_000));
        assertEquals(1, result.fragments().size());
        int left = WHOLE - damage.size();
        assertTrue(left > 400 && left < WHOLE - 400, "about half stays: " + left);
    }

    @Test
    void cubesThatNeverTouchedAreNotShakenLoose() {
        var part = part(AnatomyMaterial.FLESH, LIMB, box(6, 0, 0, 7, 1, 1));
        var result = slash(new BodyDamage(), part, 6.25, -3, -1, 10_000);
        assertTrue(result.fragments().isEmpty());
    }

    @Test
    void stabAlongTheBladeDoesNotSlice() {
        BodyDamage damage = new BodyDamage();
        damage.beginContact();
        var part = flesh();
        Vec3d a = new Vec3d(0, 6.25 * PX, -6 * PX), b = new Vec3d(0, 6.25 * PX, -3 * PX);
        Vec3d c = new Vec3d(0, 6.25 * PX, -3 * PX), d = new Vec3d(0, 6.25 * PX, 1 * PX);
        var swept = new ArrayList<Long>();
        for (int z = -4; z < 2; z++) swept.add(PartVoxels.key(0, 12, z));
        var result = CuttingEngine.apply(damage, part, swept, new CuttingEngine.Sweep(a, b, c, d, .05),
                new Strike(1000));
        assertEquals(6, result.removed());
        assertFalse(result.planeCut());
    }

    @Test
    void theSpaceASeveredPieceLeftIsNoLongerTouched() {
        BodyDamage damage = new BodyDamage();
        var part = flesh();
        slash(damage, part, 6.25, -3, 3, 10_000);
        var geometry = new AnatomyGeometry(List.of(part));
        Vec3d below = new Vec3d(.3 * PX, 9.3 * PX, -1), belowEnd = new Vec3d(.3 * PX, 9.3 * PX, 1);
        Vec3d above = new Vec3d(.3 * PX, 3.3 * PX, -1), aboveEnd = new Vec3d(.3 * PX, 3.3 * PX, 1);
        assertFalse(CutContact.touches(geometry, damage, below, belowEnd));
        assertTrue(CutContact.touches(geometry, damage, above, aboveEnd));
    }

    // ---- surface ----

    /** A cube of the given box with an identity-like texture on all faces, wound outwards. */
    private static CubeSurface surface(Bounds3d b) {
        double[] min = {b.min().x(), b.min().y(), b.min().z()}, max = {b.max().x(), b.max().y(), b.max().z()};
        List<CubeSurface.Vertex> vertices = new ArrayList<>();
        for (int face = 0; face < 6; face++) {
            int axis = face / 2, s = (axis + 1) % 3, t = (axis + 2) % 3;
            double[][] ring = {{min[s], min[t]}, {max[s], min[t]}, {max[s], max[t]}, {min[s], max[t]}};
            for (int i = 0; i < 4; i++) {
                double[] q = ring[face % 2 == 1 ? i : 3 - i], p = new double[3];
                p[axis] = face % 2 == 1 ? max[axis] : min[axis];
                p[s] = q[0];
                p[t] = q[1];
                vertices.add(new CubeSurface.Vertex(p[0], p[1], p[2], q[0], q[1]));
            }
        }
        return CubeSurface.of(vertices);
    }

    /** Volume enclosed by outward-wound quads; also checks each quad faces the way it says. */
    private static double volume(List<PartMesher.Quad> quads) {
        double volume = 0;
        for (var quad : quads) {
            Vec3d[] p = new Vec3d[4];
            for (int i = 0; i < 4; i++) p[i] = new Vec3d(quad.corners()[i * 3], quad.corners()[i * 3 + 1],
                    quad.corners()[i * 3 + 2]);
            Vec3d normal = p[1].subtract(p[0]).cross(p[2].subtract(p[0]));
            double along = new double[]{normal.x(), normal.y(), normal.z()}[quad.axis()];
            assertTrue(along * quad.sign() > 0, "winding and no degenerate quads");
            volume += quad.corners()[quad.axis()] * Math.abs(along) * quad.sign();
        }
        return volume / 3; // each of the three axes encloses the volume once
    }

    @Test
    void untouchedCubeKeepsItsSixFacesAndTexture() {
        var quads = PartMesher.mesh(List.of(surface(LIMB)), voxel -> true, p -> AnatomyMaterial.FLESH);
        assertEquals(6, quads.size());
        for (var quad : quads) {
            assertNull(quad.cut());
            int s = (quad.axis() + 1) % 3;
            assertEquals(quad.corners()[s], quad.uv()[0], 1e-6);
        }
        assertEquals(4 * 12 * 4 * PX * PX * PX, volume(quads), 1e-12);
    }

    @Test
    void bodyAndFragmentAreBothClosedAndTogetherKeepTheVolume() {
        BodyDamage damage = new BodyDamage();
        var fragment = slash(damage, flesh(), 6.25, -3, 3, 10_000).fragments().get(0);
        var cubes = List.of(surface(LIMB));
        var body = PartMesher.mesh(cubes, v -> !damage.voxels("arm").contains(v), p -> AnatomyMaterial.FLESH);
        var piece = PartMesher.mesh(cubes, fragment.voxels()::contains, p -> AnatomyMaterial.FLESH);
        double cell = Math.pow(PartVoxels.SIZE, 3);
        assertEquals(64 * 12 * cell, volume(body), 1e-12);
        assertEquals(64 * 11 * cell, volume(piece), 1e-12);
        assertEquals(1, body.stream().filter(q -> q.cut() != null).count(), "one merged cap");
        assertEquals(1, piece.stream().filter(q -> q.cut() != null).count());
    }

    @Test
    void cubesOffTheLatticeAndCavitiesStayClosed() {
        Bounds3d odd = box(-2.25, -.25, -2.25, 2.25, 8.25, 2.25);
        long hole = PartVoxels.key(0, 5, 0);
        var quads = PartMesher.mesh(List.of(surface(odd)), v -> v != hole, p -> AnatomyMaterial.BONE);
        assertEquals(4.5 * 8.5 * 4.5 * PX * PX * PX - Math.pow(PartVoxels.SIZE, 3), volume(quads), 1e-12);
        assertEquals(6, quads.stream().filter(q -> q.cut() == AnatomyMaterial.BONE).count());
    }

    @Test
    void severedEventReachesListenersUntilRemoved() {
        List<CutEvents.Severed> got = new ArrayList<>();
        Runnable remove = CutEvents.onSevered(got::add);
        var fragment = slash(new BodyDamage(), flesh(), 6.25, -3, 3, 10_000).fragments().get(0);
        CutEvents.severed(new java.util.UUID(0, 1), fragment);
        remove.run();
        CutEvents.severed(new java.util.UUID(0, 1), fragment);
        assertEquals(1, got.size());
    }
}
