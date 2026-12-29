package com.palladiumgrab.client.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.threetag.palladium.client.PalladiumKeyMappings;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

    /**
     * Palladium switches ability pages with X, but Minecraft already uses X to load a saved toolbar. Without Forge only one
     * of the two gets the key, and which one depends on the other mods. This lets Palladium see it either way.
     */
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void palladiumGrab$switchPages(long window, int key, int scanCode, int action, int modifiers, CallbackInfo ci) {
        var minecraft = Minecraft.getInstance();
        if (window == minecraft.getWindow().getWindow() && PalladiumKeyMappings.SWITCH_ABILITY_LIST.matches(key, scanCode)
                && (minecraft.screen == null || action == GLFW.GLFW_RELEASE)) {
            PalladiumKeyMappings.SWITCH_ABILITY_LIST.setDown(action != GLFW.GLFW_RELEASE);
        }
    }
}
