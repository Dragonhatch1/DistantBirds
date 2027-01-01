package com.xyrth.distantbirds.dh;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import com.seibel.distanthorizons.api.enums.rendering.EDhApiBlockMaterial;
import com.seibel.distanthorizons.api.objects.math.DhApiVec3d;
import com.seibel.distanthorizons.api.objects.render.DhApiRenderableBox;
import com.xyrth.distantbirds.client.BirdModel;

/**
 * The Distant Horizons boxes for a cluster of starlings in a {@link Murmuration}. A starling is only a pixel or two
 * wide
 * out there, so each one is a single box, and every pose looks the same.
 */
class StarlingBoxes extends BirdBoxes {

    private static final Color COLOR = new Color(0x25222A);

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

    /** Half the size of a bird along X, or along Z for the next index. Every other bird flies across the others. */
    static double halfWidth(int index, double wingspan) {
        return wingspan * (index % 2 == 0 ? 0.4 : 0.22);
    }

    static double halfHeight(double wingspan) {
        return wingspan * 0.12;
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
                double x = halfWidth(i, wingspan);
                double y = halfHeight(wingspan);
                double z = halfWidth(i + 1, wingspan);
                double[] offset = offsets[i];
                boxes.add(
                    new DhApiRenderableBox(
                        new DhApiVec3d(offset[0] - x, offset[1] - y, offset[2] - z),
                        new DhApiVec3d(offset[0] + x, offset[1] + y, offset[2] + z),
                        color,
                        EDhApiBlockMaterial.UNKNOWN));
            }
        }
        return boxes;
    }
}
