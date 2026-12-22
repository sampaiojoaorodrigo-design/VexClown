package dev.netherteam;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Sem cache: todo arquivo é lido do disco a cada uso. */
public final class KitManager {
    public static final List<String> KITS = List.of(
            "clown", "TorrianTheTitan", "EmberRat", "4blaze", "FerreMC", "Shoebilly_", "clown2");

    private static final Path BASE = FabricLoader.getInstance().getConfigDir().resolve("vexbot");
    private static final Path DIR = BASE.resolve("kits");

    /** Cria só o que não existe. Nunca sobrescreve os seus arquivos. */
    public static void createDefaults() {
        try {
            Files.createDirectories(DIR);
            for (String kit : KITS) {
                Path file = DIR.resolve(kit + ".json");
                if (Files.exists(file)) continue;
                if (kit.equals("Shoebilly_")) {
                    try (InputStream in = KitManager.class.getResourceAsStream("/defaults/Shoebilly_.json")) {
                        Files.copy(in, file);
                    }
                } else {
                    Files.writeString(file, "{\n  \"mode\": \"vexbot\",\n  \"vexbotKit\": \"" + kit + "\"\n}\n");
                }
            }
            Path settings = BASE.resolve("netherteam.json");
            if (!Files.exists(settings)) {
                Files.writeString(settings, "{\n  \"spawnCommand\": \"vexbot spawn {name} {x} {y} {z}\"\n}\n");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível criar config/vexbot", e);
        }
    }

    private static JsonObject read(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonReader json = new JsonReader(reader);
            json.setStrictness(Strictness.LENIENT); // permite // comentários
            return JsonParser.parseReader(json).getAsJsonObject();
        }
    }

    public static String spawnCommand() throws IOException {
        return read(BASE.resolve("netherteam.json")).get("spawnCommand").getAsString();
    }

    /** Converte o JSON do kit nos comandos que equipam o bot. */
    public static List<String> load(String kit) throws IOException {
        JsonObject json = read(DIR.resolve(kit + ".json"));
        String mode = json.get("mode").getAsString();
        List<String> commands = new ArrayList<>();
        switch (mode) {
            case "vexbot" -> commands.add("vexbot givekit " + json.get("vexbotKit").getAsString() + " {name}");
            case "kitid" -> commands.add("vexbot givekitid {name} " + json.get("kitId").getAsString());
            case "items" -> {
                commands.add("clear {name}");
                for (Map.Entry<String, com.google.gson.JsonElement> e : json.getAsJsonObject("items").entrySet()) {
                    commands.add("item replace entity {name} " + e.getKey() + " with " + e.getValue().getAsString());
                }
            }
            default -> throw new IOException("mode inválido: " + mode + " (use vexbot, kitid ou items)");
        }
        return commands;
    }
}
