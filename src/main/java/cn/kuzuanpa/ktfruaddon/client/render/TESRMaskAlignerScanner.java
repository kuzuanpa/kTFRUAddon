package cn.kuzuanpa.ktfruaddon.client.render;

import cn.kuzuanpa.ktfruaddon.tile.multiblock.machine.MaskAlignerScannerBase;
import cn.kuzuanpa.ktfruaddon.tile.multiblock.machine.MaskAlignerUVPlus;
import cn.kuzuanpa.ktfruaddon.tile.multiblock.parts.ScannerPart;
import gregapi.data.MT;
import gregapi.old.Textures.BlockIcons.CustomIcon;
import gregapi.render.IIconContainer;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;

import static cn.kuzuanpa.ktfruaddon.client.render.ScannerMotion.*;
import static org.lwjgl.opengl.GL11.*;

public final class TESRMaskAlignerScanner extends WorldLitTESR {
    private static final ResourceLocation METAL = new ResourceLocation("ktfruaddon:textures/specialRend/mask_aligner_2.png");
    private static final IIconContainer
            READY = new CustomIcon("machines/maskaligner/1/overlay/front_running"),
            ACTIVE = new CustomIcon("machines/maskaligner/1/overlay/front_active"),
            ITEM = new CustomIcon("machines/multiblockparts/iomanager/0/overlay/side"),
            RETICLE = new CustomIcon(ScannerPart.RETICLE),
            SOURCE = new CustomIcon(ScannerPart.SOURCE),
            POWER = new CustomIcon("machines/multiblockparts/energymodule0/overlay/front"),
            WATER = new CustomIcon(ScannerPart.WATER),
            LASER = new CustomIcon(ScannerPart.LASER),
            LASER_ACTIVE = new CustomIcon("machines/laserabsorbers/electric_laser/overlay_active/front"),
            PUMP = new CustomIcon(ScannerPart.PUMP),
            PUMP_ACTIVE = new CustomIcon("machines/pump/rotation/overlay_active/front");
    private final boolean euv;
    private final WorldLitModel model;
    private final ResourceLocation details;

    public TESRMaskAlignerScanner(boolean euv) {
        this.euv = euv;
        String name = "mask_aligner_" + (euv ? "euv" : "duv");
        model = new WorldLitModel(new ResourceLocation("ktfruaddon:models/" + name + ".obj"));
        details = new ResourceLocation("ktfruaddon:textures/specialRend/" + name + ".png");
    }

    @Override
    protected void renderTileEntity(TileEntity tile, double x, double y, double z, float partial, WorldRenderContext context) {
        MaskAlignerScannerBase scanner = (MaskAlignerScannerBase)tile;
        if (!scanner.checkStructure(false)) return;
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);
        glTranslated(x + .5, y, z + .5);
        glRotatef(scanner.mFacing == 2 ? 180 : scanner.mFacing == 4 ? -90 : scanner.mFacing == 5 ? 90 : 0, 0, 1, 0);
        // OBJ +X is screen-right, -Z goes into the machine.
        glTranslated(euv ? -4.5 : -2.5, 0, .5);
        boolean running = scanner.clientJob && scanner.mActive;
        float t = (scanner.clientTicks + (running ? partial : 0)) % (euv ? 96 : 120);

        bindTexture(METAL);
        if (euv) {
            tint(MT.W.fRGBaSolid);
            model.renderPart(context, "tungsten");
            tint(MT.TungstenSteel.fRGBaSolid);
            model.renderPart(context, "alloy");
        } else {
            tint(MT.Cr.fRGBaSolid);
            model.renderPart(context, "chrome");
        }
        glColor4f(1, 1, 1, 1);
        model.renderPart(context, "base");
        if (euv) chamber(context, scanner.clientJob, t);
        else bridge(context, scanner, t);

