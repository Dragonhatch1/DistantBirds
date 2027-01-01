package com.xyrth.distantbirds.flight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Finds loops that follow the terrain. It walks along the valley or ridge from many starting points, scores the paths,
 * and turns the best one into a long, narrow loop. Raptors get a circle around a summit instead, and gulls one over the
 * sea. Slow, so don't use it
 * on the client thread.
 */
public class RoutePlanner {

    /** Cells to average for the shape of the land, and for the wider land it's compared with. */
    private static final int DETAIL_RADIUS = 1;
    private static final int SURROUNDINGS_RADIUS = 8;

    // Paths, in blocks. The birds are life-sized, so anything much farther away is hard to see.
    private static final double NEAREST_MIDDLE = 90;
    private static final double BEST_MIDDLE = 200;
    private static final double FARTHEST_MIDDLE = 380;
    private static final double SEPARATION = 200;
    private static final int STEPS_EACH_WAY = 10;
    private static final double STEP = 16;
    private static final int DIRECTIONS = 4;
    private static final double TURN = Math.toRadians(15);
    private static final int MAX_TURNS_PER_STEP = 2;
    /** Total turn from the first direction, so that a path can't cross itself. */
    private static final int MAX_TURNS = 5;
    private static final double TURN_COST = 1;

    // Loops
    /** Half the width of the loop. The ends are half circles of this radius. */
    private static final double HALF_WIDTH = 28;
    private static final double SHARPEST_TURN = 16;
    /** How far to the sides birds in a V may be. */
    private static final double FORMATION_REACH = 14;
    /** Blocks up or down per block forwards. */
    private static final double MAX_CLIMB = 0.25;
    /** Points on each side to average, which rounds off the climbs. */
    private static final int CLIMB_SMOOTHING = 4;

    private static final int CANDIDATES_TO_BUILD = 40;
    /** Part of a path that must be where the birds live. They don't mind crossing a bit of something else. */
    private static final double LEAST_AT_HOME = 0.7;
    /** The same for herons. Rivers are narrow and winding, so they cross more of the land beside them. */
    private static final double LEAST_OVER_WETLAND = 0.4;

    // Circles around summits and over the sea
    public static final double CIRCLE_RADIUS = 40;
    /** Birds may circle this much wider than the route. */
    public static final double WIDEST_CIRCLE = 1.3;
    /** A lone bird is hard to see much farther away than this. */
    private static final double FARTHEST_CIRCLE = 300;
    private static final double BEST_CIRCLE = 180;
    /** Cells around a summit that must not be higher. */
    private static final int SUMMIT_RADIUS = 4;
    /** Blocks that a summit must stand above the average of the land around it. */
    private static final double LOWEST_SUMMIT = 12;
    /** Blocks that cliffs near a circle may stand above its middle, because the birds fly above them. */
    private static final double HIGHEST_CLIFF = 24;
    /** How far from land still counts as near the shore. */
    private static final double NEAR_SHORE = 80;
    /** Blocks above the water that count as land. */
    private static final double LAND = 3;
    /** Gap between a circle and a flock that passes it at the same height. */
    private static final double PASSING_GAP = 12;

    private final HeightMap map;
    private final float[] land;
    private final float[] surroundings;
    private final double eyeX;
    private final double eyeY;
    private final double eyeZ;
    private final Random random;

    /** @param eyeX where the player is looking from */
    public RoutePlanner(HeightMap map, double eyeX, double eyeY, double eyeZ, Random random) {
        this.map = map;
        this.eyeX = eyeX;
        this.eyeY = eyeY;
        this.eyeZ = eyeZ;
        this.random = random;
        this.land = blur(DETAIL_RADIUS);
        this.surroundings = blur(SURROUNDINGS_RADIUS);
    }

