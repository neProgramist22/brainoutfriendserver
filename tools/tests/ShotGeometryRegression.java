package com.desertkun.brainout.data.components;

public final class ShotGeometryRegression {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        for (int facing = 0; facing < 360; facing++) {
            check(ShotGeometry.accepts(facing, new float[]{facing}, 1, 1));
            check(ShotGeometry.accepts(facing, new float[]{facing - 5, facing + 5}, 2, 1));
            check(ShotGeometry.aligned(facing, facing + 360));
            check(ShotGeometry.aligned(facing, facing - 360));
            check(!ShotGeometry.aligned(facing, facing + 180));
            check(!ShotGeometry.aligned(facing, facing - 180));
        }
        check(ShotGeometry.aligned(359, 1));
        check(ShotGeometry.aligned(1, 359));
        check(!ShotGeometry.aligned(0, Float.NaN));
        check(!ShotGeometry.accepts(0, new float[]{0}, 2, 1));
        check(ShotGeometry.usableMuzzle(-1.2f, 1.1f));
        check(!ShotGeometry.usableMuzzle(Float.NaN, 0));
        System.out.println("OK 360 headings, wrap, spread, pose");
    }
}
