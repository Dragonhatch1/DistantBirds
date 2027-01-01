package com.xyrth.distantbirds.client;

import net.minecraft.client.renderer.Tessellator;

/**
 * The smooth, textured goose used up close. It has the same proportions and wingbeat as {@link BirdModel}, so that
 * switching between the two is hard to notice. Sizes are in the same cubes, and the bird faces +Z. {@link RaptorMesh}
 * has the shape of the raptors.
 */
public class BirdMesh {

    /** Parts of the texture, for {@link #drawBlock}. */
    static final int BODY_PART = 0;
    static final int WING_PART = 1;

    private static final float TEXTURE_WIDTH = 64;
    private static final float TEXTURE_HEIGHT = 32;
    static final double TEXELS_PER_CUBE = 4;
    /** Keeps samples off the border between two parts of the texture. */
    private static final double INSET = 0.05;

    private static final double BEAK_TIP = 5.7;
    private static final double BODY_TEXELS = 36.8;
    private static final double BODY_HALF_WIDTH = 0.625;
    private static final int BODY_TOP_V = 12;
    private static final int BODY_SIDE_V = 17;
    private static final int BODY_BOTTOM_V = 22;
    private static final double WING_ROOT = 0.5;
    private static final double WING_FRONT = 1.5;
    private static final int WING_TEXELS = 20;
    private static final int WING_CHORD_TEXELS = 12;

    /** Cross-sections from the tail to the beak: z, half width, bottom, top. Parts join every second pair. */
    private static final double[][] BODY = { { -3.5, 0.6, -0.1, 0.15 }, { -2, 0.5, -0.3, 0.35 }, // tail
        { -2, 0.5, -0.3, 0.35 }, { -0.5, 0.6, -0.55, 0.5 }, // rump
        { -0.5, 0.6, -0.55, 0.5 }, { 1.5, 0.55, -0.5, 0.45 }, // back
        { 1.5, 0.55, -0.5, 0.45 }, { 2.3, 0.3, -0.25, 0.3 }, // chest
        { 2.3, 0.28, -0.25, 0.3 }, { 4, 0.25, -0.2, 0.3 }, // neck
        { 4, 0.38, -0.3, 0.42 }, { 5, 0.36, -0.26, 0.38 }, // head
        { 5, 0.2, -0.2, 0.1 }, { BEAK_TIP, 0.12, -0.15, 0 } }; // beak

    /** Ribs from the body to the wingtip: distance from the middle, front edge, back edge, thickness. */
    private static final double[][] WING = { { WING_ROOT, 1.5, -1.5, 0.3 }, { 1.5, 1.5, -1.5, 0.3 },
        { 2.5, 1.5, -1.4, 0.26 }, { 3.5, 1.5, -0.8, 0.22 }, { 4.5, 1.3, -0.5, 0.18 }, { 5.5, 0.6, -0.2, 0.12 } };

    // The block being drawn. Bits of a corner's index: 1 = right or outer side, 2 = top, 4 = front.
    final double[] cornerX = new double[8];
    final double[] cornerY = new double[8];
    final double[] cornerZ = new double[8];
    /** Distance along the wing for each corner, before the wing bends. */
    final double[] cornerReach = new double[8];

    private double originX;
    private double originY;
    private double originZ;
    private double cubeSize;
    private double cos;
    private double sin;
    private double leanCos;
    private double leanSin;

    /**
     * Adds the bird to the tessellator, which must be drawing quads.
     *
     * @param x        middle of the bird, relative to the camera
     * @param yaw      direction of travel in radians, where 0 faces +Z and a quarter turn faces +X
     * @param phase    position in the wingbeat in radians
     * @param flapping strength of the wingbeat, from 0 for gliding to 1
     */
    public void draw(BirdModel model, double x, double y, double z, double yaw, double phase, double flapping,
        double wingspan) {
        originX = x;
        originY = y;
        originZ = z;
        cubeSize = wingspan / model.widthInCubes();
        cos = Math.cos(yaw);
        sin = Math.sin(yaw);
        leanCos = Math.cos(model.lean);
        leanSin = Math.sin(model.lean);
        drawParts(model, phase, flapping);
    }

