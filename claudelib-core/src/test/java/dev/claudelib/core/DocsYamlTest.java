package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.core.parse.MenuParser;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every full menu shown in docs/ and shipped by the example plugin must parse without errors. */
class DocsYamlTest extends CoreTestBase {

    private static final Pattern YAML_BLOCK = Pattern.compile("```yaml\\n(.*?)```", Pattern.DOTALL);

    private static Path root() {
        return Path.of(System.getProperty("claudelib.root", ".."));
    }

    private void assertParses(String name, String yaml) {
        MenuParser.Outcome o = core.parser().parse(owner, name, new StringReader(yaml), Optional.empty(), "doc");
        List<ConfigError> errors = o.errors().stream().filter(e -> e.severity() == ConfigError.Severity.ERROR).toList();
        assertTrue(o.menu().isPresent() && errors.isEmpty(), () -> name + " does not parse:\n" + yaml + "\n" + errors);
    }

    @Test
    void docMenusParse() throws IOException {
        List<Path> docs;
        try (Stream<Path> s = Files.walk(root().resolve("docs"))) {
            docs = s.filter(p -> p.toString().endsWith(".md")).toList();
        }
        int checked = 0;
        for (Path doc : docs) {
            Matcher m = YAML_BLOCK.matcher(Files.readString(doc).replace("\r\n", "\n"));
            while (m.find()) {
                if (m.group(1).contains("menu_title:")) {
                    assertParses(doc.getFileName() + " block " + (++checked), m.group(1));
                }
            }
        }
        assertTrue(checked >= 5, "expected several menu examples in docs, found " + checked);
    }

    @Test
    void exampleMenusParse() throws IOException {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> s = Files.walk(root().resolve("claudelib-example/src/main/resources/menus"))) {
            s.filter(p -> p.toString().endsWith(".yml")).forEach(files::add);
        }
        assertTrue(!files.isEmpty());
        for (Path f : files) {
            assertParses(f.getFileName().toString(), Files.readString(f));
        }
    }

    /** The syntax showcase must use every key correctly: no errors and no warnings. */
    @Test
    void showcaseHasNoWarnings() throws IOException {
        Path dir = root().resolve("claudelib-example/src/main/resources/menus");
        for (String name : List.of("showcase", "showcase_hopper")) {
            String yaml = Files.readString(dir.resolve(name + ".yml"));
            MenuParser.Outcome o = core.parser().parse(owner, name, new StringReader(yaml), Optional.empty(), "doc");
            // claudeexample:* extensions are registered by the example plugin, not in this test.
            List<ConfigError> problems = o.errors().stream()
                    .filter(e -> !e.message().contains("not registered (yet)")).toList();
            assertTrue(o.menu().isPresent() && problems.isEmpty(), () -> name + ": " + problems);
        }
    }
}
