package com.xyrth.distantbirds.dh;

import java.util.Random;

import com.seibel.distanthorizons.api.interfaces.render.IDhApiCustomRenderRegister;
import com.seibel.distanthorizons.api.objects.math.DhApiVec3d;
import com.xyrth.distantbirds.client.BirdMesh;
import com.xyrth.distantbirds.client.BirdModel;
import com.xyrth.distantbirds.client.StarlingMesh;
import com.xyrth.distantbirds.flight.Route;

/**
 * A crowd of starlings that keeps changing shape. It streams up out of the ground at the start and back down at the
 * end,
 * so neither has to happen out of sight.
 * <p>
 * Distant Horizons can move a group of boxes for free, but every group is a draw call and every change to its boxes is
 * an upload. So each {@link Bird} here is a cluster of starlings that keep their places. The clusters overlap and slide
 * through each other, which hides that.
 */
class Murmuration extends Flock {

    /** Clusters in a normal murmuration. */
    static final int CLUSTERS = 60;
    static final int MOST_CLUSTERS = CLUSTERS * 2;
    static final int BIRDS_PER_CLUSTER = 7;

    /** Farthest that a bird can be sideways from the middle of its cluster, in blocks. */
    private static final double CLUSTER_RADIUS = 5;
    /**
     * Size of the crowd before it is stretched. All of it stays within the widest circle that routes leave room for.
     */
    private static final double CROWD_RADIUS = 20;
    private static final double WANDER_RADIUS = 14;
    /** Seconds that a cluster takes between the ground and the sky, and between the first cluster and the last. */
    private static final double CLIMB_SECONDS = 12;
    private static final double STREAM_SECONDS = 10;
    /** Ticks after the start when every cluster is in the sky. */
    static final int ALOFT_TICKS = (int) ((CLIMB_SECONDS + STREAM_SECONDS) * 20);
    /** Blocks below the highest ground where the birds come from. */
    private static final double ROOST_DEPTH = 25;
    /** Blocks from the camera where a starling is too small for its textured model. */
    private static final double SHAPE_DISTANCE = 48;
    private static final double WINGBEATS_PER_SECOND = 7;
    /** How often each cluster makes its boxes again, which is only needed to follow the light. */
    private static final double SECONDS_PER_REFRESH = 4;

    // Shared, and ready before the constructor of Flock moves the birds.
    /** Place of each cluster in a ball with a radius of 1. */
    private static final double[][] PLACES = new double[MOST_CLUSTERS][3];
    /** Places of the birds in each cluster, in blocks. */
    private static final double[][][] OFFSETS = new double[MOST_CLUSTERS][BIRDS_PER_CLUSTER][3];

    static {
        Random random = new Random(420);
        for (int i = 0; i < MOST_CLUSTERS; i++) {
            // Spread evenly for any number of clusters.
            double height = (i + 0.5) * GOLDEN_RATIO % 1 * 2 - 1;
            double angle = (i + 0.5) * 0.754878 % 1 * Math.PI * 2;
            double radius = Math.cbrt((i + 0.5) * 0.569840 % 1);
            double across = Math.sqrt(1 - height * height) * radius;
            PLACES[i] = new double[] { Math.cos(angle) * across, height * radius, Math.sin(angle) * across };
            for (double[] offset : OFFSETS[i]) {
                double direction = random.nextDouble() * Math.PI * 2;
                double distance = Math.sqrt(random.nextDouble()) * CLUSTER_RADIUS;
                offset[0] = Math.cos(direction) * distance;
                offset[1] = (random.nextDouble() - 0.5) * CLUSTER_RADIUS;
                offset[2] = Math.sin(direction) * distance;
            }
        }
    }

    private final StarlingBoxes[] clusterBoxes;
    private final double groundY;
    // No initial values, because the constructor of Flock already sets the first one.
    private double seconds;
    private double leftAt;
    private boolean leaving;

    /**
     * @param size    number of clusters
     * @param route   must be a circle
     * @param groundY highest ground near the middle of the route
     */
    Murmuration(BirdModel model, double wingspan, int size, Route route, double groundY, long startTick) {
        super(model, wingspan, Math.min(size, MOST_CLUSTERS), route, 0, startTick);
        this.groundY = groundY;
        clusterBoxes = new StarlingBoxes[birds.length];
        for (int i = 0; i < birds.length; i++) {
            clusterBoxes[i] = new StarlingBoxes(model, wingspan, OFFSETS[i]);
            birds[i].reach = CLUSTER_RADIUS;
        }
        // Again, now that the height of the ground is known.
        move(startTick);
    }

    @Override
    void move(double tick) {
        seconds = (tick - startTick) / 20;
        route.locate(0, spot);
        for (int i = 0; i < birds.length; i++) {
            Bird cluster = birds[i];
            place(i, seconds, cluster.position);
            cluster.beat = (seconds / (SECONDS_PER_REFRESH * BirdBoxes.POSES) + i * GOLDEN_RATIO) % 1;
        }
    }

