package com.xyrth.distantbirds;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public class Config {

    /** Temporary settings. */
    private static final String CATEGORY_TEST = "testflock";

    public static int testHeight = 150;
    public static float testWingspan = 0;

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
        if (config.hasChanged()) {
            config.save();
        }
    }
}
