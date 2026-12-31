package com.xyrth.distantbirds.flight;

/** The highest point of the terrain, trees included, in each chunk-sized cell around some position. Never changes. */
public class HeightMap {

    /** Blocks per cell. */
    public static final int CELL = 16;

    /** Terrain this close to the viewer is ignored: one cell is too coarse to tell what is right next to them. */
    private static final double NEARBY = 48;

    private final int minX;
    private final int minZ;
    private final int width;
    private final float[] heights;

    /**
     * @param minX    cell with the lowest x
     * @param heights by x * width + z, or NaN where the terrain isn't known
     */
    public HeightMap(int minX, int minZ, int width, float[] heights) {
        this.minX = minX;
        this.minZ = minZ;
        this.width = width;
        this.heights = heights;
    }

    public int minX() {
        return minX;
    }

    public int minZ() {
        return minZ;
    }

    public int width() {
        return width;
    }

    /** NaN if unknown. */
    public float cell(int x, int z) {
        int column = x - minX;
        int row = z - minZ;
        if (column < 0 || row < 0 || column >= width || row >= width) {
            return Float.NaN;
        }
        return heights[column * width + row];
    }

    /** Height at a block position, or NaN if unknown. */
    public float at(double x, double z) {
        return cell((int) Math.floor(x / CELL), (int) Math.floor(z / CELL));
    }

    /** Whether no known terrain is between the eye and the target. */
    public boolean canSee(double eyeX, double eyeY, double eyeZ, double x, double y, double z) {
        double distance = Math.sqrt((x - eyeX) * (x - eyeX) + (z - eyeZ) * (z - eyeZ));
        for (double step = NEARBY; step < distance; step += CELL / 2.0) {
            double part = step / distance;
            if (at(eyeX + (x - eyeX) * part, eyeZ + (z - eyeZ) * part) > eyeY + (y - eyeY) * part) {
                return false;
            }
        }
        return true;
    }
}
