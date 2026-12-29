package com.trenchcraft.client;

import com.trenchcraft.item.FirearmItem;
import com.trenchcraft.network.ModNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public class FirearmClientController {
    private static KeyBinding reloadKey;
    private static KeyBinding adsKey;
    private static int localCooldown = 0;
    private static boolean prevUsePressed = false;

    public static void register() {
        reloadKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.trenchcraft.reload",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "category.trenchcraft"
        ));
        adsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.trenchcraft.ads",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                "category.trenchcraft"
        ));

        // Receive server shot/reload/hit confirmations to sync HUD, hit markers & animations
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.ShotFeedbackPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                FirearmAnimState.hudWeaponId = payload.weaponId();
                FirearmAnimState.hudAmmo = payload.ammo();
                FirearmAnimState.hudMaxAmmo = payload.maxAmmo();

                if (payload.isReload()) {
                    FirearmAnimState.triggerReload(payload.reloadTicks());
                } else if (payload.emptyClick()) {
                    FirearmAnimState.triggerEmptyClick();
                } else {
                    if (payload.hitEntity()) {
                        FirearmAnimState.triggerHit(payload.headshot(), payload.damageDealt());
                    }
                    // Camera muzzle climb kick
                    if (context.client().player != null) {
                        float adsScale = FirearmAnimState.isAiming ? 0.52f : 1.0f;
                        context.client().player.setPitch(
                                Math.max(-90f, context.client().player.getPitch() - payload.recoilPitch() * 0.9f * adsScale)
                        );
                    }
                }
            });
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (localCooldown > 0) localCooldown--;
            if (client.player == null || client.currentScreen != null) {
                prevUsePressed = false;
                FirearmAnimState.isAiming = false;
                return;
            }

            ItemStack main = client.player.getMainHandStack();
            if (!(main.getItem() instanceof FirearmItem firearm)) {
                prevUsePressed = false;
                FirearmAnimState.isAiming = false;
                FirearmAnimState.adsToggled = false;
                return;
            }

            FirearmItem.FirearmSpec spec = firearm.getSpec();
            FirearmAnimState.hudWeaponId = spec.id();
            FirearmAnimState.hudWeaponName = spec.displayName();
            FirearmAnimState.hudAmmo = firearm.getAmmo(main);
            FirearmAnimState.hudMaxAmmo = spec.magSize();

            // Toggle ADS with V key OR hold Left Mouse Button cleanly
            while (adsKey.wasPressed()) {
                FirearmAnimState.adsToggled = !FirearmAnimState.adsToggled;
            }
            boolean holdLeftAds = client.options.attackKey.isPressed();
            FirearmAnimState.isAiming = holdLeftAds || FirearmAnimState.adsToggled;

            // Drain vanilla attack presses so Left-Click ADS never swings or punches
            while (client.options.attackKey.wasPressed()) {
                // Intentionally consumed
            }

            // Manual reload via R key
            while (reloadKey.wasPressed()) {
                if (!FirearmAnimState.isReloading && firearm.getAmmo(main) < spec.magSize()) {
                    ClientPlayNetworking.send(new ModNetworking.ReloadGunPayload(true));
                }
            }

            // Crisp firing: hold Right-Click for MP18 full-auto, click for SMLE/M1911 semi-auto
            boolean usePressed = client.options.useKey.isPressed();
            boolean shouldTryFire = spec.fullAuto() ? usePressed : (usePressed && !prevUsePressed);
            prevUsePressed = usePressed;

            if (shouldTryFire && localCooldown <= 0 && !FirearmAnimState.isReloading) {
                int currentAmmo = firearm.getAmmo(main);
                if (currentAmmo > 0) {
                    // Instant zero-latency client visual kick & muzzle flash!
                    FirearmAnimState.triggerShot(spec.id(), spec.recoilPitch());
                    localCooldown = spec.cooldownTicks();
                } else {
                    FirearmAnimState.triggerEmptyClick();
                    localCooldown = 6;
                }
                ClientPlayNetworking.send(new ModNetworking.FireGunPayload(
                        client.player.getYaw(),
                        client.player.getPitch(),
                        FirearmAnimState.isAiming
                ));
            }
        });
    }
}
