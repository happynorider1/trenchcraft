package com.trenchcraft.client;

import com.trenchcraft.item.FirearmItem;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.ItemStack;

public class FirearmHudOverlay implements HudRenderCallback {
    @Override
    public void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.currentScreen != null) return;
        ItemStack stack = client.player.getMainHandStack();
        if (!(stack.getItem() instanceof FirearmItem firearm)) return;

        FirearmItem.FirearmSpec spec = firearm.getSpec();
        int w = context.getScaledWindowWidth();
        int h = context.getScaledWindowHeight();
        int cx = w / 2;
        int cy = h / 2;
        TextRenderer tr = client.textRenderer;

        // 1. Dynamic subtle hipfire crosshair (collapses into crisp pinpoint dot during ADS)
        float ads = FirearmAnimState.adsProgress;
        if (ads < 0.7f) {
            int gap = Math.round(5 + FirearmAnimState.recoilZ * 26f);
            int len = 4;
            int col = 0xE8F3E8D2;
            context.fill(cx - gap - len, cy, cx - gap, cy + 1, col);
            context.fill(cx + gap + 1, cy, cx + gap + 1 + len, cy + 1, col);
            context.fill(cx, cy - gap - len, cx + 1, cy - gap, col);
            context.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + len, col);
        } else {
            context.fill(cx, cy, cx + 1, cy + 1, 0xFFFFE59A);
        }

        // 2. BF1 Hit marker X + headshot indicator
        if (FirearmAnimState.hitMarkerTimer > 0f) {
            boolean hs = FirearmAnimState.hitMarkerHeadshot;
            int hmCol = hs ? 0xFFFF5533 : 0xFFFFFFFF;
            for (int d = 4; d <= 9; d++) {
                context.fill(cx - d, cy - d, cx - d + 1, cy - d + 1, hmCol);
                context.fill(cx + d, cy - d, cx + d + 1, cy - d + 1, hmCol);
                context.fill(cx - d, cy + d, cx - d + 1, cy + d + 1, hmCol);
                context.fill(cx + d, cy + d, cx + d + 1, cy + d + 1, hmCol);
            }
            String tag = hs ? String.format("爆头! -%.1f", FirearmAnimState.hitMarkerDamage)
                    : String.format("-%.1f", FirearmAnimState.hitMarkerDamage);
            int tw = tr.getWidth(tag);
            context.drawTextWithShadow(tr, tag, cx - tw / 2, cy + 14, hs ? 0xFFFFAA33 : 0xFFEBE4D6);
        }

        // 3. Tactical bottom-right weapon ammo card & reload progress bar
        int ammo = firearm.getAmmo(stack);
        int maxAmmo = spec.magSize();
        int boxW = 138;
        int boxH = 44;
        int bx = w - boxW - 14;
        int by = h - boxH - 14;

        context.fill(bx, by, bx + boxW, by + boxH, 0xAA111315);
        context.fill(bx, by, bx + 2, by + boxH, ammo == 0 ? 0xFFE05246 : 0xFFC89B54);

        context.drawTextWithShadow(tr, spec.displayName(), bx + 8, by + 6, 0xFFC89B54);

        String ammoStr = ammo + " / " + maxAmmo;
        int ammoCol = ammo == 0 ? 0xFFFF5555 : (ammo <= Math.max(2, maxAmmo / 4) ? 0xFFFFC14D : 0xFFF3EFE6);
        context.drawTextWithShadow(tr, ammoStr, bx + 8, by + 18, ammoCol);

        if (FirearmAnimState.isReloading) {
            float p = FirearmAnimState.getReloadProgress();
            int barW = boxW - 16;
            context.fill(bx + 8, by + 32, bx + 8 + barW, by + 36, 0x66FFFFFF);
            context.fill(bx + 8, by + 32, bx + 8 + Math.round(barW * p), by + 36, 0xFFC89B54);
        } else {
            String hint = "[右键]开火 [左键/V]机瞄 [R]换弹";
            int hw = tr.getWidth(hint);
            context.drawTextWithShadow(tr, hint, w - hw - 14, by - 12, 0xB8CFCAC0);
        }
    }
}
