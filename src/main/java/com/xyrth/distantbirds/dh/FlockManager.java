package com.xyrth.distantbirds.dh;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutionException;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.seibel.distanthorizons.api.interfaces.render.IDhApiCustomRenderRegister;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.xyrth.distantbirds.Config;
import com.xyrth.distantbirds.DistantBirds;
import com.xyrth.distantbirds.client.BirdLayer;
import com.xyrth.distantbirds.client.BirdMesh;
import com.xyrth.distantbirds.client.BirdModel;
import com.xyrth.distantbirds.client.RaptorMesh;
import com.xyrth.distantbirds.flight.Habitat;
import com.xyrth.distantbirds.flight.HeightMap;
import com.xyrth.distantbirds.flight.Route;
import com.xyrth.distantbirds.flight.RoutePlanner;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Keeps birds flying around the player: snow geese low through the valleys, brown geese high along the skyline, and
 * raptors circling summits. Distant Horizons draws them as boxes beyond the vanilla terrain, because only it can hide
 * birds behind its mountains. Near the vanilla terrain, which would cover those boxes, we draw textured models instead.
 * Everything here runs on the client thread, except for finding routes.
 */
public class FlockManager implements BirdLayer.Drawer {

    private static final int FLOCKS_PER_GOOSE = 3;
    private static final int RAPTOR_GROUPS = 2;
    private static final BirdModel[] RAPTORS = { BirdModel.GOLDEN_EAGLE, BirdModel.BALD_EAGLE,
        BirdModel.RED_TAILED_HAWK };
    private static final int SMALLEST_FLOCK = 7;
    private static final int LARGEST_FLOCK = 13;

    // Everything is planned around the point the player is heading for. Around the player themselves, new flocks could
    // almost only start behind them, and someone flying straight ahead would never see one.
    private static final double SECONDS_AHEAD = 20;
    private static final double MAX_BLOCKS_AHEAD = 300;
    /** Moving farther than this between checks is a teleport. */
    private static final double TELEPORT = 100;
    /** Flocks whose route is centered farther than this from that point make room for new ones, once out of sight. */
    private static final double RETIRE_DISTANCE = 420;
    private static final int TICKS_BETWEEN_CHECKS = 10;
    private static final int TICKS_BETWEEN_SEARCHES = 60;
    /** Longer, because flat land has no summits, and looking for one again and again would be a waste. */
    private static final int TICKS_BETWEEN_SUMMIT_SEARCHES = 600;
    /** Places along a route to try when looking for somewhere out of sight to start. */
    private static final int START_CHOICES = 12;

    private static final double TEST_LOOP_RADIUS = 100;
    private static final int TEST_FLOCK_SIZE = 9;

    /** Distance for {@link #startTestLoop} that keeps the flock crossing between the two versions. */
    static final int AT_SWAP = -1;

    /** The close birds get ready this far outside the vanilla terrain, because that only happens once a tick. */
    private static final double LAYER_MARGIN = 48;

    private long ticks;
    private boolean failed;

    private final Random random = new Random();
    private final List<Flock> flocks = new ArrayList<>();
    /** Routes waiting for a chance to start a flock on them unnoticed. */
    private final List<RouteFinder.Plan> waiting = new ArrayList<>();
    /** The first flocks in a world may start in view. Otherwise the sky could stay empty for a long time. */
    private boolean startInView = true;
    /** Whether to list the next flocks in chat, because the player asked for them. */
    private boolean announce;
    /** Whether a test loop has replaced the normal flocks. */
    private boolean testing;
    private long nextSearch;
    private long nextSummitSearch;
    // The player's position at the last check, and their smoothed speed in blocks per second.
    private double lastX;
    private double lastZ;
    private double speedX;
    private double speedZ;
    // The point the player is heading for.
    private double aheadX;
    private double aheadZ;
    private boolean nearVanillaTerrain;
    /** From {@link VanillaFade#start}. Until Distant Horizons has rendered, 0 keeps both versions on. */
    private double fadeStart;

