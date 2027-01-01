package com.xyrth.distantbirds.dh;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataCache;
import com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataRepo;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.xyrth.distantbirds.flight.HeightMap;

/**
 * Reads terrain heights and biomes that Distant Horizons has already saved, and remembers them. It never generates
 * terrain. Every read waits for Distant Horizons' busy worker threads, so only use this on a background thread, and
 * always the same
 * one.
 */
class TerrainScanner {

    /** Distant Horizons stores terrain in squares of this many blocks, and reads a whole one at a time. */
    private static final int SECTION = 64;
    private static final int CELLS = SECTION / HeightMap.CELL;
    /** Enough for the farthest routes, and to compare them with the land around them. */
    private static final int RADIUS = 640;
    /** Blocks between the columns that are checked. */
    private static final int SAMPLE_SPACING = 8;

    /**
     * Sections to ask for at once. Much of a read is waiting in line, so asking for one at a time is slow. More than
     * this could hold up the terrain that Distant Horizons is loading for itself.
     */
    private static final int READERS = 4;

    /**
     * How long to wait before checking whether Distant Horizons has filled in an incomplete section. It doubles each
     * time, up to the longest.
     */
    private static final long FIRST_RETRY_NANOS = 30_000_000_000L;
    private static final long LONGEST_RETRY_NANOS = 120_000_000_000L;

    /** What one read finds, by x * CELLS + z. */
    private static class Terrain {

        /** NaN where Distant Horizons has nothing yet. */
        final float[] heights = new float[CELLS * CELLS];
        /** Sets of birds that live there. */
        final int[] birds = new int[CELLS * CELLS];
    }

    private static class Section {

        final Terrain terrain;
        final boolean complete;
        final long readAt = System.nanoTime();
        final long retryNanos;

        /** @param previous the last time this section was read, or null */
        Section(Terrain terrain, Section previous) {
            this.terrain = terrain;
            this.complete = isComplete(terrain.heights);
            this.retryNanos = previous == null ? FIRST_RETRY_NANOS
                : Math.min(previous.retryNanos * 2, LONGEST_RETRY_NANOS);
        }

        boolean isOutdated() {
            return !complete && System.nanoTime() - readAt > retryNanos;
        }
    }

    private final ExecutorService readers = Executors.newFixedThreadPool(READERS, task -> {
        Thread thread = new Thread(task, "Distant Birds terrain reader");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private final BirdBiomes biomes;
    private final Map<Long, Section> sections = new HashMap<>();
    private int lastReadCount;

    TerrainScanner(BirdBiomes biomes) {
        this.biomes = biomes;
    }

    HeightMap scan(IDhApiLevelWrapper level, double blockX, double blockZ)
        throws ExecutionException, InterruptedException {
        int minX = Math.floorDiv((int) Math.floor(blockX) - RADIUS, SECTION);
        int minZ = Math.floorDiv((int) Math.floor(blockZ) - RADIUS, SECTION);
        int size = RADIUS * 2 / SECTION + 1;
        forgetFarSections(minX, minZ, size);
        readMissing(level, minX, minZ, size);

        int width = size * CELLS;
        float[] heights = new float[width * width];
        int[] birds = new int[width * width];
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                Terrain terrain = sections.get(key(minX + x, minZ + z)).terrain;
                for (int i = 0; i < CELLS; i++) {
                    int to = (x * CELLS + i) * width + z * CELLS;
                    System.arraycopy(terrain.heights, i * CELLS, heights, to, CELLS);
                    System.arraycopy(terrain.birds, i * CELLS, birds, to, CELLS);
                }
            }
        }
        return new HeightMap(minX * CELLS, minZ * CELLS, width, heights, birds);
    }

    /** How many sections the last scan had to read, rather than remember. */
    int lastReadCount() {
        return lastReadCount;
    }

    /** Stops the readers. To stop a scan in progress, interrupt its thread as well. */
    void close() {
        readers.shutdownNow();
    }

