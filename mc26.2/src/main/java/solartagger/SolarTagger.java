package solartagger;

import com.google.gson.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.lwjgl.glfw.GLFW;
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
    public static boolean enabled = true, showTier = true, inTab = true, aboveHead = true;
    public static String mode = "Overall";
    public static final List<String> MODES =
        List.of("Overall","Sword","Axe","UHC","Pot","NethOP","SMP","Mace","Vanilla");

    // set when settings or player data change, so server holograms get rebuilt
    private static volatile boolean dirty;

    private static void refreshHolograms(Minecraft client) {
        if (!dirty || client.level == null) return;
        dirty = false;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof Display.TextDisplay)) continue;
            // re-applying the same data makes the game read the text again
            var values = entity.getEntityData().getNonDefaultValues();
            if (values != null) entity.getEntityData().assignValues(values);
        }
    }

    public static int loaded() { return players.size(); }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("solartagger.properties");
    }

    private static void load() {
        Properties p = new Properties();
        try (var in = Files.newInputStream(file())) { p.load(in); } catch (Exception ignored) {}
        enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
        showTier = Boolean.parseBoolean(p.getProperty("showTier", "true"));
        inTab = Boolean.parseBoolean(p.getProperty("inTab", "true"));
        aboveHead = Boolean.parseBoolean(p.getProperty("aboveHead", "true"));
        mode = p.getProperty("mode", "Overall");
    }

    public static void save() {
        dirty = true;
        Properties p = new Properties();
        p.setProperty("enabled", "" + enabled);
        p.setProperty("showTier", "" + showTier);
        p.setProperty("inTab", "" + inTab);
        p.setProperty("aboveHead", "" + aboveHead);
        p.setProperty("mode", mode);
        try (var out = Files.newOutputStream(file())) { p.store(out, "SolarTagger"); }
        catch (Exception ex) { System.err.println("[SolarTagger] " + ex); }
    }

    /** For server holograms: tags a text that contains a ranked player's name. */
    public static Component tagText(Component text) {
        return aboveHead ? findAndTag(text) : text;
    }

    /** For tab lists where the server uses its own entry names. */
    public static Component tagTab(String username, Component text) {
        return players.containsKey(username.toLowerCase(Locale.ROOT))
            ? tag(username, text) : findAndTag(text);
    }

    private static Component findAndTag(Component text) {
        if (!enabled || text == null) return text;
        for (String word : text.getString().split("[^A-Za-z0-9_]+"))
            if (players.containsKey(word.toLowerCase(Locale.ROOT))) return tag(word, text);
        return text;
    }
    private final HttpClient http = HttpClient.newHttpClient();

    @Override
    public void onInitializeClient() {
        load();
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.solartagger.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K,
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("solartagger", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            refreshHolograms(client);
            while (key.consumeClick()) client.gui.setScreen(new MenuScreen());
        });
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "SolarTagger");
            t.setDaemon(true);
            return t;
        }).scheduleWithFixedDelay(this::refresh, 0, 60, TimeUnit.SECONDS);
    }

    private void refresh() {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(URL + "?t=" + System.currentTimeMillis())).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() != 200) return;

            Map<String, Map<String, String>> next = new HashMap<>();
            for (JsonElement e : JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonArray("players")) {
                JsonObject p = e.getAsJsonObject();
                if (!p.has("rankings") || !p.has("username")) continue;
                Map<String, String> ranks = new LinkedHashMap<>();
                p.getAsJsonObject("rankings").entrySet()
                    .forEach(r -> ranks.put(r.getKey(), r.getValue().getAsString()));
                next.put(p.get("username").getAsString().toLowerCase(Locale.ROOT), ranks);
            }
            if (!next.equals(players)) { players = next; dirty = true; }
        } catch (Exception ex) {
            System.err.println("[SolarTagger] " + ex);
        }
    }

    /** Returns the name with a tier in front, or the name unchanged if unranked. */
    public static Component tag(String username, Component original) {
        Map<String, String> ranks = players.get(username.toLowerCase(Locale.ROOT));
        if (!enabled || ranks == null) return original;

        int best = Integer.MAX_VALUE;
        String bestMode = "";
        for (Map.Entry<String, String> r : ranks.entrySet()) {
            if (!mode.equalsIgnoreCase("Overall") && !mode.equalsIgnoreCase(r.getKey())) continue;
            int i = ORDER.indexOf(r.getValue());
            if (i >= 0 && i < best) { best = i; bestMode = r.getKey(); }
        }
        boolean unranked = best == Integer.MAX_VALUE;
        if (unranked) {
            if (mode.equalsIgnoreCase("Overall")) return original;
            bestMode = mode; // show "UR" for the mode picked in the menu
        }

        int icon = ICONS.indexOf(bestMode.toLowerCase(Locale.ROOT));
        Component logo = icon >= 0
            ? Component.literal(String.valueOf((char) (0xE000 + icon))).withStyle(ICON_STYLE)
            : Component.literal(bestMode);

        // logo first, then the tier, then the name
        var out = Component.empty().append(logo).append(" ");
        if (showTier)
            out.append(Component.literal((unranked ? "UR" : ORDER.get(best)) + " ")
                .withStyle(unranked ? ChatFormatting.DARK_GRAY : COLORS[best / 2]));
        return out.append(original);
    }
}
