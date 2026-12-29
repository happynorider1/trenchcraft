package com.trenchcraft.client;

import net.minecraft.util.math.MathHelper;

/**
 * Shared client-side spring physics and animation timeline for smooth 60–240 FPS
 * recoil kick, muzzle climb, bolt cycling, slide blowback, reload tilt/mag-swap,
 * SMLE top stripper clip feed, ADS iron-sight alignment, and hit marker feedback.
 */
public class FirearmAnimState {
    public static float recoilZ = 0f;
    public static float recoilPitch = 0f;
    public static float recoilRoll = 0f;
    public static float boltProgress = 0f;
    public static float slideProgress = 0f;
    public static float hammerProgress = 0f;
    public static float triggerPull = 0f;
    public static float muzzleFlash = 0f;

    public static boolean isReloading = false;
    public static float reloadTimer = 0f;
    public static float reloadDuration = 1.6f;

    public static boolean adsToggled = false;
    public static boolean isAiming = false;
    public static float adsProgress = 0f;

    public static int hudAmmo = 0;
    public static int hudMaxAmmo = 0;
    public static String hudWeaponId = "";
    public static String hudWeaponName = "";

    public static float hitMarkerTimer = 0f;
    public static boolean hitMarkerHeadshot = false;
    public static float hitMarkerDamage = 0f;
    public static float emptyShakeTimer = 0f;

    private static long lastNano = System.nanoTime();
    private static float bobPhase = 0f;
    public static float walkBob = 0f;
    public static float walkBobX = 0f;
    public static float walkBobY = 0f;

    public static void triggerShot(String weaponId, float kick) {
        recoilZ = Math.min(0.45f, recoilZ + 0.14f + kick * 0.045f);
        recoilPitch = Math.min(18f, recoilPitch + 4.2f + kick * 2.1f);
        recoilRoll = (Math.random() > 0.5 ? 1f : -1f) * (1.4f + kick * 0.6f);
        muzzleFlash = 1.0f;
        triggerPull = 1.0f;

        if ("smle_mkiii".equals(weaponId)) {
            boltProgress = 1.0f;
        } else if ("mp18_trench".equals(weaponId)) {
            boltProgress = 0.72f;
        } else {
            slideProgress = 1.0f;
            hammerProgress = 1.0f;
        }
    }

    public static void triggerReload(int ticks) {
        isReloading = true;
        reloadDuration = Math.max(0.4f, ticks / 20.0f);
        reloadTimer = 0f;
    }

    public static void triggerHit(boolean headshot, float dmg) {
        hitMarkerTimer = 0.35f;
        hitMarkerHeadshot = headshot;
        hitMarkerDamage = dmg;
    }

    public static void triggerEmptyClick() {
        emptyShakeTimer = 0.18f;
    }

    public static float getReloadProgress() {
        if (!isReloading) return 0f;
        return MathHelper.clamp(reloadTimer / reloadDuration, 0f, 1f);
    }

    public static void stepFrame(float moveSpeed) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastNano) / 1_000_000_000.0f));
        lastNano = now;

        // Smooth exponential recovery springs
        float decay = (float) Math.exp(-dt * 12.5);
        recoilZ *= (float) Math.exp(-dt * 11.5);
        recoilPitch *= (float) Math.exp(-dt * 13.0);
        recoilRoll *= decay;
        muzzleFlash = Math.max(0f, muzzleFlash - dt * 15.0f);
        triggerPull = Math.max(0f, triggerPull - dt * 8.0f);
        slideProgress = Math.max(0f, slideProgress - dt * 9.5f);
        hammerProgress = Math.max(0f, hammerProgress - dt * 5.0f);
        boltProgress = Math.max(0f, boltProgress - dt * 1.45f);
        emptyShakeTimer = Math.max(0f, emptyShakeTimer - dt);
        hitMarkerTimer = Math.max(0f, hitMarkerTimer - dt);

        float targetAds = (isAiming && !isReloading) ? 1.0f : 0.0f;
        adsProgress += (targetAds - adsProgress) * (float) (1.0 - Math.exp(-dt * 14.0));

        if (isReloading) {
            reloadTimer += dt;
            if (reloadTimer >= reloadDuration) {
                isReloading = false;
                reloadTimer = 0f;
            }
        }

        // Tactile weapon sway / walk bob (damped cleanly during ADS)
        float bobScale = (1.0f - adsProgress * 0.85f);
        float speedFactor = MathHelper.clamp(moveSpeed * 6.5f, 0.08f, 1.35f);
        bobPhase += dt * (moveSpeed > 0.02f ? 8.5f : 1.4f);
        walkBobX = MathHelper.cos(bobPhase) * 0.012f * speedFactor * bobScale;
        walkBobY = Math.abs(MathHelper.sin(bobPhase)) * 0.014f * speedFactor * bobScale;
        walkBob = walkBobY;
    }
}
