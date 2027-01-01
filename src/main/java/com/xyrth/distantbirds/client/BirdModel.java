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

    /** What kind of bird it is, which decides how it holds and moves its wings. */
    public enum Kind {
        GOOSE,
        /** Glides with its wings in a shallow V, and flaps only now and then. */
        RAPTOR,
        /** Glides on arched wings, and flaps in short bursts. */
        GULL,
        /** Always flies in a crowd. */
        STARLING,
        /** Flaps steadily, like a goose, but faster. */
        CROW,
        /** Glides on flat wings between bursts of flapping. */
        RAVEN,
        /** Flaps slowly, on broad wings that bend down towards the tips. */
        HERON
    }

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

    /**
     * How far raptors lean into their circle, in radians. They always circle the same way, with +X on the outside. Must
     * come before the birds, which use it.
     */
    private static final double RAPTOR_LEAN = Math.toRadians(16);
    /** The same for gulls, which also circle that way. */
    private static final double GULL_LEAN = Math.toRadians(12);

    public static final BirdModel GOOSE = goose();
    public static final BirdModel SNOW_GOOSE = snowGoose();
    public static final BirdModel GOLDEN_EAGLE = raptor(
        "golden_eagle",
        2.0F,
        0x4A3625,
        0xA87D3E,
        0x2A2623,
        new int[] { 0x59442F, 0x2A1F17 },
        new int[] { 0x5E452C, 0x49351F, 0x38291B },
        0x211914);
    public static final BirdModel BALD_EAGLE = raptor(
        "bald_eagle",
        2.0F,
        0x3A2B20,
        0xF1EFE8,
        0xE3A92F,
        new int[] { 0xF1EFE8, 0xE2DFD5 },
        new int[] { 0x46352A, 0x392A20, 0x2D2119 },
        0x1C1512);
    public static final BirdModel RED_TAILED_HAWK = raptor(
        "red_tailed_hawk",
        1.3F,
        0x6A4E37,
        0x5C412D,
        0x35302C,
        new int[] { 0xB35A30, 0x8D4323 },
        new int[] { 0x6F5239, 0x7D6147, 0x8D7358 },
        0x3A2C22);

    public static final BirdModel GULL = gull();
    public static final BirdModel STARLING = starling();
    public static final BirdModel CROW = crow();
    public static final BirdModel RAVEN = raven();
    public static final BirdModel HERON = heron();

    /** Back edge of the wings. Cubes behind it belong to the tail, which doesn't flap. */
    private static final int WING_BACK = -1;

    public static final BirdModel[] ALL = { GOOSE, SNOW_GOOSE, GOLDEN_EAGLE, BALD_EAGLE, RED_TAILED_HAWK, GULL,
        STARLING, CROW, RAVEN, HERON };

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

    /** Name of the texture, and of the bird in commands. */
    public final String name;
    public final Kind kind;
    /** Lean in radians, raising the +X side. */
    final double lean;

    private BirdModel(String name, int wingLength, float wingspan, Kind kind) {
        this.name = name;
        this.kind = kind;
        this.lean = kind == Kind.RAPTOR ? RAPTOR_LEAN : kind == Kind.GULL ? GULL_LEAN : 0;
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
     * @param pose    wing pose, from 0 to poses - 1, or poses for gliding
     * @param heading compass step, from 0 to headings - 1, where 0 faces +Z and a quarter turn faces +X
     */
    public List<Cube> pose(int pose, int poses, int heading, int headings) {
        double flapping = pose < poses ? 1 : 0;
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
                    double wing = birdZ < WING_BACK ? 0 : wingHeight(Math.abs(birdX), phase, flapping);
                    float height = Math.round((wing + birdX * Math.tan(lean)) * 2) / 2F;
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

    /**
     * Height of the wing in cubes. The tip swings farther than the root and lags behind it.
     *
     * @param flapping strength of the wingbeat, from 0 for gliding to 1
     */
    double wingHeight(double distanceFromBody, double phase, double flapping) {
        if (kind == Kind.GULL) {
            // Up to the wrist, and then slightly down.
            double glide = 0.3 * Math.min(distanceFromBody, 2.8) - 0.12 * Math.max(distanceFromBody - 2.8, 0);
            return glide + flapping * distanceFromBody * 0.45 * Math.sin(phase - distanceFromBody * 0.25);
        }
        if (kind == Kind.RAPTOR) {
            double glide = 0.08 * distanceFromBody + 0.018 * distanceFromBody * distanceFromBody;
            return glide + flapping * distanceFromBody * 0.5 * Math.sin(phase - distanceFromBody * 0.2);
        }
        if (kind == Kind.CROW) {
            return 0.05 * distanceFromBody
                + flapping * distanceFromBody * 0.5 * Math.sin(phase - distanceFromBody * 0.2);
        }
        if (kind == Kind.RAVEN) {
            return 0.03 * distanceFromBody
                + flapping * distanceFromBody * 0.46 * Math.sin(phase - distanceFromBody * 0.22);
        }
        if (kind == Kind.HERON) {
            double glide = 0.24 * Math.min(distanceFromBody, 2.8) - 0.17 * Math.max(distanceFromBody - 2.8, 0);
            return glide + flapping * distanceFromBody * 0.46 * Math.sin(phase - distanceFromBody * 0.27);
        }
        return flapping * distanceFromBody * 0.62 * Math.sin(phase - distanceFromBody * 0.22);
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
        return new BirdModel("goose", 5, 1.7F, Kind.GOOSE)
            .body(-3, 0xE8E4DA, 0x6B5C4A, 0x6B5C4A, 0x7A6A56, 0x7A6A56, 0x8D7D68, 0x24211F, 0x24211F, 0x24211F)
            .wing(1, 2, 1, 0x6B5C4A, 0x5B4D3E, 0x4B4036)
            .wing(3, 4, 1, 0x5B4D3E, 0x4B4036)
            .wing(5, 5, 0, 0x2C2622);
    }

    private static BirdModel snowGoose() {
        return new BirdModel("snow_goose", 5, 1.7F, Kind.GOOSE)
            .body(-3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xF4F5F3, 0xD98A5A)
            .wing(1, 3, 1, 0xF4F5F3, 0xE6E9EA, 0xDFE3E5)
            .wing(4, 4, 1, 0xE6E9EA, 0x2B2B2D)
            .wing(5, 5, 0, 0x1D1D1F);
    }

    private static BirdModel gull() {
        int white = 0xF3F4F2;
        int grey = 0xA9B3BC;
        int black = 0x1E1F22;
        return new BirdModel("gull", 6, 1.4F, Kind.GULL).body(-3, white, white, grey, grey, white, white, 0xE8B53A)
            .wing(1, 1, 0, grey, white)
            .wing(2, 4, 1, grey, white)
            .wing(5, 5, 0, grey, black)
            .wing(6, 6, -1, black);
    }

    private static BirdModel starling() {
        int dark = 0x25222A;
        return new BirdModel("starling", 3, 0.4F, Kind.STARLING).body(-2, dark, dark, dark, dark)
            .wing(1, 2, 0, dark)
            .wing(3, 3, -1, dark);
    }

    private static BirdModel crow() {
        int black = 0x1E1F26;
        int sheen = 0x2B2D3A;
        return new BirdModel("crow", 6, 0.95F, Kind.CROW).body(-3, black, black, black, black, black, black, 0x2A2A2D)
            .wing(1, 1, -3, black)
            .wing(1, 4, 1, sheen, black, black)
            .wing(5, 5, 1, black, black, black)
            .wing(6, 6, 0, black);
    }

    private static BirdModel raven() {
        int black = 0x17181F;
        int sheen = 0x262B3C;
        return new BirdModel("raven", 6, 1.3F, Kind.RAVEN)
            .body(-4, black, black, black, black, black, black, black, 0x2A2A2D)
            // With the cube behind it, a wedge-shaped tail.
            .wing(1, 1, -3, black)
            .wing(1, 2, 1, sheen, black, black)
            .wing(3, 4, 1, sheen, black)
            .wing(5, 5, 1, black, black, black)
            // Two separate "fingers" at the tip.
            .wing(6, 6, 1, black)
            .wing(6, 6, -1, black);
    }

    private static BirdModel heron() {
        int grey = 0x8592A0;
        int dark = 0x2C323A;
        int legs = 0x8A7748;
        int beak = 0xD9A03C;
        return new BirdModel("heron", 6, 1.85F, Kind.HERON)
            .body(-5, legs, legs, 0x76828E, grey, grey, grey, grey, 0xEEF0EF, beak, beak)
            .wing(1, 1, 1, grey, dark, dark)
            .wing(2, 3, 2, grey, grey, dark, dark)
            .wing(4, 5, 1, grey, dark, dark)
            .wing(6, 6, 0, dark, dark);
    }

    /** All raptors share one shape. The colors of the tail and wings run from front to back. */
    private static BirdModel raptor(String name, float wingspan, int body, int head, int beak, int[] tail, int[] wing,
        int tip) {
        return new BirdModel(name, 6, wingspan, Kind.RAPTOR)
            .body(-4, tail[1], tail[0], body, body, body, body, head, beak)
            .wing(1, 1, -3, tail)
            .wing(1, 4, 1, wing)
            .wing(5, 5, 1, wing[0], wing[1], tip)
            // Two separate "fingers" at the tip.
            .wing(6, 6, 1, tip)
            .wing(6, 6, -1, tip);
    }
}
