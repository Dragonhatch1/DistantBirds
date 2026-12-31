package com.xyrth.distantbirds.client;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.ResourceLocation;

import com.xyrth.distantbirds.DistantBirds;

/**
 * A bird made of unit cubes, facing +Z. Distant Horizons can't rotate boxes, so {@link #pose} resamples the bird onto
 * the world grid for each heading.
 */
public class BirdModel {

    /** One colored cube. Positions are in cubes, relative to the middle of the bird. */
    public static class Cube {

        public final int x;
        public final float y;
        public final int z;
        public final Color color;

        Cube(int x, float y, int z, Color color) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.color = color;
        }
    }

    public static final BirdModel GOOSE = goose();
    public static final BirdModel SNOW_GOOSE = snowGoose();

    /** Cubes in one wing, from the body to the tip. */
    private final int wingLength;
    /** Farthest a cube can be from the middle in any heading. */
    private final int reach;
    /** Colors by [x + reach][z + reach], null where there is no cube. */
    private final Color[][] cells;

    /** Real wingspan in blocks. */
    public final float wingspan;
    /** Texture for the close-up version, {@link BirdMesh}. */
    public final ResourceLocation texture;

    private BirdModel(String name, int wingLength, float wingspan) {
        this.texture = new ResourceLocation(DistantBirds.MODID, "textures/birds/" + name + ".png");
        this.wingLength = wingLength;
        this.wingspan = wingspan;
        this.reach = wingLength + 3;
        this.cells = new Color[reach * 2 + 1][reach * 2 + 1];
    }

    /** Width of the bird in cubes, for turning a wingspan into a cube size. */
    public int widthInCubes() {
        return wingLength * 2 + 1;
    }

    /**
     * @param pose    wing pose, from 0 to poses - 1
     * @param heading compass step, from 0 to headings - 1, where 0 faces +Z and a quarter turn faces +X
     */
    public List<Cube> pose(int pose, int poses, int heading, int headings) {
        double phase = (pose + 0.5) / poses * Math.PI * 2;
        double yaw = (double) heading / headings * Math.PI * 2;
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);

        // Look up the bird from each world cell, instead of rotating the bird's cubes, so that no holes appear.
        List<Cube> cubes = new ArrayList<>();
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                int birdX = (int) Math.round(x * cos - z * sin);
                int birdZ = (int) Math.round(x * sin + z * cos);
                Color color = cell(birdX, birdZ);
                if (color != null) {
                    // Half-cube steps keep the bird looking blocky.
                    float height = Math.round(wingHeight(Math.abs(birdX), phase) * 2) / 2F;
                    cubes.add(new Cube(x, height, z, color));
                }
            }
        }
        return cubes;
    }

    private Color cell(int x, int z) {
        if (Math.abs(x) > reach || Math.abs(z) > reach) {
            return null;
        }
        return cells[x + reach][z + reach];
    }

    /** Height of the wing in cubes. The tip swings farther than the root and lags behind it. */
    static double wingHeight(double distanceFromBody, double phase) {
        return distanceFromBody * 0.62 * Math.sin(phase - distanceFromBody * 0.22);
    }

    /** Colors run from the tail towards the head. */
    private BirdModel body(int tailZ, int... colors) {
        for (int i = 0; i < colors.length; i++) {
            cells[reach][tailZ + i + reach] = new Color(colors[i]);
        }
        return this;
    }

    /** Sets both wings from one step out to another. Colors run from the front edge towards the back. */
    private BirdModel wing(int from, int to, int frontZ, int... colors) {
        for (int x = from; x <= to; x++) {
            for (int i = 0; i < colors.length; i++) {
                Color color = new Color(colors[i]);
                cells[reach + x][frontZ - i + reach] = color;
                cells[reach - x][frontZ - i + reach] = color;
            }
        }
        return this;
    }

    private static BirdModel goose() {
        return new BirdModel("goose", 5, 1.7F)
            .body(-3, 0xE8E4DA, 0x6B5C4A, 0x6B5C4A, 0x7A6A56, 0x7A6A56, 0x8D7D68, 0x24211F, 0x24211F, 0x24211F)
            .wing(1, 2, 1, 0x6B5C4A, 0x5B4D3E, 0x4B4036)
            .wing(3, 4, 1, 0x5B4D3E, 0x4B4036)
            .wing(5, 5, 0, 0x2C2622);
    }

    private static BirdModel snowGoose() {
        return new BirdModel("snow_goose", 5, 1.7F)
            .body(-3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xD98A5A)
            .wing(1, 3, 1, 0xF4F5F3, 0xE6E9EA, 0xDFE3E5)
            .wing(4, 4, 1, 0xE6E9EA, 0x2B2B2D)
            .wing(5, 5, 0, 0x1D1D1F);
    }
}
