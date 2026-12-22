package com.climbinggloves;

import com.mojang.math.Axis;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ClimbingGloves.ID, value = Dist.CLIENT)
public class ClimbClient {
    static final class Hand {
        Vec3 anchor;
        float stamina = 100;
        boolean wasDown;
        boolean locked;   // нужно отпустить кнопку, чтобы схватиться снова
        String label = "";
        float multiplier = 1;
        BlockHitResult hit;
    }

    static final Hand LEFT = new Hand(), RIGHT = new Hand();
    private static boolean jump, keyA, keyD;
    private static Vec3 grapple;
    private static BlockPos rope;
    private static int chalk;

    static GloveType glove() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.isSpectator() || p.getAbilities().flying) return null;
        if (p.getMainHandItem().getItem() instanceof GloveItem g) return g.type;
        return p.getOffhandItem().getItem() instanceof GloveItem g ? g.type : null;
    }

    /** Руки свободны: основная рука пуста или в ней перчатки. */
    static boolean handsFree() {
        LocalPlayer p = Minecraft.getInstance().player;
        return glove() != null && (p.getMainHandItem().isEmpty() || p.getMainHandItem().getItem() instanceof GloveItem);
    }

    static boolean hanging() {
        return LEFT.anchor != null || RIGHT.anchor != null;
    }

    static void setRope(BlockPos pos) {
        rope = pos;
    }

    static void useChalk() {
        chalk = 1200;
        float max = glove() == null ? 100 : glove().stamina();
        LEFT.stamina = Math.min(max, LEFT.stamina + 50);
        RIGHT.stamina = Math.min(max, RIGHT.stamina + 50);
    }

    static void fireGrapple() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p.pick(24.0, 1.0f, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            grapple = hit.getLocation();
        }
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered e) {
        if (handsFree() && (e.isAttack() || e.isUseItem())) {
            e.setSwingHand(false);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent e) {
        Input in = e.getInput();
        Minecraft mc = Minecraft.getInstance();
        jump = in.jumping;
        keyA = mc.options.keyLeft.isDown();
        keyD = mc.options.keyRight.isDown();
        // пока рука вытянута, A и D только хватают
        boolean reaching = handsFree() && (mc.options.keyAttack.isDown() || mc.options.keyUse.isDown());
        if (hanging() || grapple != null) {
            in.forwardImpulse = 0;
            in.jumping = false;
            in.shiftKeyDown = false;
        }
        if (hanging() || grapple != null || reaching) in.leftImpulse = 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.START || e.player != mc.player) return;
        LocalPlayer player = mc.player;
        if (!player.isAlive()) {
            release(LEFT);
            release(RIGHT);
            grapple = null;
            rope = null;
            return;
        }
        if (chalk > 0) chalk--;
        GloveType glove = glove();
        if (glove == null) {
            LEFT.anchor = RIGHT.anchor = null;
        } else {
            boolean both = LEFT.anchor != null && RIGHT.anchor != null;
            updateHand(LEFT, mc.options.keyAttack.isDown(), keyA, player, glove, both);
            updateHand(RIGHT, mc.options.keyUse.isDown(), keyD, player, glove, both);
        }

        boolean hold = false;
        if (hanging()) {
            grapple = null;
            if (jump) {
                double power = player.getItemBySlot(EquipmentSlot.FEET).is(ClimbingGloves.SHOES.get()) ? 0.68 : 0.55;
                Vec3 look = player.getLookAngle();
                player.setDeltaMovement(look.x * 0.45, power, look.z * 0.45);
                release(LEFT);
                release(RIGHT);
                jump = false;
                return;
            }
            // тело само подтягивается к самому высокому зацепу
            Hand top = LEFT.anchor == null || (RIGHT.anchor != null && RIGHT.anchor.y > LEFT.anchor.y) ? RIGHT : LEFT;
            Vec3 out = Vec3.atLowerCornerOf(top.hit.getDirection().getNormal());
            Vec3 target = top.anchor.add(out.scale(0.6)).add(0, -0.2, 0);
            Vec3 move = target.subtract(player.getEyePosition());
            if (move.length() > 0.12) move = move.normalize().scale(0.12);
            double wind = Conditions.wind(player.level(), player.blockPosition());
            double t = player.level().getGameTime() * 0.05;
            double gust = wind * Math.max(0, Math.sin(t * 0.7));
            player.setDeltaMovement(move.add(Math.cos(t * 0.13) * gust, 0, Math.sin(t * 0.13) * gust));
            hold = true;
        } else if (grapple != null) {
            Vec3 to = grapple.subtract(player.getEyePosition());
            if (jump || player.isShiftKeyDown()) {
                grapple = null;
            } else {
                player.setDeltaMovement(to.length() < 1.2 ? Vec3.ZERO : to.normalize().scale(0.45));
                line(player, grapple);
                hold = true;
            }
        }

        if (rope != null) {
            Vec3 point = Vec3.atCenterOf(rope);
            if (!player.level().getBlockState(rope).is(ClimbingGloves.PITON.get()) || player.distanceToSqr(point) > 400) {
                rope = null;
            } else {
                line(player, point);
                Vec3 to = point.subtract(player.position());
                if (to.length() > 8) { // верёвка натянулась
                    Vec3 dir = to.normalize();
                    Vec3 v = player.getDeltaMovement();
                    player.setDeltaMovement(v.subtract(dir.scale(Math.min(0, v.dot(dir)))).add(dir.scale(0.08)));
                    recover(LEFT, player);
                    recover(RIGHT, player);
                    hold = true;
                }
            }
        }

        if (hold) {
            player.fallDistance = 0;
            Network.CHANNEL.sendToServer(new Network.Hanging());
        }
    }

    private static void line(LocalPlayer player, Vec3 to) {
        Vec3 from = player.position().add(0, 1, 0);
        for (int i = 1; i < 8; i++) {
            Vec3 p = from.lerp(to, i / 8.0);
            if (player.tickCount % 2 == 0) player.level().addParticle(ParticleTypes.CRIT, p.x, p.y, p.z, 0, 0, 0);
        }
    }

    private static void updateHand(Hand h, boolean down, boolean grabKey, LocalPlayer player, GloveType glove, boolean both) {
        boolean free = handsFree();
        if (free && h.wasDown && !down) { // отпустил кнопку мыши
            h.anchor = null;
            h.locked = false;
        }
        h.wasDown = free && down;
        if (!down) h.locked = false;

        if (h.anchor == null) {
            recover(h, player);
            if (!free || !down || !grabKey || h.locked || h.stamina < 10) return;
            HitResult result = player.pick(3.0, 1.0f, false);
            if (result instanceof BlockHitResult hit && result.getType() == HitResult.Type.BLOCK
                    && !player.level().getBlockState(hit.getBlockPos())
                    .getCollisionShape(player.level(), hit.getBlockPos()).isEmpty()) {
                h.anchor = hit.getLocation();
                h.hit = hit;
                player.playSound(player.level().getBlockState(hit.getBlockPos()).getSoundType().getStepSound(), 0.8f, 1.0f);
            }
            return;
        }
        if (player.level().getBlockState(h.hit.getBlockPos()).isAir()
                || player.getEyePosition().distanceTo(h.anchor) > 4.0) {
            release(h);
            return;
        }
        Conditions.Result c = Conditions.check(player.level(), h.hit, glove);
        h.label = c.label();
        float m = c.multiplier();
        if (chalk > 0 && m > 1) m = 1 + (m - 1) * 0.5f;
        if (player.getItemBySlot(EquipmentSlot.FEET).is(ClimbingGloves.SHOES.get())) m *= 0.6f;
        if (!player.isCreative() && !player.onGround()) {
            h.stamina -= 0.45f * glove.drain * m * (both ? 1f : 1.8f);
            if (h.stamina <= 0) {
                h.stamina = 0;
                release(h);
            }
        }
    }

    private static void release(Hand h) {
        h.anchor = null;
        h.locked = true;
    }

    private static void recover(Hand h, LocalPlayer player) {
        float max = glove() == null ? 100 : glove().stamina();
        h.stamina = Math.min(max, h.stamina + (player.onGround() ? 3f : 0.6f));
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!handsFree()) return;
        boolean left = mc.options.keyAttack.isDown() || LEFT.anchor != null;
        boolean right = mc.options.keyUse.isDown() || RIGHT.anchor != null;
        if (!left && !right) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND
                || !(mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof PlayerRenderer r)) return;
        for (int side : new int[]{-1, 1}) {
            if (side < 0 ? !left : !right) continue;
            boolean grip = (side < 0 ? LEFT : RIGHT).anchor != null;
            var pose = e.getPoseStack();
            pose.pushPose();
            pose.translate(side * 0.66, grip ? -0.35 : -0.48, -0.1);
            pose.mulPose(Axis.XP.rotationDegrees(grip ? -72 : -84));
            if (side < 0) r.renderLeftHand(pose, e.getMultiBufferSource(), e.getPackedLight(), mc.player);
            else r.renderRightHand(pose, e.getMultiBufferSource(), e.getPackedLight(), mc.player);
            pose.popPose();
        }
    }

    static void drawHud(GuiGraphics g, int width, int height) {
        if (glove() == null) return;
        bar(g, LEFT, width / 2 - 70, height / 2 + 30);
        bar(g, RIGHT, width / 2 + 20, height / 2 + 30);
    }

    private static void bar(GuiGraphics g, Hand h, int x, int y) {
        int color = h.stamina > glove().stamina() / 2 ? 0xFF55DD55 : h.stamina > 20 ? 0xFFEECC33 : 0xFFEE3333;
        g.fill(x - 1, y - 1, x + 51, y + 5, 0x90000000);
        g.fill(x, y, x + (int) (50 * h.stamina / glove().stamina()), y + 4, color);
        if (h.anchor != null && !h.label.isEmpty()) {
            g.drawString(Minecraft.getInstance().font,
                    Component.translatable("climbinggloves.condition." + h.label), x, y + 8, 0xFFFFFF);
        }
    }
}
