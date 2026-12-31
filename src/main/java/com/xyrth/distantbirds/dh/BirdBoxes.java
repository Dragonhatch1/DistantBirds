package com.xyrth.distantbirds.dh;

import java.util.ArrayList;
import java.util.List;

import com.seibel.distanthorizons.api.enums.rendering.EDhApiBlockMaterial;
import com.seibel.distanthorizons.api.objects.math.DhApiVec3d;
import com.seibel.distanthorizons.api.objects.render.DhApiRenderableBox;
import com.xyrth.distantbirds.client.BirdModel;

/** The Distant Horizons boxes for one bird at one size. Each pose and heading is built once, when first needed. */
class BirdBoxes {

    static final int POSES = 6;
    static final int HEADINGS = 16;

    private final BirdModel model;
    /** Wingspan these boxes were built for, in blocks. */
    final double wingspan;
    private final double cubeSize;
    private final List<List<DhApiRenderableBox>> cache = new ArrayList<>();

    BirdBoxes(BirdModel model, double wingspan) {
        this.model = model;
        this.wingspan = wingspan;
        this.cubeSize = wingspan / model.widthInCubes();
        for (int i = 0; i < POSES * HEADINGS; i++) {
            cache.add(null);
        }
    }

    /** The returned boxes are shared, and Distant Horizons reads them on another thread, so never modify them. */
    List<DhApiRenderableBox> get(int pose, int heading) {
        int index = pose * HEADINGS + heading;
        List<DhApiRenderableBox> boxes = cache.get(index);
        if (boxes == null) {
            boxes = build(pose, heading);
            cache.set(index, boxes);
        }
        return boxes;
    }

    private List<DhApiRenderableBox> build(int pose, int heading) {
        List<DhApiRenderableBox> boxes = new ArrayList<>();
        for (BirdModel.Cube cube : model.pose(pose, POSES, heading, HEADINGS)) {
            DhApiVec3d min = new DhApiVec3d(
                (cube.x - 0.5) * cubeSize,
                (cube.y - 0.5) * cubeSize,
                (cube.z - 0.5) * cubeSize);
            DhApiVec3d max = new DhApiVec3d(min.x + cubeSize, min.y + cubeSize, min.z + cubeSize);
            boxes.add(new DhApiRenderableBox(min, max, cube.color, EDhApiBlockMaterial.UNKNOWN));
        }
        return boxes;
    }
}
