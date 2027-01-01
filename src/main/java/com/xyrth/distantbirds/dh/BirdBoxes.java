package com.xyrth.distantbirds.dh;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import com.seibel.distanthorizons.api.enums.rendering.EDhApiBlockMaterial;
import com.seibel.distanthorizons.api.objects.math.DhApiVec3d;
import com.seibel.distanthorizons.api.objects.render.DhApiRenderableBox;
import com.xyrth.distantbirds.client.BirdModel;

/** The Distant Horizons boxes for one bird at one size. Each pose and heading is built when needed, and then kept. */
class BirdBoxes {

    /** Poses of a wingbeat. */
    static final int POSES = 6;
    /** The pose after those, for birds that glide. */
    static final int GLIDING = POSES;
    static final int HEADINGS = 16;
    /** Steps of brightness, so that boxes can be reused until the light has really changed. */
    private static final int SHADES = 64;

    private final BirdModel model;
    private final double cubeSize;
    private final List<List<DhApiRenderableBox>> cache = new ArrayList<>();
    /** The shade of each entry in the cache. Only the latest is kept, because the light keeps changing. */
    private final int[] cachedShades = new int[(POSES + 1) * HEADINGS];

    BirdBoxes(BirdModel model, double wingspan) {
        this.model = model;
        this.cubeSize = wingspan / model.widthInCubes();
        for (int i = 0; i < (POSES + 1) * HEADINGS; i++) {
            cache.add(null);
        }
    }

    /**
     * The returned boxes are shared, and Distant Horizons reads them on another thread, so never modify them.
     *
     * @param brightness from 0 to 1, where 1 keeps the colors as they are
     */
    List<DhApiRenderableBox> get(int pose, int heading, double brightness) {
        int shade = (int) Math.round(brightness * SHADES);
        int index = pose * HEADINGS + heading;
        List<DhApiRenderableBox> boxes = cache.get(index);
        if (boxes == null || cachedShades[index] != shade) {
            boxes = build(pose, heading, (float) shade / SHADES);
            cache.set(index, boxes);
            cachedShades[index] = shade;
        }
        return boxes;
    }

    private List<DhApiRenderableBox> build(int pose, int heading, float brightness) {
        List<DhApiRenderableBox> boxes = new ArrayList<>();
        for (BirdModel.Cube cube : model.pose(pose, POSES, heading, HEADINGS)) {
            DhApiVec3d min = new DhApiVec3d(
                (cube.x - 0.5) * cubeSize,
                (cube.y - 0.5) * cubeSize,
                (cube.z - 0.5) * cubeSize);
            DhApiVec3d max = new DhApiVec3d(min.x + cubeSize, min.y + cubeSize, min.z + cubeSize);
            boxes.add(new DhApiRenderableBox(min, max, darken(cube.color, brightness), EDhApiBlockMaterial.UNKNOWN));
        }
        return boxes;
    }

    private static Color darken(Color color, float brightness) {
        return new Color(
            color.getRed() / 255F * brightness,
            color.getGreen() / 255F * brightness,
            color.getBlue() / 255F * brightness);
    }
}