    /** Finds the middle of a cluster at some time. */
    private void place(int cluster, double time, com.seibel.distanthorizons.api.objects.math.DhApiVec3d result) {
        double[] place = PLACES[cluster];
        // Turn the crowd around itself, and then stretch it along a direction that turns more slowly.
        double turn = time * 0.35 + Math.sin(time * 0.11) * 0.6;
        double x = place[0] * Math.cos(turn) - place[2] * Math.sin(turn);
        double z = place[0] * Math.sin(turn) + place[2] * Math.cos(turn);
        double y = place[1];
        double stretchedX = x * (1 + 0.45 * Math.sin(time * 0.23));
        double stretchedZ = z * (1 - 0.35 * Math.sin(time * 0.23 + 0.6));
        double stretchedY = y * (0.45 + 0.2 * Math.sin(time * 0.31));
        // Waves that run through the crowd.
        double waveX = Math.sin(y * 2 + z * 1.5 + time * 0.9) * 2.5;
        double waveY = Math.sin(x * 2.5 - time * 1.3) * 3;
        double slowTurn = time * 0.07;
        double alongX = stretchedX * CROWD_RADIUS + waveX;
        double alongZ = stretchedZ * CROWD_RADIUS;

        double aloft = aloft(cluster, time);
        double width = 0.2 + 0.8 * aloft;
        double wander = WANDER_RADIUS * (0.75 + 0.25 * Math.sin(time * 0.13));
        double roostY = groundY - ROOST_DEPTH;
        double skyY = spot.y + stretchedY * CROWD_RADIUS + waveY + Math.sin(time * 0.17) * 3;
        result.x = route.centerX + Math.cos(time * 0.3) * wander
            + (alongX * Math.cos(slowTurn) - alongZ * Math.sin(slowTurn)) * width;
        result.y = roostY + (skyY - roostY) * aloft;
        result.z = route.centerZ + Math.sin(time * 0.3) * wander
            + (alongX * Math.sin(slowTurn) + alongZ * Math.cos(slowTurn)) * width;
    }

    /** From 0 while the cluster is in the ground to 1 when it has joined the crowd. */
    private double aloft(int cluster, double time) {
        double delay = STREAM_SECONDS * cluster / birds.length;
        double up = ease((time - delay) / CLIMB_SECONDS);
        return leaving ? up * (1 - ease((time - leftAt - delay) / CLIMB_SECONDS)) : up;
    }

    private static double ease(double part) {
        double t = Math.max(0, Math.min(part, 1));
        return t * t * (3 - 2 * t);
    }

    @Override
    void leave() {
        if (!leaving) {
            leaving = true;
            leftAt = seconds;
        }
    }

    @Override
    boolean isLeaving() {
        return leaving;
    }

    @Override
    boolean hasLeft() {
        return leaving && seconds > leftAt + CLIMB_SECONDS + STREAM_SECONDS;
    }

    @Override
    void updateBoxes(IDhApiCustomRenderRegister register, double light) {
        for (int i = 0; i < birds.length; i++) {
            // Underground there is nothing to draw. This also spreads the work of making the groups.
            birds[i].distant &= aloft(i, seconds) > 0;
            birds[i].updateBoxes(register, clusterBoxes[i], light);
        }
    }

    @Override
    void drawClose(BirdMesh mesh, double cameraX, double cameraY, double cameraZ) {
        com.seibel.distanthorizons.api.objects.math.DhApiVec3d next = new DhApiVec3d();
        for (int i = 0; i < birds.length; i++) {
            Bird cluster = birds[i];
            if (!cluster.close || aloft(i, seconds) <= 0) {
                continue;
            }
            double x = cluster.position.x - cameraX;
            double y = cluster.position.y - cameraY;
            double z = cluster.position.z - cameraZ;
            if (x * x + y * y + z * z > SHAPE_DISTANCE * SHAPE_DISTANCE) {
                for (int j = 0; j < BIRDS_PER_CLUSTER; j++) {
                    double[] offset = OFFSETS[i][j];
                    for (double[] box : StarlingBoxes.shape(j)) {
                        StarlingMesh.drawBox(
                            x + offset[0] + box[0] * wingspan,
                            y + offset[1] + box[1] * wingspan,
                            z + offset[2] + box[2] * wingspan,
                            box[3] * wingspan,
                            box[4] * wingspan,
                            box[5] * wingspan);
                    }
                }
                continue;
            }
            place(i, seconds + 0.05, next);
            double yaw = Math.atan2(next.x - cluster.position.x, next.z - cluster.position.z);
            for (int j = 0; j < BIRDS_PER_CLUSTER; j++) {
                double[] offset = OFFSETS[i][j];
                double own = (i * BIRDS_PER_CLUSTER + j) * GOLDEN_RATIO % 1;
                mesh.draw(
                    model,
                    x + offset[0],
                    y + offset[1],
                    z + offset[2],
                    yaw + (own - 0.5) * 0.5,
                    (seconds * WINGBEATS_PER_SECOND + own) % 1 * Math.PI * 2,
                    1,
                    wingspan);
            }
        }
    }
}
