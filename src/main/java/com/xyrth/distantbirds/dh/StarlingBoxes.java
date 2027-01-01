package com.xyrth.distantbirds.dh;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import com.seibel.distanthorizons.api.enums.rendering.EDhApiBlockMaterial;
import com.seibel.distanthorizons.api.objects.math.DhApiVec3d;
import com.seibel.distanthorizons.api.objects.render.DhApiRenderableBox;
import com.xyrth.distantbirds.client.BirdModel;

/**
 * The Distant Horizons boxes for a cluster of starlings in a {@link Murmuration}. A starling is only a few pixels wide
 * out there, so each one is just a body crossed by a wing bar, and every pose looks the same.
 */
class StarlingBoxes extends BirdBoxes {

    private static final Color COLOR = new Color(0x25222A);

    /**
     * The boxes of one bird, in wingspans: the middle (x, y, z) and then half the size (x, y, z). The body comes first,
     * and then the wings. They are thicker than real ones, because thin boxes often fall between the pixels.
     */
    private static final double[][] ALONG_Z = { { 0, 0, -0.03, 0.11, 0.11, 0.32 },
        { 0, 0.03, 0.05, 0.5, 0.055, 0.125 } };
    private static final double[][] ALONG_X = { { -0.03, 0, 0, 0.32, 0.11, 0.11 },
        { 0.05, 0.03, 0, 0.125, 0.055, 0.5 } };

    private final double wingspan;
    /** Positions of the birds relative to the middle of the cluster. */
    private final double[][] offsets;
    private List<DhApiRenderableBox> boxes;
    private int shownShade;

    StarlingBoxes(BirdModel model, double wingspan, double[][] offsets) {
        super(model, wingspan);
        this.wingspan = wingspan;
        this.offsets = offsets;
    }

    /** The boxes of a bird in a cluster, in wingspans. Every other bird flies across the others. Never modify them. */
    static double[][] shape(int index) {
        return index % 2 == 0 ? ALONG_Z : ALONG_X;
    }

    @Override
    List<DhApiRenderableBox> get(int pose, int heading, double brightness) {
        int shade = (int) Math.round(brightness * SHADES);
        if (boxes == null || shade != shownShade) {
            shownShade = shade;
            Color color = darken(COLOR, (float) shade / SHADES);
            // Never change the old list: Distant Horizons may still be reading it.
            boxes = new ArrayList<>();
            for (int i = 0; i < offsets.length; i++) {
                double[] offset = offsets[i];
                for (double[] box : shape(i)) {
                    double x = offset[0] + box[0] * wingspan;
                    double y = offset[1] + box[1] * wingspan;
                    double z = offset[2] + box[2] * wingspan;
                    double halfX = box[3] * wingspan;
                    double halfY = box[4] * wingspan;
                    double halfZ = box[5] * wingspan;
                    boxes.add(
                        new DhApiRenderableBox(
                            new DhApiVec3d(x - halfX, y - halfY, z - halfZ),
                            new DhApiVec3d(x + halfX, y + halfY, z + halfZ),
                            color,
                            EDhApiBlockMaterial.UNKNOWN));
                }
            }
        }
        return boxes;
    }
}
