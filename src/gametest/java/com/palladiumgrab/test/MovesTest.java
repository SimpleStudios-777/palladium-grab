package com.palladiumgrab.test;

import com.palladiumgrab.client.LabAccess;
import com.palladiumgrab.dummy.LagDummy;
import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabManager;
import net.minecraft.client.CameraType;
import net.minecraft.world.phys.Vec3;

/** Goes through all four pages of the test hero with real key presses, against a player with 120 ping. */
class MovesTest extends GrabTest.Script {

    private static final float[] SIDE = {90, 8, 5};
    private int time = 0;
    private Vec3 spot = Vec3.ZERO;
    private float health;
    private float distance;

    /** Split in two so both halves can run at the same time. */
    MovesTest(boolean firstHalf) {
        this.time = 20;
        this.step(40, () -> {
            GrabTest.command("time set noon");
            GrabTest.command("gamerule doMobSpawning false");
            GrabTest.command("superpower set palladium_grab_test:hero @s");
            GrabTest.command("tp @s 0 -60 0 0 0");
            GrabTest.command("grabdummy spawn 120");
        });

        if (firstHalf) {
            this.twoHands();
        } else {
            this.oneHand();
            this.telekinesis();
            this.feet();
        }
        this.step(5, () -> this.check("player with ping is still connected", LagDummy.get() != null && !GrabTest.dummy().hasDisconnected()));
        this.step(5, this::finish);
    }

    /** Page 1 */
    private void twoHands() {
        this.ready(2, false);
        this.tap("v", 20);
        this.step(1, () -> this.check("two-hand grab", grabbing("two_hand")));
        this.step(1, () -> this.key("b", true));
        this.step(16, () -> this.view(CameraType.FIRST_PERSON, null));
        this.step(4, () -> this.shot("01_charge_first_person"));
        this.step(14, () -> this.view(CameraType.THIRD_PERSON_BACK, SIDE));
        this.step(4, () -> this.shot("02_charge_full"));
        this.step(5, () -> this.key("b", false));
        this.step(3, () -> {
            this.shot("03_thrown");
            this.check("throw lets go", !GrabTest.held());
            this.check("thrown pose shows", LabAccess.isThrown(clientDummy()));
        });
        this.step(4, () -> this.shot("04_flying_away"));
        this.step(30, () -> {
        });
        this.step(1, () -> {
            double far = GrabTest.dummy().position().distanceTo(this.spot);
            this.check(String.format("full charge throws far (%.1f blocks)", far), far > 10);
        });

        this.ready(2, false);
        this.tap("v", 20);
        this.tap("b", 30);
        this.step(1, () -> {
            double far = GrabTest.dummy().position().distanceTo(this.spot);
            this.check(String.format("quick tap only shoves (%.1f blocks)", far), !GrabTest.held() && far > 0.8 && far < 9);
        });

        // Into a wall
        this.step(2, () -> GrabTest.command("fill -5 -60 8 5 -54 8 minecraft:stone"));
        this.ready(2, false);
        this.tap("v", 20);
        this.step(1, () -> this.key("b", true));
        this.step(35, () -> this.key("b", false));
        this.step(3, () -> this.health = GrabTest.dummy().getHealth());
        this.step(3, () -> this.shot("05_before_wall"));
        this.step(3, () -> this.shot("06_wall"));
        this.step(12, () -> this.check(String.format("wall hurts (%.1f to %.1f)", this.health, GrabTest.dummy().getHealth()), GrabTest.dummy().getHealth() < this.health - 2F));
        this.step(2, () -> GrabTest.command("fill -5 -60 8 5 -54 8 minecraft:air"));

        // Slam on the ground
        this.ready(2, false);
        this.tap("v", 20);
        this.step(1, () -> this.key("n", true));
        this.step(8, () -> this.key("n", false));
        this.step(6, () -> this.shot("07_slam"));
        this.step(14, () -> this.check(String.format("slam hurts and lets go (health %.1f)", GrabTest.dummy().getHealth()), !GrabTest.held() && GrabTest.dummy().getHealth() < 15F));

        // Dive from the air
        this.ready(2, false);
        this.tap("v", 20);
        this.takeOff(24);
        this.step(1, () -> {
            this.check(String.format("took off (%.1f blocks up)", GrabTest.hero().getY() + 60), GrabTest.held() && GrabTest.hero().getY() > -56);
            this.key("n", true);
        });
        this.step(5, () -> this.key("n", false));
        this.step(1, () -> this.shot("08_dive"));
        this.step(40, () -> {
        });
        this.step(1, () -> {
            this.check(String.format("dive lands (height %.1f, health %.1f)", GrabTest.hero().getY() + 60, GrabTest.dummy().getHealth()),
                    GrabTest.hero().getY() < -59 && !GrabTest.held() && GrabTest.dummy().getHealth() < 14F);
            this.check("hero isn't hurt by the dive", GrabTest.hero().getHealth() == GrabTest.hero().getMaxHealth());
        });

        // Shove without a grab
        this.ready(2.2, false);
        this.step(1, () -> this.key("b", true));
        this.step(20, () -> this.shot("09_shove_charge"));
        this.step(1, () -> this.key("b", false));
        this.step(4, () -> this.shot("10_shove"));
        this.step(20, () -> this.check("shove works without a grab", GrabTest.dummy().position().distanceTo(this.spot) > 4));
    }

