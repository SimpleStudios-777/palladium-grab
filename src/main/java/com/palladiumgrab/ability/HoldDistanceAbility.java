package com.palladiumgrab.ability;

import com.palladiumgrab.grab.GrabMoves;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.util.icon.ItemIcon;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.PalladiumProperty;

/** Moves a telekinesis victim closer or farther. */
public class HoldDistanceAbility extends HeldMoveAbility {

    public static final PalladiumProperty<Float> SPEED = new FloatProperty("speed").configurable("Blocks per tick. Above 0 moves the victim away, below 0 pulls them closer");

    public HoldDistanceAbility() {
        this.withProperty(ICON, new ItemIcon(Items.ENDER_PEARL));
        this.withProperty(SPEED, 0.25F);
    }

    @Override
    protected void use(ServerPlayer player, AbilityInstance entry) {
        GrabMoves.changeDistance(player, entry.getProperty(SPEED));
    }

    @Override
    public String getDocumentationDescription() {
        return "Moves the entity you are holding with telekinesis closer or farther.";
    }
}
