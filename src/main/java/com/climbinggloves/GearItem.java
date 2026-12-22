package com.climbinggloves;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

public class GearItem extends Item {
    public enum Kind { GRAPPLE, ROPE, CHALK }
    private final Kind kind;

    public GearItem(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (kind == Kind.GRAPPLE) {
            if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClimbClient.fireGrapple());
            else stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            player.getCooldowns().addCooldown(this, 20);
        } else if (kind == Kind.CHALK) {
            if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClimbClient.useChalk());
            else if (!player.isCreative()) stack.shrink(1);
            player.getCooldowns().addCooldown(this, 40);
        } else if (player.isShiftKeyDown() && player instanceof ServerPlayer sp) {
            Network.sendRope(sp, null);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (kind != Kind.ROPE || player == null
                || !ctx.getLevel().getBlockState(ctx.getClickedPos()).is(ClimbingGloves.PITON.get())) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer sp) {
            if (!sp.getInventory().contains(new ItemStack(ClimbingGloves.HARNESS.get()))) {
                sp.displayClientMessage(Component.translatable("climbinggloves.need_harness"), true);
                return InteractionResult.FAIL;
            }
            Network.sendRope(sp, ctx.getClickedPos());
            ctx.getItemInHand().hurtAndBreak(1, sp, p -> p.broadcastBreakEvent(ctx.getHand()));
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }
}
