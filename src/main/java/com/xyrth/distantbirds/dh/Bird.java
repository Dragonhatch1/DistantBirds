package com.xyrth.distantbirds.dh;

import java.io.Closeable;
import java.io.IOException;
import java.util.List;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiCustomRenderRegister;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiRenderableBoxGroup;
import com.seibel.distanthorizons.api.objects.math.DhApiVec3d;
import com.seibel.distanthorizons.api.objects.render.DhApiRenderableBox;
import com.xyrth.distantbirds.DistantBirds;

/**
 * One bird in a {@link Flock}. Distant Horizons draws the distant version, but vanilla terrain covers that even when
 * the terrain is behind it. So we draw the close version until no vanilla terrain can be behind the bird.
 */
class Bird {

    private static final String GROUP_NAME = "DistantBirds:Bird";
    /**
     * Blocks past the render distance where the close version takes over. Vanilla draws every chunk that has a corner
     * within the render distance, so its terrain can reach the diagonal of a chunk, 23 blocks, farther than that.
     */
    private static final double MARGIN = 24;
    /** Birds go this much farther out before switching back, so they can't flicker at the edge. */
    static final double LEAVING_MARGIN = 32;

    /** Tells whether the client has the chunk at a block position. */
    interface ChunkCheck {

        boolean isLoaded(double x, double z);
    }

    final DhApiVec3d position = new DhApiVec3d();
    /** Direction of travel in radians, where 0 faces +Z and a quarter turn faces +X. */
    double yaw;
    /** Position in the wingbeat, from 0 to 1. */
    double beat;
    /** Strength of the wingbeat, from 0 for gliding to 1. */
    double flapping = 1;
    /** How far its boxes reach past the position, in blocks. Only matters for more than one bird. */
    double reach;
    /** Whether to draw the close version. */
    boolean close;
    /** Whether Distant Horizons should draw the distant version. Near the edge, both are on. */
    boolean distant;

    private IDhApiRenderableBoxGroup group;
    /** Wing pose and heading of the boxes being shown. */
    private int shownPose;
    private int shownHeading;
    /** How far above the bird the viewer is: 1 is straight above, 0 is level, and -1 is straight below. */
    private double viewedFrom;

    /**
     * Decides which versions to show from here.
     *
     * @param fadeStart from {@link VanillaFade#start}. The distant version is on from there, but no nearer, because its
     *                  boxes stick out around the close version.
     */
    void chooseVersions(double viewerX, double viewerY, double viewerZ, double renderDistance, double fadeStart,
        ChunkCheck chunks) {
        double dx = position.x - viewerX;
        double dy = position.y - viewerY;
        double dz = position.z - viewerZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        double margin = (close ? LEAVING_MARGIN : MARGIN) + reach;
        // Servers may send fewer chunks than we asked for, so also check for one just in front of the bird.
        double part = Math.max(1 - margin / Math.max(distance, 1), 0);
        close = distance < renderDistance + margin && chunks.isLoaded(viewerX + dx * part, viewerZ + dz * part);
        double distance3d = Math.sqrt(distance * distance + dy * dy);
        distant = !close || distance3d > fadeStart;
        viewedFrom = -dy / Math.max(distance3d, 1);
    }

    /**
     * Shows, moves or hides the distant version.
     *
     * @param register may be null if the level isn't ready
     * @param light    from {@link ShaderLight#current}
     */
    void updateBoxes(IDhApiCustomRenderRegister register, BirdBoxes boxes, double light) {
        if (!distant) {
            if (group != null) {
                group.setActive(false);
            }
            return;
        }
        if (register == null) {
            return;
        }

        int pose = flapping > 0 ? (int) (beat * BirdBoxes.POSES) : BirdBoxes.GLIDING;
        int heading = Math.floorMod((int) Math.round(yaw / (Math.PI * 2) * BirdBoxes.HEADINGS), BirdBoxes.HEADINGS);

        if (group == null) {
            List<DhApiRenderableBox> wanted = shadedBoxes(boxes, pose, heading, light);
            group = DhApi.Delayed.customRenderObjectFactory
                .createRelativePositionedGroup(GROUP_NAME, new DhApiVec3d(position.x, position.y, position.z), wanted);
            // Ambient occlusion would add a dark smudge around something this small.
            group.setSsaoEnabled(false);
            group.setPreRenderFunc(ShaderDepth::matchTerrain);
            register.add(group);
        } else {
            group.setOriginBlockPos(position);
            group.setActive(true);
            // The light changes slowly, so it can wait for the next pose. That way it never causes extra rebuilds.
            if (pose != shownPose || heading != shownHeading) {
                group.clear();
                group.addAll(shadedBoxes(boxes, pose, heading, light));
                // Distant Horizons can lose this if it's still building the last pose. The next pose corrects that.
                group.triggerBoxChange();
            }
        }
        shownPose = pose;
        shownHeading = heading;
    }

    private List<DhApiRenderableBox> shadedBoxes(BirdBoxes boxes, int pose, int heading, double light) {
        return boxes.get(pose, heading, light > 0 ? ShaderLight.shade(light, viewedFrom) : 1);
    }

    /**
     * Flaps at the start of each cycle, and glides for the rest.
     *
     * @param cycle seconds since the cycle started
     * @param burst seconds of flapping, which should be a whole number of wingbeats
     */
    void flapInBursts(double cycle, double burst, double beatsPerSecond) {
        if (cycle < burst) {
            // Starts and ends gently.
            flapping = Math.min(Math.sin(Math.PI * cycle / burst) * 1.6, 1);
            beat = cycle * beatsPerSecond % 1;
        } else {
            flapping = 0;
            beat = 0;
        }
    }

    /** Removes the distant version, and frees its buffers. */
    void detach(IDhApiCustomRenderRegister register) {
        IDhApiRenderableBoxGroup removed = group;
        group = null;
        if (register != null && removed != null) {
            register.remove(removed.getId());
            freeBuffers(removed);
        }
    }

    /**
     * Distant Horizons doesn't free the buffers of a removed group by itself. Closing it isn't part of the API, but its
     * groups can do it, and wait for the render thread by themselves.
     */
    private static void freeBuffers(IDhApiRenderableBoxGroup removed) {
        try {
            // Without a container it was never drawn. Then it has no buffers, and closing it would fail.
            if (removed instanceof Closeable && removed.getRenderVertexBufferContainer() != null) {
                ((Closeable) removed).close();
            }
        } catch (IOException | LinkageError e) {
            // Other versions may not have the container. Leaking a little is better than crashing.
            DistantBirds.LOG.warn("Could not free the buffers of a distant bird.", e);
        }
    }
}
