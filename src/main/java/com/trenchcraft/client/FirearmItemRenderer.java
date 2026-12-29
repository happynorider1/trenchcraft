package com.trenchcraft.client;

import com.trenchcraft.item.FirearmItem;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public class FirearmItemRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
    @Override
    public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                       VertexConsumerProvider consumers, int light, int overlay) {
        if (!(stack.getItem() instanceof FirearmItem firearm)) return;
        String id = firearm.getSpec().id();
        TcMeshModel mesh = TcMeshModel.get(id);
        if (mesh == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        float moveSpeed = 0f;
        if (client.player != null) {
            double dx = client.player.getVelocity().x;
            double dz = client.player.getVelocity().z;
            moveSpeed = (float) Math.sqrt(dx * dx + dz * dz);
        }

        if (mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND
                || mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND) {
            FirearmAnimState.stepFrame(moveSpeed);
        }

        matrices.push();
        // Undo ItemRenderer's -0.5 centering shift for builtin/entity models
        matrices.translate(0.5f, 0.5f, 0.5f);

        boolean firstPerson = mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND
                || mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND;
        boolean animate = firstPerson && client.player != null && client.player.getMainHandStack() == stack;

        float scale = switch (id) {
            case "smle_mkiii" -> 0.36f;
            case "mp18_trench" -> 0.34f;
            default -> 0.44f;
        };

        switch (mode) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
                float ads = animate ? FirearmAnimState.adsProgress : 0f;
                float rZ = animate ? FirearmAnimState.recoilZ : 0f;
                float rPitch = animate ? FirearmAnimState.recoilPitch : 0f;
                float rRoll = animate ? FirearmAnimState.recoilRoll : 0f;
                float emptyShake = animate && FirearmAnimState.emptyShakeTimer > 0f
                        ? MathHelper.sin(FirearmAnimState.emptyShakeTimer * 55f) * 2.5f : 0f;

                // Reload tilt & drop animation
                float relP = animate ? FirearmAnimState.getReloadProgress() : 0f;
                float relTilt = (float) Math.sin(relP * Math.PI);

                // Cancel vanilla right-hand offset (-0.56, +0.52, +0.72) smoothly as player enters ADS
                float hipX = mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND ? 0.14f : -0.14f;
                float hipY = 0.14f;
                float hipZ = id.equals("m1911") ? -0.02f : -0.10f;
                float adsX = mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND ? 0.56f : -0.56f;
                float adsY = 0.52f - mesh.sightLineY * scale;
                float adsZ = id.equals("m1911") ? 0.24f : (id.equals("mp18_trench") ? 0.34f : 0.40f);

                float tx = MathHelper.lerp(ads, hipX, adsX) + (animate ? FirearmAnimState.walkBobX : 0f) - relTilt * 0.08f;
                float ty = MathHelper.lerp(ads, hipY, adsY) - (animate ? FirearmAnimState.walkBobY : 0f) - relTilt * 0.16f;
                float tz = MathHelper.lerp(ads, hipZ, adsZ) + rZ * (1.0f - ads * 0.45f);

                matrices.translate(tx, ty, tz);

                // Recoil climb & reload roll
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rPitch * (1.0f - ads * 0.38f) - relTilt * 16f));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rRoll + emptyShake + relTilt * 26f));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.lerp(ads, 4.5f, 0f) + relTilt * 14f));

                // Orient CAD +X muzzle straight forward downrange along -Z
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0f));
                matrices.scale(scale, scale, scale);
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                float tpScale = id.equals("m1911") ? 0.46f : 0.34f;
                matrices.translate(0f, 0.04f, -0.06f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0f));
                matrices.scale(tpScale, tpScale, tpScale);
            }
            case GUI -> {
                // Fullbright angled 3D weapon filling the hotbar & creative slot crisply
                light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
                float guiScale = id.equals("m1911") ? 0.62f : (id.equals("mp18_trench") ? 0.30f : 0.25f);
                matrices.translate(0.0f, -0.04f, 0.0f);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(24.0f));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(16.0f));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(14.0f));
                matrices.scale(guiScale, guiScale, guiScale);
            }
            case GROUND -> {
                float gScale = id.equals("m1911") ? 0.40f : 0.25f;
                matrices.translate(0f, 0.05f, 0f);
                matrices.scale(gScale, gScale, gScale);
            }
            default -> {
                float fScale = id.equals("m1911") ? 0.48f : 0.28f;
                matrices.scale(fScale, fScale, fScale);
            }
        }

        // Render all sculpted CAD parts with real per-part mechanical animation
        float bolt = animate ? FirearmAnimState.boltProgress : 0f;
        float slide = animate ? FirearmAnimState.slideProgress : 0f;
        float hammer = animate ? FirearmAnimState.hammerProgress : 0f;
        float trigger = animate ? FirearmAnimState.triggerPull : 0f;
        float relP = animate ? FirearmAnimState.getReloadProgress() : 0f;
        boolean showReloadClip = animate && FirearmAnimState.isReloading && "smle_mkiii".equals(id);

        for (int p = 0; p < 7; p++) {
            // Keep SMLE top 5-round stripper clip strictly hidden unless actively reloading!
            if (p == 6 && !showReloadClip) continue;

            matrices.push();
            if (animate) {
                switch (p) {
                    case 1 -> {
                        // Bolt handle lifts & pulls back (SMLE heavy cycle, MP18 crisp slap)
                        if ("smle_mkiii".equals(id)) {
                            float lift = (float) Math.sin(Math.min(1f, bolt * 2f) * Math.PI);
                            float pull = bolt > 0.15f && bolt < 0.85f ? (float) Math.sin(((bolt - 0.15f) / 0.7f) * Math.PI) : 0f;
                            matrices.translate(-pull * 0.26f, lift * 0.04f, 0f);
                        } else {
                            matrices.translate(-bolt * 0.22f, 0f, 0f);
                        }
                    }
                    case 2 -> {
                        // M1911 slide blows straight back every shot
                        matrices.translate(-slide * 0.24f, 0f, 0f);
                    }
                    case 3 -> {
                        // Magazine drop-out & snap-in during reload (MP18 snail drum & M1911 box mag)
                        if (FirearmAnimState.isReloading && !"smle_mkiii".equals(id)) {
                            float drop = (float) Math.sin(relP * Math.PI);
                            matrices.translate(0f, -drop * 0.55f, 0f);
                        }
                    }
                    case 4 -> {
                        // Hammer cocks/snaps on M1911
                        matrices.translate(-hammer * 0.05f, -hammer * 0.03f, 0f);
                    }
                    case 5 -> {
                        // Trigger pull
                        matrices.translate(-trigger * 0.04f, 0f, 0f);
                    }
                    case 6 -> {
                        // SMLE 5-round brass stripper clip slides cleanly into the charger bridge
                        float feed = MathHelper.clamp((relP - 0.12f) / 0.58f, 0f, 1f);
                        matrices.translate(0f, (1.0f - feed) * 0.34f - (feed > 0.82f ? (feed - 0.82f) * 0.6f : 0f), 0f);
                    }
                }
            }
            mesh.renderPart(p, matrices, consumers, light, overlay);
            matrices.pop();
        }

        // Blazing 3D golden star-burst muzzle flash
        if (animate && FirearmAnimState.muzzleFlash > 0.01f) {
            mesh.renderMuzzleFlash(FirearmAnimState.muzzleFlash, matrices, consumers);
        }

        matrices.pop();
    }
}
