package com.xyrth.distantbirds.dh;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.xyrth.distantbirds.DistantBirds;
import com.xyrth.distantbirds.flight.Habitat;
import com.xyrth.distantbirds.flight.HeightMap;
import com.xyrth.distantbirds.flight.Route;
import com.xyrth.distantbirds.flight.RoutePlanner;

/** Plans routes on its own thread. Use one per world, from the client thread, and close it when the world unloads. */
class RouteFinder {

    /** A route that no flock is using yet. */
    static class Plan {

        final Habitat habitat;
        final Route route;
        /** Set of birds that could fly it, from {@link BirdBiomes}. */
        final int birds;

        Plan(Habitat habitat, Route route, int birds) {
            this.habitat = habitat;
            this.route = route;
            this.birds = birds;
        }
    }

    static class Result {

        final HeightMap map;
        final List<Plan> plans;
        /** What the search was for, with one entry for each route. */
        final List<Habitat> wanted;

        Result(HeightMap map, List<Plan> plans, List<Habitat> wanted) {
            this.map = map;
            this.plans = plans;
            this.wanted = wanted;
        }
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Distant Birds route finder");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    /** Only used on the route finder's thread. */
    private final TerrainScanner scanner;
    private Future<Result> pending;

    RouteFinder(BirdBiomes biomes) {
        scanner = new TerrainScanner(biomes);
    }

    boolean isBusy() {
        return pending != null;
    }

    /**
     * @param wanted   one entry for each new route
     * @param existing routes to keep away from
     */
    void start(IDhApiLevelWrapper level, double eyeX, double eyeY, double eyeZ, List<Habitat> wanted,
        List<Route> existing) {
        pending = executor.submit(() -> {
            long startTime = System.nanoTime();
            HeightMap map = scanner.scan(level, eyeX, eyeZ);
            long readTime = System.nanoTime();
            RoutePlanner planner = new RoutePlanner(map, eyeX, eyeY, eyeZ, new Random());
            List<Plan> plans = new ArrayList<>();
            List<Route> taken = new ArrayList<>(existing);
            for (Habitat habitat : wanted) {
                int birds = BirdBiomes.birdsOf(habitat);
                Route route = planner.plan(habitat, birds, taken);
                if (route != null) {
                    // The flock itself has to live at a summit. Geese were checked along the whole route.
                    int living = habitat == Habitat.PEAK ? birds & map.birdsAt(route.centerX, route.centerZ) : birds;
                    plans.add(new Plan(habitat, route, living));
                    taken.add(route);
                }
            }
            DistantBirds.LOG.info(
                "Found {} of {} routes near x={}, z={}. Read {} terrain sections in {} ms, and planned in {} ms.",
                plans.size(),
                wanted.size(),
                (int) eyeX,
                (int) eyeZ,
                scanner.lastReadCount(),
                (readTime - startTime) / 1000000,
                (System.nanoTime() - readTime) / 1000000);
            return new Result(map, plans, wanted);
        });
    }

    /** Returns null until the routes are ready, and then returns them once. */
    Result poll() throws ExecutionException, InterruptedException {
        if (pending == null || !pending.isDone()) {
            return null;
        }
        Future<Result> done = pending;
        pending = null;
        return done.get();
    }

    /** Ignores the search in progress, but keeps the terrain it has read. A new search can start straight away. */
    void forget() {
        pending = null;
    }

    /**
     * Stops the threads. Distant Horizons drops waiting reads when it leaves a world, so without the interrupts they
     * could wait forever.
     */
    void close() {
        executor.shutdownNow();
        scanner.close();
    }
}
