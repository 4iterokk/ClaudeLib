package dev.claudelib.api.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiFunction;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Built-in {@link ArgumentType}s. Invalid input produces {@code command-*} messages from ClaudeLib's
 * {@code messages.yml}. Usually used through the {@link Argument} factories.
 *
 * <pre>{@code
 * Argument<Integer> amount = Argument.of("amount", ArgumentTypes.integer(1, 64));
 * }</pre>
 */
public final class ArgumentTypes {

    private static final List<String> BOOLEANS = List.of("true", "false");

    private ArgumentTypes() {
    }

    /**
     * Custom type from lambdas.
     *
     * <pre>{@code
     * ArgumentType<Arena> ARENA = ArgumentTypes.of("arena",
     *         (sender, input) -> arenas.find(input).orElseThrow(() -> new ArgumentParseException("<red>No arena " + input)),
     *         (sender, prefix) -> arenas.names());
     * }</pre>
     *
     * @param name      type name
     * @param parser    parses input or throws {@link ArgumentParseException}
     * @param suggester completions, may be {@code null}
     * @param <T>       value type
     * @return the type
     */
    public static <T> ArgumentType<T> of(String name, BiFunction<CommandSender, String, T> parser,
                                         BiFunction<CommandSender, String, ? extends List<String>> suggester) {
        return new Simple<>(name, parser, suggester, false);
    }

    /**
     * One word.
     *
     * <pre>{@code ArgumentType<String> t = ArgumentTypes.word(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<String> word() {
        return new Simple<>("word", (s, in) -> in, null, false);
    }

    /**
     * All remaining words, joined with spaces; must be the last argument.
     *
     * <pre>{@code ArgumentType<String> t = ArgumentTypes.greedyString(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<String> greedyString() {
        return new Simple<>("greedy_string", (s, in) -> in, null, true);
    }

    /**
     * Any integer.
     *
     * <pre>{@code ArgumentType<Integer> t = ArgumentTypes.integer(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<Integer> integer() {
        return integer(Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    /**
     * Integer in {@code [min, max]}. Ranges of up to 20 values are suggested.
     *
     * <pre>{@code ArgumentType<Integer> t = ArgumentTypes.integer(1, 10); }</pre>
     *
     * @param min minimum, inclusive
     * @param max maximum, inclusive
     * @return the type
     */
    public static ArgumentType<Integer> integer(int min, int max) {
        if (min > max) {
            throw new IllegalArgumentException("min > max");
        }
        return new Simple<>("integer", (s, in) -> {
            int v;
            try {
                v = Integer.parseInt(in);
            } catch (NumberFormatException e) {
                throw ArgumentParseException.key("invalid-number", "input", in);
            }
            if (v < min || v > max) {
                throw ArgumentParseException.key("number-out-of-range", "input", in,
                        "min", String.valueOf(min), "max", String.valueOf(max));
            }
            return v;
        }, (s, p) -> {
            if ((long) max - min >= 20) {
                return List.of();
            }
            List<String> out = new ArrayList<>();
            for (int i = min; i <= max; i++) {
                out.add(String.valueOf(i));
            }
            return out;
        }, false);
    }

    /**
     * Any finite decimal number.
     *
     * <pre>{@code ArgumentType<Double> t = ArgumentTypes.decimal(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<Double> decimal() {
        return decimal(-Double.MAX_VALUE, Double.MAX_VALUE);
    }

    /**
     * Decimal number in {@code [min, max]}.
     *
     * <pre>{@code ArgumentType<Double> t = ArgumentTypes.decimal(0, 1); }</pre>
     *
     * @param min minimum, inclusive
     * @param max maximum, inclusive
     * @return the type
     */
    public static ArgumentType<Double> decimal(double min, double max) {
        if (min > max) {
            throw new IllegalArgumentException("min > max");
        }
        return new Simple<>("decimal", (s, in) -> {
            double v;
            try {
                v = Double.parseDouble(in);
            } catch (NumberFormatException e) {
                throw ArgumentParseException.key("invalid-number", "input", in);
            }
            if (!Double.isFinite(v)) {
                throw ArgumentParseException.key("invalid-number", "input", in);
            }
            if (v < min || v > max) {
                throw ArgumentParseException.key("number-out-of-range", "input", in,
                        "min", format(min), "max", format(max));
            }
            return v;
        }, null, false);
    }

