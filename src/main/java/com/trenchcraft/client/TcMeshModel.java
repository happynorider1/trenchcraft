package com.trenchcraft.client;

import com.trenchcraft.TrenchCraftMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads and renders high-detail binary sculpted CAD weapon meshes (.tcmesh) baked
 * directly from the TrenchCraft 3D studio with procedural material colors and
 * animated part IDs (body, bolt, slide, magazine, hammer, trigger, ammo clip).
 */
public class TcMeshModel {
    public static class Tri {
        public final int partId;
        public final boolean emissive;
        public final int r, g, b;
        public final float x0, y0, z0;
        public final float x1, y1, z1;
        public final float x2, y2, z2;
        public final float nx, ny, nz;

        public Tri(int partId, boolean emissive, int r, int g, int b,
                   float x0, float y0, float z0,
                   float x1, float y1, float z1,
                   float x2, float y2, float z2,
                   float nx, float ny, float nz) {
            this.partId = partId;
            this.emissive = emissive;
            this.r = r;
            this.g = g;
            this.b = b;
            this.x0 = x0; this.y0 = y0; this.z0 = z0;
            this.x1 = x1; this.y1 = y1; this.z1 = z1;
            this.x2 = x2; this.y2 = y2; this.z2 = z2;
            this.nx = nx; this.ny = ny; this.nz = nz;
        }
    }

    public final float muzzleX, muzzleY, muzzleZ;
    public final float sightLineY;
    public final float adsCamX;
    public final Tri[][] partLit;
    public final Tri[][] partEmissive;

    private static final Map<String, TcMeshModel> CACHE = new HashMap<>();
    private static Identifier whiteTexId = null;

    private TcMeshModel(float muzzleX, float muzzleY, float muzzleZ,
                        float sightLineY, float adsCamX,
                        Tri[][] partLit, Tri[][] partEmissive) {
        this.muzzleX = muzzleX;
        this.muzzleY = muzzleY;
        this.muzzleZ = muzzleZ;
        this.sightLineY = sightLineY;
        this.adsCamX = adsCamX;
        this.partLit = partLit;
        this.partEmissive = partEmissive;
    }

    public static Identifier getWhiteTexture() {
        if (whiteTexId == null) {
            NativeImage img = new NativeImage(1, 1, false);
            img.setColor(0, 0, 0xFFFFFFFF);
            NativeImageBackedTexture tex = new NativeImageBackedTexture(img);
            whiteTexId = TrenchCraftMod.id("dynamic/white");
            MinecraftClient.getInstance().getTextureManager().registerTexture(whiteTexId, tex);
        }
        return whiteTexId;
    }

    public static TcMeshModel get(String weaponId) {
        if (CACHE.containsKey(weaponId)) return CACHE.get(weaponId);
        TcMeshModel loaded = load(weaponId);
        CACHE.put(weaponId, loaded);
        return loaded;
    }

    @SuppressWarnings("unchecked")
    private static TcMeshModel load(String weaponId) {
        Identifier resId = TrenchCraftMod.id("models/tcmesh/" + weaponId + ".tcmesh");
        Optional<Resource> opt = MinecraftClient.getInstance().getResourceManager().getResource(resId);
        if (opt.isEmpty()) {
            TrenchCraftMod.LOGGER.error("Missing TrenchCraft mesh resource: {}", resId);
            return null;
        }
        try (InputStream raw = opt.get().getInputStream();
             DataInputStream in = new DataInputStream(new BufferedInputStream(raw))) {
            byte b0 = in.readByte();
            byte b1 = in.readByte();
            byte b2 = in.readByte();
            byte b3 = in.readByte();
            if (b0 != 'T' || b1 != 'C' || b2 != 'M' || b3 != '1') {
                TrenchCraftMod.LOGGER.error("Invalid magic header in {}", resId);
                return null;
            }
            float mx = in.readFloat();
            float my = in.readFloat();
            float mz = in.readFloat();
            in.readFloat(); // ejectionX
            in.readFloat(); // ejectionY
            in.readFloat(); // ejectionZ
            float sightY = in.readFloat();
            float adsX = in.readFloat();
            int triCount = in.readInt();

            List<Tri>[] litBuckets = new ArrayList[7];
            List<Tri>[] emBuckets = new ArrayList[7];
            for (int p = 0; p < 7; p++) {
                litBuckets[p] = new ArrayList<>();
                emBuckets[p] = new ArrayList<>();
            }

            for (int i = 0; i < triCount; i++) {
                int partId = in.readUnsignedByte();
                boolean emissive = in.readUnsignedByte() != 0;
                int r = in.readUnsignedByte();
                int g = in.readUnsignedByte();
                int b = in.readUnsignedByte();
                float x0 = in.readFloat(), y0 = in.readFloat(), z0 = in.readFloat();
                float x1 = in.readFloat(), y1 = in.readFloat(), z1 = in.readFloat();
                float x2 = in.readFloat(), y2 = in.readFloat(), z2 = in.readFloat();
                float nx = in.readFloat(), ny = in.readFloat(), nz = in.readFloat();
                if (partId < 0 || partId > 6) partId = 0;
                Tri tri = new Tri(partId, emissive, r, g, b, x0, y0, z0, x1, y1, z1, x2, y2, z2, nx, ny, nz);
                if (emissive) emBuckets[partId].add(tri);
                else litBuckets[partId].add(tri);
            }

            Tri[][] litArr = new Tri[7][];
            Tri[][] emArr = new Tri[7][];
            for (int p = 0; p < 7; p++) {
                litArr[p] = litBuckets[p].toArray(new Tri[0]);
                emArr[p] = emBuckets[p].toArray(new Tri[0]);
            }
            return new TcMeshModel(mx, my, mz, sightY, adsX, litArr, emArr);
        } catch (Exception e) {
            TrenchCraftMod.LOGGER.error("Failed to load mesh {}: {}", resId, e.getMessage());
            return null;
        }
    }