    private void forgetFarSections(int minX, int minZ, int size) {
        Iterator<Long> keys = sections.keySet()
            .iterator();
        while (keys.hasNext()) {
            long key = keys.next();
            int x = (int) (key >> 32);
            int z = (int) key;
            if (x < minX - size || z < minZ - size || x > minX + size * 2 || z > minZ + size * 2) {
                keys.remove();
            }
        }
    }

    /** Reads every section in the square that isn't known yet, several at once, and waits for them. */
    private void readMissing(IDhApiLevelWrapper level, int minX, int minZ, int size)
        throws ExecutionException, InterruptedException {
        Map<Long, Future<Terrain>> reads = new LinkedHashMap<>();
        for (int x = minX; x < minX + size; x++) {
            for (int z = minZ; z < minZ + size; z++) {
                Section section = sections.get(key(x, z));
                if (section == null || section.isOutdated()) {
                    int blockX = x * SECTION;
                    int blockZ = z * SECTION;
                    reads.put(key(x, z), readers.submit(() -> read(level, blockX, blockZ)));
                }
            }
        }
        lastReadCount = reads.size();
        for (Map.Entry<Long, Future<Terrain>> read : reads.entrySet()) {
            Terrain terrain = read.getValue()
                .get();
            sections.put(read.getKey(), new Section(terrain, sections.get(read.getKey())));
        }
    }

    private static long key(int sectionX, int sectionZ) {
        return (long) sectionX << 32 | sectionZ & 0xFFFFFFFFL;
    }

    private static boolean isComplete(float[] section) {
        for (float height : section) {
            if (Float.isNaN(height)) {
                return false;
            }
        }
        return true;
    }

    /** Runs on the readers' threads. */
    private Terrain read(IDhApiLevelWrapper level, int blockX, int blockZ) {
        // A section takes a lot of memory and nothing else needs this one, so the cache only lasts for one read.
        try (IDhApiTerrainDataCache cache = DhApi.Delayed.terrainRepo.createSoftCache()) {
            return read(level, blockX, blockZ, cache);
        }
    }

    private Terrain read(IDhApiLevelWrapper level, int blockX, int blockZ, IDhApiTerrainDataCache cache) {
        IDhApiTerrainDataRepo repo = DhApi.Delayed.terrainRepo;
        Terrain result = new Terrain();
        for (int x = SAMPLE_SPACING / 2; x < SECTION; x += SAMPLE_SPACING) {
            for (int z = SAMPLE_SPACING / 2; z < SECTION; z += SAMPLE_SPACING) {
                DhApiResult<DhApiTerrainDataPoint[]> column = repo
                    .getColumnDataAtBlockPos(level, blockX + x, blockZ + z, cache);
                if (!column.success) {
                    // The rest of the section would fail in the same way.
                    Arrays.fill(result.heights, Float.NaN);
                    return result;
                }
                int cell = x / HeightMap.CELL * CELLS + z / HeightMap.CELL;
                // One unknown column makes the whole cell unknown, because Math.max keeps NaN.
                DhApiTerrainDataPoint surface = surface(column.payload);
                result.heights[cell] = Math
                    .max(result.heights[cell], surface == null ? Float.NaN : surface.topYBlockPos);
                if (surface != null) {
                    result.birds[cell] = biomes
                        .birdsIn(surface.biomeWrapper == null ? null : surface.biomeWrapper.getWrappedMcObject());
                }
            }
        }
        return result;
    }

    /** The highest thing that isn't air, or null if there is nothing. Columns run from top to bottom. */
    private static DhApiTerrainDataPoint surface(DhApiTerrainDataPoint[] column) {
        for (DhApiTerrainDataPoint point : column) {
            if (point != null && point.blockStateWrapper != null && !point.blockStateWrapper.isAir()) {
                return point;
            }
        }
        return null;
    }
}
