package com.palladiumgrab.ability;

import com.palladiumgrab.grab.GrabManager;
import com.palladiumgrab.grab.GrabSettings;
import com.palladiumgrab.grab.GrabStyle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.threetag.palladium.power.IPowerHolder;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.util.icon.ItemIcon;
import net.threetag.palladium.util.property.BooleanProperty;
import net.threetag.palladium.util.property.ColorProperty;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.IntegerProperty;
import net.threetag.palladium.util.property.PalladiumProperty;
import net.threetag.palladium.util.property.ResourceLocationProperty;

import java.awt.Color;

/** Grabs whoever the player is looking at. Using it again lets them go; using a different grab switches the hold. */
public class GrabAbility extends Ability {

    public static final PalladiumProperty<ResourceLocation> ANIMATION = new ResourceLocationProperty("animation").configurable("The shared grab animation both players use. Found in assets/<namespace>/palladium_grab/animations");
    public static final PalladiumProperty<ResourceLocation> EFFECT = new ResourceLocationProperty("effect").configurable("Effect file played when someone is grabbed. Found in assets/<namespace>/palladium_grab/effects");
    public static final PalladiumProperty<GrabStyle> STYLE = new LowercaseEnumProperty<>("style", GrabStyle.class).configurable("Where the victim is held: in front of the body, under the feet, or floating where the player looks");

    public static final PalladiumProperty<Float> RANGE = new FloatProperty("range").configurable("How far away someone can be grabbed from, in blocks");
    public static final PalladiumProperty<Float> AIM_ASSIST = new FloatProperty("aim_assist").configurable("How far next to someone the player can aim and still grab them, in blocks. Helps against players with a high ping");
    public static final PalladiumProperty<Boolean> GRAB_PLAYERS = new BooleanProperty("grab_players").configurable("Whether players can be grabbed");
    public static final PalladiumProperty<Boolean> GRAB_MOBS = new BooleanProperty("grab_mobs").configurable("Whether mobs can be grabbed");
    public static final PalladiumProperty<Float> MAX_SIZE = new FloatProperty("max_size").configurable("Anything wider or taller than this, in blocks, can't be grabbed");
    public static final PalladiumProperty<Float> MAX_HEALTH = new FloatProperty("max_health").configurable("Anything with more maximum health than this can't be grabbed. 0 means no limit");

    public static final PalladiumProperty<Integer> MAX_TIME = new IntegerProperty("max_time").configurable("How many ticks someone can be held for. 0 means no limit");
    public static final PalladiumProperty<Float> CARRY_SPEED = new FloatProperty("carry_speed").configurable("Walking and flying speed while holding someone. 1 is normal, 0.5 is half");
    public static final PalladiumProperty<Float> DROP_DAMAGE = new FloatProperty("drop_damage").configurable("The player lets go after taking this much damage. 0 means never");
    public static final PalladiumProperty<Boolean> VICTIM_CAN_ATTACK = new BooleanProperty("victim_can_attack").configurable("Whether the victim can hit back while held");
    public static final PalladiumProperty<Float> SQUEEZE_DAMAGE = new FloatProperty("squeeze_damage").configurable("Damage the victim takes over time while held. 0 means none");
    public static final PalladiumProperty<Integer> SQUEEZE_INTERVAL = new IntegerProperty("squeeze_interval").configurable("Ticks between squeezes");

    public static final PalladiumProperty<Float> DISTANCE = new FloatProperty("distance").configurable("Telekinesis only: how far away the victim floats at first");
    public static final PalladiumProperty<Float> MIN_DISTANCE = new FloatProperty("min_distance").configurable("Telekinesis only: the closest they can be pulled");
    public static final PalladiumProperty<Float> MAX_DISTANCE = new FloatProperty("max_distance").configurable("Telekinesis only: the farthest they can be moved");
    public static final PalladiumProperty<Boolean> GLOW = new BooleanProperty("glow").configurable("Telekinesis only: whether energy glows around the victim");
    public static final PalladiumProperty<Color> GLOW_COLOR = new ColorProperty("glow_color").configurable("Telekinesis only: the color of the energy around the victim");

    public static final PalladiumProperty<Integer> ESCAPE_PRESSES = new IntegerProperty("escape_presses").configurable("How many jump presses it takes a player to break free. 0 means they can't");
    public static final PalladiumProperty<Boolean> ESCAPE_BY_JUMPING = new BooleanProperty("escape_by_jumping").configurable("Whether mashing jump counts. Turn it off to only allow your own way out with palladium_grab:struggle");
    public static final PalladiumProperty<Float> ESCAPE_DECAY = new FloatProperty("escape_decay").configurable("How many presses are lost every second");
    public static final PalladiumProperty<Integer> MOB_ESCAPE_TIME = new IntegerProperty("mob_escape_time").configurable("Ticks until a mob breaks free by itself. 0 means never");
    public static final PalladiumProperty<Float> BREAK_FREE_PUSH = new FloatProperty("break_free_push").configurable("How hard both are pushed apart when the victim breaks free. 0 means not at all");
    public static final PalladiumProperty<Integer> REGRAB_DELAY = new IntegerProperty("regrab_delay").configurable("Ticks after breaking free before the victim can be grabbed again");
    public static final PalladiumProperty<ResourceLocation> STRUGGLE_EFFECT = new ResourceLocationProperty("struggle_effect").configurable("Effect file played for every press");
    public static final PalladiumProperty<ResourceLocation> BREAK_FREE_EFFECT = new ResourceLocationProperty("break_free_effect").configurable("Effect file played when the victim breaks free");

