package com.xyrth.distantbirds;

import com.xyrth.distantbirds.dh.DhCompat;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class ClientProxy extends CommonProxy {

    private static final String DH_MODID = "distanthorizons";

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        Config.init(event.getSuggestedConfigurationFile());
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        if (!Loader.isModLoaded(DH_MODID)) {
            DistantBirds.LOG.info("Distant Horizons is not installed, so there will be no birds.");
            return;
        }
        try {
            DhCompat.register();
        } catch (LinkageError e) {
            DistantBirds.LOG.error("This version of Distant Horizons is not supported, so there will be no birds.", e);
        }
    }
}
