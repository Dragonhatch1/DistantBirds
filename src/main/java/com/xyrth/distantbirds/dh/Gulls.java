package com.xyrth.distantbirds.dh;

import com.xyrth.distantbirds.client.BirdModel;
import com.xyrth.distantbirds.flight.Route;
import com.xyrth.distantbirds.flight.RoutePlanner;

/** A loose group of gulls. Each one flies its own loops, around a point that slowly follows a smaller circle. */
class Gulls extends Flock {

    static final int SMALLEST_GROUP = 5;
    static final int LARGEST_GROUP = 9;

    private static final double DRIFT_PER_SECOND = 3;
    /** Radius of the circle that the group follows, as a part of the route's. */
    private static final double DRIFT_RADIUS = 0.75;
    /** Smallest loop, in blocks. The largest one just stays within the widest circle that routes leave room for. */
    private static final double SMALLEST_LOOP = 10;
    /** Blocks between the heights of the birds. Each one has its own, so that wings never touch. */
    private static final double LAYER = 1.8;
    private static final double SLOWEST = 6.5;
    private static final double WINGBEATS_PER_SECOND = 2.5;
    private static final double BURST_SECONDS = 4 / WINGBEATS_PER_SECOND;

    /** @param route must be a circle */
    Gulls(BirdModel model, double wingspan, int size, Route route, double startDistance, long startTick) {
        super(model, wingspan, size, route, startDistance, startTick);
    }

    @Override
    void move(double tick) {
        double seconds = (tick - startTick) / 20;
        double routeRadius = route.length / (Math.PI * 2);
        double driftRadius = routeRadius * DRIFT_RADIUS;
        double largestLoop = routeRadius * RoutePlanner.WIDEST_CIRCLE - driftRadius;
        double drift = startDistance / routeRadius + seconds * DRIFT_PER_SECOND / driftRadius;
        route.locate(0, spot);
        double height = spot.y + Math.sin(seconds * 0.3);
        for (int i = 0; i < birds.length; i++) {
            // Three unrelated spreads, each from 0 to 1, so that the group has no pattern.
            double a = (i + 0.5) * GOLDEN_RATIO % 1;
            double b = (i + 0.5) * 0.754878 % 1;
            double c = (i + 0.5) * 0.569840 % 1;
            double loopRadius = SMALLEST_LOOP + (largestLoop - SMALLEST_LOOP) * a;
            double speed = SLOWEST + b * 2;
            double loop = c * Math.PI * 2 + seconds * speed / loopRadius;

            // Both circles turn the same way as the route, so the middle stays on the -X side, where birds lean.
            Bird bird = birds[i];
            bird.position.x = route.centerX + Math.cos(drift) * driftRadius + Math.cos(loop) * loopRadius;
            int layer = i * 4 % LARGEST_GROUP;
            bird.position.y = height + (layer - (LARGEST_GROUP - 1) / 2) * LAYER;
            bird.position.z = route.centerZ + Math.sin(drift) * driftRadius + Math.sin(loop) * loopRadius;
            bird.yaw = Math.atan2(
                -Math.sin(drift) * DRIFT_PER_SECOND - Math.sin(loop) * speed,
                Math.cos(drift) * DRIFT_PER_SECOND + Math.cos(loop) * speed);
            bird.flapInBursts((seconds + i * 3.1) % (BURST_SECONDS + 3 + 3 * c), BURST_SECONDS, WINGBEATS_PER_SECOND);
        }
    }
}
