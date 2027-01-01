package com.xyrth.distantbirds.dh;

import com.xyrth.distantbirds.client.BirdModel;
import com.xyrth.distantbirds.flight.Route;
import com.xyrth.distantbirds.flight.RoutePlanner;

/** One to three raptors that circle together. Each has its own radius and height, and flaps only now and then. */
class Raptors extends Flock {

    static final int LARGEST_GROUP = 3;

    private static final double BLOCKS_PER_SECOND = 9;
    private static final double WINGBEATS_PER_SECOND = 2;
    private static final int BEATS_PER_BURST = 3;
    private static final double BURST_SECONDS = BEATS_PER_BURST / WINGBEATS_PER_SECOND;

    // For each bird. Radius and speed are multiplied by these, and height is in blocks.
    private static final double[] RADIUS = { 1, 0.7, RoutePlanner.WIDEST_CIRCLE };
    private static final double[] SPEED = { 1, 0.93, 1.06 };
    private static final double[] HEIGHT = { 0, 9, -5 };
    private static final double[] GLIDE_SECONDS = { 10, 12.5, 8.5 };

    /** @param route must be a circle */
    Raptors(BirdModel model, double wingspan, int size, Route route, double startDistance, long startTick) {
        super(model, wingspan, Math.min(size, LARGEST_GROUP), route, startDistance, startTick);
    }

    @Override
    void move(double tick) {
        double seconds = (tick - startTick) / 20;
        double radius = route.length / (Math.PI * 2);
        for (int i = 0; i < birds.length; i++) {
            // Birds on a smaller circle get around it sooner.
            double travelled = seconds * BLOCKS_PER_SECOND * SPEED[i] / RADIUS[i];
            route.locate(startDistance + travelled + i * 2.4 * radius, spot);

            Bird bird = birds[i];
            // The middle of the circle is on the -X side.
            double outwards = (RADIUS[i] - 1) * radius;
            bird.position.x = spot.x + Math.cos(spot.yaw) * outwards;
            bird.position.y = spot.y + HEIGHT[i] + Math.sin(seconds * 0.17 + i * 2) * 3;
            bird.position.z = spot.z - Math.sin(spot.yaw) * outwards;
            bird.yaw = spot.yaw;

            double cycle = (seconds + i * 4.3) % (GLIDE_SECONDS[i] + BURST_SECONDS);
            if (cycle < BURST_SECONDS) {
                // Starts and ends gently.
                bird.flapping = Math.min(Math.sin(Math.PI * cycle / BURST_SECONDS) * 1.6, 1);
                bird.beat = cycle * WINGBEATS_PER_SECOND % 1;
            } else {
                bird.flapping = 0;
                bird.beat = 0;
            }
        }
    }
}
