package com.xyrth.distantbirds.dh;

import java.util.List;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiCustomRenderRegister;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiRenderableBoxGroup;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.api.objects.math.DhApiVec3d;
import com.seibel.distanthorizons.api.objects.render.DhApiRenderableBox;
import com.xyrth.distantbirds.Config;
import com.xyrth.distantbirds.DistantBirds;
import com.xyrth.distantbirds.client.BirdLayer;
import com.xyrth.distantbirds.client.BirdMesh;
import com.xyrth.distantbirds.client.BirdModel;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * One goose circling a fixed point. Distant Horizons draws it as boxes beyond the vanilla terrain, because only it can
 * hide birds behind its mountains. Over the vanilla terrain, which would cover those boxes, we draw a textured model
 * instead. Everything here runs on the client thread.
 */
public class TestGoose implements BirdLayer.Drawer {

    /** Distance for {@link #placeAgain} that keeps the goose crossing between the two versions. */
    static final int AT_SWAP = -1;

    private static final String GROUP_NAME = "DistantBirds:Goose";

    private static final double CIRCLE_RADIUS = 40;
    private static final double BLOCKS_PER_SECOND = 8;
    private static final double WINGBEATS_PER_SECOND = 1.5;

    /** Pixels per block at a distance of one block, at 1080p and 70 FOV. Fixed, so that zooming can't resize birds. */
    private static final double PIXELS_PER_BLOCK = 771;
    private static final double MIN_WINGSPAN_PIXELS = 12;
    private static final double MAX_WINGSPAN = 16;
    /** How far the wingspan may drift before the boxes are rebuilt at the new size. */
    private static final double RESIZE_THRESHOLD = 0.04;

    /** The goose comes this far inside the vanilla terrain before switching, so it can't flicker at the edge. */
    private static final double SWAP_MARGIN = 16;
    /** Distant Horizons takes a few frames to show the boxes, so the close goose stays that long. */
    private static final int OVERLAP_FRAMES = 5;
    /** The close goose gets ready this far outside the vanilla terrain, because that only happens once a tick. */
    private static final double LAYER_MARGIN = 32;

    private long ticks;
    private boolean failed;

    // The circle. Cleared when the world unloads.
    private boolean placed;
    private double centerX;
    private double centerY;
    private double centerZ;
    private BirdModel model;

    // The goose this frame.
    private final DhApiVec3d position = new DhApiVec3d();
    private double yaw;
    /** Position in the wingbeat, from 0 to 1. */
    private double beat;
    private double wingspan;
    private boolean close;
    private boolean nearVanillaTerrain;
    private int overlapFrames;

    // What Distant Horizons is drawing. Its register belongs to one level, so it must not outlive the world.
    private IDhApiCustomRenderRegister register;
    private IDhApiRenderableBoxGroup group;
    private BirdBoxes boxes;
    private List<DhApiRenderableBox> shownBoxes;

