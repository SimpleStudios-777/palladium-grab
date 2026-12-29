package com.palladiumgrab.ability;

import com.palladiumgrab.grab.GrabMoves;
import com.palladiumgrab.grab.SlamSettings;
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

/** Slams the held entity into the ground. In the air it becomes a dive. */
public class SlamAbility extends Ability {

    public static final PalladiumProperty<Float> DAMAGE = new FloatProperty("damage").configurable("Damage to the victim");
    public static final PalladiumProperty<Float> DAMAGE_PER_BLOCK = new FloatProperty("damage_per_block").configurable("Extra damage for every block of a dive");
    public static final PalladiumProperty<Float> MAX_DAMAGE = new FloatProperty("max_damage").configurable("The most a long dive can do");
    public static final PalladiumProperty<Float> SPLASH_DAMAGE = new FloatProperty("splash_damage").configurable("Damage to others standing close to the impact. 0 means none");
    public static final PalladiumProperty<Float> RADIUS = new FloatProperty("radius").configurable("Size of the shockwave, in blocks");
    public static final PalladiumProperty<Float> DIVE_HEIGHT = new FloatProperty("dive_height").configurable("Used higher than this above the ground, in blocks, it becomes a dive");
    public static final PalladiumProperty<Float> DIVE_SPEED = new FloatProperty("dive_speed").configurable("Speed of a dive, in blocks per tick");
    public static final PalladiumProperty<Integer> WINDUP = new IntegerProperty("windup").configurable("Ticks before the slam lands when used on the ground");
    public static final PalladiumProperty<Boolean> KEEP_HOLDING = new BooleanProperty("keep_holding").configurable("Whether the victim stays grabbed afterwards");
    public static final PalladiumProperty<String> CLIP = new StringProperty("clip").configurable("Which move of the grab's animation is the slam");
    public static final PalladiumProperty<String> DIVE_CLIP = new StringProperty("dive_clip").configurable("Which move of the grab's animation is the dive");
    public static final PalladiumProperty<ResourceLocation> EFFECT = new ResourceLocationProperty("effect").configurable("Effect file played where the slam lands. Found in assets/<namespace>/palladium_grab/effects");
    public static final PalladiumProperty<ResourceLocation> SWING_EFFECT = new ResourceLocationProperty("swing_effect").configurable("Effect file played when a slam on the ground starts");
    public static final PalladiumProperty<ResourceLocation> DIVE_EFFECT = new ResourceLocationProperty("dive_effect").configurable("Effect file played when a dive starts");

    public SlamAbility() {
        this.withProperty(ICON, new ItemIcon(Items.ANVIL));
        var defaults = new SlamSettings();
        this.withProperty(DAMAGE, defaults.damage);
        this.withProperty(DAMAGE_PER_BLOCK, defaults.damagePerBlock);
        this.withProperty(MAX_DAMAGE, defaults.maxDamage);
        this.withProperty(SPLASH_DAMAGE, defaults.splashDamage);
        this.withProperty(RADIUS, defaults.radius);
        this.withProperty(DIVE_HEIGHT, defaults.diveHeight);
        this.withProperty(DIVE_SPEED, defaults.diveSpeed);
        this.withProperty(WINDUP, defaults.windup);
        this.withProperty(KEEP_HOLDING, defaults.keepHolding);
        this.withProperty(CLIP, defaults.clip);
        this.withProperty(DIVE_CLIP, defaults.diveClip);
        this.withProperty(EFFECT, defaults.effect);
        this.withProperty(SWING_EFFECT, defaults.swingEffect);
        this.withProperty(DIVE_EFFECT, defaults.diveEffect);
    }

    private static SlamSettings settings(AbilityInstance entry) {
        var settings = new SlamSettings();
        settings.damage = entry.getProperty(DAMAGE);
        settings.damagePerBlock = entry.getProperty(DAMAGE_PER_BLOCK);
        settings.maxDamage = entry.getProperty(MAX_DAMAGE);
        settings.splashDamage = entry.getProperty(SPLASH_DAMAGE);
        settings.radius = entry.getProperty(RADIUS);
        settings.diveHeight = entry.getProperty(DIVE_HEIGHT);
        settings.diveSpeed = entry.getProperty(DIVE_SPEED);
        settings.windup = entry.getProperty(WINDUP);
        settings.keepHolding = entry.getProperty(KEEP_HOLDING);
        settings.clip = entry.getProperty(CLIP);
        settings.diveClip = entry.getProperty(DIVE_CLIP);
        settings.effect = entry.getProperty(EFFECT);
        settings.swingEffect = entry.getProperty(SWING_EFFECT);
        settings.diveEffect = entry.getProperty(DIVE_EFFECT);
        return settings;
    }

    @Override
    public void firstTick(LivingEntity entity, AbilityInstance entry, IPowerHolder holder, boolean enabled) {
        if (enabled && entity instanceof ServerPlayer player) {
            GrabMoves.slam(player, settings(entry));
        }
    }

    @Override
    public String getDocumentationDescription() {
        return "Slams the entity you are holding into the ground with a shockwave. Used in the air, you dive down with them first.";
    }
}
