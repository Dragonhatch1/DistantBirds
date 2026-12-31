package com.xyrth.distantbirds.dh;

import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;

/**
 * Where everything vanilla starts to fade into the Distant Horizons terrain, and our close birds along with it. The
 * fade counts height, so it is a sphere around the player.
 */
final class VanillaFade {

    /** Shows the boxes this many blocks early, because they appear a few frames late. */
    private static final double LEAD = 2;
    /**
     * Angelica tells shader packs that the render distance is a chunk shorter, unless set to track chunks as vanilla.
     */
    private static final double CHUNK = 16;
    /** Part of that distance where Eclipse starts to fade. It ends at 1.03. */
    private static final double PACK_START = 0.98;

    private VanillaFade() {}

    /** Distance in blocks at which the distant birds have to take over. */
    static double start(DhApiRenderParam param, double renderDistance) {
        double start;
        if (ShaderDepth.isPackDrawing()) {
            start = (renderDistance - CHUNK) * PACK_START;
        } else {
            // The same as in GlDhVanillaFadeShader. The clip plane gets nearer when the player moves fast.
            start = (param.nearClipPlane + 16) * 1.5;
        }
        return Math.max(start - LEAD, 0);
    }
}
