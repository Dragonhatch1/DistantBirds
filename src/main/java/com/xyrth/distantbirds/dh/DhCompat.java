package com.xyrth.distantbirds.dh;

import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiAfterDhInitEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.xyrth.distantbirds.DistantBirds;
import com.xyrth.distantbirds.client.BirdLayer;
import com.xyrth.distantbirds.client.BirdLayerRenderer;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;

/** Entry point for everything that uses Distant Horizons. Only call this when Distant Horizons is installed. */
public class DhCompat {

    public static void register() {
        // Forge only collects entity renderers while mods are loading, so this can't wait for Distant Horizons.
        RenderingRegistry.registerEntityRenderingHandler(BirdLayer.class, new BirdLayerRenderer());

        // DhApi.Delayed is null until this fires. If it already has, binding calls the handler straight away.
        DhApi.events.bind(DhApiAfterDhInitEvent.class, new DhApiAfterDhInitEvent() {

            @Override
            public void afterDistantHorizonsInit(DhApiEventParam<Void> event) {
                onDhReady();
            }
        });
    }

    private static void onDhReady() {
        DistantBirds.LOG.info(
            "Distant Horizons {} is ready (API {}.{}.{}).",
            DhApi.getModVersion(),
            DhApi.getApiMajorVersion(),
            DhApi.getApiMinorVersion(),
            DhApi.getApiPatchVersion());

        final FlockManager flocks = new FlockManager();
        FMLCommonHandler.instance()
            .bus()
            .register(flocks);
        MinecraftForge.EVENT_BUS.register(flocks);
        ClientCommandHandler.instance.registerCommand(new BirdCommand(flocks));

        // Never cancel this event: that would stop Distant Horizons from rendering.
        DhApi.events.bind(DhApiBeforeRenderEvent.class, new DhApiBeforeRenderEvent() {

            @Override
            public void beforeRender(DhApiCancelableEventParam<DhApiRenderParam> event) {
                flocks.beforeRender(event.value);
            }
        });
    }
}