    private final BirdMesh mesh = new BirdMesh();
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
            updateLayer(!failed && track(0) && nearVanillaTerrain);
        } catch (Exception | LinkageError e) {
            fail(e);
        }
    }

    /** Adds or removes the layer that draws the close goose, so it only exists when it may be needed. */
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
            detach();
            placed = false;
            boxes = null;
            layer = null;
        }
    }

    /** Called every frame before Distant Horizons renders. */
    void beforeRender(DhApiRenderParam param) {
        if (failed) {
            return;
        }
        try {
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
            if (!track(partialTicks)) {
                return;
            }
            if (close) {
                drawMesh(partialTicks);
            } else if (overlapFrames > 0) {
                overlapFrames--;
                drawMesh(partialTicks);
            }
        } catch (Exception | LinkageError e) {
            fail(e);
        }
    }

    /** Gives up, rather than logging the same error every frame. */
    private void fail(Throwable e) {
        failed = true;
        DistantBirds.LOG.error("Could not draw the goose. Use /distantbirds to try again.", e);
    }

    /** Works out where the goose is and which version to show. Returns false if there is no goose. */
    private boolean track(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityLivingBase viewer = mc.renderViewEntity;
        if (mc.theWorld == null || mc.thePlayer == null || viewer == null || mc.theWorld.provider.hasNoSky) {
            return false;
        }
        if (!placed) {
            // The player's real position isn't known until the server has sent it, which closes this screen.
            if (mc.currentScreen instanceof GuiDownloadTerrain) {
                return false;
            }
            place(Config.testDistance);
        }

        double seconds = (ticks + partialTicks) / 20;
        double angle = seconds * BLOCKS_PER_SECOND / CIRCLE_RADIUS;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        position.x = centerX + cos * CIRCLE_RADIUS;
        position.y = centerY;
        position.z = centerZ + sin * CIRCLE_RADIUS;
        // The direction of travel is (-sin, cos). A yaw of 0 faces +Z, and a quarter turn faces +X.
        yaw = Math.atan2(-sin, cos);
        beat = seconds * WINGBEATS_PER_SECOND % 1;

        double dx = position.x - (viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks);
        double dy = position.y - (viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks);
        double dz = position.z - (viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks);
        wingspan = wingspanAt(Math.sqrt(dx * dx + dy * dy + dz * dz));

        // Vanilla draws a square of chunks. Servers may send fewer than we asked for, and Distant Horizons fills in for
        // those, so the goose's own chunk has to be there too.
        double limit = close ? vanillaEdge() : vanillaEdge() - SWAP_MARGIN;
        double offset = Math.max(Math.abs(dx), Math.abs(dz));
        nearVanillaTerrain = offset < vanillaEdge() + LAYER_MARGIN;
        close = offset < limit && !mc.theWorld
            .getChunkFromBlockCoords(MathHelper.floor_double(position.x), MathHelper.floor_double(position.z))
            .isEmpty();
        return true;
    }

    private static double vanillaEdge() {
        return Minecraft.getMinecraft().gameSettings.renderDistanceChunks * 16;
    }

    /** Birds grow with distance, because a life-sized one would be under two pixels wide out there. */
    private double wingspanAt(double distance) {
        if (Config.testWingspan > 0) {
            return Config.testWingspan;
        }
        double wanted = MIN_WINGSPAN_PIXELS * distance / PIXELS_PER_BLOCK;
        return Math.max(model.wingspan, Math.min(wanted, MAX_WINGSPAN));
    }

    private void updateBoxes(DhApiRenderParam param) {
        IDhApiCustomRenderRegister current = param.clientLevelWrapper == null ? null
            : param.clientLevelWrapper.getRenderRegister();
        if (current != register) {
            detach();
            register = current;
        }
        if (close) {
            if (group != null) {
                group.setActive(false);
            }
            overlapFrames = OVERLAP_FRAMES;
            return;
        }
        if (register == null) {
            return;
        }

        if (boxes == null || Math.abs(wingspan / boxes.wingspan - 1) > RESIZE_THRESHOLD) {
            boxes = new BirdBoxes(model, wingspan);
        }
        int pose = (int) (beat * BirdBoxes.POSES);
        int heading = Math.floorMod((int) Math.round(yaw / (Math.PI * 2) * BirdBoxes.HEADINGS), BirdBoxes.HEADINGS);
        List<DhApiRenderableBox> wanted = boxes.get(pose, heading);

        if (group == null) {
            group = DhApi.Delayed.customRenderObjectFactory
                .createRelativePositionedGroup(GROUP_NAME, new DhApiVec3d(position.x, position.y, position.z), wanted);
            // Ambient occlusion would add a dark smudge around something this small.
            group.setSsaoEnabled(false);
            register.add(group);
        } else {
            group.setOriginBlockPos(position);
            group.setActive(true);
            if (wanted != shownBoxes) {
                group.clear();
                group.addAll(wanted);
                // Distant Horizons can lose this if it's still building the last pose. The next pose corrects that.
                group.triggerBoxChange();
            }
        }
        shownBoxes = wanted;
    }

    private void drawMesh(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager()
            .bindTexture(model.texture);

        // Distant Horizons takes over from the vanilla fog, which would hide the goose at this range. Fog that comes
        // from
        // being underwater or blind still applies.
        Material eyes = ActiveRenderInfo.getBlockAtEntityViewpoint(mc.theWorld, mc.renderViewEntity, partialTicks)
            .getMaterial();
        boolean clearFog = GL11.glIsEnabled(GL11.GL_FOG) && !eyes.isLiquid()
            && !mc.renderViewEntity.isPotionActive(Potion.blindness);
        if (clearFog) {
            GL11.glDisable(GL11.GL_FOG);
        }
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        mesh.draw(
            position.x - RenderManager.renderPosX,
            position.y - RenderManager.renderPosY,
            position.z - RenderManager.renderPosZ,
            yaw,
            beat * Math.PI * 2,
            wingspan);
        tessellator.draw();
        if (clearFog) {
            GL11.glEnable(GL11.GL_FOG);
        }
    }

    private void detach() {
        if (register != null && group != null) {
            // Distant Horizons frees the group's buffers once nothing refers to it.
            register.remove(group.getId());
        }
        group = null;
        shownBoxes = null;
        register = null;
    }

    /** Centers the circle ahead of the player. */
    private void place(int distance) {
        Minecraft mc = Minecraft.getMinecraft();
        detach();
        double yaw = Math.toRadians(mc.thePlayer.rotationYaw);
        double aheadX = -Math.sin(yaw);
        double aheadZ = Math.cos(yaw);
        double blocks = distance;
        if (distance == AT_SWAP) {
            blocks = (vanillaEdge() - SWAP_MARGIN / 2) / Math.max(Math.abs(aheadX), Math.abs(aheadZ));
        }
        centerX = mc.thePlayer.posX + aheadX * blocks;
        centerY = Config.testHeight;
        centerZ = mc.thePlayer.posZ + aheadZ * blocks;
        model = Config.testSnowGoose ? BirdModel.SNOW_GOOSE : BirdModel.GOOSE;
        boxes = null;
        placed = true;
        DistantBirds.LOG.info(describe());
    }

    private String describe() {
        return String.format(
            "The goose is circling x=%d, y=%d, z=%d. It turns into the close version within %d blocks.",
            MathHelper.floor_double(centerX),
            MathHelper.floor_double(centerY),
            MathHelper.floor_double(centerZ),
            Math.round(vanillaEdge() - SWAP_MARGIN));
    }

    /** Applies the current config and moves the goose to where the player is looking. Returns what happened. */
    String placeAgain(int distance) {
        if (Minecraft.getMinecraft().theWorld.provider.hasNoSky) {
            return "There are no birds in this dimension.";
        }
        failed = false;
        place(distance);
        return describe();
    }
}
