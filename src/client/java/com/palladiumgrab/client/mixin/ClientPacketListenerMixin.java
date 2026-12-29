package com.palladiumgrab.client.mixin;

import com.palladiumgrab.grab.GrabLinked;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    /** "Press Left Shift to Dismount" isn't true for someone who has been grabbed. */
    @Redirect(method = "handleSetEntityPassengersPacket", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;setOverlayMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void palladiumGrab$noDismountHint(Gui gui, Component message, boolean animate) {
        if (GrabLinked.hold(Minecraft.getInstance().player) == null) {
            gui.setOverlayMessage(message, animate);
        }
    }
}
