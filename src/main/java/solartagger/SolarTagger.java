package solartagger;

import com.google.gson.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public class SolarTagger implements ClientModInitializer {
    private static final String URL =
        "https://janzzz8277-cyber.github.io/solartiersV3/SolarTiers/data/players.json";
    private static final List<String> ORDER =
        List.of("HT1","LT1","HT2","LT2","HT3","LT3","HT4","LT4","HT5","LT5");
    private static final ChatFormatting[] COLORS = {
        ChatFormatting.YELLOW, ChatFormatting.GRAY, ChatFormatting.GOLD,
        ChatFormatting.LIGHT_PURPLE, ChatFormatting.GREEN };

    // same order as the chars in assets/solartagger/font/icons.json
    private static final List<String> ICONS =
        List.of("sword","axe","uhc","pot","nethop","smp","mace","vanilla");
    private static final Style ICON_STYLE = Style.EMPTY
        .withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("solartagger", "icons")))
        .withColor(ChatFormatting.WHITE);

    private static volatile Map<String, Map<String, String>> players = Map.of();
    private static volatile String mode = "Overall";
    private final HttpClient http = HttpClient.newHttpClient();

    @Override
    public void onInitializeClient() {
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "SolarTagger");
            t.setDaemon(true);
            return t;
        }).scheduleWithFixedDelay(this::refresh, 0, 60, TimeUnit.SECONDS);
    }

    private void refresh() {
        try {
            Path cfg = FabricLoader.getInstance().getConfigDir().resolve("solartagger.txt");
            if (!Files.exists(cfg)) Files.writeString(cfg, "Overall");
            mode = Files.readString(cfg).trim();

            HttpRequest req = HttpRequest.newBuilder(URI.create(URL + "?t=" + System.currentTimeMillis())).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() != 200) return;

            Map<String, Map<String, String>> next = new HashMap<>();
            for (JsonElement e : JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonArray("players")) {
                JsonObject p = e.getAsJsonObject();
                Map<String, String> ranks = new LinkedHashMap<>();
                p.getAsJsonObject("rankings").entrySet()
                    .forEach(r -> ranks.put(r.getKey(), r.getValue().getAsString()));
                next.put(p.get("username").getAsString().toLowerCase(Locale.ROOT), ranks);
            }
            players = next;
        } catch (Exception ex) {
            System.err.println("[SolarTagger] " + ex);
        }
    }

    /** Returns the name with a tier in front, or the name unchanged if unranked. */
    public static Component tag(String username, Component original) {
        Map<String, String> ranks = players.get(username.toLowerCase(Locale.ROOT));
        if (ranks == null) return original;

        int best = Integer.MAX_VALUE;
        String bestMode = "";
        for (Map.Entry<String, String> r : ranks.entrySet()) {
            if (!mode.equalsIgnoreCase("Overall") && !mode.equalsIgnoreCase(r.getKey())) continue;
            int i = ORDER.indexOf(r.getValue());
            if (i >= 0 && i < best) { best = i; bestMode = r.getKey(); }
        }
        if (best == Integer.MAX_VALUE) return original;

        int icon = ICONS.indexOf(bestMode.toLowerCase(Locale.ROOT));
        Component logo = icon >= 0
            ? Component.literal(String.valueOf((char) (0xE000 + icon))).withStyle(ICON_STYLE)
            : Component.literal(bestMode);

        return Component.empty()
            .append(logo)
            .append(Component.literal(" " + ORDER.get(best)).withStyle(COLORS[best / 2]))
            .append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY))
            .append(original);
    }
}
