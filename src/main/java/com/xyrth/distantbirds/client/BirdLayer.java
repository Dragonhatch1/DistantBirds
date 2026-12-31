package com.xyrth.distantbirds.client;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * Not a creature, only a hook for drawing birds together with the entities, where shader packs expect them.
 * {@code RenderWorldLastEvent} is too late: Angelica has already applied the shader pack by then.
 * <p>
 * It goes in the client world's weather effects, like a lightning bolt, so it isn't in any chunk or entity list, and is
 * never saved or sent anywhere.
 */
public class BirdLayer extends Entity {

    /** Draws the birds that are close enough. */
    public interface Drawer {

        void drawCloseBirds(float partialTicks);
    }

    private static final int FULL_SKY_LIGHT = 15 << 20;

    final Drawer drawer;

    public BirdLayer(World world, Drawer drawer) {
        super(world);
        this.drawer = drawer;
    }

    @Override
    protected void entityInit() {}

    @Override
    public void onUpdate() {}

    @Override
    public boolean isInRangeToRender3d(double x, double y, double z) {
        return true;
    }

    /** Angelica skips entities in hidden chunks, but always draws ones with this box. */
    @Override
    public AxisAlignedBB getBoundingBox() {
        return TileEntity.INFINITE_EXTENT_AABB;
    }

    /** The same light that Distant Horizons gives the distant birds. */
    @Override
    public int getBrightnessForRender(float partialTicks) {
        return FULL_SKY_LIGHT;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {}

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {}
}
