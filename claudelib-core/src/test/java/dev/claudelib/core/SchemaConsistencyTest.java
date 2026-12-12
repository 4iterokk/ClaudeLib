package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.claudelib.core.parse.MenuParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** schema/menu.schema.json and the parser must list exactly the same keys (AGENTS.md §8). */
class SchemaConsistencyTest {

    private static JsonObject schema() throws IOException {
        Path root = Path.of(System.getProperty("claudelib.root", ".."));
        return JsonParser.parseString(Files.readString(root.resolve("schema/menu.schema.json"))).getAsJsonObject();
    }

    private static Set<String> props(JsonObject obj) {
        return new TreeSet<>(obj.getAsJsonObject("properties").keySet());
    }

    @Test
    void menuKeys() throws IOException {
        assertEquals(new TreeSet<>(MenuParser.MENU_KEYS), props(schema()));
    }

    @Test
    void itemKeys() throws IOException {
        assertEquals(new TreeSet<>(MenuParser.ITEM_KEYS), props(schema().getAsJsonObject("$defs").getAsJsonObject("item")));
    }

    @Test
    void paginationAndRequirementKeys() throws IOException {
        JsonObject defs = schema().getAsJsonObject("$defs");
        assertEquals(new TreeSet<>(MenuParser.PAGINATION_KEYS), props(defs.getAsJsonObject("pagination")));
        assertEquals(new TreeSet<>(MenuParser.ANIMATION_KEYS), props(defs.getAsJsonObject("animation")));
        assertEquals(new TreeSet<>(MenuParser.REQUIREMENT_BLOCK_KEYS), props(defs.getAsJsonObject("requirementBlock")));
        assertEquals(new TreeSet<>(MenuParser.REQUIREMENT_ENTRY_KEYS), props(defs.getAsJsonObject("requirement")));
    }
}