        // Overlay triangles share the shell's vertices. Transparent pixels reveal the continuous metal UVs.
        bindTexture(TextureMap.locationBlocksTexture);
        glDepthFunc(GL_LEQUAL);
        IIconContainer front = running ? ACTIVE : scanner.mRunning ? READY : MaskAlignerUVPlus.sOverlayFront;
        model.renderPart(context, "control", false, front.getIcon(0));
        model.renderPart(context, "item", false, (euv ? SOURCE : ITEM).getIcon(0));
        model.renderPart(context, "eu", false, POWER.getIcon(0));
        model.renderPart(context, "reticleTop", false, RETICLE.getIcon(0));
        model.renderPart(context, "lu", false, LASER.getIcon(0));
        if (running) model.renderPart(context, "lu", true, LASER_ACTIVE.getIcon(0));
        if (euv) model.renderPart(context, "pump", false, (running ? PUMP_ACTIVE : PUMP).getIcon(0));
        else if (scanner.immersionHead) model.renderPart(context, "wet", false, WATER.getIcon(0));

        bindTexture(details);
        if (scanner.mRunning && !scanner.clientJob) model.renderPart(context, "ready", true);
        if (!running) return;
        if (euv) chamberLights(context, t);
        else {
            if (scanner.immersionJob && t >= 44 && t <= 92) model.renderPart(context, "film");
            if (lit(t)) model.renderPart(context, scanner.immersionJob ? "slit" : "beam", true);
        }
    }

    private void tint(short[] color) {
        glColor4f(.5f + color[0] / 510f, .5f + color[1] / 510f, .5f + color[2] / 510f, 1);
    }

    private void move(WorldRenderContext c, String group, float x, float y, float depth, boolean lit) {
        glPushMatrix();
        glTranslatef(x, y, -depth);
        model.renderPart(c, group, lit);
        glPopMatrix();
    }

    private void bridge(WorldRenderContext c, MaskAlignerScannerBase tile, float t) {
        float probe = travel(t, 0, 4) - 2 * travel(t, 4, 8) + travel(t, 12, 4);
        move(c, "probe", 1.5f + .33f * probe, 0, 0, false);
        move(c, "reticle", 2.9f + 1.2f * sweep(t), 0, 0, false);
        move(c, "stage", waferX(t), 0, waferZ(t), false);
        move(c, "stage", 3.5f - 2 * exchange(t), 0, 1.5f + separation(t), false);
        if (tile.clientJob && t < 108) move(c, "wafer", waferX(t), 1.3125f, waferZ(t), false);
        if (tile.immersionHead) {
            float down = tile.immersionJob ? travel(t, 40, 4) - travel(t, 92, 5) : 0;
            move(c, "ring", 0, .125f * (1 - down), 0, false);
        }
    }

    private void chamber(WorldRenderContext c, boolean job, float t) {
        float x = 4.25f + .5f * (travel(t, 37, 11) - travel(t, 57, 11));
        move(c, "stage", x, 0, 0, false);
        if (job && t >= 26 && t < 70) move(c, "wafer", x, 2.125f, .5f, false);
        for (int y = 0; y <= 1; y++) {
            float local = y == 1 ? t : t - 80;
            // Retract into the lintel. Translating the entire door would push it through the roof.
            float open = gate(local);
            if (open < .5f) {
                glPushMatrix();
                glTranslatef(0, y + .75f, 0);
                glScalef(1, 1 - 2 * open, 1);
                glTranslatef(0, -.75f, 0);
                model.renderPart(c, "gate");
                glPopMatrix();
            }
            move(c, "fork", 0, y, fork(local), false);
            if (job && (y == 1 ? t >= 8 && t < 26 : t >= 70 && t < 88))
                move(c, "wafer", 6.5f, y + .375f, .5625f + fork(local), false);
        }
    }

    private void chamberLights(WorldRenderContext c, float t) {
        for (int y = 0; y <= 1; y++) {
            if (gate(y == 1 ? t : t - 80) > 0) continue;
            if (inner(t, y == 1)) move(c, "interlock", 0, y, 0, true);
            else {
                for (int i = 0; i < pressure(t, y == 1); i++) move(c, "pressure", .1875f * i, y, 0, true);
            }
        }
        if (t < 28 || t >= 68) return;
        float phase = (t - 28) % 20;
        for (int i = 0; i < pulse(phase); i++) move(c, "pulse", .1875f * i, 0, 0, true);
        if (phase >= 9) model.renderPart(c, "slit", true);
    }
}
