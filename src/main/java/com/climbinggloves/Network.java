package com.climbinggloves;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.PacketDistributor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class Network {
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ClimbingGloves.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    /** Клиент шлёт это каждый тик, пока игрок висит. */
    public static class Hanging { }

    public record Rope(boolean on, BlockPos pos) { }

    public static void sendRope(ServerPlayer player, BlockPos pos) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new Rope(pos != null, pos == null ? BlockPos.ZERO : pos));
    }

    public static void register() {
        CHANNEL.registerMessage(1, Rope.class,
                (msg, buf) -> { buf.writeBoolean(msg.on()); buf.writeBlockPos(msg.pos()); },
                buf -> new Rope(buf.readBoolean(), buf.readBlockPos()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClimbClient.setRope(msg.on() ? msg.pos() : null)));
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(0, Hanging.class, (msg, buf) -> { }, buf -> new Hanging(), (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null) return;
                ItemStack stack = player.getMainHandItem();
                InteractionHand hand = InteractionHand.MAIN_HAND;
                if (!(stack.getItem() instanceof GloveItem)) {
                    stack = player.getOffhandItem();
                    hand = InteractionHand.OFF_HAND;
                }
                player.fallDistance = 0;
                if (!(stack.getItem() instanceof GloveItem glove)) return;
                InteractionHand used = hand;
                int wear = glove.type == GloveType.MUD && player.level().isRainingAt(player.blockPosition()) ? 4 : 1;
                int ticks = player.getPersistentData().getInt("climbTicks") + 1;
                if (ticks >= 40) {
                    ticks = 0;
                    stack.hurtAndBreak(wear, player, p -> p.broadcastBreakEvent(used));
                }
                player.getPersistentData().putInt("climbTicks", ticks);
            });
            ctx.get().setPacketHandled(true);
        });
    }
}
