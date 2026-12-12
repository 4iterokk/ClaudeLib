package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.claudelib.api.ClaudeLib;
import dev.claudelib.api.menu.LoadResult;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** validate / dump-registry tooling used by agents (AGENTS.md §9). */
class ToolingTest extends CoreTestBase {

    @Test
    void apiIsRegisteredAsService() {
        assertTrue(ClaudeLib.isAvailable());
        assertEquals(core, ClaudeLib.api());
    }

    @Test
    void dumpRegistryListsEverything() throws Exception {
        core.actions().register(owner, "queue", c -> { }, "[testowner:queue] <mode>");
        load("id: dumped\nmenu_title: x\nrows: 1\n");
        JsonObject json = RegistryDumper.dump(core);
        String text = json.toString();
        assertTrue(text.contains("\"key\":\"message\""));
        assertTrue(text.contains("\"key\":\"testowner:queue\""));
        assertTrue(text.contains("\"key\":\"has permission\""));
        assertTrue(text.contains("{arg:<name>}"));
        assertTrue(text.contains("testowner:dumped"));
        Path out = RegistryDumper.write(core);
        assertTrue(Files.size(out) > 100);
    }

    @Test
    void validateReportsWithoutRegistering() throws Exception {
        Path file = Files.createTempFile("menu", ".yml");
        Files.writeString(file, "menu_title: x\nrows: 1\nitems:\n  a: { material: NOPE, slot: 0 }\n");
        LoadResult r = core.menus().validate(owner, file);
        assertTrue(r.hasErrors());
        assertTrue(r.errors().get(0).toString().contains(":4 items.a.material"), r.errors().toString());
        assertTrue(core.menus().menus(owner).isEmpty());
    }

    @Test
    void validateCommandRuns() {
        var p = server.addPlayer();
        p.setOp(true);
        load("id: v\nmenu_title: x\nrows: 1\n");
        assertTrue(server.dispatchCommand(server.getConsoleSender(), "claudelib list"));
        assertTrue(server.dispatchCommand(server.getConsoleSender(), "claudelib dump-registry"));
        assertTrue(p.performCommand("claudelib open testowner:v"));
        assertEquals("v", core.menus().session(p).orElseThrow().menu().id().key());
    }
}
