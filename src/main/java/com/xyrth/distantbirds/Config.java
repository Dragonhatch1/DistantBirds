package com.xyrth.distantbirds;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

import net.minecraftforge.common.config.Configuration;

import com.xyrth.distantbirds.client.BirdModel;

public class Config {

    private static final String CATEGORY_BIRDS = "birds";
    private static final String CATEGORY_SPECIES = "species";
    private static final String CATEGORY_SHADERS = "shaders";
    /** Temporary settings. */
    private static final String CATEGORY_TEST = "testflock";

    /** How many flocks to have, where 1 is the normal number. */
    public static float density = 1;
    /** How large birds are, where 1 is life-sized. */
    public static float size = 1;
    /** Chance of a murmuration each evening, from 0 to 1. */
    public static float murmurationChance = 0.33F;
    public static int testHeight = 150;
    public static float shaderBrightness = 0.6F;

    /** Names of the birds that are switched off. Replaced as a whole, because the route finder's thread reads it. */
    private static volatile Set<String> disabledBirds = new HashSet<>();

    private static File file;

    public static void init(File configFile) {
        file = configFile;
        reload();
    }

    /** Reads the file again, so values can be changed without restarting the game. */
    public static void reload() {
        Configuration config = new Configuration(file);

        density = config.getFloat(
            "density",
            CATEGORY_BIRDS,
            1,
            0,
            2,
            "How many flocks to have around you. 1 is normal, 0.5 is about half, 2 is twice as many, and 0 is none.");
        size = config
            .getFloat("size", CATEGORY_BIRDS, 1, 0.5F, 3, "How large birds are. 1 is life-sized, and 2 is twice that.");
        murmurationChance = config.getFloat(
            "murmurationChance",
            CATEGORY_BIRDS,
            0.33F,
            0,
            1,
            "Chance that a large flock of starlings gathers on a clear evening. 1 is every evening.");
        Set<String> disabled = new HashSet<>();
        for (BirdModel bird : BirdModel.ALL) {
            if (!config.getBoolean(bird.name, CATEGORY_SPECIES, true, "Whether these birds can appear.")) {
                disabled.add(bird.name);
            }
        }
        disabledBirds = disabled;

        testHeight = config.getInt("height", CATEGORY_TEST, 150, 0, 1024, "Y level of the test loop.");
        shaderBrightness = config.getFloat(
            "distantBirdBrightness",
            CATEGORY_SHADERS,
            0.6F,
            0,
            1,
            "Brightness of distant birds in full daylight while a shader pack is on. Lower it if they seem to glow. "
                + "0 leaves their light to the pack, for packs that light them properly.");
        config.setCategoryComment(CATEGORY_BIRDS, "Use /distantbirds in the game to apply changes to this file.");
        config.setCategoryComment(CATEGORY_SPECIES, "Which birds can appear. \"goose\" is the brown goose.");
        if (config.hasChanged()) {
            config.save();
        }
    }

    public static boolean isEnabled(BirdModel bird) {
        return !disabledBirds.contains(bird.name);
    }
}