    /** Sets the corners of each block, and draws it. */
    void drawParts(BirdModel model, double phase, double flapping) {
        for (int i = 0; i < BODY.length; i += 2) {
            for (int corner = 0; corner < 8; corner++) {
                double[] section = BODY[(corner & 4) == 0 ? i : i + 1];
                cornerX[corner] = (corner & 1) == 0 ? -section[1] : section[1];
                cornerY[corner] = (corner & 2) == 0 ? section[2] : section[3];
                cornerZ[corner] = section[0];
            }
            drawBlock(BODY_PART);
        }

        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < WING.length - 1; i++) {
                for (int corner = 0; corner < 8; corner++) {
                    setWingCorner(model, corner, side, (corner & 1) == 0 ? WING[i] : WING[i + 1], phase, flapping);
                }
                drawBlock(WING_PART);
            }
        }
    }

    /** @param side -1 or 1, for the wing on the -X or +X side */
    void setWingCorner(BirdModel model, int corner, int side, double[] rib, double phase, double flapping) {
        double height = model.wingHeight(rib[0], phase, flapping);
        // A raised or lowered wing doesn't reach as far out.
        cornerX[corner] = side * rib[0] * Math.cos(Math.atan(height / rib[0]) * 0.8);
        cornerY[corner] = height + ((corner & 2) == 0 ? -rib[3] : rib[3]) / 2;
        cornerZ[corner] = (corner & 4) == 0 ? rib[2] : rib[1];
        cornerReach[corner] = rib[0];
    }

    void drawBlock(int part) {
        double middleX = 0;
        double middleY = 0;
        double middleZ = 0;
        for (int corner = 0; corner < 8; corner++) {
            middleX += cornerX[corner] / 8;
            middleY += cornerY[corner] / 8;
            middleZ += cornerZ[corner] / 8;
        }
        for (int axis = 1; axis <= 4; axis *= 2) {
            // The other two bits, which run around the face.
            int across = axis == 1 ? 2 : 1;
            int along = axis == 4 ? 2 : 4;
            drawFace(part, axis, 0, across, along, middleX, middleY, middleZ);
            drawFace(part, axis, axis, across, along, middleX, middleY, middleZ);
        }
    }

    private void drawFace(int part, int axis, int side, int across, int along, double middleX, double middleY,
        double middleZ) {
        int a = side;
        int b = side | across;
        int c = side | across | along;
        int d = side | along;

        // The diagonals give the normal even when two corners of the face meet.
        double ux = cornerX[c] - cornerX[a];
        double uy = cornerY[c] - cornerY[a];
        double uz = cornerZ[c] - cornerZ[a];
        double vx = cornerX[d] - cornerX[b];
        double vy = cornerY[d] - cornerY[b];
        double vz = cornerZ[d] - cornerZ[b];
        double nx = uy * vz - uz * vy;
        double ny = uz * vx - ux * vz;
        double nz = ux * vy - uy * vx;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-6) {
            return;
        }
        boolean inward = nx * (cornerX[a] - middleX) + ny * (cornerY[a] - middleY) + nz * (cornerZ[a] - middleZ) < 0;
        length = inward ? -length : length;
        nx /= length;
        ny /= length;
        nz /= length;

        double leanedX = nx * leanCos - ny * leanSin;
        double leanedY = nx * leanSin + ny * leanCos;
        Tessellator.instance
            .setNormal((float) (leanedX * cos + nz * sin), (float) leanedY, (float) (nz * cos - leanedX * sin));
        // Keep the corners counterclockwise from outside.
        addVertex(part, axis, side, a);
        addVertex(part, axis, side, inward ? d : b);
        addVertex(part, axis, side, c);
        addVertex(part, axis, side, inward ? b : d);
    }

    private void addVertex(int part, int axis, int side, int corner) {
        double x = cornerX[corner] * leanCos - cornerY[corner] * leanSin;
        double y = cornerX[corner] * leanSin + cornerY[corner] * leanCos;
        double z = cornerZ[corner];
        boolean underside = axis == 2 && side == 0;
        Tessellator.instance.addVertexWithUV(
            originX + (x * cos + z * sin) * cubeSize,
            originY + y * cubeSize,
            originZ + (z * cos - x * sin) * cubeSize,
            textureU(part, underside, corner) / TEXTURE_WIDTH,
            textureV(part, axis == 2, underside, corner) / TEXTURE_HEIGHT);
    }

    /** Column of the texture for a corner, in texels. */
    double textureU(int part, boolean underside, int corner) {
        if (part == WING_PART) {
            return inset((cornerReach[corner] - WING_ROOT) * TEXELS_PER_CUBE, WING_TEXELS)
                + (underside ? WING_TEXELS : 0);
        }
        return inset((BEAK_TIP - cornerZ[corner]) * TEXELS_PER_CUBE, BODY_TEXELS);
    }

    /**
     * Row of the texture for a corner, in texels.
     *
     * @param level whether this is the top or underside, rather than a side
     */
    double textureV(int part, boolean level, boolean underside, int corner) {
        if (part == WING_PART) {
            return inset((WING_FRONT - cornerZ[corner]) * TEXELS_PER_CUBE, WING_CHORD_TEXELS);
        }
        double across = level ? cornerX[corner] : cornerY[corner];
        return inset((BODY_HALF_WIDTH - across) * TEXELS_PER_CUBE, BODY_HALF_WIDTH * 2 * TEXELS_PER_CUBE)
            + (!level ? BODY_SIDE_V : underside ? BODY_BOTTOM_V : BODY_TOP_V);
    }

    static double inset(double texel, double size) {
        return Math.max(INSET, Math.min(texel, size - INSET));
    }
}
