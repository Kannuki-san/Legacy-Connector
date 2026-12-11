package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.cpw.mods.fml.common.network.simpleimpl.IMessage;
import legacyconnector.v1_7_10.cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import legacyconnector.v1_7_10.cpw.mods.fml.common.network.simpleimpl.MessageContext;
import legacyconnector.v1_7_10.cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import legacyconnector.v1_7_10.cpw.mods.fml.relauncher.Side;
import org.junit.jupiter.api.Test;

/**
 * A tile entity whose {@code getDescriptionPacket} returns {@code SimpleNetworkWrapper.getPacketFrom(message)}
 * (AccessChest+ syncs its colour/grade this way) travels inside the block entity update tag as channel,
 * discriminator and bytes. Before, the packet fell into the legacy wire serialization, which wrote an id byte
 * and no data, so the client handler never ran and the chest rendered near-black after every relog.
 */
class DescriptionMessage1710Test {

    public static final class ColourMessage implements IMessage, IMessageHandler<ColourMessage, IMessage> {
        static final List<Integer> RECEIVED = new ArrayList<>();
        int colour;

        public ColourMessage() {
        }

        ColourMessage(int colour) {
            this.colour = colour;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            colour = buf.readInt();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(colour);
        }

        @Override
        public IMessage onMessage(ColourMessage message, MessageContext ctx) {
            RECEIVED.add(message.colour);
            return null;
        }
    }

    @Test
    void descriptionMessageRoundTripsThroughTheUpdateTagFields() {
        ColourMessage.RECEIVED.clear();
        SimpleNetworkWrapper network = new SimpleNetworkWrapper("description-message-test");
        network.registerMessage(ColourMessage.class, ColourMessage.class, 8, Side.CLIENT);

        var packet = network.getPacketFrom(new ColourMessage(15));
        var payload = SimpleNetworkWrapper.payloadOf(packet);
        assertNotNull(payload, "the description packet must expose its payload for the update tag");
        assertEquals("description-message-test", payload.channel());
        assertEquals(8, payload.discriminator());

        NetworkBridge.deliverClientMessage(payload.channel(), payload.discriminator(), payload.data());
        assertEquals(List.of(15), ColourMessage.RECEIVED);
    }

    @Test
    void otherPacketsHaveNoMessagePayload() {
        assertNull(SimpleNetworkWrapper.payloadOf(null));
    }
}
