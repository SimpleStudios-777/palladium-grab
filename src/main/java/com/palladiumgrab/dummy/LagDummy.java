package com.palladiumgrab.dummy;

import com.mojang.authlib.GameProfile;
import com.palladiumgrab.PalladiumGrab;
import com.palladiumgrab.grab.AttackSettings;
import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabManager;
import com.palladiumgrab.grab.GrabMoves;
import com.palladiumgrab.grab.GrabSettings;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ServerGamePacketListener;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.List;

/**
 * A pretend player on a bad connection, for testing grabs alone.
 * <p>
 * The server side is a real {@link ServerPlayer}. The other half is a small simulated client with its own position and
 * speed. Packets between the two are delayed both ways with some jitter, and go through Minecraft's normal packet
 * handling. So just like a real laggy friend, it finds out late that it was grabbed or let go, and the server only
 * hears back about that later still.
 */
public class LagDummy {

    public static final String NAME = "LagDummy";
    @Nullable
    private static LagDummy instance;

    private final DummyConnection connection = new DummyConnection(this);
    private final RandomSource random = RandomSource.create();
    private final ArrayDeque<Delayed> toClient = new ArrayDeque<>();
    private final ArrayDeque<Delayed> toServer = new ArrayDeque<>();
    private int ping;
    private long now = 0;
    private long lastToClient = 0;
    private long lastToServer = 0;
    private boolean simulating = false;

    public boolean walking = false;
    /** Tries to break free by mashing jump. */
    public boolean struggling = false;
    /** Punches whoever it is holding every now and then. */
    public boolean punching = false;

    // What the pretend client believes.
    private int entityId;
    private Vec3 position = Vec3.ZERO;
    private Vec3 motion = Vec3.ZERO;
    private float yRot, xRot;
    private boolean onGround = false;
    private int vehicleId = -1;
    private int ticks = 0;
    private int walkTicks = 0;
    private float walkYaw = 0F;
    private int nextPunch = 0;

    private record Delayed(long due, Packet<?> packet) {
    }

    private LagDummy(int ping) {
        this.ping = ping;
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (instance != null) {
                instance.tick();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> instance = null);
    }

    @Nullable
    public static LagDummy get() {
        return instance;
    }

    public static LagDummy spawn(ServerLevel level, Vec3 pos, float yaw, int ping) {
        remove();
        MinecraftServer server = level.getServer();
        var dummy = new LagDummy(ping);
        var player = new ServerPlayer(server, level, new GameProfile(UUIDUtil.createOfflinePlayerUUID(NAME), NAME));
        server.getPlayerList().placeNewPlayer(dummy.connection, player);
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());
        player.teleportTo(level, pos.x, pos.y, pos.z, yaw, 0F);

