package com.xyrth.distantbirds.flight;

/** A smooth closed loop, measured by distance along it. */
public class Route {

    /** Roughly how far apart the points are, in blocks. */
    static final double SPACING = 8;

    /** Evenly spaced along the loop, ignoring height. */
    final double[] x;
    final double[] y;
    final double[] z;
    public final double length;
    public final double centerX;
    public final double centerZ;
    /** Whether this is a circle, rather than a loop that follows the terrain. */
    public final boolean circular;

    Route(double[] x, double[] y, double[] z, double length) {
        this(x, y, z, length, false);
    }

    private Route(double[] x, double[] y, double[] z, double length, boolean circular) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.length = length;
        this.circular = circular;
        double sumX = 0;
        double sumZ = 0;
        for (int i = 0; i < x.length; i++) {
            sumX += x[i];
            sumZ += z[i];
        }
        this.centerX = sumX / x.length;
        this.centerZ = sumZ / z.length;
    }

    /** A level circle, flown with the center on the -X side of a bird that faces +Z. */
    public static Route circle(double centerX, double y, double centerZ, double radius) {
        double length = Math.PI * 2 * radius;
        int count = (int) Math.round(length / SPACING);
        double[] pointsX = new double[count];
        double[] pointsY = new double[count];
        double[] pointsZ = new double[count];
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            pointsX[i] = centerX + Math.cos(angle) * radius;
            pointsY[i] = y;
            pointsZ[i] = centerZ + Math.sin(angle) * radius;
        }
        return new Route(pointsX, pointsY, pointsZ, length, true);
    }

    /** Finds a position on the loop. Any distance works, because it wraps around. */
    public void locate(double distance, Spot spot) {
        int count = x.length;
        double position = distance / length * count;
        double floor = Math.floor(position);
        double t = position - floor;
        int b = (int) Math.floorMod((long) floor, (long) count);
        int a = (b + count - 1) % count;
        int c = (b + 1) % count;
        int d = (b + 2) % count;
        spot.x = curve(x[a], x[b], x[c], x[d], t);
        spot.y = curve(y[a], y[b], y[c], y[d], t);
        spot.z = curve(z[a], z[b], z[c], z[d], t);
        spot.yaw = Math.atan2(slope(x[a], x[b], x[c], x[d], t), slope(z[a], z[b], z[c], z[d], t));
    }

    /** Catmull-Rom, which passes through b and c without corners. */
    private static double curve(double a, double b, double c, double d, double t) {
        return b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
    }

    private static double slope(double a, double b, double c, double d, double t) {
        return 0.5 * (c - a + t * (2 * (2 * a - 5 * b + 4 * c - d) + t * 3 * (3 * (b - c) + d - a)));
    }

    /** A position on a route. Reused, because it's needed for every bird in every frame. */
    public static class Spot {

        public double x;
        public double y;
        public double z;
        /** Direction of travel in radians, where 0 faces +Z and a quarter turn faces +X. */
        public double yaw;
    }
}
