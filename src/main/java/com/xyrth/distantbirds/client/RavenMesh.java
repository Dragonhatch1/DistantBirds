package com.xyrth.distantbirds.client;

/**
 * The smooth, textured raven used up close: longer wings than a crow's, a heavy beak and a wedge-shaped tail. Its
 * texture has the raptors' layout.
 */
public class RavenMesh extends RaptorMesh {

    /** Cross-sections from the rump to the beak: z, half width, bottom, top. Parts join every second pair. */
    private static final double[][] BODY = { { -2.4, 0.32, -0.18, 0.28 }, { -1, 0.5, -0.44, 0.42 },
        { -1, 0.5, -0.44, 0.42 }, { 0.9, 0.52, -0.48, 0.42 }, { 0.9, 0.52, -0.48, 0.42 }, { 1.5, 0.4, -0.5, 0.42 },
        { 1.5, 0.4, -0.52, 0.48 }, { 2.4, 0.33, -0.3, 0.44 }, { 2.4, 0.19, -0.16, 0.3 }, { 3, 0.16, -0.16, 0.24 },
        { 3, 0.16, -0.16, 0.24 }, { 3.5, 0.07, -0.24, -0.02 } };
    private static final double[][] TAIL = { { -4.4, 0.3, 0, 0.08 }, { -3.6, 1, 0, 0.11 }, { -3.6, 1, 0, 0.11 },
        { -2, 0.4, -0.05, 0.2 } };

    /** Ribs from the body outwards: distance from the middle, front edge, back edge, thickness. */
    private static final double[][] WING = { { 0.5, 1.1, -1.1, 0.3 }, { 1.6, 1.35, -1.35, 0.28 },
        { 2.8, 1.75, -1.15, 0.24 }, { 3.9, 1.55, -0.95, 0.2 }, { 4.6, 1.25, -0.95, 0.15 } };
    /** The feathers at the wingtip, as pairs of ribs. */
    private static final double[][] FEATHERS = { { 4.6, 1.25, 0.782, 0.14 }, { 6.15, 1, 0.67, 0.07 },
        { 4.6, 0.7, 0.232, 0.14 }, { 6.5, 0.33, -0, 0.07 }, { 4.6, 0.15, -0.318, 0.14 }, { 6.38, -0.34, -0.67, 0.07 },
        { 4.6, -0.4, -0.868, 0.14 }, { 5.95, -1.01, -1.34, 0.07 } };

    @Override
    void drawParts(BirdModel model, double phase, double flapping) {
        drawBody(BODY, TAIL);
        drawWings(model, WING, FEATHERS, phase, flapping);
    }
}
