package dev.bladecraft.render;

/** Implemented per PlayerModel, so the two camera paths reuse the same skinned arms. */
public interface PlayerRigAccess {
    PlayerRig bladecraft$rig();
    PlayerRig bladecraft$existingRig();
}
