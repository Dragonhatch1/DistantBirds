package com.xyrth.distantbirds.dh;

import com.xyrth.distantbirds.client.BirdModel;
import com.xyrth.distantbirds.flight.Route;

/** Birds that follow a route without a formation: a scattered group of crows, one or two ravens, or a lone heron. */
class LooseFlock extends Flock {

    static final int SMALLEST_CROW_GROUP = 4;
    static final int LARGEST_CROW_GROUP = 8;
    static final int LARGEST_RAVEN_GROUP = 2;

    private static final double CROW_SPEED = 10;
    private static final double CROW_WINGBEATS = 3.2;

    private static final double RAVEN_SPEED = 10;
    private static final double RAVEN_WINGBEATS = 2.4;
    private static final double RAVEN_BURST_SECONDS = 4 / RAVEN_WINGBEATS;
    private static final double RAVEN_GLIDE_SECONDS = 3;

    private static final double HERON_SPEED = 9;
    private static final double HERON_WINGBEATS = 1.8;

    // In wingspans
    /** From one bird to the next along the route. Wide enough that drifting birds can't touch. */
    private static final double GAP = 2.2;
    private static final double DRIFT = 0.4;
    /** How far birds may be to the side of the route, and above or below it. */
    private static final double SPREAD = 5;
    private static final double HEIGHT_SPREAD = 1.5;
    /** The same as SPREAD, but in blocks. Routes only stay clear of the terrain this far to the side, plus a wing. */
    private static final double WIDEST_SPREAD = 11;

    /** @param route must not be a circle around a summit or over the sea, because these birds don't lean */
    LooseFlock(BirdModel model, double wingspan, int size, Route route, double startDistance, long startTick) {
        super(model, wingspan, Math.min(size, largestGroup(model)), route, startDistance, startTick);
    }

    private static int largestGroup(BirdModel model) {
        switch (model.kind) {
            case CROW:
                return LARGEST_CROW_GROUP;
            case RAVEN:
                return LARGEST_RAVEN_GROUP;
            default:
                return 1;
        }
    }

    // The constructor of Flock calls this, so it can't use fields of this class.
    @Override
    void move(double tick) {
        double seconds = (tick - startTick) / 20;
        double blocksPerSecond = model.kind == BirdModel.Kind.CROW ? CROW_SPEED
            : model.kind == BirdModel.Kind.RAVEN ? RAVEN_SPEED : HERON_SPEED;
        double spread = Math.min(SPREAD * wingspan, WIDEST_SPREAD - DRIFT * wingspan);
        for (int i = 0; i < birds.length; i++) {
            // Two unrelated spreads, each from 0 to 1, so that the group has no pattern.
            double a = (i + 0.5) * GOLDEN_RATIO % 1;
            double b = (i + 0.5) * 0.754878 % 1;
            double along = (Math.sin(seconds * 0.3 + i * 2.1) * DRIFT - i * GAP) * wingspan;
            double across = (a * 2 - 1) * spread + Math.sin(seconds * 0.4 + i * 1.3) * DRIFT * wingspan;
            double above = ((b * 2 - 1) * HEIGHT_SPREAD + Math.sin(seconds * 0.6 + i * 1.7) * DRIFT) * wingspan;
            route.locate(startDistance + seconds * blocksPerSecond + along, spot);

            Bird bird = birds[i];
            bird.position.x = spot.x + Math.cos(spot.yaw) * across;
            bird.position.y = spot.y + above;
            bird.position.z = spot.z - Math.sin(spot.yaw) * across;
            bird.yaw = spot.yaw;

            if (model.kind == BirdModel.Kind.RAVEN) {
                double cycle = (seconds + i * 2.3) % (RAVEN_BURST_SECONDS + RAVEN_GLIDE_SECONDS + b);
                bird.flapInBursts(cycle, RAVEN_BURST_SECONDS, RAVEN_WINGBEATS);
            } else {
                double speed = model.kind == BirdModel.Kind.CROW ? CROW_WINGBEATS : HERON_WINGBEATS;
                // Slightly different speeds, so the birds never settle into a repeating pattern.
                bird.beat = (seconds * speed * (0.95 + 0.1 * a) + a) % 1;
            }
        }
    }
}
