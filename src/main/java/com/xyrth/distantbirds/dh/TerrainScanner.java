package com.xyrth.distantbirds.dh;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BooleanSupplier;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataCache;
import com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataRepo;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.xyrth.distantbirds.flight.HeightMap;

/**
 * Reads terrain heights that Distant Horizons has already saved, and remembers them. It never generates terrain. Every
 * read waits for the disk, so only use this on a background thread.
 */
class TerrainScanner {

    /** Distant Horizons stores terrain in squares of this many blocks, and reads a whole one at a time. */
    private static final int SECTION = 64;
    private static final int CELLS = SECTION / HeightMap.CELL;
    /** Enough for the farthest routes, and to compare them with the land around them. */
    private static final int RADIUS = 640;
    /** Blocks between the columns that are checked. */
    private static final int SAMPLE_SPACING = 8;

    /** How long to wait before checking whether Distant Horizons has filled in an incomplete section. */
    private static final long RETRY_NANOS = 30_000_000_000L;

    private static class Section {

        /** NaN where Distant Horizons has nothing yet. */
        final float[] heights;
        final boolean complete;
        final long readAt = System.nanoTime();

        Section(float[] heights) {
            this.heights = heights;
            this.complete = isComplete(heights);
        }
    }

    private final Map<Long, Section> sections = new HashMap<>();

    /** Returns null if cancelled. */
    HeightMap scan(IDhApiLevelWrapper level, double blockX, double blockZ, BooleanSupplier cancelled) {
        int minX = Math.floorDiv((int) Math.floor(blockX) - RADIUS, SECTION);
        int minZ = Math.floorDiv((int) Math.floor(blockZ) - RADIUS, SECTION);
        int size = RADIUS * 2 / SECTION + 1;
        forgetFarSections(minX, minZ, size);

        int width = size * CELLS;
        float[] heights = new float[width * width];
        IDhApiTerrainDataCache cache = DhApi.Delayed.terrainRepo.createSoftCache();
        try {
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    if (cancelled.getAsBoolean()) {
                        return null;
                    }
                    float[] section = section(level, minX + x, minZ + z, cache);
                    for (int i = 0; i < CELLS; i++) {
                        System.arraycopy(section, i * CELLS, heights, (x * CELLS + i) * width + z * CELLS, CELLS);
                    }
                }
            }
        } finally {
            cache.close();
        }
        return new HeightMap(minX * CELLS, minZ * CELLS, width, heights);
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

    private float[] section(IDhApiLevelWrapper level, int sectionX, int sectionZ, IDhApiTerrainDataCache cache) {
        long key = (long) sectionX << 32 | sectionZ & 0xFFFFFFFFL;
        Section section = sections.get(key);
        if (section == null || !section.complete && System.nanoTime() - section.readAt > RETRY_NANOS) {
            section = new Section(read(level, sectionX * SECTION, sectionZ * SECTION, cache));
            sections.put(key, section);
            // A section takes a lot of memory, and nothing else needs this one.
            cache.clear();
        }
        return section.heights;
    }

    private static boolean isComplete(float[] section) {
        for (float height : section) {
            if (Float.isNaN(height)) {
                return false;
            }
        }
        return true;
    }

    private static float[] read(IDhApiLevelWrapper level, int blockX, int blockZ, IDhApiTerrainDataCache cache) {
        IDhApiTerrainDataRepo repo = DhApi.Delayed.terrainRepo;
        float[] result = new float[CELLS * CELLS];
        for (int x = SAMPLE_SPACING / 2; x < SECTION; x += SAMPLE_SPACING) {
            for (int z = SAMPLE_SPACING / 2; z < SECTION; z += SAMPLE_SPACING) {
                DhApiResult<DhApiTerrainDataPoint[]> column = repo
                    .getColumnDataAtBlockPos(level, blockX + x, blockZ + z, cache);
                if (!column.success) {
                    // The rest of the section would fail in the same way.
                    Arrays.fill(result, Float.NaN);
                    return result;
                }
                int cell = x / HeightMap.CELL * CELLS + z / HeightMap.CELL;
                // One unknown column makes the whole cell unknown, because Math.max keeps NaN.
                result[cell] = Math.max(result[cell], surface(column.payload));
            }
        }
        return result;
    }

    /** Columns run from top to bottom. */
    private static float surface(DhApiTerrainDataPoint[] column) {
        for (DhApiTerrainDataPoint point : column) {
            if (point != null && point.blockStateWrapper != null && !point.blockStateWrapper.isAir()) {
                return point.topYBlockPos;
            }
        }
        return Float.NaN;
    }
}
