package dev.bladecraft.cut;

import dev.bladecraft.anatomy.AnatomyRegion;
import dev.bladecraft.anatomy.Vec3d;
import it.unimi.dsi.fastutil.longs.LongSet;

/**
 * A piece that lost its connection to the body: its voxels in the lattice of the part it came from
 * and the state a physics body would start with. Stage 4 only hands this over; nothing moves it.
 *
 * @param center          centre of mass in the world (blocks)
 * @param centerLocal     the same in part coordinates
 * @param halfExtents     half size of the local bounding box, for a box collider
 * @param mass            kilograms
 * @param velocity        blocks per second
 * @param angularVelocity radians per second, world axes
 */
public record Fragment(String part, AnatomyRegion region, LongSet voxels, double mass, Vec3d center,
                       Vec3d centerLocal, Vec3d halfExtents, Vec3d velocity, Vec3d angularVelocity) {}
