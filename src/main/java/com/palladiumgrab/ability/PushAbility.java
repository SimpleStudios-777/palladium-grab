package com.palladiumgrab.ability;

import com.palladiumgrab.grab.GrabMoves;
import com.palladiumgrab.grab.PushSettings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.threetag.palladium.power.IPowerHolder;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.util.icon.ItemIcon;
import net.threetag.palladium.util.property.BooleanProperty;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.IntegerProperty;
import net.threetag.palladium.util.property.PalladiumProperty;
import net.threetag.palladium.util.property.ResourceLocationProperty;
import net.threetag.palladium.util.property.StringProperty;

/** Charges while the key is held and throws or shoves on release. */
public class PushAbility extends Ability {

    public static final PalladiumProperty<Integer> CHARGE_TIME = new IntegerProperty("charge_time").configurable("Ticks of holding the key until it is fully charged");
    public static final PalladiumProperty<Float> MIN_POWER = new FloatProperty("min_power").configurable("How hard a quick tap pushes, in blocks per tick");
    public static final PalladiumProperty<Float> MAX_POWER = new FloatProperty("max_power").configurable("How hard a fully charged push is, in blocks per tick");
    public static final PalladiumProperty<Float> MIN_DAMAGE = new FloatProperty("min_damage").configurable("Damage of a quick tap");
    public static final PalladiumProperty<Float> MAX_DAMAGE = new FloatProperty("max_damage").configurable("Damage when fully charged");
    public static final PalladiumProperty<Boolean> WITHOUT_GRAB = new BooleanProperty("without_grab").configurable("Whether it also pushes someone nearby who isn't being held");
    public static final PalladiumProperty<Float> RANGE = new FloatProperty("range").configurable("Reach when nobody is being held, in blocks");
    public static final PalladiumProperty<ResourceLocation> ANIMATION = new ResourceLocationProperty("animation").configurable("Animation used when nobody is being held. Otherwise the grab's own animation is used");
    public static final PalladiumProperty<String> CHARGE_CLIP = new StringProperty("charge_clip").configurable("Which move of the animation is used while charging");
    public static final PalladiumProperty<String> THROW_CLIP = new StringProperty("throw_clip").configurable("Which move of the animation is used on release");
    public static final PalladiumProperty<ResourceLocation> EFFECT = new ResourceLocationProperty("effect").configurable("Effect file played on whoever is thrown or shoved");
    public static final PalladiumProperty<ResourceLocation> MISS_EFFECT = new ResourceLocationProperty("miss_effect").configurable("Effect file played when nobody is there");

    public PushAbility() {
        this.withProperty(ICON, new ItemIcon(Items.PISTON));
        var defaults = new PushSettings();
        this.withProperty(CHARGE_TIME, defaults.chargeTime);
        this.withProperty(MIN_POWER, defaults.minPower);
        this.withProperty(MAX_POWER, defaults.maxPower);
        this.withProperty(MIN_DAMAGE, defaults.minDamage);
        this.withProperty(MAX_DAMAGE, defaults.maxDamage);
        this.withProperty(WITHOUT_GRAB, defaults.withoutGrab);
        this.withProperty(RANGE, defaults.range);
        this.withProperty(ANIMATION, defaults.animation);
        this.withProperty(CHARGE_CLIP, defaults.chargeClip);
        this.withProperty(THROW_CLIP, defaults.throwClip);
        this.withProperty(EFFECT, defaults.effect);
        this.withProperty(MISS_EFFECT, defaults.missEffect);
        ThrowProperties.add(this, defaults.thrown.wallDamage);
    }

    private static PushSettings settings(AbilityInstance entry) {
        var settings = new PushSettings();
        settings.chargeTime = entry.getProperty(CHARGE_TIME);
        settings.minPower = entry.getProperty(MIN_POWER);
        settings.maxPower = entry.getProperty(MAX_POWER);
        settings.minDamage = entry.getProperty(MIN_DAMAGE);
        settings.maxDamage = entry.getProperty(MAX_DAMAGE);
        settings.withoutGrab = entry.getProperty(WITHOUT_GRAB);
        settings.range = entry.getProperty(RANGE);
        settings.animation = entry.getProperty(ANIMATION);
        settings.chargeClip = entry.getProperty(CHARGE_CLIP);
        settings.throwClip = entry.getProperty(THROW_CLIP);
        settings.effect = entry.getProperty(EFFECT);
        settings.missEffect = entry.getProperty(MISS_EFFECT);
        settings.thrown = ThrowProperties.read(entry);
        return settings;
    }

    @Override
    public void firstTick(LivingEntity entity, AbilityInstance entry, IPowerHolder holder, boolean enabled) {
        if (enabled && entity instanceof ServerPlayer player) {
            GrabMoves.startCharge(player, settings(entry));
        }
    }

    @Override
    public void lastTick(LivingEntity entity, AbilityInstance entry, IPowerHolder holder, boolean enabled) {
        if (entity instanceof ServerPlayer player) {
            GrabMoves.releaseCharge(player);
        }
    }

    @Override
    public String getDocumentationDescription() {
        return "Hold the key to charge and let go to throw whoever you are holding, or shove someone nearby. Needs a 'palladium:held' enabling condition.";
    }
}
