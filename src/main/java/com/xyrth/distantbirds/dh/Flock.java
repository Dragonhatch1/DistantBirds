package com.xyrth.distantbirds.dh;

import com.seibel.distanthorizons.api.interfaces.render.IDhApiCustomRenderRegister;
import com.xyrth.distantbirds.client.BirdModel;
import com.xyrth.distantbirds.flight.Route;

/** Geese flying in a V along a route. Every bird keeps its own place in the V, and its own wingbeat. */
class Flock {

    private static final double BLOCKS_PER_SECOND = 12;
    private static final double WINGBEATS_PER_SECOND = 1.5;
    /** Gap between neighbors, both sideways and front to back, in wingspans. Wide enough that wings never touch. */
    private static final double SPACING = 1.1;
    /** How far birds drift from their place in the V, in wingspans. */
    private static final double DRIFT = 0.12;
    /** Steps by this fraction spread any number of birds evenly over the wingbeat. */
    private static final double GOLDEN_RATIO = 0.618034;

    final BirdModel model;
    /** In blocks. The same at every distance, so that birds shrink and grow naturally as the player moves. */
    final double wingspan;
    final Route route;
    final Bird[] birds;

    /** Shared by the whole flock, because all of its birds are the same size. */
    private final BirdBoxes boxes;
    private final double startDistance;
    private final long startTick;
    private final Route.Spot spot = new Route.Spot();

    /** @param startDistance where on the route the leader starts */
    Flock(BirdModel model, double wingspan, int size, Route route, double startDistance, long startTick) {
        this.model = model;
        this.wingspan = wingspan;
        this.route = route;
        this.startDistance = startDistance;
        this.startTick = startTick;
        this.boxes = new BirdBoxes(model, wingspan);
        this.birds = new Bird[size];
        for (int i = 0; i < size; i++) {
            birds[i] = new Bird();
        }
        move(startTick);
    }

    /** Moves every bird to where it is at this time. */
    void move(double tick) {
        double seconds = (tick - startTick) / 20;
        for (int i = 0; i < birds.length; i++) {
            // The leader is number 0. The others alternate between the two arms of the V.
            int row = (i + 1) / 2;
            int side = i % 2 == 0 ? 1 : -1;
            double gap = row * SPACING * wingspan;
            double sway = Math.sin(seconds * 0.5 + i * 2.1) * DRIFT * wingspan;
            double bob = Math.sin(seconds * 0.7 + i * 1.7) * DRIFT * wingspan;
            route.locate(startDistance + seconds * BLOCKS_PER_SECOND - gap, spot);

            Bird bird = birds[i];
            double across = side * gap + sway;
            bird.position.x = spot.x + Math.cos(spot.yaw) * across;
            bird.position.y = spot.y + bob;
            bird.position.z = spot.z - Math.sin(spot.yaw) * across;
            bird.yaw = spot.yaw;

            double offset = i * GOLDEN_RATIO % 1;
            // Slightly different speeds, so the birds never settle into a repeating pattern.
            double speed = WINGBEATS_PER_SECOND * (0.95 + 0.1 * offset);
            bird.beat = (seconds * speed + offset) % 1;
        }
    }

    /**
     * Shows the distant versions.
     *
     * @param register may be null if the level isn't ready
     * @param light    from {@link ShaderLight#current}
     */
    void updateBoxes(IDhApiCustomRenderRegister register, double light) {
        for (Bird bird : birds) {
            bird.updateBoxes(register, boxes, light);
        }
    }

    /** Whether any bird needs its close version drawn. */
    boolean isAnyClose() {
        for (Bird bird : birds) {
            if (bird.close) {
                return true;
            }
        }
        return false;
    }

    /** Removes the distant versions. */
    void detach(IDhApiCustomRenderRegister register) {
        for (Bird bird : birds) {
            bird.detach(register);
        }
    }
}