    public void renderPart(int partId, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
        Tri[] lit = partLit[partId];
        Tri[] em = partEmissive[partId];
        if (lit.length == 0 && em.length == 0) return;

        Identifier white = getWhiteTexture();
        MatrixStack.Entry entry = matrices.peek();

        if (lit.length > 0) {
            VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(white));
            for (Tri t : lit) {
                emitTri(vc, entry, t, light, overlay);
            }
        }
        if (em.length > 0) {
            VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(white));
            int fullLight = LightmapTextureManager.MAX_LIGHT_COORDINATE;
            for (Tri t : em) {
                emitTri(vc, entry, t, fullLight, OverlayTexture.DEFAULT_UV);
            }
        }
    }

    private static void emitTri(VertexConsumer vc, MatrixStack.Entry entry, Tri t, int light, int overlay) {
        // Minecraft 1.21.1 entity layers expect QUADS; repeat last vertex to form a clean triangle
        vc.vertex(entry.getPositionMatrix(), t.x0, t.y0, t.z0).color(t.r, t.g, t.b, 255).texture(0f, 0f).overlay(overlay).light(light).normal(entry, t.nx, t.ny, t.nz);
        vc.vertex(entry.getPositionMatrix(), t.x1, t.y1, t.z1).color(t.r, t.g, t.b, 255).texture(0f, 0f).overlay(overlay).light(light).normal(entry, t.nx, t.ny, t.nz);
        vc.vertex(entry.getPositionMatrix(), t.x2, t.y2, t.z2).color(t.r, t.g, t.b, 255).texture(0f, 0f).overlay(overlay).light(light).normal(entry, t.nx, t.ny, t.nz);
        vc.vertex(entry.getPositionMatrix(), t.x2, t.y2, t.z2).color(t.r, t.g, t.b, 255).texture(0f, 0f).overlay(overlay).light(light).normal(entry, t.nx, t.ny, t.nz);
    }

    public void renderMuzzleFlash(float intensity, MatrixStack matrices, VertexConsumerProvider consumers) {
        if (intensity <= 0.01f) return;
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(getWhiteTexture()));
        MatrixStack.Entry entry = matrices.peek();
        int fullLight = LightmapTextureManager.MAX_LIGHT_COORDINATE;
        int alpha = Math.min(255, (int) (intensity * 235f));
        float len = 0.55f + intensity * 0.45f;
        float w = 0.14f + intensity * 0.16f;

        matrices.push();
        matrices.translate(muzzleX + 0.04f, muzzleY, muzzleZ);
        // Star-cross flash blades extending forward along +X
        emitQuad(vc, entry, 0, -w, 0, 0, w, 0, len, 0.02f, 0, len, -0.02f, 0, 255, 224, 115, alpha, fullLight);
        emitQuad(vc, entry, 0, 0, -w, 0, 0, w, len, 0, 0.02f, len, 0, -0.02f, 255, 198, 72, alpha, fullLight);
        // Bright white-hot core
        float cw = w * 0.55f;
        emitQuad(vc, entry, -0.02f, -cw, -cw, -0.02f, cw, -cw, 0.16f, cw, cw, 0.16f, -cw, cw, 255, 250, 210, alpha, fullLight);
        matrices.pop();
    }

    private static void emitQuad(VertexConsumer vc, MatrixStack.Entry entry,
                                 float x0, float y0, float z0,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 int r, int g, int b, int a, int light) {
        vc.vertex(entry.getPositionMatrix(), x0, y0, z0).color(r, g, b, a).texture(0f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry.getPositionMatrix(), x1, y1, z1).color(r, g, b, a).texture(0f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry.getPositionMatrix(), x2, y2, z2).color(r, g, b, a).texture(0f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry.getPositionMatrix(), x3, y3, z3).color(r, g, b, a).texture(0f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, 0f, 1f, 0f);
    }
}