    // These belong to one level, so they must not outlive the world.
    private RouteFinder finder;
    /** The terrain around the last place we searched from. Null until the first search is done. */
    private HeightMap map;
    private IDhApiLevelWrapper level;
    private IDhApiCustomRenderRegister register;

    private final BirdMesh gooseMesh = new BirdMesh();
    private final BirdMesh raptorMesh = new RaptorMesh();
    private BirdLayer layer;

    /** Counts our own ticks: the world time jumps whenever the server corrects it. */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END || mc.isGamePaused()) {
            return;
        }
        ticks++;

        try {
            if (!failed && !testing && ticks % TICKS_BETWEEN_CHECKS == 0 && isWorldReady()) {
                manageFlocks();
            }
            updateLayer(!failed && track(0) && nearVanillaTerrain);
        } catch (Exception | LinkageError e) {
            fail(e);
        }
    }

    /** Adds or removes the layer that draws the close birds, so it only exists when it may be needed. */
    private void updateLayer(boolean wanted) {
        WorldClient world = Minecraft.getMinecraft().theWorld;
        if (!wanted) {
            if (layer != null) {
                layer.worldObj.weatherEffects.remove(layer);
                layer = null;
            }
            return;
        }
        if (layer == null || layer.worldObj != world) {
            layer = new BirdLayer(world, this);
        }
        if (!world.weatherEffects.contains(layer)) {
            world.addWeatherEffect(layer);
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        // In singleplayer this also fires for the server's worlds, on the server thread.
        if (event.world.isRemote) {
            clear();
            register = null;
            level = null;
            map = null;
            layer = null;
            if (finder != null) {
                finder.close();
                finder = null;
            }
            testing = false;
            announce = false;
        }
    }

    /** Called every frame before Distant Horizons renders. */
    void beforeRender(DhApiRenderParam param) {
        if (failed) {
            return;
        }
        try {
            level = param.clientLevelWrapper;
            fadeStart = VanillaFade.start(param, vanillaEdge());
            if (track(param.partialTicks)) {
                updateBoxes(param);
            }
        } catch (Exception | LinkageError e) {
            fail(e);
        }
    }

    @Override
    public void drawCloseBirds(float partialTicks) {
        if (failed) {
            return;
        }
        try {
            if (track(partialTicks)) {
                drawMeshes(partialTicks);
            }
        } catch (Exception | LinkageError e) {
            fail(e);
        }
    }

    /** Gives up, rather than logging the same error every frame. */
    private void fail(Throwable e) {
        failed = true;
        DistantBirds.LOG.error("Could not update the birds. Use /distantbirds to try again.", e);
    }

    private static boolean isWorldReady() {
        Minecraft mc = Minecraft.getMinecraft();
        // The player's real position isn't known until the server has sent it, which closes this screen.
        return mc.theWorld != null && mc.thePlayer != null
            && mc.renderViewEntity != null
            && !mc.theWorld.provider.hasNoSky
            && !(mc.currentScreen instanceof GuiDownloadTerrain);
    }

    /** Retires flocks that were left behind, and starts new ones, both out of sight. */
    private void manageFlocks() throws ExecutionException, InterruptedException {
        EntityLivingBase viewer = Minecraft.getMinecraft().renderViewEntity;
        lookAhead(viewer);
        if (finder != null) {
            RouteFinder.Result result = finder.poll();
            if (result != null) {
                map = result.map;
                waiting.addAll(result.plans);
                if (announce) {
                    announce = false;
                    announce(viewer, result.plans);
                }
            }
        }

        Sightline sightline = new Sightline(viewer, map);
        Iterator<Flock> iterator = flocks.iterator();
        while (iterator.hasNext()) {
            Flock flock = iterator.next();
            flock.move(ticks);
            if (isLeftBehind(flock.route) && !sightline.canSee(flock)) {
                flock.detach(register);
                iterator.remove();
            }
        }
        waiting.removeIf(plan -> isLeftBehind(plan.route));
        if (!waiting.isEmpty()) {
            waiting.removeIf(plan -> startFlock(plan, sightline));
            startInView = false;
        }
        findRoutes(viewer);
    }

    private void lookAhead(EntityLivingBase viewer) {
        double movedX = viewer.posX - lastX;
        double movedZ = viewer.posZ - lastZ;
        lastX = viewer.posX;
        lastZ = viewer.posZ;
        if (Math.hypot(movedX, movedZ) > TELEPORT) {
            speedX = 0;
            speedZ = 0;
        } else {
            // Smoothed over a couple of seconds, so that turning briefly doesn't matter.
            double checksPerSecond = 20.0 / TICKS_BETWEEN_CHECKS;
            speedX += (movedX * checksPerSecond - speedX) * 0.25;
            speedZ += (movedZ * checksPerSecond - speedZ) * 0.25;
        }
        double distance = Math.hypot(speedX, speedZ) * SECONDS_AHEAD;
        double scale = distance > MAX_BLOCKS_AHEAD ? MAX_BLOCKS_AHEAD / distance : 1;
        aheadX = viewer.posX + speedX * SECONDS_AHEAD * scale;
        aheadZ = viewer.posZ + speedZ * SECONDS_AHEAD * scale;
    }

    private boolean isLeftBehind(Route route) {
        return Math.hypot(route.centerX - aheadX, route.centerZ - aheadZ) > RETIRE_DISTANCE;
    }

    /** Returns false if every place it could start is in view. */
    private boolean startFlock(RouteFinder.Plan plan, Sightline sightline) {
        BirdModel model = pickModel(plan.habitat);
        int size = pickSize(model);
        double first = random.nextDouble();
        for (int i = 0; i < START_CHOICES; i++) {
            double start = (first + (double) i / START_CHOICES) * plan.route.length;
            Flock flock = createFlock(model, size, plan.route, start);
            if (startInView || !sightline.canSee(flock)) {
                flocks.add(flock);
                return true;
            }
        }
        return false;
    }

    private BirdModel pickModel(Habitat habitat) {
        if (habitat != Habitat.PEAK) {
            return habitat == Habitat.VALLEY ? BirdModel.SNOW_GOOSE : BirdModel.GOOSE;
        }
        // Prefer one that isn't flying yet.
        List<BirdModel> choices = new ArrayList<>(Arrays.asList(RAPTORS));
        for (Flock flock : flocks) {
            choices.remove(flock.model);
        }
        return choices.isEmpty() ? RAPTORS[random.nextInt(RAPTORS.length)]
            : choices.get(random.nextInt(choices.size()));
    }

    private int pickSize(BirdModel model) {
        return model.raptor ? 1 + random.nextInt(Raptors.LARGEST_GROUP)
            : SMALLEST_FLOCK + random.nextInt(LARGEST_FLOCK - SMALLEST_FLOCK + 1);
    }

    private Flock createFlock(BirdModel model, int size, Route route, double start) {
        return model.raptor ? new Raptors(model, wingspanOf(model), size, route, start, ticks)
            : new Flock(model, wingspanOf(model), size, route, start, ticks);
    }

    private static Habitat habitatOf(BirdModel model) {
        if (model.raptor) {
            return Habitat.PEAK;
        }
        return model == BirdModel.SNOW_GOOSE ? Habitat.VALLEY : Habitat.SKYLINE;
    }

    /** Starts looking for the routes that are missing, if any. */
    private void findRoutes(EntityLivingBase viewer) {
        if (level == null || ticks < nextSearch || finder != null && finder.isBusy()) {
            return;
        }
        int[] counts = new int[Habitat.values().length];
        List<Route> existing = new ArrayList<>();
        for (Flock flock : flocks) {
            existing.add(flock.route);
            counts[habitatOf(flock.model).ordinal()]++;
        }
        for (RouteFinder.Plan plan : waiting) {
            existing.add(plan.route);
            counts[plan.habitat.ordinal()]++;
        }
        List<Habitat> wanted = new ArrayList<>();
        // Summits first, because geese have more places to choose from.
        if (ticks >= nextSummitSearch) {
            for (int i = counts[Habitat.PEAK.ordinal()]; i < RAPTOR_GROUPS; i++) {
                wanted.add(Habitat.PEAK);
                nextSummitSearch = ticks + TICKS_BETWEEN_SUMMIT_SEARCHES;
            }
        }
        for (int i = 0; i < FLOCKS_PER_GOOSE; i++) {
            if (i >= counts[Habitat.VALLEY.ordinal()]) {
                wanted.add(Habitat.VALLEY);
            }
            if (i >= counts[Habitat.SKYLINE.ordinal()]) {
                wanted.add(Habitat.SKYLINE);
            }
        }
        if (wanted.isEmpty()) {
            return;
        }
        if (finder == null) {
            finder = new RouteFinder();
        }
        nextSearch = ticks + TICKS_BETWEEN_SEARCHES;
        finder.start(level, aheadX, viewer.posY + viewer.getEyeHeight(), aheadZ, wanted, existing);
    }

    private static void announce(EntityLivingBase viewer, List<RouteFinder.Plan> plans) {
        if (plans.isEmpty()) {
            say("Distant Horizons hasn't loaded enough terrain for routes yet. Birds will appear once it has.");
        }
        for (RouteFinder.Plan plan : plans) {
            double dx = plan.route.centerX - viewer.posX;
            double dz = plan.route.centerZ - viewer.posZ;
            String[] directions = { "south", "south-west", "west", "north-west", "north", "north-east", "east",
                "south-east" };
            int direction = Math.floorMod((int) Math.round(Math.atan2(-dx, dz) / (Math.PI / 4)), 8);
            say(
                String.format(
                    "%s: about %d blocks %s.",
                    describe(plan.habitat),
                    Math.round(Math.hypot(dx, dz)),
                    directions[direction]));
        }
    }

    private static String describe(Habitat habitat) {
        switch (habitat) {
            case VALLEY:
                return "Snow geese in a valley";
            case PEAK:
                return "Raptors over a summit";
            default:
                return "Brown geese on the skyline";
        }
    }

    private static void say(String message) {
        Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentText(message));
    }

    private static double wingspanOf(BirdModel model) {
        return Config.testWingspan > 0 ? Config.testWingspan : model.wingspan;
    }

    /** Works out where the birds are and which version of each to show. Returns false if there are none. */
    private boolean track(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        nearVanillaTerrain = false;
        if (flocks.isEmpty() || !isWorldReady()) {
            return false;
        }
        EntityLivingBase viewer = mc.renderViewEntity;
        double viewerX = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks;
        double viewerY = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks;
        double viewerZ = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks;
        double edge = vanillaEdge();
        for (Flock flock : flocks) {
            flock.move(ticks + (double) partialTicks);
            for (Bird bird : flock.birds) {
                bird.chooseVersions(viewerX, viewerY, viewerZ, edge, fadeStart, FlockManager::isChunkLoaded);
                double distance = Math.hypot(bird.position.x - viewerX, bird.position.z - viewerZ);
                nearVanillaTerrain |= distance < edge + LAYER_MARGIN;
            }
        }
        return true;
    }

    private static boolean isChunkLoaded(double x, double z) {
        return !Minecraft.getMinecraft().theWorld
            .getChunkFromBlockCoords(MathHelper.floor_double(x), MathHelper.floor_double(z))
            .isEmpty();
    }

    private static double vanillaEdge() {
        return Minecraft.getMinecraft().gameSettings.renderDistanceChunks * 16;
    }

    private void updateBoxes(DhApiRenderParam param) {
        IDhApiCustomRenderRegister current = param.clientLevelWrapper == null ? null
            : param.clientLevelWrapper.getRenderRegister();
        if (current != register) {
            detachAll();
            register = current;
        }
        double light = ShaderLight.current(Minecraft.getMinecraft().theWorld, param.partialTicks);
        for (Flock flock : flocks) {
            flock.updateBoxes(register, light);
        }
    }

    private void drawMeshes(float partialTicks) {
        boolean any = false;
        for (Flock flock : flocks) {
            any |= flock.isAnyClose();
        }
        if (!any) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        // Distant Horizons takes over from the vanilla fog, which would hide birds at this range. Fog from being
        // underwater or blind still applies.
        Material eyes = ActiveRenderInfo.getBlockAtEntityViewpoint(mc.theWorld, mc.renderViewEntity, partialTicks)
            .getMaterial();
        boolean clearFog = GL11.glIsEnabled(GL11.GL_FOG) && !eyes.isLiquid()
            && !mc.renderViewEntity.isPotionActive(Potion.blindness);
        if (clearFog) {
            GL11.glDisable(GL11.GL_FOG);
        }
        for (Flock flock : flocks) {
            if (flock.isAnyClose()) {
                drawMeshes(flock);
            }
        }
        if (clearFog) {
            GL11.glEnable(GL11.GL_FOG);
        }
    }

    private void drawMeshes(Flock flock) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(flock.model.texture);
        BirdMesh mesh = flock.model.raptor ? raptorMesh : gooseMesh;
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        for (Bird bird : flock.birds) {
            if (bird.close) {
                mesh.draw(
                    flock.model,
                    bird.position.x - RenderManager.renderPosX,
                    bird.position.y - RenderManager.renderPosY,
                    bird.position.z - RenderManager.renderPosZ,
                    bird.yaw,
                    bird.beat * Math.PI * 2,
                    bird.flapping,
                    flock.wingspan);
            }
        }
        tessellator.draw();
    }

    private void detachAll() {
        for (Flock flock : flocks) {
            flock.detach(register);
        }
    }

    /** Removes every flock, and allows the next ones to start in view. */
    private void clear() {
        detachAll();
        flocks.clear();
        waiting.clear();
        startInView = true;
        nextSearch = 0;
        nextSummitSearch = 0;
    }

    /** Replaces every flock with new ones around the player. Returns what happened. */
    String findNewFlocks() {
        if (Minecraft.getMinecraft().theWorld.provider.hasNoSky) {
            return "There are no birds in this dimension.";
        }
        clear();
        if (finder != null) {
            // A search in progress would be for wherever the player was before.
            finder.forget();
        }
        failed = false;
        testing = false;
        announce = true;
        return "Looking for routes in the terrain around you...";
    }

    /** Replaces every flock with one on a level circle this many blocks ahead, for testing. Returns what happened. */
    String startTestLoop(int distance, BirdModel model) {
        Minecraft mc = Minecraft.getMinecraft();
        clear();
        failed = false;
        testing = true;
        announce = false;
        double yaw = Math.toRadians(mc.thePlayer.rotationYaw);
        double aheadX = -Math.sin(yaw);
        double aheadZ = Math.cos(yaw);
        double radius = model.raptor ? RoutePlanner.CIRCLE_RADIUS : TEST_LOOP_RADIUS;
        double toCenter = distance + radius;
        if (distance == AT_SWAP) {
            toCenter = vanillaEdge() + Bird.LEAVING_MARGIN;
        }
        Route route = Route.circle(
            mc.thePlayer.posX + aheadX * toCenter,
            Config.testHeight,
            mc.thePlayer.posZ + aheadZ * toCenter,
            radius);
        // Start at the point nearest to the player.
        double start = Math.atan2(-aheadZ, -aheadX) * radius;
        int size = model.raptor ? Raptors.LARGEST_GROUP : TEST_FLOCK_SIZE;
        flocks.add(createFlock(model, size, route, start));
        return "One test flock is circling at y=" + Config.testHeight + ". Use /distantbirds for normal flocks.";
    }
}
