package ru.mrail.railclimbing;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Server -> client: full climb state of one player. */
public class StateMessage implements IMessage {
    public int playerId;
    public boolean attached, main, off, flipping;
    public int pose, side, stockId, flipTicks;
    public float u, v;

    public StateMessage() {}

    public static StateMessage of(int playerId, ClimbState s) {
        StateMessage m = new StateMessage();
        m.playerId = playerId;
        if (s == null) return m;
        m.attached = s.attached;
        m.main = s.mainHand;
        m.off = s.offHand;
        m.flipping = s.flipping;
        m.pose = s.pose;
        m.side = s.side;
        m.stockId = s.stockId;
        m.flipTicks = s.flipTicks;
        m.u = (float) s.u;
        m.v = (float) s.v;
        return m;
    }

    @Override
    public void fromBytes(ByteBuf b) {
        playerId = b.readInt();
        int f = b.readByte();
        attached = (f & 1) != 0;
        main = (f & 2) != 0;
        off = (f & 4) != 0;
        flipping = (f & 8) != 0;
        pose = b.readByte();
        side = b.readByte();
        stockId = b.readInt();
        flipTicks = b.readByte();
        u = b.readFloat();
        v = b.readFloat();
    }

    @Override
    public void toBytes(ByteBuf b) {
        b.writeInt(playerId);
        b.writeByte((attached ? 1 : 0) | (main ? 2 : 0) | (off ? 4 : 0) | (flipping ? 8 : 0));
        b.writeByte(pose);
        b.writeByte(side);
        b.writeInt(stockId);
        b.writeByte(flipTicks);
        b.writeFloat(u);
        b.writeFloat(v);
    }

    public static class Handler implements IMessageHandler<StateMessage, IMessage> {
        @Override
        public IMessage onMessage(StateMessage m, MessageContext ctx) {
            RailClimbing.proxy.onState(m);
            return null;
        }
    }
}
