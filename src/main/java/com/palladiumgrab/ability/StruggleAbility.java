package com.palladiumgrab.ability;

import com.palladiumgrab.grab.GrabManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.threetag.palladium.power.IPowerHolder;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.util.icon.ItemIcon;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.PalladiumProperty;

/** For the one being held: a way out that a pack maker can put behind any key, cooldown or condition. */
public class StruggleAbility extends Ability {

    public static final PalladiumProperty<Float> PRESSES = new FloatProperty("presses").configurable("How much closer this gets them to breaking free, counted in jump presses. Use a high number to break free right away");

    public StruggleAbility() {
        this.withProperty(ICON, new ItemIcon(Items.CHAIN));
        this.withProperty(PRESSES, 1F);
    }

    @Override
    public void firstTick(LivingEntity entity, AbilityInstance entry, IPowerHolder holder, boolean enabled) {
        if (enabled && !entity.level().isClientSide) {
            GrabManager.struggle(entity, entry.getProperty(PRESSES));
        }
    }

    @Override
    public String getDocumentationDescription() {
        return "Helps someone who is being held to break free. Does nothing against a grab with 0 escape_presses.";
    }
}