        // Shows up right away in the player list. Minecraft takes over with real measurements after a few seconds.
        player.latency = ping;
        dummy.entityId = player.getId();
        dummy.position = pos;
        dummy.yRot = dummy.walkYaw = yaw;
        dummy.simulating = true;
        instance = dummy;
        return dummy;
    }

    public static boolean remove() {
        if (instance == null) {
            return false;
        }

        var dummy = instance;
        instance = null;
        dummy.connection.disconnect(Component.literal("Removed"));
        dummy.connection.handleDisconnection();
        return true;
    }

    public ServerPlayer player() {
        return ((ServerGamePacketListenerImpl) this.connection.getPacketListener()).player;
    }

    public int getPing() {
        return this.ping;
    }

    public void setPing(int ping) {
        this.ping = ping;
    }

    /** Half the round trip, plus normal wobble and the occasional spike. */
    private long oneWayDelay() {
        double delay = this.ping / 2D + this.random.nextGaussian() * this.ping * 0.08D;
        if (this.random.nextInt(60) == 0) {
            delay += this.ping * 0.75D;
        }
        return Math.max(0, Math.round(delay));
    }

    void receiveFromServer(Packet<?> packet) {
        if (packet instanceof ClientboundPlayerPositionPacket || packet instanceof ClientboundKeepAlivePacket
                || packet instanceof ClientboundSetEntityMotionPacket || packet instanceof ClientboundSetPassengersPacket
                || packet instanceof ClientboundPlayerCombatKillPacket) {
            this.lastToClient = Math.max(this.lastToClient, this.now + this.oneWayDelay());
            this.toClient.add(new Delayed(this.lastToClient, packet));
        }
    }

    private void sendToServer(Packet<ServerGamePacketListener> packet) {
        this.lastToServer = Math.max(this.lastToServer, this.now + this.oneWayDelay());
        this.toServer.add(new Delayed(this.lastToServer, packet));
    }

    @SuppressWarnings("unchecked")
    private void tick() {
        if (!this.connection.isConnected()) {
            PalladiumGrab.LOGGER.info("LagDummy was disconnected: {}", this.connection.getDisconnectedReason().getString());
            this.connection.handleDisconnection();
            if (instance == this) {
                instance = null;
            }
            return;
        }

        this.now += 50;

        while (!this.toServer.isEmpty() && this.toServer.peek().due <= this.now) {
            ((Packet<ServerGamePacketListener>) this.toServer.poll().packet)
                    .handle((ServerGamePacketListener) this.connection.getPacketListener());
        }

        this.connection.tick();

        while (!this.toClient.isEmpty() && this.toClient.peek().due <= this.now) {
            this.handleOnClient(this.toClient.poll().packet);
        }

        if (this.simulating && this.connection.isConnected()) {
            this.clientTick();
        }
    }

    private void handleOnClient(Packet<?> packet) {
        if (packet instanceof ClientboundPlayerPositionPacket p) {
            var relative = p.getRelativeArguments();
            this.position = new Vec3(
                    relative.contains(RelativeMovement.X) ? this.position.x + p.getX() : p.getX(),
                    relative.contains(RelativeMovement.Y) ? this.position.y + p.getY() : p.getY(),
                    relative.contains(RelativeMovement.Z) ? this.position.z + p.getZ() : p.getZ());
            this.yRot = relative.contains(RelativeMovement.Y_ROT) ? this.yRot + p.getYRot() : p.getYRot();
            this.xRot = relative.contains(RelativeMovement.X_ROT) ? this.xRot + p.getXRot() : p.getXRot();
            this.motion = Vec3.ZERO;
            this.sendToServer(new ServerboundAcceptTeleportationPacket(p.getId()));
            this.sendToServer(new ServerboundMovePlayerPacket.PosRot(this.position.x, this.position.y, this.position.z, this.yRot, this.xRot, false));
        } else if (packet instanceof ClientboundKeepAlivePacket p) {
            this.sendToServer(new ServerboundKeepAlivePacket(p.getId()));
        } else if (packet instanceof ClientboundSetEntityMotionPacket p && p.getId() == this.entityId) {
            this.motion = new Vec3(p.getXa() / 8000D, p.getYa() / 8000D, p.getZa() / 8000D);
        } else if (packet instanceof ClientboundSetPassengersPacket p) {
            boolean riding = false;
            for (int id : p.getPassengers()) {
                riding |= id == this.entityId;
            }

            if (riding) {
                this.vehicleId = p.getVehicle();
                this.motion = Vec3.ZERO;
            } else if (this.vehicleId == p.getVehicle()) {
                this.vehicleId = -1;
                this.position = this.player().position();
            }
        } else if (packet instanceof ClientboundPlayerCombatKillPacket) {
            this.vehicleId = -1;
            this.sendToServer(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        }
    }

    private void clientTick() {
        this.ticks++;
        var player = this.player();
        this.entityId = player.getId();

        if (!player.isAlive()) {
            return;
        }

        if (this.vehicleId != -1) {
            var grabber = GrabLinked.heldBy(player);
            if (grabber != null) {
                this.lookAt(grabber, 12F);
            }
            this.sendToServer(new ServerboundMovePlayerPacket.Rot(this.yRot, this.xRot, false));
            this.sendToServer(new ServerboundPlayerInputPacket(0F, 0F, this.struggling && this.ticks % 6 < 3, false));
            return;
        }

        if (this.punching && this.ticks >= this.nextPunch) {
            this.nextPunch = this.ticks + 45;
            var punch = new AttackSettings();
            punch.clips = new String[]{"punch", "hook"};
            punch.damage = 1F;
            punch.windup = 12;
            GrabMoves.attack(player, punch);
        }

        boolean jump = false;
        double inputX = 0, inputZ = 0;

        if (this.walking) {
            if (--this.walkTicks < -30) {
                this.walkTicks = 30 + this.random.nextInt(50);
                this.walkYaw = this.random.nextFloat() * 360F;
            }

            if (this.walkTicks > 0) {
                this.yRot = Mth.rotLerp(0.3F, this.yRot, this.walkYaw);
                this.xRot = Mth.lerp(0.3F, this.xRot, 0F);
                inputX = -Math.sin(Math.toRadians(this.yRot));
                inputZ = Math.cos(Math.toRadians(this.yRot));
            }
        }

        if (this.walkTicks <= 0 || !this.walking) {
            var nearby = player.level().getNearestPlayer(player.getX(), player.getY(), player.getZ(), 10D, entity -> entity != player && !entity.isSpectator());
            if (nearby != null) {
                this.lookAt(nearby, 8F);
            }
        }

        // The same walking and falling numbers Minecraft uses.
        double friction = this.onGround ? 0.546D : 0.91D;
        double acceleration = this.onGround ? 0.1D : 0.02D;
        this.motion = this.motion.add(inputX * acceleration, 0, inputZ * acceleration);
        var moved = Entity.collideBoundingBox(null, this.motion, player.getDimensions(player.getPose()).makeBoundingBox(this.position), player.level(), List.of());
        boolean blockedX = Math.abs(moved.x - this.motion.x) > 1.0E-5;
        boolean blockedY = Math.abs(moved.y - this.motion.y) > 1.0E-5;
        boolean blockedZ = Math.abs(moved.z - this.motion.z) > 1.0E-5;
        this.position = this.position.add(moved);
        this.onGround = blockedY && this.motion.y < 0;
        jump = this.onGround && (blockedX || blockedZ) && this.walkTicks > 0;
        this.motion = new Vec3(blockedX ? 0 : this.motion.x * friction,
                jump ? 0.42D : ((blockedY ? 0 : this.motion.y) - 0.08D) * 0.98D,
                blockedZ ? 0 : this.motion.z * friction);

        this.sendToServer(new ServerboundMovePlayerPacket.PosRot(this.position.x, this.position.y, this.position.z, this.yRot, this.xRot, this.onGround));
    }

    /** Lets the test player be the one who grabs, to try the other side alone. */
    public boolean grab(ServerPlayer victim, GrabSettings settings) {
        GrabManager.release(this.player());
        // Enough time to see what is going on.
        this.nextPunch = this.ticks + 50;
        return GrabManager.grab(this.player(), victim, settings);
    }

    private void lookAt(Entity target, float speed) {
        var eye = this.vehicleId != -1 ? this.player().getEyePosition() : this.position.add(0, 1.62D, 0);
        var delta = target.getEyePosition().subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
        this.yRot = Mth.approachDegrees(this.yRot, yaw, speed);
        this.xRot = Mth.clamp(Mth.approachDegrees(this.xRot, pitch, speed), -90F, 90F);
    }
}
