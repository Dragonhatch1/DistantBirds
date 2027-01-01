package com.xyrth.distantbirds.client;

import net.minecraft.client.renderer.Tessellator;

/**
 * The textured starling used up close. Hundreds are drawn at once and they are tiny, so it has as few faces as
 * possible.
 * Its texture has the same layout as the raptors'.
 */
public class StarlingMesh extends RaptorMesh {

    /** Cross-sections from the rump to the beak: z, half width, bottom, top. */
    private static final double[][] BODY = { { -1.1, 0.42, -0.35, 0.4 }, { 1.9, 0.14, -0.12, 0.2 } };
    private static final double[][] TAIL = { { -2.1, 0.4, 0, 0.12 }, { -1.1, 0.3, -0.1, 0.2 } };
    /** The root and tip of the pointed wings: distance from the middle, front edge, back edge, thickness. */
    private static final double[] WING_ROOT = { 0.3, 0.9, -0.7, 0.22 };
    private static final double[] WING_TIP = { 3.2, -0.5, -0.85, 0.06 };

    /** Somewhere on the texture that is plain dark. */
    private static final double PLAIN_U = 0.05;
    private static final double PLAIN_V = 0.1;

    /**
     * Adds a plain box to the tessellator, for starlings too far away for the textured model.
     *
     * @param x middle of the box, relative to the camera
     */
    public static void drawBox(double x, double y, double z, double halfX, double halfY, double halfZ) {
        double x0 = x - halfX;
        double y0 = y - halfY;
        double z0 = z - halfZ;
        double x1 = x + halfX;
        double y1 = y + halfY;
        double z1 = z + halfZ;
        // Only three sides can face the camera.
        if (y < 0) {
            drawQuad(0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        } else {
            drawQuad(0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        }
        if (x < 0) {
            drawQuad(1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
        } else {
            drawQuad(-1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        }
        if (z < 0) {
            drawQuad(0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        } else {
            drawQuad(0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        }
    }

    // Not a varargs array, because this runs thousands of times per frame.
    private static void drawQuad(float normalX, float normalY, float normalZ, double x0, double y0, double z0,
        double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3) {
        Tessellator tessellator = Tessellator.instance;
        tessellator.setNormal(normalX, normalY, normalZ);
        tessellator.addVertexWithUV(x0, y0, z0, PLAIN_U, PLAIN_V);
        tessellator.addVertexWithUV(x1, y1, z1, PLAIN_U, PLAIN_V);
        tessellator.addVertexWithUV(x2, y2, z2, PLAIN_U, PLAIN_V);
        tessellator.addVertexWithUV(x3, y3, z3, PLAIN_U, PLAIN_V);
    }

    @Override
    void drawParts(BirdModel model, double phase, double flapping) {
        drawBody(BODY, TAIL);
        drawWing(model, -1, WING_ROOT, WING_TIP, phase, flapping);
        drawWing(model, 1, WING_ROOT, WING_TIP, phase, flapping);
    }
}