    public GrabAbility() {
        var defaults = new GrabSettings();
        this.withProperty(ICON, new ItemIcon(Items.LEAD));
        this.withProperty(ANIMATION, defaults.animation);
        this.withProperty(STYLE, defaults.style);
        this.withProperty(EFFECT, defaults.effect);
        this.withProperty(RANGE, defaults.range);
        this.withProperty(AIM_ASSIST, defaults.aimAssist);
        this.withProperty(GRAB_PLAYERS, defaults.grabPlayers);
        this.withProperty(GRAB_MOBS, defaults.grabMobs);
        this.withProperty(MAX_SIZE, defaults.maxSize);
        this.withProperty(MAX_HEALTH, defaults.maxHealth);
        this.withProperty(MAX_TIME, defaults.maxTime);
        this.withProperty(CARRY_SPEED, defaults.carrySpeed);
        this.withProperty(DROP_DAMAGE, defaults.dropDamage);
        this.withProperty(VICTIM_CAN_ATTACK, defaults.victimCanAttack);
        this.withProperty(SQUEEZE_DAMAGE, defaults.squeezeDamage);
        this.withProperty(SQUEEZE_INTERVAL, defaults.squeezeInterval);
        this.withProperty(DISTANCE, defaults.distance);
        this.withProperty(MIN_DISTANCE, defaults.minDistance);
        this.withProperty(MAX_DISTANCE, defaults.maxDistance);
        this.withProperty(GLOW, defaults.glow);
        this.withProperty(GLOW_COLOR, new Color(defaults.color));
        this.withProperty(ESCAPE_PRESSES, defaults.escapePresses);
        this.withProperty(ESCAPE_BY_JUMPING, defaults.escapeByJumping);
        this.withProperty(ESCAPE_DECAY, defaults.escapeDecay);
        this.withProperty(MOB_ESCAPE_TIME, defaults.mobEscapeTime);
        this.withProperty(BREAK_FREE_PUSH, defaults.breakFreePush);
        this.withProperty(REGRAB_DELAY, defaults.regrabDelay);
        this.withProperty(STRUGGLE_EFFECT, defaults.struggleEffect);
        this.withProperty(BREAK_FREE_EFFECT, defaults.breakFreeEffect);
    }

    public static GrabSettings settings(AbilityInstance entry) {
        var settings = new GrabSettings();
        settings.animation = entry.getProperty(ANIMATION);
        settings.style = entry.getProperty(STYLE);
        settings.effect = entry.getProperty(EFFECT);
        settings.range = entry.getProperty(RANGE);
        settings.aimAssist = entry.getProperty(AIM_ASSIST);
        settings.grabPlayers = entry.getProperty(GRAB_PLAYERS);
        settings.grabMobs = entry.getProperty(GRAB_MOBS);
        settings.maxSize = entry.getProperty(MAX_SIZE);
        settings.maxHealth = entry.getProperty(MAX_HEALTH);
        settings.maxTime = entry.getProperty(MAX_TIME);
        settings.carrySpeed = Math.max(0F, entry.getProperty(CARRY_SPEED));
        settings.dropDamage = entry.getProperty(DROP_DAMAGE);
        settings.victimCanAttack = entry.getProperty(VICTIM_CAN_ATTACK);
        settings.squeezeDamage = entry.getProperty(SQUEEZE_DAMAGE);
        settings.squeezeInterval = entry.getProperty(SQUEEZE_INTERVAL);
        settings.distance = entry.getProperty(DISTANCE);
        settings.minDistance = entry.getProperty(MIN_DISTANCE);
        settings.maxDistance = Math.max(settings.minDistance, entry.getProperty(MAX_DISTANCE));
        settings.glow = entry.getProperty(GLOW);
        settings.color = entry.getProperty(GLOW_COLOR).getRGB() & 0xFFFFFF;
        settings.escapePresses = entry.getProperty(ESCAPE_PRESSES);
        settings.escapeByJumping = entry.getProperty(ESCAPE_BY_JUMPING);
        settings.escapeDecay = Math.max(0F, entry.getProperty(ESCAPE_DECAY));
        settings.mobEscapeTime = entry.getProperty(MOB_ESCAPE_TIME);
        settings.breakFreePush = entry.getProperty(BREAK_FREE_PUSH);
        settings.regrabDelay = entry.getProperty(REGRAB_DELAY);
        settings.struggleEffect = entry.getProperty(STRUGGLE_EFFECT);
        settings.breakFreeEffect = entry.getProperty(BREAK_FREE_EFFECT);
        return settings;
    }

    @Override
    public void firstTick(LivingEntity entity, AbilityInstance entry, IPowerHolder holder, boolean enabled) {
        if (!enabled || !(entity instanceof ServerPlayer player)) {
            return;
        }

        var settings = settings(entry);
        if (!GrabManager.isGrabbing(player)) {
            GrabManager.tryGrab(player, settings);
        } else if (settings.animation.equals(GrabManager.getAnimation(player))) {
            GrabManager.release(player);
        } else {
            GrabManager.switchHold(player, settings);
        }
    }

    @Override
    public String getDocumentationDescription() {
        return "Grabs the entity you are looking at with a shared animation. Use it again to let go, or use a different grab to switch the hold.";
    }
}
