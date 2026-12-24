package com.ogboundsmp.modreporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.Set;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;

public final class ModReporter implements ClientModInitializer {

    private static final int CHECK_INTERVAL_TICKS = 20;
    /** Always present, so not worth reporting. */
    private static final Set<String> BUILT_IN = Set.of("minecraft", "java", "fabricloader", "mixinextras");

    private int ticks;
    /** What this server was last told, or null if nothing has been sent on this connection. */
    private String lastSent;

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.serverboundPlay().register(ReportPayload.TYPE, ReportPayload.CODEC);
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> lastSent = null));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        // canSend is only true when the server says it listens on our channel.
        if (++ticks % CHECK_INTERVAL_TICKS != 0 || client.player == null
            || !ClientPlayNetworking.canSend(ReportPayload.TYPE)) {
            return;
        }
        String report = buildReport(client);
        if (report.equals(lastSent)) {
            return;
        }
        ClientPlayNetworking.send(new ReportPayload(gzip(report)));
        if (lastSent == null) {
            client.player.sendSystemMessage(Component.literal(
                "\u2726 Your mod list and enabled resource packs were shared with this server's staff.")
                .withStyle(ChatFormatting.GOLD));
        }
        lastSent = report;
    }

    private static String buildReport(Minecraft client) {
        JsonArray mods = new JsonArray();
        FabricLoader.getInstance().getAllMods().stream()
            .filter(mod -> mod.getContainingMod().isEmpty())
            .filter(mod -> !BUILT_IN.contains(mod.getMetadata().getId()))
            .sorted(Comparator.comparing((ModContainer mod) -> mod.getMetadata().getName(), String.CASE_INSENSITIVE_ORDER))
            .forEach(mod -> mods.add(mod.getMetadata().getName() + " "
                + mod.getMetadata().getVersion().getFriendlyString()));

        JsonArray packs = new JsonArray();
        for (Pack pack : client.getResourcePackRepository().getSelectedPacks()) {
            if (!pack.isRequired()) {
                packs.add(pack.getTitle().getString());
            }
        }
        JsonObject report = new JsonObject();
        report.add("mods", mods);
        report.add("packs", packs);
        return report.toString();
    }

    private static byte[] gzip(String text) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
            zip.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }
}
