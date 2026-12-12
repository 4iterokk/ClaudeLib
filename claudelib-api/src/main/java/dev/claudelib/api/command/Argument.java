package dev.claudelib.api.command;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * A named, typed command argument. Immutable: {@link #optional()} and friends return copies. Keep
 * arguments in constants and read them type-safely with {@link CommandContext#get(Argument)}.
 *
 * <pre>{@code
 * static final Argument<Player> TARGET = Argument.player("target");
 * static final Argument<Integer> AMOUNT = Argument.integer("amount", 1, 64).optional(1);
 * static final Argument<Player> WHO = Argument.player("player").optionalOr(sender -> (Player) sender);
 * static final Argument<String> REASON = Argument.greedyString("reason").optional("No reason");
 * }</pre>
 *
 * @param <T> value type
 */
public final class Argument<T> {

    private final String name;
    private final ArgumentType<T> type;
    private final boolean optional;
    private final Function<CommandSender, ? extends T> defaultValue;
    private final BiFunction<CommandSender, String, ? extends Collection<String>> suggestions;

    private Argument(String name, ArgumentType<T> type, boolean optional,
                     Function<CommandSender, ? extends T> defaultValue,
                     BiFunction<CommandSender, String, ? extends Collection<String>> suggestions) {
        this.name = name;
        this.type = type;
        this.optional = optional;
        this.defaultValue = defaultValue;
        this.suggestions = suggestions;
    }

    /**
     * Argument of any type.
     *
     * <pre>{@code Argument<Kit> kit = Argument.of("kit", KIT_TYPE); }</pre>
     *
     * @param name name, {@code [a-z0-9_-]+}
     * @param type type
     * @param <T>  value type
     * @return required argument
     */
    public static <T> Argument<T> of(String name, ArgumentType<T> type) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        if (!name.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException("Argument name must match [a-z0-9_-]+: " + name);
        }
        return new Argument<>(name, type, false, null, null);
    }

    /** @param name name @return one-word string argument ({@link ArgumentTypes#word()}) */
    public static Argument<String> string(String name) {
        return of(name, ArgumentTypes.word());
    }

    /** @param name name @return rest-of-line string argument; must be last ({@link ArgumentTypes#greedyString()}) */
    public static Argument<String> greedyString(String name) {
        return of(name, ArgumentTypes.greedyString());
    }

    /** @param name name @return integer argument */
    public static Argument<Integer> integer(String name) {
        return of(name, ArgumentTypes.integer());
    }

    /** @param name name @param min min, inclusive @param max max, inclusive @return integer argument */
    public static Argument<Integer> integer(String name, int min, int max) {
        return of(name, ArgumentTypes.integer(min, max));
    }

    /** @param name name @return decimal argument */
    public static Argument<Double> decimal(String name) {
        return of(name, ArgumentTypes.decimal());
    }

    /** @param name name @param min min, inclusive @param max max, inclusive @return decimal argument */
    public static Argument<Double> decimal(String name, double min, double max) {
        return of(name, ArgumentTypes.decimal(min, max));
    }

    /** @param name name @return boolean argument */
    public static Argument<Boolean> bool(String name) {
        return of(name, ArgumentTypes.bool());
    }

    /** @param name name @return online player argument */
    public static Argument<Player> player(String name) {
        return of(name, ArgumentTypes.player());
    }

    /** @param name name @return cached offline player argument */
    public static Argument<OfflinePlayer> offlinePlayer(String name) {
        return of(name, ArgumentTypes.offlinePlayer());
    }

    /** @param name name @return world argument */
    public static Argument<World> world(String name) {
        return of(name, ArgumentTypes.world());
    }

    /** @param name name @return material argument */
    public static Argument<Material> material(String name) {
        return of(name, ArgumentTypes.material());
    }

    /** @param name name @param values allowed values @return fixed-choice argument */
    public static Argument<String> choice(String name, String... values) {
        return of(name, ArgumentTypes.choice(values));
    }

    /** @param name name @param type enum class @param <E> enum type @return enum argument */
    public static <E extends Enum<E>> Argument<E> enumOf(String name, Class<E> type) {
        return of(name, ArgumentTypes.enumOf(type));
    }

    /**
     * Optional without a default: {@link CommandContext#find(Argument)} is empty when omitted.
     *
     * <pre>{@code Argument<Player> target = Argument.player("target").optional(); }</pre>
     *
     * @return optional copy
     */
    public Argument<T> optional() {
        return new Argument<>(name, type, true, null, suggestions);
    }

    /**
     * Optional with a fixed default.
     *
     * <pre>{@code Argument<Integer> amount = Argument.integer("amount").optional(1); }</pre>
     *
     * @param value default value
     * @return optional copy
     */
    public Argument<T> optional(T value) {
        Objects.requireNonNull(value, "value");
        return new Argument<>(name, type, true, sender -> value, suggestions);
    }

    /**
     * Optional with a default computed from the sender (e.g. the sender themself). If the function
     * returns {@code null} the value is absent.
     *
     * <pre>{@code
     * Argument<Player> target = Argument.player("target")
     *         .optionalOr(sender -> sender instanceof Player p ? p : null);
     * }</pre>
     *
     * @param value default value function
     * @return optional copy
     */
    public Argument<T> optionalOr(Function<CommandSender, ? extends T> value) {
        Objects.requireNonNull(value, "value");
        return new Argument<>(name, type, true, value, suggestions);
    }

    /**
     * Replaces the type's tab completions.
     *
     * <pre>{@code Argument.string("arena").suggests((sender, prefix) -> arenas.names()); }</pre>
     *
     * @param suggestions completions for (sender, typed prefix)
     * @return copy
     */
    public Argument<T> suggests(BiFunction<CommandSender, String, ? extends Collection<String>> suggestions) {
        return new Argument<>(name, type, optional, defaultValue, Objects.requireNonNull(suggestions, "suggestions"));
    }

    /**
     * Replaces the type's tab completions with fixed values.
     *
     * <pre>{@code Argument.integer("amount").suggests("1", "16", "64"); }</pre>
     *
     * @param values completions
     * @return copy
     */
    public Argument<T> suggests(String... values) {
        List<String> list = List.of(values);
        return suggests((sender, prefix) -> list);
    }

    /** @return argument name */
    public String name() {
        return name;
    }

    /** @return argument type */
    public ArgumentType<T> type() {
        return type;
    }

    /** @return whether the argument may be omitted */
    public boolean isOptional() {
        return optional;
    }

    /** @return whether it consumes the rest of the input */
    public boolean isGreedy() {
        return type.greedy();
    }

    /**
     * Default value for a sender, if any.
     *
     * <pre>{@code Optional<Integer> d = AMOUNT.defaultValue(sender); }</pre>
     *
     * @param sender sender
     * @return default value
     */
    public Optional<T> defaultValue(CommandSender sender) {
        return defaultValue == null ? Optional.empty() : Optional.ofNullable(defaultValue.apply(sender));
    }

    /**
     * Completions for the typed prefix (custom ones if set, else the type's).
     *
     * <pre>{@code List<String> s = TARGET.suggest(sender, "St"); }</pre>
     *
     * @param sender sender
     * @param prefix typed prefix
     * @return candidates (not yet filtered)
     */
    public List<String> suggest(CommandSender sender, String prefix) {
        if (suggestions != null) {
            Collection<String> c = suggestions.apply(sender, prefix);
            return c == null ? List.of() : List.copyOf(c);
        }
        return type.suggest(sender, prefix);
    }

    /**
     * Usage token: {@code <name>}, {@code [name]}, {@code <name...>}.
     *
     * <pre>{@code TARGET.usage(); // "<target>" }</pre>
     *
     * @return usage token
     */
    public String usage() {
        String n = isGreedy() ? name + "..." : name;
        return optional ? "[" + n + "]" : "<" + n + ">";
    }

    @Override
    public String toString() {
        return usage() + ":" + type.name();
    }
}
