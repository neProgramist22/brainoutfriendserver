package com.desertkun.brainout.data.components;

import com.desertkun.brainout.Constants;

/** Pure server-side checks. Angles use game degrees and can cross zero. */
final class ShotGeometry {
    // Recoil plus half the maximum spread, with room for pose interpolation.
    private static final float CONE = Constants.Weapon.RECOIL_LAUNCH_ANGLE_LIMIT
        + Constants.Weapon.ACCURACY_MAX_MAX * 0.5f + 7.5f;

    static boolean aligned(float facing, float angle) {
        if (!Float.isFinite(facing) || !Float.isFinite(angle)) return false;
        float delta = Math.abs((angle - facing) % 360f);
        return delta <= CONE || delta >= 360f - CONE;
    }

    static boolean accepts(float facing, float[] angles, int pellets, int rounds) {
        if (angles == null || rounds <= 0 || pellets <= 0 ||
            angles.length != (long) pellets * rounds) return false;
        for (float angle : angles) if (!aligned(facing, angle)) return false;
        return true;
    }

    static boolean usableMuzzle(float dx, float dy) {
        return dx * dx + dy * dy <= 16f;
    }
}
