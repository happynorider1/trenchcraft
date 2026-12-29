package com.trenchcraft.network;

import com.trenchcraft.TrenchCraftMod;
import com.trenchcraft.item.FirearmItem;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;

public class ModNetworking {
    public record FireGunPayload(float yaw, float pitch, boolean isAiming) implements CustomPayload {
        public static final Id<FireGunPayload> ID = new Id<>(TrenchCraftMod.id("fire_gun"));
        public static final PacketCodec<PacketByteBuf, FireGunPayload> CODEC = PacketCodec.of(
                (val, buf) -> {
                    buf.writeFloat(val.yaw());
                    buf.writeFloat(val.pitch());
                    buf.writeBoolean(val.isAiming());
                },
                buf -> new FireGunPayload(buf.readFloat(), buf.readFloat(), buf.readBoolean())
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record ReloadGunPayload(boolean trigger) implements CustomPayload {
        public static final Id<ReloadGunPayload> ID = new Id<>(TrenchCraftMod.id("reload_gun"));
        public static final PacketCodec<PacketByteBuf, ReloadGunPayload> CODEC = PacketCodec.of(
                (val, buf) -> buf.writeBoolean(val.trigger()),
                buf -> new ReloadGunPayload(buf.readBoolean())
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record ShotFeedbackPayload(
            String weaponId,
            boolean isReload,
            boolean emptyClick,
            int ammo,
            int maxAmmo,
            int reloadTicks,
            boolean hitEntity,
            boolean headshot,
            float damageDealt,
            float recoilPitch
    ) implements CustomPayload {
        public static final Id<ShotFeedbackPayload> ID = new Id<>(TrenchCraftMod.id("shot_feedback"));
        public static final PacketCodec<PacketByteBuf, ShotFeedbackPayload> CODEC = PacketCodec.of(
                (val, buf) -> {
                    buf.writeString(val.weaponId());
                    buf.writeBoolean(val.isReload());
                    buf.writeBoolean(val.emptyClick());
                    buf.writeInt(val.ammo());
                    buf.writeInt(val.maxAmmo());
                    buf.writeInt(val.reloadTicks());
                    buf.writeBoolean(val.hitEntity());
                    buf.writeBoolean(val.headshot());
                    buf.writeFloat(val.damageDealt());
                    buf.writeFloat(val.recoilPitch());
                },
                buf -> new ShotFeedbackPayload(
                        buf.readString(),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readInt(),
                        buf.readInt(),
                        buf.readInt(),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readFloat(),
                        buf.readFloat()
                )
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void registerPayloads() {
        PayloadTypeRegistry.playC2S().register(FireGunPayload.ID, FireGunPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ReloadGunPayload.ID, ReloadGunPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ShotFeedbackPayload.ID, ShotFeedbackPayload.CODEC);
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(FireGunPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> {
                ItemStack stack = player.getMainHandStack();
                if (stack.getItem() instanceof FirearmItem firearm) {
                    firearm.fireServer(player, Hand.MAIN_HAND, payload.yaw(), payload.pitch(), payload.isAiming());
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ReloadGunPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> {
                ItemStack stack = player.getMainHandStack();
                if (stack.getItem() instanceof FirearmItem firearm) {
                    firearm.reloadServer(player, Hand.MAIN_HAND);
                }
            });
        });
    }
}