    /** Page 2, taken over from the two-hand grab */
    private void oneHand() {
        this.ready(2, false);
        this.tap("v", 20);
        this.tap("x", 6);
        this.tap("v", 12);
        this.step(1, () -> this.check("X then V switches the hold without letting go", GrabTest.held() && GrabTest.clientHeld() && grabbing("one_hand")));
        this.step(1, () -> {
            this.health = GrabTest.dummy().getHealth();
            this.key("n", true);
        });
        this.step(12, () -> this.shot("11_punch"));
        for (int i = 0; i < 4; i++) {
            this.step(3, () -> GrabTest.dummy().setHealth(Math.max(8F, GrabTest.dummy().getHealth())));
            int index = i;
            this.step(1, () -> this.shot("12_combo_" + index));
        }
        this.step(30, () -> this.key("n", false));
        this.step(20, () -> this.check(String.format("holding N punches several times (%.1f to %.1f)", this.health, GrabTest.dummy().getHealth()),
                GrabTest.held() && GrabTest.dummy().getHealth() <= this.health - 6F));
        this.ready(2, false);
        this.tap("v", 20);
        this.step(1, () -> this.key("m", true));
        this.step(2, () -> this.key("m", false));
        this.step(13, () -> this.shot("14_uppercut"));
        this.step(5, () -> this.shot("15_launched"));
        this.step(1, () -> this.check(String.format("uppercut launches (health %.1f)", GrabTest.dummy().getHealth()), !GrabTest.held() && GrabTest.dummy().getHealth() < 15F));
        this.step(20, () -> {
        });

        this.ready(2, false);
        this.step(1, () -> this.view(CameraType.THIRD_PERSON_BACK, new float[]{-110, 8, 4}));
        this.tap("v", 20);
        this.step(1, () -> this.key("n", true));
        this.step(12, () -> this.shot("15b_punch_side"));
        this.step(2, () -> this.shot("15c_punch_side"));
        this.step(1, () -> this.key("n", false));
        this.step(16, () -> this.key("m", true));
        this.step(2, () -> this.key("m", false));
        this.step(14, () -> this.shot("15d_uppercut_side"));
        this.step(3, () -> this.shot("15e_uppercut_side"));

        // Breaking free while the punch key is down must not carry over to the next grab
        this.ready(2, true);
        this.tap("v", 20);
        this.step(1, () -> this.key("n", true));
        this.step(90, () -> {
            this.check("mashed their way out", !GrabTest.held());
            this.key("n", false);
        });
        this.ready(2, false);
        this.tap("v", 24);
        this.step(1, () -> this.check("next grab doesn't punch by itself", GrabTest.held() && GrabTest.dummy().getHealth() == 20F));
        this.tap("v", 6);
    }

