package com.palladiumgrab.grab;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Tells clients to play an effect file.
 *
 * @param direction which way the hit or throw goes
 * @param strength  0 to 1
 * @param color     used by the parts of the effect that are set to "glow"
 */
public record EffectInfo(ResourceLocation effect, Vec3 pos, Vec3 direction, float strength, int color) {

    public static final int WHITE = 0xFFFFFF;

    void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(this.effect);
        buf.writeDouble(this.pos.x).writeDouble(this.pos.y).writeDouble(this.pos.z);
        buf.writeFloat((float) this.direction.x).writeFloat((float) this.direction.y).writeFloat((float) this.direction.z);
        buf.writeFloat(this.strength);
        buf.writeInt(this.color);
    }

    public static EffectInfo read(FriendlyByteBuf buf) {
        return new EffectInfo(buf.readResourceLocation(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readFloat(), buf.readInt());
    }
}
