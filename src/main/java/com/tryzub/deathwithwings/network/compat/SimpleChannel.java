package com.tryzub.deathwithwings.network.compat;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Bridges the mod's proven FriendlyByteBuf packet implementations to the
 * CustomPacketPayload transport required by NeoForge 1.21.1.
 */
public final class SimpleChannel {
    private final int protocolVersion;
    private final CustomPacketPayload.Type<Envelope> payloadType;
    private final StreamCodec<RegistryFriendlyByteBuf, Envelope> payloadCodec;
    private final List<MessageSpec<?>> messages = new ArrayList<>();
    private final Map<Class<?>, MessageSpec<?>> messagesByClass = new HashMap<>();

    SimpleChannel(ResourceLocation name, int protocolVersion) {
        this.protocolVersion = protocolVersion;
        this.payloadType = new CustomPacketPayload.Type<>(name);
        this.payloadCodec = StreamCodec.of(
                (buffer, payload) -> {
                    buffer.writeVarInt(payload.messageId());
                    buffer.writeByteArray(payload.data());
                },
                buffer -> new Envelope(payloadType, buffer.readVarInt(), buffer.readByteArray()));
    }

    public <T> MessageBuilder<T> messageBuilder(Class<T> messageType) {
        return new MessageBuilder<>(this, messageType);
    }

    public void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(Integer.toString(protocolVersion))
                .playBidirectional(payloadType, payloadCodec, this::receive);
    }

    public void send(Object message, PacketDistributor.Target target) {
        MessageSpec<Object> spec = findMessage(message);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            spec.encoder.accept(message, buffer);
            byte[] data = new byte[buffer.readableBytes()];
            buffer.getBytes(buffer.readerIndex(), data);
            Envelope payload = new Envelope(payloadType, spec.id, data);
            if (target instanceof PacketDistributor.ToServer) {
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(payload);
            } else if (target instanceof PacketDistributor.ToPlayer playerTarget) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(playerTarget.player(), payload);
            } else {
                throw new IllegalArgumentException("Unsupported packet target " + target);
            }
        } finally {
            buffer.release();
        }
    }

    public void build() {
        // Registration is performed by registerPayloads on the mod event bus.
    }

    @SuppressWarnings("unchecked")
    private MessageSpec<Object> findMessage(Object message) {
        MessageSpec<?> spec = messagesByClass.get(message.getClass());
        if (spec == null) {
            throw new IllegalArgumentException("Unregistered packet type " + message.getClass().getName());
        }
        return (MessageSpec<Object>) spec;
    }

    private void receive(Envelope envelope, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (envelope.messageId < 0 || envelope.messageId >= messages.size()) {
                throw new IllegalArgumentException("Unknown packet id " + envelope.messageId + " on " + payloadType.id());
            }
            dispatch(messages.get(envelope.messageId), envelope.data, context);
        });
    }

    private <T> void dispatch(MessageSpec<T> spec, byte[] data, IPayloadContext context) {
        ByteBuf raw = Unpooled.wrappedBuffer(data);
        FriendlyByteBuf buffer = new FriendlyByteBuf(raw);
        try {
            T message = spec.decoder.apply(buffer);
            spec.handler.accept(message, new LegacyPacketContext(context));
        } finally {
            buffer.release();
        }
    }

    private <T> void add(MessageSpec<T> spec) {
        if (messagesByClass.putIfAbsent(spec.messageType, spec) != null) {
            throw new IllegalStateException("Packet type already registered: " + spec.messageType.getName());
        }
        messages.add(spec);
    }

    private record Envelope(CustomPacketPayload.Type<Envelope> payloadType, int messageId, byte[] data)
            implements CustomPacketPayload {
        @Override
        public Type<? extends CustomPacketPayload> type() {
            return payloadType;
        }
    }

    private static final class MessageSpec<T> {
        private final int id;
        private final Class<T> messageType;
        private final BiConsumer<T, FriendlyByteBuf> encoder;
        private final Function<FriendlyByteBuf, T> decoder;
        private final BiConsumer<T, LegacyPacketContext> handler;

        private MessageSpec(int id, Class<T> messageType, BiConsumer<T, FriendlyByteBuf> encoder,
                Function<FriendlyByteBuf, T> decoder, BiConsumer<T, LegacyPacketContext> handler) {
            this.id = id;
            this.messageType = messageType;
            this.encoder = encoder;
            this.decoder = decoder;
            this.handler = handler;
        }
    }

    public static final class MessageBuilder<T> {
        private final SimpleChannel channel;
        private final Class<T> messageType;
        private BiConsumer<T, FriendlyByteBuf> encoder;
        private Function<FriendlyByteBuf, T> decoder;
        private BiConsumer<T, LegacyPacketContext> handler;

        private MessageBuilder(SimpleChannel channel, Class<T> messageType) {
            this.channel = channel;
            this.messageType = messageType;
        }

        public MessageBuilder<T> direction(PacketFlow ignored) {
            return this;
        }

        public MessageBuilder<T> encoder(BiConsumer<T, FriendlyByteBuf> encoder) {
            this.encoder = encoder;
            return this;
        }

        public MessageBuilder<T> decoder(Function<FriendlyByteBuf, T> decoder) {
            this.decoder = decoder;
            return this;
        }

        public MessageBuilder<T> consumerMainThread(BiConsumer<T, LegacyPacketContext> handler) {
            this.handler = handler;
            return this;
        }

        public void add() {
            if (encoder == null || decoder == null || handler == null) {
                throw new IllegalStateException("Incomplete packet registration for " + messageType.getName());
            }
            channel.add(new MessageSpec<>(channel.messages.size(), messageType, encoder, decoder, handler));
        }
    }
}
