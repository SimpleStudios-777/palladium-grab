package com.palladiumgrab.ability;

import com.google.gson.JsonObject;
import com.palladiumgrab.grab.GrabManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.threetag.palladium.condition.Condition;
import net.threetag.palladium.condition.ConditionSerializer;
import net.threetag.palladium.util.context.DataContext;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.PalladiumProperty;
import net.threetag.palladium.util.property.ResourceLocationProperty;
import org.jetbrains.annotations.Nullable;

/** True while the player holds someone. Can be limited to one kind of grab. */
public class HoldingSomeoneCondition extends Condition {

    @Nullable
    private final ResourceLocation animation;
    private final float minEscape;

    public HoldingSomeoneCondition(@Nullable ResourceLocation animation, float minEscape) {
        this.animation = animation;
        this.minEscape = minEscape;
    }

    @Override
    public boolean active(DataContext context) {
        return context.getEntity() instanceof Player player && GrabManager.isGrabbing(player)
                && (this.animation == null || this.animation.equals(GrabManager.getAnimation(player)))
                && GrabManager.getEscapeProgress(player) >= this.minEscape;
    }

    @Override
    public ConditionSerializer getSerializer() {
        return GrabAbilities.HOLDING_SOMEONE.get();
    }

    public static class Serializer extends ConditionSerializer {

        public static final PalladiumProperty<ResourceLocation> ANIMATION = new ResourceLocationProperty("animation").configurable("Only counts grabs with this animation. Leave it out for any grab");
        public static final PalladiumProperty<Float> MIN_ESCAPE = new FloatProperty("min_escape").configurable("Only counts once the victim is this close to breaking free. 0 is not at all, 1 is free");

        public Serializer() {
            this.withProperty(ANIMATION, null);
            this.withProperty(MIN_ESCAPE, 0F);
        }

        @Override
        public Condition make(JsonObject json) {
            return new HoldingSomeoneCondition(this.getProperty(json, ANIMATION), this.getProperty(json, MIN_ESCAPE));
        }

        @Override
        public String getDocumentationDescription() {
            return "Checks if the player is holding someone with a grab.";
        }
    }
}
