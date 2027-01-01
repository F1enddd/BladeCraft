# Stage 4.1 — Combat Feel, Collision & Stability

## Purpose

This stage addresses the combat-feel and collision problems found during manual in-game testing of the Stage 4 Cutting Engine. The goal is to make sword contact predictable and controllable while preserving the existing voxel-carving and plane-cutting systems.

This is a planning and implementation specification for Stage 4.1. Do not silently expand the work into Stage 5 (full skeletal restructuring, advanced animation, or complete ragdoll simulation).

## Observed problems

### 1. Camera lock and anatomical aiming

- The camera tends to lock onto the mob's torso.
- It is difficult to aim at the head or another specific body part.
- Camera tracking and the anatomical point used for aiming should be decoupled.

**Expected direction:** keep camera tracking stable while allowing the player to aim the blade at visible anatomical regions, including the head, torso, arms, and legs. Avoid forcing the camera target to be the same point as the blade's current anatomical target.

### 2. Blade slows or stops against collisions

- The blade slows down when it contacts a block or entity.
- The current response makes it difficult to reach legs and smaller entities such as spiders, baby zombies, and silverfish.
- World collision and entity collision may be interfering with one another.

**Expected direction:** inspect and separate world-geometry collision from entity/body collision. Define predictable contact response, including stopping and sliding along surfaces where appropriate. Small targets must remain reachable without allowing the blade to tunnel through geometry.

### 3. Knockback breaks cutting contact

- A mob is knocked away after taking damage.
- The blade then exits the entity's collision volume, interrupting the intended cut.

**Expected direction:** remove or prevent the conflicting vanilla knockback response for BladeCraft sword interactions. Preserve stable blade-to-body contact during a valid cutting motion. Do not freeze the entity artificially; handle the interaction through a consistent collision/contact response.

### 4. Vanilla hit feedback conflicts with BladeCraft

- Reduce the intensity or frequency of the vanilla red damage flash.
- Remove the vanilla critical-hit visual effect for BladeCraft sword interactions.
- Avoid duplicate or misleading feedback when BladeCraft's own damage and cutting effects are active.

**Expected direction:** make BladeCraft's contact, damage, and cutting feedback authoritative for its custom sword interactions while retaining unrelated vanilla behavior where possible.

### 5. Physical blade contact must be separate from damage validation

The sword must not pass through a mob merely because the swing is too slow to cause damage.

**Required behavior:**

- The blade physically stops or responds at the entity's surface on contact, regardless of whether the swing qualifies for damage.
- A slow touch can create physical contact without causing damage or a cut.
- Damage and cutting are applied only when the swing satisfies the relevant validation rules.
- The blade can slide along the entity surface rather than tunneling through it.
- Repeated contact while resting against the same surface must not generate repeated damage events.

**Implementation principle:** keep collision detection and collision response independent from damage/cutting validation. A failed damage check must not cancel physical contact.

## Priority order

### P0 — Critical contact and knockback issues

1. Implement reliable physical blade collision with entities.
2. Separate physical contact from damage and cutting validation.
3. Prevent vanilla knockback from breaking blade contact during BladeCraft sword interactions.
4. Prevent tunneling through entities and avoid repeated damage while the blade remains in contact.

### P1 — Targeting and collision behavior

1. Separate camera tracking from anatomical aiming.
2. Make head, arms, torso, and legs reliably targetable.
3. Separate world collision from entity collision and define their interaction.
4. Ensure small mobs and narrow body parts can be reached and contacted reliably.

### P2 — Visual feedback

1. Reduce or replace the vanilla red damage flash.
2. Remove vanilla critical-hit visuals for BladeCraft sword interactions.
3. Ensure custom hit/cut feedback is not duplicated by vanilla effects.

## Developer testing — swing-speed validation toggle

Add a dedicated, configurable keybind that toggles a developer/testing mode which bypasses only the normal swing-speed validation.

### Expected behavior

- Pressing the keybind toggles the bypass ON or OFF.
- When enabled, the player can move the blade smoothly and continuously through a mob and exercise the cutting system without needing to exceed the normal minimum swing-speed threshold.
- Voxel carving and plane cutting continue to run through their normal processing paths.
- The mode makes it easier to test how continuous blade trajectories interact with different body parts and how the cutting system accumulates and processes contact.
- Show a clear on-screen indicator while the bypass is enabled.
- Make the keybind configurable through the normal controls/keybind settings.
- Document the default keybind once selected by the implementation. Do not silently assume a key that conflicts with existing bindings.

