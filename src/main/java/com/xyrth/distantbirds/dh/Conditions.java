package com.xyrth.distantbirds.dh;

import java.util.Random;

import net.minecraft.world.World;

import com.xyrth.distantbirds.Config;
import com.xyrth.distantbirds.flight.Habitat;

/** Decides how many flocks should be out, from the time of day, the weather and the config. */
final class Conditions {

    private static final int GEESE = 2;
    private static final int GEESE_IN_RAIN = 1;
    private static final int SNOW_GEESE_IN_RAIN = 0;
    private static final int RAPTORS = 2;
    private static final int GULLS = 2;
    private static final int GULLS_IN_RAIN = 1;
    private static final int CROWS = 2;
    private static final int CROWS_IN_RAIN = 1;
    // Ravens and herons don't mind rain.
    private static final int RAVENS = 1;
    private static final int HERONS = 1;

    /** Strength at which it counts as raining. Rain takes a few seconds to start or stop. */
    private static final float RAIN = 0.2F;
    /** Height of the sun, from -1 at midnight to 1 at noon, below which it's too dark to notice a distant bird. */
    private static final double DARK = -0.35;
    /** Heights of the sun between which starlings gather, in the evening only. */
    private static final double GATHER = 0.3;
    private static final double ROOST = -0.12;
    private static final int TICKS_PER_DAY = 24000;

    private final double sunHeight;
    private final boolean raining;
    private final boolean starlings;

    Conditions(World world) {
        this(
            Math.cos(world.getCelestialAngleRadians(1)),
            world.getRainStrength(1),
            isEvening(world.getCelestialAngleRadians(1)) && isMurmurationDay(world.getWorldTime() / TICKS_PER_DAY));
    }

    /** @param starlings whether this is an evening with a murmuration */
    Conditions(double sunHeight, float rainStrength, boolean starlings) {
        this.sunHeight = sunHeight;
        this.raining = rainStrength > RAIN;
        this.starlings = starlings;
    }

    /** @param angle of the sun in radians, where 0 is noon */
    static boolean isEvening(double angle) {
        return Math.sin(angle) > 0;
    }

    /** The same all evening, and after joining the world again. */
    static boolean isMurmurationDay(long day) {
        return new Random(day * 341873128712L).nextFloat() < Config.murmurationChance;
    }

    /** Whether the sun is down, which is when every bird rests, except for starlings at dusk. */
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
        if (habitat == Habitat.FIELD) {
            // The density changes the size of the murmuration instead.
            return normal;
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
        if (habitat == Habitat.FIELD) {
            return starlings && !raining && sunHeight < GATHER && sunHeight > ROOST ? 1 : 0;
        }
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
        if (habitat == Habitat.WOODS) {
            return raining ? CROWS_IN_RAIN : CROWS;
        }
        if (habitat == Habitat.RIDGE) {
            return RAVENS;
        }
        if (habitat == Habitat.WETLAND) {
            return HERONS;
        }
        if (habitat == Habitat.VALLEY) {
            return raining ? SNOW_GEESE_IN_RAIN : GEESE;
        }
        return raining ? GEESE_IN_RAIN : GEESE;
    }
}
