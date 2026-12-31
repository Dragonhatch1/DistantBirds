package com.xyrth.distantbirds;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public class Config {

    private static final String CATEGORY_SHADERS = "shaders";
    /** Temporary settings. */
    private static final String CATEGORY_TEST = "testflock";

    public static int testHeight = 150;
    public static float testWingspan = 0;
    public static float shaderBrightness = 0.6F;

    private static File file;

    public static void init(File configFile) {
        file = configFile;
        reload();
    }

    /** Reads the file again, so values can be changed without restarting the game. */
    public static void reload() {
        Configuration config = new Configuration(file);

        testHeight = config.getInt("height", CATEGORY_TEST, 150, 0, 1024, "Y level of the test loop.");
        testWingspan = config.getFloat(
            "wingspan",
            CATEGORY_TEST,
            0,
            0,
            64,
            "Wingspan in blocks, the same at every distance. 0 is life-sized.");
        shaderBrightness = config.getFloat(
            "distantBirdBrightness",
            CATEGORY_SHADERS,
            0.6F,
            0,
            1,
            "Brightness of distant birds in full daylight while a shader pack is on. Lower it if they seem to glow. "
                + "0 leaves their light to the pack, for packs that light them properly.");
        if (config.hasChanged()) {
            config.save();
        }
    }
}
