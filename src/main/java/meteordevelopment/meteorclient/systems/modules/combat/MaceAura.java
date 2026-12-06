/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules.combat;

import meteordevelopment.meteorclient.events.entity.player.AttackEntityEvent;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class MaceAura extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> fallHeight = sgGeneral.add(new IntSetting.Builder()
        .name("fall-height")
        .description("Maximum unobstructed height used to amplify a mace hit.")
        .defaultValue(22)
        .range(1, 170)
        .sliderMax(80)
        .build()
    );

    public MaceAura() {
        super(Categories.Combat, "mace-aura", "Applies an unobstructed simulated fall height when attacking with a mace.");
    }

    @EventHandler
    private void onAttackEntity(AttackEntityEvent event) {
        if (mc.player == null || mc.level == null || mc.player.connection == null) return;
        if (!mc.player.getMainHandItem().is(Items.MACE)) return;

        int height = determineHeight();

        if (height > 10) {
            int packetsRequired = (int) Math.ceil(Math.abs(height / 10.0));
            for (int i = 0; i < packetsRequired; i++) {
                mc.player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(false, mc.player.horizontalCollision));
            }
        } else {
            // Shorter offsets need extra status updates to keep horizontal movement stable.
            for (int i = 0; i < 2; i++) {
                mc.player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(mc.player.onGround(), mc.player.horizontalCollision));
            }
        }

        Vec3 originalPosition = mc.player.position();
        Vec3 elevatedPosition = originalPosition.add(0.0, height, 0.0);

        mc.player.connection.send(new ServerboundMovePlayerPacket.Pos(
            elevatedPosition.x, elevatedPosition.y, elevatedPosition.z,
            false, mc.player.horizontalCollision
        ));
        mc.player.connection.send(new ServerboundMovePlayerPacket.Pos(
            originalPosition.x, originalPosition.y, originalPosition.z,
            false, mc.player.horizontalCollision
        ));
    }

    private int determineHeight() {
        AABB playerBox = mc.player.getBoundingBox();

        for (int height = fallHeight.get(); height >= 1; height--) {
            AABB candidateBox = playerBox.move(0.0, height, 0.0);
            boolean obstructed = mc.level.getBlockCollisions(mc.player, candidateBox).iterator().hasNext();

            if (!obstructed) return height;
        }

        return 0;
    }
}
