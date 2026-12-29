package com.palladiumgrab.grab;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** What clients need to know to draw a grab. */
public record GrabInfo(ResourceLocation animation, int ticks, GrabStyle style, float distance, boolean canAttack, boolean glow, int color) {

    void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(this.animation);
        buf.writeVarInt(this.ticks);
        buf.writeEnum(this.style);
        buf.writeFloat(this.distance);
        buf.writeBoolean(this.canAttack);
        buf.writeBoolean(this.glow);
        buf.writeInt(this.color);
    }

    public static GrabInfo read(FriendlyByteBuf buf) {
        return new GrabInfo(buf.readResourceLocation(), buf.readVarInt(), buf.readEnum(GrabStyle.class), buf.readFloat(),
                buf.readBoolean(), buf.readBoolean(), buf.readInt());
    }
}
