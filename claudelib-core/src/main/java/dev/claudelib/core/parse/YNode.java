package dev.claudelib.core.parse;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;
import org.yaml.snakeyaml.nodes.Tag;

/**
 * Minimal YAML tree that keeps 1-based line numbers (Bukkit's YamlConfiguration drops them).
 * Built from SnakeYAML's composed node graph, which is what YamlConfiguration uses internally.
 */
public sealed interface YNode {

    int line();

    /** Human readable type for error messages. */
    String typeName();

    record YScalar(String value, boolean isNull, int line) implements YNode {
        @Override
        public String typeName() {
            return isNull ? "null" : "scalar";
        }
    }

    record YList(List<YNode> items, int line) implements YNode {
        @Override
        public String typeName() {
            return "list";
        }
    }

    record YMap(Map<String, YNode> entries, Map<String, Integer> keyLines, int line) implements YNode {
        @Override
        public String typeName() {
            return "map";
        }

        public YNode get(String key) {
            return entries.get(key);
        }

        public boolean has(String key) {
            return entries.containsKey(key);
        }

        public int lineOf(String key) {
            return keyLines.getOrDefault(key, line);
        }
    }

    /**
     * Parses YAML text.
     *
     * @throws org.yaml.snakeyaml.error.YAMLException on syntax errors
     */
    static YNode parse(Reader reader) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(50);
        Yaml yaml = new Yaml(new SafeConstructor(options));
        Node root = yaml.compose(reader);
        if (root == null) {
            return new YMap(Map.of(), Map.of(), 1);
        }
        return convert(root);
    }

    private static YNode convert(Node node) {
        int line = node.getStartMark() == null ? 0 : node.getStartMark().getLine() + 1;
        if (node instanceof ScalarNode s) {
            return new YScalar(s.getValue(), Tag.NULL.equals(s.getTag()), line);
        }
        if (node instanceof SequenceNode seq) {
            List<YNode> items = new ArrayList<>();
            for (Node n : seq.getValue()) {
                items.add(convert(n));
            }
            return new YList(Collections.unmodifiableList(items), line);
        }
        MappingNode map = (MappingNode) node;
        Map<String, YNode> entries = new LinkedHashMap<>();
        Map<String, Integer> lines = new LinkedHashMap<>();
        for (NodeTuple t : map.getValue()) {
            Node k = t.getKeyNode();
            String key = k instanceof ScalarNode ks ? ks.getValue() : String.valueOf(k);
            entries.put(key, convert(t.getValueNode()));
            lines.put(key, k.getStartMark() == null ? line : k.getStartMark().getLine() + 1);
        }
        return new YMap(Collections.unmodifiableMap(entries), Collections.unmodifiableMap(lines), line);
    }

    /** Converts to plain Java objects (String / List / Map) for requirement configs. */
    static Object toJava(YNode node) {
        return switch (node) {
            case YScalar s -> s.isNull() ? null : s.value();
            case YList l -> l.items().stream().map(YNode::toJava).toList();
            case YMap m -> {
                Map<String, Object> out = new LinkedHashMap<>();
                m.entries().forEach((k, v) -> out.put(k, toJava(v)));
                yield out;
            }
        };
    }
}
