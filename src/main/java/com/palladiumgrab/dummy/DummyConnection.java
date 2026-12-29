package com.palladiumgrab.dummy;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.TickablePacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundDisconnectPacket;
import org.jetbrains.annotations.Nullable;

/** A connection with no network behind it. Everything the server sends goes to the pretend client instead. */
class DummyConnection extends Connection {

    private final LagDummy dummy;
    private boolean open = true;
    private boolean handled = false;
    private Component reason = Component.empty();

    DummyConnection(LagDummy dummy) {
        super(PacketFlow.SERVERBOUND);
        this.dummy = dummy;
    }

    @Override
    public void send(Packet<?> packet) {
        this.send(packet, null);
    }

    @Override
    public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
        if (packet instanceof ClientboundDisconnectPacket disconnect) {
            this.disconnect(disconnect.getReason());
        } else if (this.open) {
            this.dummy.receiveFromServer(packet);
        }

        if (listener != null) {
            listener.onSuccess();
        }
    }

    @Override
    public void tick() {
        if (this.open && this.getPacketListener() instanceof TickablePacketListener listener) {
            listener.tick();
        }
    }

    @Override
    public void disconnect(Component component) {
        if (this.open) {
            this.open = false;
            this.reason = component;
        }
    }

    @Override
    public void handleDisconnection() {
        if (!this.open && !this.handled) {
            this.handled = true;
            this.getPacketListener().onDisconnect(this.reason);
        }
    }

    @Override
    public Component getDisconnectedReason() {
        return this.reason;
    }

    @Override
    public boolean isConnected() {
        return this.open;
    }

    @Override
    public boolean isConnecting() {
        return false;
    }

    @Override
    public boolean isMemoryConnection() {
        return true;
    }

    @Override
    public void setReadOnly() {
    }

    @Override
    public void setupCompression(int threshold, boolean validate) {
    }
}