    /** Page 3 */
    private void telekinesis() {
        this.tap("x", 6);
        this.ready(7, false);
        this.tap("v", 25);
        this.step(1, () -> {
            this.distance = this.floating();
            this.check(String.format("telekinesis holds from afar (%.1f blocks)", this.distance), grabbing("telekinesis") && GrabTest.held() && this.distance > 3 && this.distance < 5);
            this.shot("16_telekinesis");
            this.key("m", true);
        });
        this.step(16, () -> this.key("m", false));
        this.step(10, () -> {
            this.check(String.format("farther (%.1f blocks)", this.floating()), this.floating() > this.distance + 2);
            this.key("n", true);
        });
        this.step(30, () -> this.key("n", false));
        this.step(10, () -> this.check(String.format("closer (%.1f blocks)", this.floating()), this.floating() < 3));
        this.step(1, () -> {
            this.health = GrabTest.dummy().getHealth();
            this.view(CameraType.FIRST_PERSON, null);
        });
        this.tap("comma", 10);
        this.step(2, () -> this.shot("17_crush_first_person"));
        this.step(14, () -> this.check("crush hurts and keeps holding", GrabTest.held() && GrabTest.dummy().getHealth() < this.health));
        this.step(1, () -> {
            this.view(CameraType.THIRD_PERSON_BACK, SIDE);
            this.key("b", true);
        });
        this.step(32, () -> this.shot("18_fling_charge"));
        this.step(1, () -> this.key("b", false));
        this.step(40, () -> {
        });
        this.step(1, () -> this.check("fling", !GrabTest.held() && GrabTest.dummy().position().distanceTo(GrabTest.hero().position()) > 15));
    }

    /** Page 4 */
    private void feet() {
        this.tap("x", 6);
        this.ready(2, false);
        this.tap("v", 24);
        this.step(1, () -> {
            this.check("foot grab", grabbing("foot") && GrabTest.held());
            this.shot("19_foot");
        });
        this.tap("n", 9);
        this.step(4, () -> this.shot("20_kick"));
        this.step(40, () -> {
        });
        this.step(1, () -> this.check(String.format("kick sends them away (%.1f blocks)", GrabTest.dummy().position().distanceTo(this.spot)),
                !GrabTest.held() && GrabTest.dummy().position().distanceTo(this.spot) > 6));
        this.ready(2, false);
        this.tap("v", 24);
        this.takeOff(26);
        this.step(1, () -> {
            this.check("still held in the air", GrabTest.held() && GrabTest.clientHeld());
            this.shot("21_foot_air");
        });
        this.tap("m", 4);
        this.step(1, () -> this.shot("22_dive_stomp"));
        this.step(5, () -> this.shot("23_dive_stomp"));
        this.step(40, () -> {
        });
        this.step(1, () -> this.check(String.format("dive stomp lands (height %.1f, health %.1f)", GrabTest.hero().getY() + 60, GrabTest.dummy().getHealth()),
                GrabTest.hero().getY() < -59 && !GrabTest.held() && GrabTest.dummy().getHealth() < 14F));
    }

    /** Waits, then runs something. */
    private void step(int wait, Runnable step) {
        this.time += wait;
        this.at(this.time, step);
    }

    private void tap(String key, int wait) {
        this.press(this.time, key, 2);
        this.time += Math.max(3, wait);
    }

    private void takeOff(int climb) {
        this.press(this.time, "space", 2);
        this.press(this.time + 4, "space", climb);
        this.time += 4 + climb + 4;
    }

    /** Puts both back in place and heals them. */
    private void ready(double distance, boolean struggling) {
        this.step(12, () -> GrabTest.server().execute(() -> {
            var hero = GrabTest.hero();
            var dummy = GrabTest.dummy();
            GrabManager.release(hero);
            ((net.threetag.palladium.entity.PalladiumPlayerExtension) hero).palladium$getFlightHandler().setFlightType(net.threetag.palladium.entity.FlightHandler.FlightType.NONE);
            new net.threetag.palladium.network.SyncFlightStateMessage(hero.getId(), false).sendToTrackingAndSelf(hero);
            hero.connection.teleport(0, -60, 0, 0F, 0F);
        }));
        this.step(14, () -> GrabTest.server().execute(() -> {
            var dummy = GrabTest.dummy();
            this.spot = new Vec3(0, -60, distance);
            dummy.setHealth(20F);
            dummy.getFoodData().setFoodLevel(10);
            dummy.setDeltaMovement(Vec3.ZERO);
            dummy.connection.teleport(this.spot.x, this.spot.y, this.spot.z, 180F, 0F);
            LagDummy.get().struggling = struggling;
        }));
        this.time += 14;
    }

    private static boolean grabbing(String animation) {
        var id = GrabManager.getAnimation(GrabTest.hero());
        return id != null && id.getPath().equals(animation);
    }

    private float floating() {
        return (float) GrabTest.dummy().getBoundingBox().getCenter().distanceTo(GrabTest.hero().getEyePosition());
    }

    private static net.minecraft.world.entity.player.Player clientDummy() {
        return net.minecraft.client.Minecraft.getInstance().level.getPlayerByUUID(GrabTest.dummy().getUUID());
    }
}
