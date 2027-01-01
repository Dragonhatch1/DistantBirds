package com.xyrth.distantbirds.client;

/**
 * The smooth, textured gull used up close: long, narrow wings that bend back at the wrist, and a short tail. Its
 * texture
 * has the same layout as the raptors'.
 */
public class GullMesh extends RaptorMesh {

    /** Cross-sections from the rump to the beak: z, half width, bottom, top. Parts join every second pair. */
    private static final double[][] BODY = { { -2.3, 0.3, -0.12, 0.25 }, { -1, 0.48, -0.42, 0.42 }, // rump
        { -1, 0.48, -0.42, 0.42 }, { 0.9, 0.5, -0.48, 0.42 }, // back
        { 0.9, 0.5, -0.48, 0.42 }, { 1.6, 0.34, -0.28, 0.4 }, // chest
        { 1.6, 0.36, -0.28, 0.44 }, { 2.6, 0.3, -0.18, 0.4 }, // head
        { 2.6, 0.13, -0.08, 0.16 }, { 3.4, 0.08, -0.12, 0.06 } }; // beak
    private static final double[][] TAIL = { { -3.6, 0.85, 0, 0.1 }, { -2, 0.35, -0.05, 0.18 } };

    /** Ribs from the body outwards: distance from the middle, front edge, back edge, thickness. */
    private static final double[][] WING = { { 0.5, 1, -0.9, 0.28 }, { 1.5, 1.3, -0.7, 0.26 }, { 2.8, 1.6, -0.3, 0.22 },
        { 4, 1.3, -0.3, 0.17 }, { 5.2, 0.5, -0.7, 0.12 }, { 6.4, -0.7, -1.1, 0.06 } };

    @Override
    void drawParts(BirdModel model, double phase, double flapping) {
        drawBody(BODY, TAIL);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < WING.length - 1; i++) {
                drawWing(model, side, WING[i], WING[i + 1], phase, flapping);
            }
        }
    }
}
