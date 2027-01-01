package com.xyrth.distantbirds.dh;

import net.minecraft.world.World;

import com.xyrth.distantbirds.Config;
import com.xyrth.distantbirds.flight.Habitat;

/** Decides how many flocks should be out, from the time of day, the weather and the config. */
final class Conditions {

    private static final int GEESE = 3;
    private static final int GEESE_IN_RAIN = 1;
    private static final int RAPTORS = 2;
    private static final int GULLS = 2;
    private static final int GULLS_IN_RAIN = 1;

    /** Strength at which it counts as raining. Rain takes a few seconds to start or stop. */
    private static final float RAIN = 0.2F;
    /** Height of the sun, from -1 at midnight to 1 at noon, below which it's too dark to notice a distant bird. */
    private static final double DARK = -0.35;

    private final double sunHeight;
    private final boolean raining;

    Conditions(World world) {
        this(Math.cos(world.getCelestialAngleRadians(1)), world.getRainStrength(1));
    }

    Conditions(double sunHeight, float rainStrength) {
        this.sunHeight = sunHeight;
        this.raining = rainStrength > RAIN;
    }

    /** Whether the sun is down, which is when every bird rests. */
    boolean isNight() {
        return sunHeight < 0;
    }

    boolean isDark() {
        return sunHeight < DARK;
    }

    /** The most flocks that should be flying in one kind of terrain. */
    int limit(Habitat habitat) {
        int normal = normalLimit(habitat);
        if (normal == 0 || Config.density <= 0 || BirdBiomes.birdsOf(habitat) == 0) {
            return 0;
        }
        return Math.max(Math.round(normal * Config.density), 1);
    }

    /** Whether any flocks should be flying at all. */
    boolean allowsBirds() {
        for (Habitat habitat : Habitat.values()) {
            if (limit(habitat) > 0) {
                return true;
            }
        }
        return false;
    }

    private int normalLimit(Habitat habitat) {
        if (isNight()) {
            return 0;
        }
        if (habitat == Habitat.PEAK) {
            // Raptors need the rising air of a dry day to circle on.
            return raining ? 0 : RAPTORS;
        }
        if (habitat == Habitat.SEA) {
            return raining ? GULLS_IN_RAIN : GULLS;
        }
        return raining ? GEESE_IN_RAIN : GEESE;
    }
}