    /**
     * Returns null if nothing fits, usually because too little of the terrain is known, or the birds don't live here.
     *
     * @param birds set of birds that could use the route. At least one of them must live there.
     */
    public Route plan(Habitat habitat, int birds, List<Route> existing) {
        if (habitat.circular) {
            return planCircle(habitat, birds, existing);
        }
        List<Path> paths = new ArrayList<>();
        int reach = (int) (FARTHEST_MIDDLE / HeightMap.CELL);
        for (int cellX = -reach; cellX <= reach; cellX += 2) {
            for (int cellZ = -reach; cellZ <= reach; cellZ += 2) {
                for (int i = 0; i < DIRECTIONS; i++) {
                    double startX = eyeX + cellX * HeightMap.CELL;
                    double startZ = eyeZ + cellZ * HeightMap.CELL;
                    if ((map.birdsAt(startX, startZ) & birds) == 0) {
                        continue;
                    }
                    Path path = walk(habitat, startX, startZ, Math.PI * i / DIRECTIONS);
                    if (path != null && score(path, habitat, birds, existing)) {
                        paths.add(path);
                    }
                }
            }
        }
        Collections.sort(paths);
        for (int i = 0; i < paths.size() && i < CANDIDATES_TO_BUILD; i++) {
            Route route = buildLoop(paths.get(i), habitat);
            if (route != null) {
                return route;
            }
        }
        return null;
    }

    /**
     * Finds the best summit, or piece of sea or open country, to circle. Returns null if there is none, which is
     * normal.
     */
    private Route planCircle(Habitat habitat, int birds, List<Route> existing) {
        Route best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        int eyeCellX = (int) Math.floor(eyeX / HeightMap.CELL);
        int eyeCellZ = (int) Math.floor(eyeZ / HeightMap.CELL);
        int reach = (int) (FARTHEST_CIRCLE / HeightMap.CELL);
        for (int cellX = eyeCellX - reach; cellX <= eyeCellX + reach; cellX++) {
            for (int cellZ = eyeCellZ - reach; cellZ <= eyeCellZ + reach; cellZ++) {
                double centerX = (cellX + 0.5) * HeightMap.CELL;
                double centerZ = (cellZ + 0.5) * HeightMap.CELL;
                double distance = Math.hypot(centerX - eyeX, centerZ - eyeZ);
                if (distance < NEAREST_MIDDLE || distance > FARTHEST_CIRCLE
                    || (map.birdsAt(centerX, centerZ) & birds) == 0
                    || !(habitat == Habitat.PEAK ? isSummit(cellX, cellZ) : isMostlyHome(centerX, centerZ, birds))) {
                    continue;
                }
                double highest = highestAround(centerX, centerZ);
                double height = highest + habitat.clearance;
                double appeal;
                // Unknown terrain gives NaN, which fails all of these.
                if (habitat == Habitat.PEAK) {
                    double relief = sample(land, centerX, centerZ) - sample(surroundings, centerX, centerZ);
                    if (!(relief >= LOWEST_SUMMIT)) {
                        continue;
                    }
                    appeal = Math.min(relief, 50);
                } else {
                    if (!(highest - map.at(centerX, centerZ) <= HIGHEST_CLIFF)) {
                        continue;
                    }
                    appeal = habitat == Habitat.SEA && isNearShore(centerX, centerZ) ? 25 : 0;
                }
                if (!(height > 0) || !isFree(centerX, height, centerZ, existing)) {
                    continue;
                }
                boolean visible = map.canSee(eyeX, eyeY, eyeZ, centerX, height, centerZ);
                double score = appeal + (visible ? 40 : 0)
                    - Math.abs(distance - BEST_CIRCLE) / 6
                    + random.nextDouble() * 10;
                if (score > bestScore) {
                    bestScore = score;
                    best = Route.circle(centerX, height, centerZ, CIRCLE_RADIUS);
                }
            }
        }
        return best;
    }

