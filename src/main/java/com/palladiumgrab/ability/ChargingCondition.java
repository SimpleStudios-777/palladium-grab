package com.palladiumgrab.ability;

import com.google.gson.JsonObject;
import com.palladiumgrab.grab.GrabMoves;
import net.minecraft.world.entity.player.Player;
import net.threetag.palladium.condition.Condition;
import net.threetag.palladium.condition.ConditionSerializer;
import net.threetag.palladium.util.context.DataContext;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.PalladiumProperty;

/** True while the player charges a push. With the limits, a pack can show its own overlay, sound or particles for each stage. */
public class ChargingCondition extends Condition {

    private final float min, max;

    public ChargingCondition(float min, float max) {
        this.min = min;
        this.max = max;
    }

    @Override
    public boolean active(DataContext context) {
        if (!(context.getEntity() instanceof Player player)) {
            return false;
        }
        float charge = GrabMoves.getCharge(player);
        return charge >= 0F && charge >= this.min && charge <= this.max;
    }

    @Override
    public ConditionSerializer getSerializer() {
        return GrabAbilities.CHARGING.get();
    }

    public static class Serializer extends ConditionSerializer {

        public static final PalladiumProperty<Float> MIN = new FloatProperty("min").configurable("The lowest charge that counts. 0 is none, 1 is full");
        public static final PalladiumProperty<Float> MAX = new FloatProperty("max").configurable("The highest charge that counts");

        public Serializer() {
            this.withProperty(MIN, 0F);
            this.withProperty(MAX, 1F);
        }

        @Override
        public Condition make(JsonObject json) {
            return new ChargingCondition(this.getProperty(json, MIN), this.getProperty(json, MAX));
        }

        @Override
        public String getDocumentationDescription() {
            return "Checks if the player is charging a palladium_grab:push, and how far.";
        }
    }
}
