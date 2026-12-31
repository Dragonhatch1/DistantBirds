package com.xyrth.distantbirds.dh;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;

import com.xyrth.distantbirds.flight.HeightMap;

/** What the player could notice at one moment, so that flocks can start and end out of sight. */
class Sightline {

    /** A life-sized goose is only about three pixels wide from here, so it can appear or vanish without much notice. */
    private static final double TOO_FAR = 400;
    /** Cosine of an angle past the corner of the screen, even at the widest field of view. */
    private static final double BEHIND = -0.2;
    private static final int FRONT_VIEW = 2;

    private final double x;
    private final double y;
    private final double z;
    private final Vec3 look;
    /** Null if no terrain is known yet. */
    private final HeightMap map;

    Sightline(EntityLivingBase viewer, HeightMap map) {
        this.x = viewer.posX;
        this.y = viewer.posY + viewer.getEyeHeight();
        this.z = viewer.posZ;
        // The front view looks back at the player, so nothing counts as being behind the camera.
        this.look = Minecraft.getMinecraft().gameSettings.thirdPersonView == FRONT_VIEW ? null : viewer.getLook(1);
        this.map = map;
    }

    boolean canSee(Flock flock) {
        for (Bird bird : flock.birds) {
            if (canSee(bird.position.x, bird.position.y, bird.position.z)) {
                return true;
            }
        }
        return false;
    }

    private boolean canSee(double targetX, double targetY, double targetZ) {
        double dx = targetX - x;
        double dy = targetY - y;
        double dz = targetZ - z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance > TOO_FAR) {
            return false;
        }
        if (look != null && dx * look.xCoord + dy * look.yCoord + dz * look.zCoord < BEHIND * distance) {
            return false;
        }
        return map == null || map.canSee(x, y, z, targetX, targetY, targetZ);
    }
}
