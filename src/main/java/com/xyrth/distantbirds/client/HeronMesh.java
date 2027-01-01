package com.xyrth.distantbirds.client;

/**
 * The smooth, textured heron used up close: broad wings, a folded neck and trailing legs. Its texture has the raptors'
 * layout, with the legs in a corner that those leave empty.
 */
public class HeronMesh extends RaptorMesh {

    private static final int LEG_PART = 3;
    private static final double LEG_ROOT = -2.3;
    private static final double LEG_X = 0.15;
    private static final int LEG_U = 25;
    private static final double LEG_V = 18.5;
    private static final int LEG_TEXELS = 14;

    /** One leg and its foot, as pairs of cross-sections like the body's. */
    private static final double[][] LEG = { { -4.5, 0.05, 0, 0.1 }, { LEG_ROOT, 0.06, -0.06, 0.06 },
        { -5.3, 0.11, 0, 0.06 }, { -4.5, 0.07, 0, 0.09 } };

    /** Cross-sections from the rump to the beak: z, half width, bottom, top. Parts join every second pair. */
    private static final double[][] BODY = { { -2.6, 0.28, -0.1, 0.28 }, { -1.6, 0.48, -0.34, 0.4 },
        { -1.6, 0.48, -0.34, 0.4 }, { 0.7, 0.52, -0.48, 0.42 }, { 0.7, 0.52, -0.48, 0.42 }, { 1.4, 0.3, -0.4, 0.34 },
        { 0.8, 0.2, -0.8, -0.1 }, { 1.95, 0.16, -0.74, -0.1 }, { 1.2, 0.18, -0.1, 0.44 }, { 1.8, 0.19, -0.04, 0.48 },
        { 1.8, 0.22, -0.02, 0.5 }, { 2.45, 0.16, 0.06, 0.4 }, { 2.45, 0.1, 0.1, 0.3 }, { 3.5, 0.03, 0.13, 0.2 } };
    private static final double[][] TAIL = { { -3.2, 0.55, 0, 0.1 }, { -2, 0.4, -0.05, 0.2 } };

    /** Ribs from the body outwards: distance from the middle, front edge, back edge, thickness. */
    private static final double[][] WING = { { 0.4, 1.3, -1.6, 0.3 }, { 1.6, 1.75, -1.8, 0.28 },
        { 2.9, 1.85, -1.75, 0.24 }, { 4.1, 1.65, -1.55, 0.2 }, { 5.1, 1.25, -1.25, 0.15 } };
    /** The feathers at the wingtip, as pairs of ribs. */
    private static final double[][] FEATHERS = { { 5.1, 1.25, 0.719, 0.14 }, { 6.05, 1, 0.625, 0.07 },
        { 5.1, 0.625, 0.094, 0.14 }, { 6.4, 0.255, -0.12, 0.07 }, { 5.1, 0, -0.531, 0.14 },
        { 6.28, -0.49, -0.865, 0.07 }, { 5.1, -0.625, -1.156, 0.14 }, { 5.85, -1.235, -1.61, 0.07 } };

    @Override
    void drawParts(BirdModel model, double phase, double flapping) {
        drawBody(BODY, TAIL);
        for (int i = 0; i < LEG.length; i += 2) {
            drawSection(LEG[i], LEG[i + 1], -LEG_X, LEG_PART);
            drawSection(LEG[i], LEG[i + 1], LEG_X, LEG_PART);
        }
        drawWings(model, WING, FEATHERS, phase, flapping);
    }

    @Override
    double textureU(int part, boolean underside, int corner) {
        return part == LEG_PART ? LEG_U + inset((LEG_ROOT - cornerZ[corner]) * TEXELS_PER_CUBE, LEG_TEXELS)
            : super.textureU(part, underside, corner);
    }

    @Override
    double textureV(int part, boolean level, boolean underside, int corner) {
        return part == LEG_PART ? LEG_V : super.textureV(part, level, underside, corner);
    }
}
