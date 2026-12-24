package com.ogboundsmp.modreporter;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Gzipped JSON, sent as the raw packet body so a Bukkit plugin can read it. */
record ReportPayload(byte[] data) implements CustomPacketPayload {

    static final Type<ReportPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("ogmodviewer", "report"));

    static final StreamCodec<FriendlyByteBuf, ReportPayload> CODEC = CustomPacketPayload.codec(
        (payload, buf) -> buf.writeBytes(payload.data),
        buf -> {
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new ReportPayload(data);
        });

    @Override
    public Type<ReportPayload> type() {
        return TYPE;
    }
}
