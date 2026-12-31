package com.xyrth.distantbirds.dh;

import net.minecraft.world.World;

import com.xyrth.distantbirds.Config;

/**
 * Darkens the distant birds while a shader pack is on.
 * <p>
 * Distant Horizons lights custom objects by the time of day, and shades their sides. Angelica passes the sky light on,
 * but not the shading, and a pack may ignore both. Eclipse draws every custom object as if it glows, day and night. The
 * color of the boxes is then the only thing that still counts, so the light has to go in there.
 */
final class ShaderLight {

    // How bright a bird is from each side, like the faces of a block. A bird overhead shows its shaded belly.
    private static final double TOP = 1;
    private static final double SIDE = 0.7;
    private static final double BOTTOM = 0.5;

    private ShaderLight() {}

    /** Brightness for all birds right now, from 0 to 1, or 0 if they are lit without our help. */
    static double current(World world, float partialTicks) {
        if (Config.shaderBrightness <= 0 || !ShaderDepth.isPackDrawing()) {
            return 0;
        }
        // From 0.2 at night to 1 by day, and lower in rain. The vanilla light map uses the same value.
        return Config.shaderBrightness * world.getSunBrightness(partialTicks);
    }

    /** @param viewedFrom 1 if the viewer is straight above the bird, 0 if level with it, -1 if straight below */
    static double shade(double brightness, double viewedFrom) {
        return brightness * (SIDE + (viewedFrom > 0 ? TOP - SIDE : SIDE - BOTTOM) * viewedFrom);
    }
}
