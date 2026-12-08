/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules.player;

import com.mojang.blaze3d.platform.InputConstants;
import meteordevelopment.meteorclient.events.meteor.KeyInputEvent;
import meteordevelopment.meteorclient.events.meteor.MouseClickEvent;
import meteordevelopment.meteorclient.settings.KeybindSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.misc.input.KeyAction;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;

public class PearlThrow extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Keybind> trigger = sgGeneral.add(new KeybindSetting.Builder()
        .name("trigger-key")
        .description("Key or mouse button that throws an ender pearl from your inventory.")
        .defaultValue(Keybind.fromKey(InputConstants.KEY_G))
        .build()
    );

    public PearlThrow() {
        super(Categories.Player, "pearl-throw", "Throws an ender pearl from your hotbar or inventory with a keybind.");
    }

    @EventHandler
    private void onKeyInput(KeyInputEvent event) {
        if (event.action != KeyAction.Press || mc.gui.screen() != null || !trigger.get().matches(event.input)) return;
        throwPearl();
    }

    @EventHandler
    private void onMouseClick(MouseClickEvent event) {
        if (event.action != KeyAction.Press || mc.gui.screen() != null || !trigger.get().matches(event.input)) return;
        throwPearl();
    }

    private void throwPearl() {
        if (mc.player == null || mc.gameMode == null) return;

        FindItemResult pearl = InvUtils.findInHotbar(Items.ENDER_PEARL);
        if (!pearl.found()) pearl = InvUtils.find(Items.ENDER_PEARL);

        if (!pearl.found()) {
            warning("No ender pearl found in your inventory.");
            return;
        }

        if (pearl.isOffhand()) {
            mc.gameMode.useItem(mc.player, InteractionHand.OFF_HAND);
            return;
        }

        int selectedSlot = mc.player.getInventory().getSelectedSlot();

        if (pearl.isMainHand()) {
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        } else if (pearl.isHotbar()) {
            if (!InvUtils.swap(pearl.slot(), true)) return;

            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            InvUtils.swapBack();
        } else if (pearl.isMain()) {
            InvUtils.quickSwap().fromHotbar(selectedSlot).to(pearl.slot());

            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);

            InvUtils.quickSwap().fromHotbar(selectedSlot).to(pearl.slot());
        } else {
            warning("The ender pearl is not in a usable inventory slot.");
        }
    }
}
