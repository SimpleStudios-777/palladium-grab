package com.palladiumgrab.test;

import com.palladiumgrab.dummy.LagDummy;
import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabManager;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** The other side of a grab, with real key presses: the player here is held by the test player. */
class EscapeTest extends GrabTest.Script {

    private boolean mashing = false;

    EscapeTest() {
        this.at(20, () -> {
            GrabTest.command("time set noon");
            GrabTest.command("gamerule doMobSpawning false");
            GrabTest.command("tp @s 0 -60 0 0 0");
            GrabTest.command("grabdummy spawn 120");
            this.view(CameraType.FIRST_PERSON, null);
        });
        this.at(60, () -> GrabTest.command("grabdummy grabme"));
        this.at(75, () -> {
            this.check("held by the test player", GrabLinked.hold(GrabTest.hero()) != null && GrabLinked.hold(GrabTest.player()) != null);
            this.shot("50_held");
        });
        this.press(80, "left.shift", 6);
        this.at(100, () -> this.check("sneaking doesn't escape", GrabLinked.hold(GrabTest.hero()) != null));
        this.at(160, () -> {
            this.check(String.format("punches hurt (health %.1f)", GrabTest.hero().getHealth()), GrabTest.hero().getHealth() < 20F);
            this.mashing = true;
        });
        this.at(280, () -> {
            this.mashing = false;
            this.key("space", false);
            this.check("mashing jump breaks free", GrabLinked.hold(GrabTest.hero()) == null);
            GrabManager.release(LagDummy.get().player());
        });
        this.at(290, this::finish);
    }

    @Override
    void worldTick(Minecraft minecraft) {
        if (this.mashing) {
            this.key("space", this.tick % 4 < 2);
        }
    }
}
