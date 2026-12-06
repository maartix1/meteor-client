/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules.combat;

import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.SwingMode;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class MaceAura extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> radius = sgGeneral.add(new DoubleSetting.Builder()
        .name("radius")
        .description("Maximum distance at which Mace Aura selects a target.")
        .defaultValue(5.0)
        .range(0.1, 10.0)
        .sliderMax(10.0)
        .decimalPlaces(1)
        .build()
    );

    private final Setting<Double> height = sgGeneral.add(new DoubleSetting.Builder()
        .name("height")
        .description("Vertical position offset used during the two-stage attack.")
        .defaultValue(100.0)
        .range(1.0, 255.0)
        .sliderMax(255.0)
        .decimalPlaces(0)
        .build()
    );

    private final Setting<Boolean> targetAnimals = sgGeneral.add(new BoolSetting.Builder()
        .name("target-animals")
        .description("Select animals as targets.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> targetMonsters = sgGeneral.add(new BoolSetting.Builder()
        .name("target-monsters")
        .description("Select hostile mobs as targets.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> targetPlayers = sgGeneral.add(new BoolSetting.Builder()
        .name("target-players")
        .description("Select players as targets.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> targetFriends = sgGeneral.add(new BoolSetting.Builder()
        .name("target-friends")
        .description("Allow players on your friends list to be selected.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> triggerOnClick = sgGeneral.add(new BoolSetting.Builder()
        .name("trigger-on-click")
        .description("Only start an attack while the attack key is held.")
        .defaultValue(false)
        .build()
    );

    private LivingEntity selectedTarget;
    private boolean jumped;

    public MaceAura() {
        super(Categories.Combat, "mace-aura", "Selects nearby entities and performs a two-stage mace attack.");
    }

    @Override
    public void onDeactivate() {
        selectedTarget = null;
        jumped = false;
    }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.level == null) {
            selectedTarget = null;
            return;
        }

        float tickDelta = mc.level.tickRateManager().isFrozen() ? 1.0f : event.tickDelta;
        Vec3 playerPosition = interpolatedPosition(mc.player, tickDelta);
        double radiusSquared = radius.get() * radius.get();

        LivingEntity bestTarget = null;
        double bestDistanceSquared = 0.0;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || !(entity instanceof LivingEntity livingEntity)) continue;

            if (entity instanceof Player player) {
                if (!targetPlayers.get()) continue;
                if (!targetFriends.get() && Friends.get().isFriend(player)) continue;
            } else if (entity instanceof Animal) {
                if (!targetAnimals.get()) continue;
            } else if (entity instanceof Enemy) {
                if (!targetMonsters.get()) continue;
            } else {
                continue;
            }

            double distanceSquared = playerPosition.distanceToSqr(interpolatedPosition(entity, tickDelta));
            if (distanceSquared > radiusSquared) continue;

            if (bestTarget == null || distanceSquared < bestDistanceSquared) {
                bestTarget = livingEntity;
                bestDistanceSquared = distanceSquared;
            }
        }

        selectedTarget = bestTarget;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.level == null || mc.player.connection == null || mc.gameMode == null) return;
        if (mc.player.getAttackStrengthScale(0) != 1) return;

        if (!jumped) {
            if (triggerOnClick.get() && !mc.options.keyAttack.isDown()) return;

            LivingEntity target = selectedTarget;
            if (target == null || target.isRemoved() || !target.isAlive()) return;

            sendStatusPackets();

            Vec3 elevatedPosition = mc.player.position().add(0.0, height.get(), 0.0);
            mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(
                elevatedPosition.x, elevatedPosition.y, elevatedPosition.z, false, false
            ));

            jumped = true;
        } else {
            sendStatusPackets();

            Vec3 originalPosition = mc.player.position();
            mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(
                originalPosition.x, originalPosition.y, originalPosition.z, false, false
            ));

            LivingEntity target = selectedTarget;
            if (target != null && !target.isRemoved() && target.isAlive()) {
                mc.gameMode.attack(mc.player, target);
                SwingMode.Both.attackSwing(InteractionHand.MAIN_HAND);
            }

            jumped = false;
        }
    }

    private void sendStatusPackets() {
        int packetsRequired = (int) Math.ceil(Math.abs(height.get() / 10.0));
        for (int i = 0; i < packetsRequired; i++) {
            mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.StatusOnly(false, false));
        }
    }

    private Vec3 interpolatedPosition(Entity entity, float tickDelta) {
        return new Vec3(
            Mth.lerp((double) tickDelta, entity.xOld, entity.getX()),
            Mth.lerp((double) tickDelta, entity.yOld, entity.getY()),
            Mth.lerp((double) tickDelta, entity.zOld, entity.getZ())
        );
    }
}