### Strict boundaries

The toggle must bypass **only swing-speed validation**. It must not disable or bypass:

- Physical collision with entities or world geometry.
- Contact constraints, blade stopping, or surface sliding.
- Swept collision / continuous collision detection.
- Voxel geometry processing, carving, or plane-cut calculations.
- Existing safeguards against duplicate damage/cut events.

When the toggle is OFF, normal swing-speed validation must behave exactly as before. Toggling it must take effect immediately and must not change ordinary combat behavior when disabled.

### Acceptance criteria

1. With the bypass enabled, a slow, smooth blade movement can produce the expected test cut when it meets the cutting system's other requirements.
2. A slow touch still creates physical contact but does not cause damage or cutting unless the applicable rules are satisfied.
3. The blade cannot pass through a mob simply because speed validation is bypassed or a damage check fails.
4. Collision, contact response, and geometry processing remain active in both toggle states.
5. The on-screen indicator clearly communicates whether the bypass is enabled.
6. Turning the bypass off immediately restores the normal swing-speed threshold.
7. With the bypass off, there are no unintended changes to normal combat behavior.

## Investigation and implementation requirements

Before changing the collision architecture:

1. Inspect the current Stage 4 implementation and identify the exact classes/methods responsible for swing-speed validation, swept blade collision, entity contact, world collision, knockback, and vanilla hit feedback.
2. Trace the full interaction path from blade movement to contact detection, damage validation, and cutting-engine invocation.
3. Identify why collision currently slows the blade and why smaller targets or lower body parts are difficult to reach.
4. Explain how the proposed changes preserve existing Stage 4 carving and plane-cutting behavior.
5. Prefer targeted changes over broad rewrites. Avoid introducing a second competing collision or damage pipeline.
6. Keep the testing toggle isolated from production combat rules and make its state explicit and easy to inspect.

## Testing plan

### Automated tests

Add or update tests covering:

- Physical contact occurs even when swing speed is below the damage threshold.
- Below-threshold contact does not cause damage or cutting.
- Valid contact can invoke the existing cutting pipeline.
- The speed-validation bypass allows slow test swings to reach the cutting pipeline.
- Disabling the bypass restores the normal speed threshold.
- The bypass does not disable entity or world collision.
- Continuous/swept collision prevents the blade from tunneling through an entity.
- Resting contact does not repeatedly apply damage or cuts.
- Knockback does not invalidate an active BladeCraft contact unexpectedly.
- Small entities and narrow body regions are represented in collision tests.

### In-game verification

Test at minimum:

- Zombie: head, torso, arms, and legs.
- Small targets: baby zombie, spider, and silverfish.
- Contact with blocks and entity surfaces, including glancing contact and sliding.
- Slow touch with the speed bypass disabled.
- Slow continuous cutting motion with the speed bypass enabled.
- Fast normal swing with the bypass disabled.
- Repeated contact without repeated damage events.

Record which checks are automated and which are verified in the actual Minecraft client. Do not mark the stage complete based only on stub compilation or unit tests.

## Scope boundary

Stage 4.1 is limited to combat feel, collision/contact correctness, targeting, vanilla feedback conflicts, and the developer swing-speed testing toggle. Full detached-fragment physics, complete skeletal changes, advanced animation, and full ragdoll behavior remain Stage 5 unless a small prerequisite is strictly necessary for the Stage 4.1 acceptance criteria.

## Definition of done

Stage 4.1 is complete only when:

- The blade has reliable physical contact with entities and world geometry.
- Contact is independent of whether damage/cutting validation succeeds.
- Knockback no longer breaks intended BladeCraft contact.
- Anatomical aiming is usable without destabilizing camera tracking.
- Small targets and lower body parts can be reached reliably.
- Vanilla visual feedback no longer conflicts with BladeCraft's custom feedback.
- The configurable swing-speed bypass works as a testing-only toggle and leaves collision active.
- Automated tests pass, and the required behavior is verified in the Minecraft client.
- Documentation and test results accurately distinguish implemented, automated-tested, and in-game-verified behavior.
