package ru.mrail.railclimbing;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Client -> server: grips, flip, movement input, release. */
public class ClimbMessage implements IMessage {
    public static final int LEFT_DOWN = 0, LEFT_UP = 1, RIGHT_DOWN = 2, RIGHT_UP = 3,
            FLIP = 4, INPUT = 5, RELEASE = 6;

    public int action;
    public int targetId;
    public float forward, strafe;

    public ClimbMessage() {}

    public ClimbMessage(int action, int targetId, float forward, float strafe) {
        this.action = action;
        this.targetId = targetId;
        this.forward = forward;
        this.strafe = strafe;
    }

    @Override
    public void fromBytes(ByteBuf b) {
        action = b.readByte();
        targetId = b.readInt();
        forward = b.readFloat();
        strafe = b.readFloat();
    }

    @Override
    public void toBytes(ByteBuf b) {
        b.writeByte(action);
        b.writeInt(targetId);
        b.writeFloat(forward);
        b.writeFloat(strafe);
    }

    public static class Handler implements IMessageHandler<ClimbMessage, IMessage> {
        @Override
        public IMessage onMessage(final ClimbMessage m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    ClimbService.handle(p, m);
                }
            });
            return null;
        }
    }
}
