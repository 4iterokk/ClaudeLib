package dev.claudelib.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every ```java block in docs/ must be preceded by {@code <!-- snippet:NAME -->} and be identical
 * (after de-indenting) to the {@code // @snippet:NAME ... // @end} region in the example sources,
 * which the build compiles. So documentation code cannot rot.
 */
class SnippetTest {

    private static final Pattern START = Pattern.compile("^\\s*// @snippet:([a-z0-9-]+)\\s*$");
    private static final Pattern END = Pattern.compile("^\\s*// @end\\s*$");
    private static final Pattern DOC_BLOCK = Pattern.compile(
            "(?:<!-- snippet:([a-z0-9-]+) -->\\s*\\n)?```java\\n(.*?)```", Pattern.DOTALL);

    private static Path root() {
        return Path.of(System.getProperty("claudelib.root", ".."));
    }

    static Map<String, String> snippets() throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        List<Path> sources;
        try (Stream<Path> s = Files.walk(root().resolve("claudelib-example/src/main/java"))) {
            sources = s.filter(p -> p.toString().endsWith(".java")).toList();
        }
        for (Path file : sources) {
            List<String> lines = Files.readAllLines(file);
            String name = null;
            List<String> body = new ArrayList<>();
            for (String line : lines) {
                Matcher m = START.matcher(line);
                if (m.matches()) {
                    name = m.group(1);
                    body.clear();
                } else if (name != null && END.matcher(line).matches()) {
                    if (out.put(name, dedent(body)) != null) {
                        fail("Duplicate snippet " + name);
                    }
                    name = null;
                } else if (name != null) {
                    body.add(line);
                }
            }
        }
        return out;
    }

    static String dedent(List<String> lines) {
        int min = lines.stream().filter(l -> !l.isBlank())
                .mapToInt(l -> l.length() - l.stripLeading().length()).min().orElse(0);
        StringBuilder sb = new StringBuilder();
        for (String l : lines) {
            sb.append(l.isBlank() ? "" : l.substring(min)).append('\n');
        }
        return sb.toString();
    }

    @Test
    void docsUseOnlyCompiledSnippets() throws IOException {
        Map<String, String> snippets = snippets();
        assertFalse(snippets.isEmpty(), "no snippets found");
        List<Path> docs;
        try (Stream<Path> s = Files.walk(root().resolve("docs"))) {
            docs = s.filter(p -> p.toString().endsWith(".md")).toList();
        }
        assertFalse(docs.isEmpty(), "no docs found");
        int checked = 0;
        for (Path doc : docs) {
            String text = Files.readString(doc).replace("\r\n", "\n");
            Matcher m = DOC_BLOCK.matcher(text);
            while (m.find()) {
                String name = m.group(1);
                if (name == null) {
                    fail(doc.getFileName() + ": ```java block without <!-- snippet:NAME --> marker:\n" + m.group(2));
                }
                assertTrue(snippets.containsKey(name), doc.getFileName() + ": unknown snippet '" + name + "'");
                assertEquals(snippets.get(name), m.group(2), doc.getFileName() + ": snippet '" + name
                        + "' differs from claudelib-example sources");
                checked++;
            }
        }
        assertTrue(checked > 0, "no java blocks checked");
    }

    /** Prints all snippets; handy when updating docs. */
    public static void main(String[] args) throws IOException {
        snippets().forEach((k, v) -> System.out.println("<!-- snippet:" + k + " -->\n```java\n" + v + "```\n"));
    }
}
