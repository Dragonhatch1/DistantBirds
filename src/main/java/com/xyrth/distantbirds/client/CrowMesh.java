package com.xyrth.distantbirds.client;

/**
 * The smooth, textured crow used up close: broad, blunt wings and a fan-shaped tail. Its texture has the raptors'
 * layout.
 */
public class CrowMesh extends RaptorMesh {

    /** Cross-sections from the rump to the beak: z, half width, bottom, top. Parts join every second pair. */
    private static final double[][] BODY = { { -2.4, 0.34, -0.2, 0.3 }, { -1, 0.53, -0.45, 0.44 },
        { -1, 0.53, -0.45, 0.44 }, { 0.9, 0.54, -0.48, 0.44 }, { 0.9, 0.54, -0.48, 0.44 }, { 1.6, 0.38, -0.3, 0.42 },
        { 1.6, 0.37, -0.26, 0.46 }, { 2.5, 0.3, -0.14, 0.4 }, { 2.5, 0.14, -0.08, 0.22 }, { 3.3, 0.06, -0.12, 0.03 } };
    private static final double[][] TAIL = { { -3.8, 0.95, 0, 0.11 }, { -2, 0.42, -0.05, 0.2 } };

    /** Ribs from the body outwards: distance from the middle, front edge, back edge, thickness. */
    private static final double[][] WING = { { 0.5, 1.2, -1.3, 0.3 }, { 1.5, 1.45, -1.55, 0.28 },
        { 2.6, 1.6, -1.5, 0.24 }, { 3.8, 1.45, -1.3, 0.2 }, { 4.8, 1.15, -1.15, 0.15 } };
    /** The feathers at the wingtip, as pairs of ribs. */
    private static final double[][] FEATHERS = { { 4.8, 1.15, 0.661, 0.14 }, { 5.85, 0.9, 0.555, 0.07 },
        { 4.8, 0.575, 0.086, 0.14 }, { 6.2, 0.205, -0.14, 0.07 }, { 4.8, 0, -0.489, 0.14 },
        { 6.08, -0.49, -0.835, 0.07 }, { 4.8, -0.575, -1.064, 0.14 }, { 5.65, -1.185, -1.53, 0.07 } };

    @Override
    void drawParts(BirdModel model, double phase, double flapping) {
        drawBody(BODY, TAIL);
        drawWings(model, WING, FEATHERS, phase, flapping);
    }
}
