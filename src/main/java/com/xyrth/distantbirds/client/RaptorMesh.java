package com.xyrth.distantbirds.client;

/** The smooth, textured raptor used up close: broad wings with separate feathers at the tips, and a fan-shaped tail. */
public class RaptorMesh extends BirdMesh {

    private static final int TAIL_PART = 2;

    private static final double BEAK_TIP = 3.5;
    private static final int BODY_TEXELS = 24;
    private static final double BODY_HALF_WIDTH = 0.62;
    private static final int BODY_WIDTH_TEXELS = 5;
    private static final int BODY_TOP_V = 16;
    private static final int BODY_SIDE_V = 21;
    private static final int BODY_BOTTOM_V = 26;
    private static final double TAIL_ROOT = -2;
    private static final double TAIL_HALF_WIDTH = 1.5;
    private static final int TAIL_WIDTH_TEXELS = 12;
    private static final int TAIL_TEXELS = 11;
    private static final int TAIL_TOP_U = 48;
    private static final int TAIL_BOTTOM_U = 40;
    private static final int TAIL_BOTTOM_V = 16;
    private static final double WING_ROOT = 0.5;
    private static final double WING_FRONT = 1.9;
    private static final int WING_TEXELS = 24;
    private static final int WING_CHORD_TEXELS = 15;

    /** Cross-sections from the rump to the beak: z, half width, bottom, top. Parts join every second pair. */
    private static final double[][] BODY = { { -2.4, 0.35, -0.2, 0.3 }, { -1, 0.6, -0.5, 0.5 }, // rump
        { -1, 0.6, -0.5, 0.5 }, { 1, 0.62, -0.55, 0.5 }, // back
        { 1, 0.62, -0.55, 0.5 }, { 1.8, 0.42, -0.35, 0.48 }, // chest
        { 1.8, 0.42, -0.32, 0.5 }, { 2.8, 0.36, -0.22, 0.46 }, // head
        { 2.8, 0.17, -0.12, 0.26 }, { 3.4, 0.09, -0.3, 0.06 } }; // hooked beak
    private static final double[][] TAIL = { { -4.6, 1.45, 0, 0.12 }, { TAIL_ROOT, 0.45, -0.05, 0.2 } };

    /** Ribs from the body outwards: distance from the middle, front edge, back edge, thickness. */
    private static final double[][] WING = { { WING_ROOT, 1.4, -1.3, 0.32 }, { 1.5, 1.6, -1.6, 0.3 },
        { 2.5, 1.8, -1.6, 0.26 }, { 3.5, 1.8, -1.5, 0.22 }, { 4.6, 1.6, -1.3, 0.17 } };
    /** The feathers at the wingtip, as pairs of ribs. */
    private static final double[][] FEATHERS = { { 4.6, 1.6, 1, 0.15 }, { 6.1, 1.25, 0.95, 0.08 },
        { 4.6, 0.9, 0.3, 0.15 }, { 6.5, 0.6, 0.25, 0.08 }, { 4.6, 0.2, -0.4, 0.15 }, { 6.4, -0.25, -0.6, 0.08 },
        { 4.6, -0.5, -1.3, 0.15 }, { 5.8, -1.2, -1.6, 0.08 } };

    @Override
    void drawParts(BirdModel model, double phase, double flapping) {
        drawBody(BODY, TAIL);
        drawWings(model, WING, FEATHERS, phase, flapping);
    }

    /**
     * @param ribs     ribs of the wing, from the body outwards
     * @param feathers pairs of ribs, one for each feather at the wingtip
     */
    void drawWings(BirdModel model, double[][] ribs, double[][] feathers, double phase, double flapping) {
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < ribs.length - 1; i++) {
                drawWing(model, side, ribs[i], ribs[i + 1], phase, flapping);
            }
            for (int i = 0; i < feathers.length; i += 2) {
                drawWing(model, side, feathers[i], feathers[i + 1], phase, flapping);
            }
        }
    }

    /**
     * @param sections pairs of cross-sections
     * @param tail     the same, for the tail
     */
    void drawBody(double[][] sections, double[][] tail) {
        for (int i = 0; i < sections.length; i += 2) {
            drawSection(sections[i], sections[i + 1], 0, BODY_PART);
        }
        for (int i = 0; i < tail.length; i += 2) {
            drawSection(tail[i], tail[i + 1], 0, TAIL_PART);
        }
    }

    /** @param middleX distance from the middle of the bird to the middle of this part */
    void drawSection(double[] back, double[] front, double middleX, int part) {
        for (int corner = 0; corner < 8; corner++) {
            double[] section = (corner & 4) == 0 ? back : front;
            cornerX[corner] = middleX + ((corner & 1) == 0 ? -section[1] : section[1]);
            cornerY[corner] = (corner & 2) == 0 ? section[2] : section[3];
            cornerZ[corner] = section[0];
        }
        drawBlock(part);
    }

    void drawWing(BirdModel model, int side, double[] inner, double[] outer, double phase, double flapping) {
        for (int corner = 0; corner < 8; corner++) {
            setWingCorner(model, corner, side, (corner & 1) == 0 ? inner : outer, phase, flapping);
        }
        drawBlock(WING_PART);
    }

    @Override
    double textureU(int part, boolean underside, int corner) {
        if (part == WING_PART) {
            return inset((cornerReach[corner] - WING_ROOT) * TEXELS_PER_CUBE, WING_TEXELS)
                + (underside ? WING_TEXELS : 0);
        }
        if (part == TAIL_PART) {
            return inset((TAIL_HALF_WIDTH - cornerX[corner]) * TEXELS_PER_CUBE, TAIL_WIDTH_TEXELS)
                + (underside ? TAIL_BOTTOM_U : TAIL_TOP_U);
        }
        return inset((BEAK_TIP - cornerZ[corner]) * TEXELS_PER_CUBE, BODY_TEXELS);
    }

    @Override
    double textureV(int part, boolean level, boolean underside, int corner) {
        if (part == WING_PART) {
            return inset((WING_FRONT - cornerZ[corner]) * TEXELS_PER_CUBE, WING_CHORD_TEXELS);
        }
        if (part == TAIL_PART) {
            return inset((TAIL_ROOT - cornerZ[corner]) * TEXELS_PER_CUBE, TAIL_TEXELS)
                + (underside ? TAIL_BOTTOM_V : 0);
        }
        double across = level ? cornerX[corner] : cornerY[corner];
        return inset((BODY_HALF_WIDTH - across) * TEXELS_PER_CUBE, BODY_WIDTH_TEXELS)
            + (!level ? BODY_SIDE_V : underside ? BODY_BOTTOM_V : BODY_TOP_V);
    }
}
