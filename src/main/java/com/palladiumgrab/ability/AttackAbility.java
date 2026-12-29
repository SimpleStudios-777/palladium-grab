package com.palladiumgrab.ability;

import com.palladiumgrab.grab.AttackSettings;
import com.palladiumgrab.grab.GrabMoves;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.util.icon.ItemIcon;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.IntegerProperty;
import net.threetag.palladium.util.property.PalladiumProperty;
import net.threetag.palladium.util.property.ResourceLocationProperty;
import net.threetag.palladium.util.property.StringArrayProperty;

/** Hits whoever is being held. Keeps going while the key is down if it uses a held condition. */
public class AttackAbility extends HeldMoveAbility {

    public static final PalladiumProperty<String[]> CLIPS = new StringArrayProperty("clips").configurable("Which moves of the grab's animation to play, one after the other. For example [\"punch\", \"hook\"]");
    public static final PalladiumProperty<Float> DAMAGE = new FloatProperty("damage").configurable("Damage per hit");
    public static final PalladiumProperty<Integer> WINDUP = new IntegerProperty("windup").configurable("Ticks before the hit lands. The animation speeds up or slows down to match");
    public static final PalladiumProperty<Integer> RECOVERY = new IntegerProperty("recovery").configurable("Ticks after a hit before the next one can start");
    public static final PalladiumProperty<Float> LAUNCH = new FloatProperty("launch").configurable("Knocks the victim out of the hold at this speed, in blocks per tick. 0 keeps holding them");
    public static final PalladiumProperty<ResourceLocation> EFFECT = new ResourceLocationProperty("effect").configurable("Effect file played where the hit lands. Found in assets/<namespace>/palladium_grab/effects");
    public static final PalladiumProperty<ResourceLocation> SWING_EFFECT = new ResourceLocationProperty("swing_effect").configurable("Effect file played when the attack starts");

    public AttackAbility() {
        this.withProperty(ICON, new ItemIcon(Items.IRON_SWORD));
        var defaults = new AttackSettings();
        this.withProperty(CLIPS, defaults.clips);
        this.withProperty(DAMAGE, defaults.damage);
        this.withProperty(WINDUP, defaults.windup);
        this.withProperty(RECOVERY, defaults.recovery);
        this.withProperty(LAUNCH, defaults.launch);
        this.withProperty(EFFECT, defaults.effect);
        this.withProperty(SWING_EFFECT, defaults.swingEffect);
        ThrowProperties.add(this, 3F);
    }

    @Override
    protected void use(ServerPlayer player, AbilityInstance entry) {
        var settings = new AttackSettings();
        settings.clips = entry.getProperty(CLIPS);
        settings.damage = entry.getProperty(DAMAGE);
        settings.windup = entry.getProperty(WINDUP);
        settings.recovery = entry.getProperty(RECOVERY);
        settings.launch = entry.getProperty(LAUNCH);
        settings.effect = entry.getProperty(EFFECT);
        settings.swingEffect = entry.getProperty(SWING_EFFECT);
        settings.thrown = ThrowProperties.read(entry);
        GrabMoves.attack(player, settings);
    }

    @Override
    public String getDocumentationDescription() {
        return "Hits the entity you are holding, for example with your free hand.";
    }
}
