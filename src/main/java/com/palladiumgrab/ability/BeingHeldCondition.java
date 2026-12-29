package com.palladiumgrab.ability;

import com.google.gson.JsonObject;
import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabManager;
import net.threetag.palladium.condition.Condition;
import net.threetag.palladium.condition.ConditionSerializer;
import net.threetag.palladium.util.context.DataContext;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.PalladiumProperty;

/** True while someone else is holding this entity. Useful for turning off powers, or for ones that help them escape. */
public class BeingHeldCondition extends Condition {

    private final float minEscape;

    public BeingHeldCondition(float minEscape) {
        this.minEscape = minEscape;
    }

    @Override
    public boolean active(DataContext context) {
        var hold = context.getEntity() == null ? null : GrabLinked.hold(context.getEntity());
        return hold != null && GrabManager.getEscapeProgress(hold.grabber) >= this.minEscape;
    }

    @Override
    public ConditionSerializer getSerializer() {
        return GrabAbilities.BEING_HELD.get();
    }

    public static class Serializer extends ConditionSerializer {

        public static final PalladiumProperty<Float> MIN_ESCAPE = new FloatProperty("min_escape").configurable("Only counts once they are this close to breaking free. 0 is not at all, 1 is free");

        public Serializer() {
            this.withProperty(MIN_ESCAPE, 0F);
        }

        @Override
        public Condition make(JsonObject json) {
            return new BeingHeldCondition(this.getProperty(json, MIN_ESCAPE));
        }

        @Override
        public String getDocumentationDescription() {
            return "Checks if the entity is being held by someone's grab.";
        }
    }
}