    /**
     * {@code true} / {@code false} (also {@code yes}/{@code no}, {@code on}/{@code off}).
     *
     * <pre>{@code ArgumentType<Boolean> t = ArgumentTypes.bool(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<Boolean> bool() {
        return new Simple<>("boolean", (s, in) -> switch (in.toLowerCase(Locale.ROOT)) {
            case "true", "yes", "on" -> true;
            case "false", "no", "off" -> false;
            default -> throw ArgumentParseException.key("invalid-boolean", "input", in);
        }, (s, p) -> BOOLEANS, false);
    }

    /**
     * Online player by exact name (case-insensitive); suggests players the sender can see.
     *
     * <pre>{@code ArgumentType<Player> t = ArgumentTypes.player(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<Player> player() {
        return new Simple<>("player", (s, in) -> {
            Player p = Bukkit.getPlayerExact(in);
            if (p == null || (s instanceof Player viewer && !viewer.canSee(p))) {
                throw ArgumentParseException.key("player-not-online", "input", in);
            }
            return p;
        }, ArgumentTypes::playerNames, false);
    }

    /**
     * Player who has joined before (from the server's cache, no blocking lookup); suggests online players.
     *
     * <pre>{@code ArgumentType<OfflinePlayer> t = ArgumentTypes.offlinePlayer(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<OfflinePlayer> offlinePlayer() {
        return new Simple<>("offline_player", (s, in) -> {
            OfflinePlayer p = Bukkit.getOfflinePlayerIfCached(in);
            if (p == null) {
                throw ArgumentParseException.key("player-unknown", "input", in);
            }
            return p;
        }, ArgumentTypes::playerNames, false);
    }

    /**
     * Loaded world by name.
     *
     * <pre>{@code ArgumentType<World> t = ArgumentTypes.world(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<World> world() {
        return new Simple<>("world", (s, in) -> {
            World w = Bukkit.getWorld(in);
            if (w == null) {
                throw ArgumentParseException.key("invalid-world", "input", in);
            }
            return w;
        }, (s, p) -> Bukkit.getWorlds().stream().map(World::getName).toList(), false);
    }

    /**
     * Material by name or key ({@code diamond_sword}, {@code minecraft:diamond_sword}).
     *
     * <pre>{@code ArgumentType<Material> t = ArgumentTypes.material(); }</pre>
     *
     * @return the type
     */
    public static ArgumentType<Material> material() {
        return new Simple<>("material", (s, in) -> {
            Material m = Material.matchMaterial(in);
            if (m == null || m.isLegacy()) {
                throw ArgumentParseException.key("invalid-material", "input", in);
            }
            return m;
        }, (s, prefix) -> {
            String pre = prefix.toLowerCase(Locale.ROOT);
            return Arrays.stream(Material.values()).filter(m -> !m.isLegacy())
                    .map(m -> m.getKey().getKey()).filter(k -> k.startsWith(pre)).toList();
        }, false);
    }

    /**
     * One of fixed values (case-insensitive); the value is returned as written in {@code values}.
     *
     * <pre>{@code ArgumentType<String> t = ArgumentTypes.choice("solo", "duo", "squad"); }</pre>
     *
     * @param values allowed values
     * @return the type
     */
    public static ArgumentType<String> choice(String... values) {
        List<String> list = List.of(values);
        if (list.isEmpty()) {
            throw new IllegalArgumentException("choice needs at least one value");
        }
        return new Simple<>("choice", (s, in) -> list.stream().filter(v -> v.equalsIgnoreCase(in)).findFirst()
                .orElseThrow(() -> ArgumentParseException.key("invalid-choice", "input", in,
                        "choices", String.join(", ", list))),
                (s, p) -> list, false);
    }

    /**
     * Enum constant by name (case-insensitive, {@code -} accepted for {@code _}).
     *
     * <pre>{@code ArgumentType<GameMode> t = ArgumentTypes.enumOf(GameMode.class); }</pre>
     *
     * @param type enum class
     * @param <E>  enum type
     * @return the type
     */
    public static <E extends Enum<E>> ArgumentType<E> enumOf(Class<E> type) {
        Objects.requireNonNull(type, "type");
        List<String> names = Arrays.stream(type.getEnumConstants())
                .map(e -> e.name().toLowerCase(Locale.ROOT)).toList();
        return new Simple<>("enum", (s, in) -> {
            String n = in.replace('-', '_');
            for (E e : type.getEnumConstants()) {
                if (e.name().equalsIgnoreCase(n)) {
                    return e;
                }
            }
            throw ArgumentParseException.key("invalid-choice", "input", in, "choices", String.join(", ", names));
        }, (s, p) -> names, false);
    }

    private static List<String> playerNames(CommandSender sender, String prefix) {
        return Bukkit.getOnlinePlayers().stream()
                .filter(p -> !(sender instanceof Player viewer) || viewer.canSee(p))
                .map(Player::getName).toList();
    }

    private static String format(double d) {
        return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(d);
    }

    private record Simple<T>(String name, BiFunction<CommandSender, String, T> parser,
                             BiFunction<CommandSender, String, ? extends List<String>> suggester,
                             boolean greedy) implements ArgumentType<T> {

        private Simple {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(parser, "parser");
        }

        @Override
        public T parse(CommandSender sender, String input) {
            return Objects.requireNonNull(parser.apply(sender, input), "parser returned null");
        }

        @Override
        public List<String> suggest(CommandSender sender, String prefix) {
            if (suggester == null) {
                return List.of();
            }
            List<String> out = suggester.apply(sender, prefix);
            return out == null ? List.of() : out;
        }
    }
}
