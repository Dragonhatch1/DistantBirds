package com.xyrth.distantbirds;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public class Config {

    /** Temporary settings for the single test goose. */
    private static final String CATEGORY_TEST = "testbird";

    public static int testDistance = 400;
    public static int testHeight = 150;
    public static float testWingspan = 0;
    public static boolean testSnowGoose = false;

    private static File file;

    public static void init(File configFile) {
        file = configFile;
        reload();
    }

    /** Reads the file again, so values can be changed without restarting the game. */
    public static void reload() {
        Configuration config = new Configuration(file);

        testDistance = config
            .getInt("distance", CATEGORY_TEST, 400, 0, 8192, "Blocks from the player to the point the goose circles.");
        testHeight = config.getInt("height", CATEGORY_TEST, 150, 0, 1024, "Y level the goose flies at.");
        testWingspan = config.getFloat(
            "wingspan",
            CATEGORY_TEST,
            0,
            0,
            64,
            "Wingspan in blocks. 0 keeps the goose about 12 pixels wide in the distance, and life-sized up close.");
        testSnowGoose = config.getBoolean(
            "snowGoose",
            CATEGORY_TEST,
            false,
            "Use the white snow goose, which is easier to see against land. The brown goose is easier to see against sky.");

        if (config.hasChanged()) {
            config.save();
        }
    }
}