    /** Whether the birds live in most of the circle, and not only in the middle. */
    private boolean isMostlyHome(double centerX, double centerZ, int birds) {
        int atHome = 0;
        int count = 8;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            double x = centerX + Math.cos(angle) * CIRCLE_RADIUS;
            double z = centerZ + Math.sin(angle) * CIRCLE_RADIUS;
            if ((map.birdsAt(x, z) & birds) != 0) {
                atHome++;
            }
        }
        return atHome >= count * LEAST_AT_HOME;
    }

    private boolean isNearShore(double centerX, double centerZ) {
        double land = map.at(centerX, centerZ) + LAND;
        for (double x = -NEAR_SHORE; x <= NEAR_SHORE; x += HeightMap.CELL) {
            for (double z = -NEAR_SHORE; z <= NEAR_SHORE; z += HeightMap.CELL) {
                if (map.at(centerX + x, centerZ + z) > land) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isSummit(int cellX, int cellZ) {
        float height = blurred(cellX, cellZ);
        for (int x = -SUMMIT_RADIUS; x <= SUMMIT_RADIUS; x++) {
            for (int z = -SUMMIT_RADIUS; z <= SUMMIT_RADIUS; z++) {
                if (!(blurred(cellX + x, cellZ + z) <= height)) {
                    return false;
                }
            }
        }
        return true;
    }

    private float blurred(int cellX, int cellZ) {
        int column = cellX - map.minX();
        int row = cellZ - map.minZ();
        int width = map.width();
        return column < 0 || row < 0 || column >= width || row >= width ? Float.NaN : land[column * width + row];
    }

    /** Highest terrain that birds circling here could pass over, or NaN if some of it is unknown. */
    private double highestAround(double centerX, double centerZ) {
        double reach = CIRCLE_RADIUS * WIDEST_CIRCLE + HeightMap.CELL;
        double highest = Double.NEGATIVE_INFINITY;
        for (double x = -reach; x <= reach; x += HeightMap.CELL / 2.0) {
            for (double z = -reach; z <= reach; z += HeightMap.CELL / 2.0) {
                // Math.max keeps NaN.
                highest = Math.max(highest, map.at(centerX + x, centerZ + z));
            }
        }
        return highest;
    }

    /** Whether a circle here would stay clear of the other flocks. */
    private static boolean isFree(double centerX, double height, double centerZ, List<Route> existing) {
        for (Route route : existing) {
            if (route.circular) {
                if (Math.hypot(centerX - route.centerX, centerZ - route.centerZ) < SEPARATION) {
                    return false;
                }
                continue;
            }
            double gap = CIRCLE_RADIUS * WIDEST_CIRCLE + FORMATION_REACH + PASSING_GAP;
            for (int i = 0; i < route.x.length; i++) {
                if (Math.abs(height - route.y[i]) < PASSING_GAP * 2
                    && Math.hypot(centerX - route.x[i], centerZ - route.z[i]) < gap) {
                    return false;
                }
            }
        }
        return true;
    }

    private static class Path implements Comparable<Path> {

        final double[] x = new double[STEPS_EACH_WAY * 2 + 1];
        final double[] z = new double[STEPS_EACH_WAY * 2 + 1];
        double score;

        /** Best first. */
        @Override
        public int compareTo(Path other) {
            return Double.compare(other.score, score);
        }
    }

    /** Follows the lowest or highest ground both ways from a point. Returns null if it reaches unknown terrain. */
    private Path walk(Habitat habitat, double startX, double startZ, double direction) {
        if (Float.isNaN(sample(land, startX, startZ))) {
            return null;
        }
        Path path = new Path();
        path.x[STEPS_EACH_WAY] = startX;
        path.z[STEPS_EACH_WAY] = startZ;
        for (int way = -1; way <= 1; way += 2) {
            double x = startX;
            double z = startZ;
            int turns = 0;
            for (int step = 1; step <= STEPS_EACH_WAY; step++) {
                int bestTurns = 0;
                double bestCost = Double.POSITIVE_INFINITY;
                for (int turn = -MAX_TURNS_PER_STEP; turn <= MAX_TURNS_PER_STEP; turn++) {
                    if (Math.abs(turns + turn) > MAX_TURNS) {
                        continue;
                    }
                    double angle = direction + (turns + turn) * TURN;
                    double stepX = Math.sin(angle) * STEP * way;
                    double stepZ = Math.cos(angle) * STEP * way;
                    // Look two steps ahead. Unknown terrain gives NaN, which is never less than the best.
                    double height = sample(land, x + stepX, z + stepZ) + sample(land, x + stepX * 2, z + stepZ * 2);
                    double cost = habitat.sign * height / 2 + Math.abs(turn) * TURN_COST;
                    if (cost < bestCost) {
                        bestCost = cost;
                        bestTurns = turns + turn;
                    }
                }
                if (bestCost == Double.POSITIVE_INFINITY) {
                    return null;
                }
                turns = bestTurns;
                x += Math.sin(direction + turns * TURN) * STEP * way;
                z += Math.cos(direction + turns * TURN) * STEP * way;
                path.x[STEPS_EACH_WAY + step * way] = x;
                path.z[STEPS_EACH_WAY + step * way] = z;
            }
        }
        return path;
    }

    /** Returns false if the path is unsuitable. */
    private boolean score(Path path, Habitat habitat, int birds, List<Route> existing) {
        int count = path.x.length;
        int atHome = 0;
        for (int i = 0; i < count; i++) {
            if ((map.birdsAt(path.x[i], path.z[i]) & birds) != 0) {
                atHome++;
            }
        }
        boolean wetland = habitat == Habitat.WETLAND;
        if (atHome < count * (wetland ? LEAST_OVER_WETLAND : LEAST_AT_HOME)) {
            return false;
        }
        double middleX = 0;
        double middleZ = 0;
        for (int i = 0; i < count; i++) {
            middleX += path.x[i] / count;
            middleZ += path.z[i] / count;
        }
        double distance = Math.hypot(middleX - eyeX, middleZ - eyeZ);
        if (distance < NEAREST_MIDDLE || distance > FARTHEST_MIDDLE) {
            return false;
        }
        for (Route route : existing) {
            if (route.circular) {
                double gap = CIRCLE_RADIUS * WIDEST_CIRCLE + HALF_WIDTH + FORMATION_REACH + PASSING_GAP;
                for (int i = 0; i < count; i++) {
                    if (Math.hypot(path.x[i] - route.centerX, path.z[i] - route.centerZ) < gap) {
                        return false;
                    }
                }
                continue;
            }
            if (Math.hypot(middleX - route.centerX, middleZ - route.centerZ) < SEPARATION) {
                return false;
            }
        }

        double relief = 0;
        int visible = 0;
        double lowest = Double.POSITIVE_INFINITY;
        double highest = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            double height = sample(land, path.x[i], path.z[i]);
            relief += habitat.sign * (sample(surroundings, path.x[i], path.z[i]) - height) / count;
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
            if (map.canSee(eyeX, eyeY, eyeZ, path.x[i], height + habitat.clearance, path.z[i])) {
                visible++;
            }
        }
        // Passing behind mountains now and then is what makes them look distant, so don't insist on seeing it all.
        double visibility = Math.min((double) visible / count, 0.7);
        path.score = Math.min(relief, 40) + visibility * 60
            + (wetland ? 40.0 * atHome / count : 0)
            - (highest - lowest) / 4
            - Math.abs(distance - BEST_MIDDLE) / 20
            + random.nextDouble() * 6;
        return true;
    }

    /** Goes up one side of the path and back down the other. Returns null if a turn is too sharp. */
    private Route buildLoop(Path path, Habitat habitat) {
        double[] pathX = path.x.clone();
        double[] pathZ = path.z.clone();
        for (int i = 0; i < 4; i++) {
            pathX = smooth(pathX, false);
            pathZ = smooth(pathZ, false);
        }

        List<double[]> outline = new ArrayList<>();
        int last = pathX.length - 1;
        for (int i = 0; i <= last; i++) {
            addSide(outline, pathX, pathZ, i, HALF_WIDTH);
        }
        addEnd(outline, pathX, pathZ, last, 1);
        for (int i = last; i >= 0; i--) {
            addSide(outline, pathX, pathZ, i, -HALF_WIDTH);
        }
        addEnd(outline, pathX, pathZ, 0, -1);

        double[][] points = spaceEvenly(outline);
        for (int i = 0; i < 3; i++) {
            points[0] = smooth(points[0], true);
            points[1] = smooth(points[1], true);
        }
        List<double[]> smoothed = new ArrayList<>();
        for (int i = 0; i < points[0].length; i++) {
            smoothed.add(new double[] { points[0][i], points[1][i] });
        }
        double length = lengthOf(smoothed);
        points = spaceEvenly(smoothed);
        if (sharpestTurn(points[0], points[1], length) < SHARPEST_TURN) {
            return null;
        }
        double[] heights = planHeights(points[0], points[1], length, habitat.clearance);
        return heights == null ? null : new Route(points[0], heights, points[1], length);
    }

    private static void addSide(List<double[]> outline, double[] x, double[] z, int i, double offset) {
        double angle = angleAt(x, z, i);
        outline.add(new double[] { x[i] + Math.cos(angle) * offset, z[i] - Math.sin(angle) * offset });
    }

    /** Adds a half circle around one end. */
    private static void addEnd(List<double[]> outline, double[] x, double[] z, int i, int way) {
        double angle = angleAt(x, z, i);
        for (int step = 1; step < 8; step++) {
            double across = Math.cos(Math.PI * step / 8) * HALF_WIDTH * way;
            double beyond = Math.sin(Math.PI * step / 8) * HALF_WIDTH * way;
            outline.add(
                new double[] { x[i] + Math.cos(angle) * across + Math.sin(angle) * beyond,
                    z[i] - Math.sin(angle) * across + Math.cos(angle) * beyond });
        }
    }

    private static double angleAt(double[] x, double[] z, int i) {
        int before = Math.max(i - 1, 0);
        int after = Math.min(i + 1, x.length - 1);
        return Math.atan2(x[after] - x[before], z[after] - z[before]);
    }

    private static double[] smooth(double[] values, boolean closed) {
        int count = values.length;
        double[] result = values.clone();
        for (int i = closed ? 0 : 1; i < (closed ? count : count - 1); i++) {
            result[i] = (values[(i + count - 1) % count] + values[i] * 2 + values[(i + 1) % count]) / 4;
        }
        return result;
    }

    private static double lengthOf(List<double[]> outline) {
        double length = 0;
        for (int i = 0; i < outline.size(); i++) {
            double[] from = outline.get(i);
            double[] to = outline.get((i + 1) % outline.size());
            length += Math.hypot(to[0] - from[0], to[1] - from[1]);
        }
        return length;
    }

    private static double[][] spaceEvenly(List<double[]> outline) {
        double length = lengthOf(outline);
        int count = (int) Math.round(length / Route.SPACING);
        double[][] result = new double[2][count];
        int segment = 0;
        double segmentStart = 0;
        for (int i = 0; i < count; i++) {
            double wanted = length * i / count;
            while (true) {
                double[] from = outline.get(segment);
                double[] to = outline.get((segment + 1) % outline.size());
                double segmentLength = Math.hypot(to[0] - from[0], to[1] - from[1]);
                if (wanted <= segmentStart + segmentLength || segment == outline.size() - 1) {
                    double part = segmentLength == 0 ? 0 : (wanted - segmentStart) / segmentLength;
                    result[0][i] = from[0] + (to[0] - from[0]) * part;
                    result[1][i] = from[1] + (to[1] - from[1]) * part;
                    break;
                }
                segmentStart += segmentLength;
                segment++;
            }
        }
        return result;
    }

    /** Radius of the tightest turn, in blocks. */
    private static double sharpestTurn(double[] x, double[] z, double length) {
        int count = x.length;
        double largest = 0;
        for (int i = 0; i < count; i++) {
            int before = (i + count - 1) % count;
            int after = (i + 1) % count;
            double turn = Math.atan2(x[after] - x[i], z[after] - z[i]) - Math.atan2(x[i] - x[before], z[i] - z[before]);
            largest = Math.max(largest, Math.abs(Math.IEEEremainder(turn, Math.PI * 2)));
        }
        return length / count / largest;
    }

    /** Stays above all nearby terrain, without climbing or sinking too steeply. Returns null over unknown terrain. */
    private double[] planHeights(double[] x, double[] z, double length, double clearance) {
        int count = x.length;
        double spacing = length / count;
        double[] lowest = new double[count];
        for (int i = 0; i < count; i++) {
            double highestLand = Double.NEGATIVE_INFINITY;
            for (int sideX = -1; sideX <= 1; sideX++) {
                for (int sideZ = -1; sideZ <= 1; sideZ++) {
                    float height = map.at(x[i] + sideX * FORMATION_REACH, z[i] + sideZ * FORMATION_REACH);
                    if (Float.isNaN(height)) {
                        return null;
                    }
                    highestLand = Math.max(highestLand, height);
                }
            }
            lowest[i] = highestLand + clearance;
        }

        // Taking the highest nearby value first means that averaging afterwards can't end up below the lowest.
        double[] raised = new double[count];
        for (int i = 0; i < count; i++) {
            raised[i] = Double.NEGATIVE_INFINITY;
            for (int j = 0; j < count; j++) {
                int apart = Math.abs(i - j);
                apart = Math.max(Math.min(apart, count - apart) - CLIMB_SMOOTHING, 0);
                raised[i] = Math.max(raised[i], lowest[j] - apart * spacing * MAX_CLIMB);
            }
        }
        double[] result = new double[count];
        for (int i = 0; i < count; i++) {
            for (int j = -CLIMB_SMOOTHING; j <= CLIMB_SMOOTHING; j++) {
                result[i] += raised[Math.floorMod(i + j, count)] / (CLIMB_SMOOTHING * 2 + 1);
            }
        }
        return result;
    }

    /** Average height of the known cells around each cell. Cells that aren't known themselves stay unknown. */
    private float[] blur(int radius) {
        int width = map.width();
        // Running totals over rectangles, so that the cost doesn't depend on the radius.
        double[] sums = new double[(width + 1) * (width + 1)];
        int[] counts = new int[(width + 1) * (width + 1)];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                float height = map.cell(x + map.minX(), z + map.minZ());
                boolean known = !Float.isNaN(height);
                int index = (x + 1) * (width + 1) + z + 1;
                sums[index] = (known ? height : 0) + sums[index - 1]
                    + sums[index - width - 1]
                    - sums[index - width - 2];
                counts[index] = (known ? 1 : 0) + counts[index - 1]
                    + counts[index - width - 1]
                    - counts[index - width - 2];
            }
        }
        float[] result = new float[width * width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (Float.isNaN(map.cell(x + map.minX(), z + map.minZ()))) {
                    result[x * width + z] = Float.NaN;
                    continue;
                }
                int left = Math.max(x - radius, 0) * (width + 1);
                int right = Math.min(x + radius + 1, width) * (width + 1);
                int top = Math.max(z - radius, 0);
                int bottom = Math.min(z + radius + 1, width);
                double sum = sums[right + bottom] - sums[left + bottom] - sums[right + top] + sums[left + top];
                int count = counts[right + bottom] - counts[left + bottom] - counts[right + top] + counts[left + top];
                result[x * width + z] = (float) (sum / count);
            }
        }
        return result;
    }

    /** Blends between cell centers. NaN if any of them isn't known. */
    private float sample(float[] values, double x, double z) {
        double column = x / HeightMap.CELL - 0.5 - map.minX();
        double row = z / HeightMap.CELL - 0.5 - map.minZ();
        int left = (int) Math.floor(column);
        int top = (int) Math.floor(row);
        int width = map.width();
        if (left < 0 || top < 0 || left >= width - 1 || top >= width - 1) {
            return Float.NaN;
        }
        double partX = column - left;
        double partZ = row - top;
        int index = left * width + top;
        return (float) ((values[index] * (1 - partZ) + values[index + 1] * partZ) * (1 - partX)
            + (values[index + width] * (1 - partZ) + values[index + width + 1] * partZ) * partX);
    }
}
