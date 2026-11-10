package dev.claudelib.core.action;

import dev.claudelib.api.action.ActionArgs;
import dev.claudelib.api.action.ActionFlag;
import dev.claudelib.api.action.ActionType;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.core.Core;
import dev.claudelib.core.Ctx;
import dev.claudelib.core.menu.MenuSessionImpl;
import dev.claudelib.core.text.TextPipeline;
import dev.claudelib.core.text.TextPipeline.Escape;
import dev.claudelib.core.util.Sounds;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Registers the built-in {@code [type]} actions. */
public final class BuiltinActions {

    public static final String BUNGEE_CHANNEL = "BungeeCord";

    private BuiltinActions() {
    }

    public static void register(Core core) {
        ActionRegistryImpl r = core.actions();

        r.registerBuiltin("player", ctx -> {
            String cmd = ctx.argument();
            if (!cmd.isEmpty()) {
                ctx.player().performCommand(cmd);
            }
        }, "[player] <command> — run as the player (no leading /)", Escape.COMMAND);

        r.registerBuiltin("console", ctx -> {
            String cmd = ctx.argument();
            if (!cmd.isEmpty()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            }
        }, "[console] <command> — run as console", Escape.COMMAND);

        r.registerBuiltin("op", ctx -> {
            if (!core.config().allowOpAction()) {
                core.plugin().getLogger().warning("[op] action used in " + ctx.menu().id()
                        + " but allow-op-action is false in config.yml");
                return;
            }
            Player p = ctx.player();
            boolean wasOp = p.isOp();
            try {
                if (!wasOp) {
                    p.setOp(true);
                }
                p.performCommand(ctx.argument());
            } finally {
                if (!wasOp) {
                    p.setOp(false);
                }
            }
        }, "[op] <command> — run as the player with temporary op (disabled by default)", Escape.COMMAND);

        ActionFlag all = ActionFlag.toggle("all", "Every online player");
        ActionFlag world = ActionFlag.toggle("world", "Every player in the player's world");
        ActionFlag perm = ActionFlag.text("perm", "Only receivers with this permission", "permission");

        r.registerBuiltin(ActionType.builder("message")
                .usage("[message] <text> [-all|-world] [-perm:<permission>]")
                .description("Chat message to the player (or to -all / -world)")
                .argument(ActionType.ArgumentMode.TEMPLATE)
                .flags(all, world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    Component msg = ctx.text(ctx.argument());
                    receivers(ctx, ctx.args(), false).forEach(p -> p.sendMessage(msg));
                })
                .build());

        r.registerBuiltin(ActionType.builder("broadcast")
                .usage("[broadcast] <text> [-world] [-perm:<permission>]")
                .description("Chat message to everyone (and console)")
                .argument(ActionType.ArgumentMode.TEMPLATE)
                .flags(world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    Component msg = ctx.text(ctx.argument());
                    if (ctx.args().has("world") || ctx.args().flag("perm").isPresent()) {
                        receivers(ctx, ctx.args(), true).forEach(p -> p.sendMessage(msg));
                    } else {
                        Bukkit.getServer().broadcast(msg);
                    }
                })
                .build());

        r.registerBuiltin(ActionType.builder("actionbar")
                .usage("[actionbar] <text> [-duration|-d:<duration>] [-all|-world] [-perm:<permission>]")
                .description("Action bar message; -d keeps it visible longer than vanilla's ~2s")
                .argument(ActionType.ArgumentMode.TEMPLATE)
                .flags(ActionFlag.duration("duration", "How long to keep it visible", "d"), all, world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    Component msg = ctx.text(ctx.argument());
                    int ticks = ctx.args().ticks("duration", 0);
                    receivers(ctx, ctx.args(), false).forEach(p -> core.displays().actionBar(p, msg, ticks));
                })
                .build());

        r.registerBuiltin(ActionType.builder("title")
                .usage("[title] <title>;<subtitle> [-in:<duration>] [-stay:<duration>] [-out:<duration>] "
                        + "[-subtitle|-sub:<text>] [-all|-world]")
                .description("Title + subtitle; the old form title;subtitle;fadeIn;stay;fadeOut also works")
                .argument(ActionType.ArgumentMode.TEMPLATE)
                .flags(ActionFlag.duration("in", "Fade in (default 10 ticks)", "fade-in", "fadein"),
                        ActionFlag.duration("stay", "Stay (default 40 ticks)"),
                        ActionFlag.duration("out", "Fade out (default 10 ticks)", "fade-out", "fadeout"),
                        ActionFlag.text("subtitle", "Subtitle (instead of ;subtitle)", "sub"),
                        all, world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    ActionArgs args = ctx.args();
                    String[] parts = ctx.argument().split(";", -1);
                    Component title = ctx.text(parts[0]);
                    String subRaw = args.flag("subtitle").orElse(parts.length > 1 ? parts[1] : "");
                    Component sub = subRaw.isEmpty() ? Component.empty() : ctx.text(subRaw);
                    int in = args.ticks("in", parts.length > 2 ? ticksOr(ctx.resolve(parts[2]), 10) : 10);
                    int stay = args.ticks("stay", parts.length > 3 ? ticksOr(ctx.resolve(parts[3]), 40) : 40);
                    int out = args.ticks("out", parts.length > 4 ? ticksOr(ctx.resolve(parts[4]), 10) : 10);
                    Title t = Title.title(title, sub, Title.Times.times(
                            Duration.ofMillis(in * 50L), Duration.ofMillis(stay * 50L), Duration.ofMillis(out * 50L)));
                    receivers(ctx, args, false).forEach(p -> p.showTitle(t));
                })
                .build());

        r.registerBuiltin(ActionType.builder("sound")
                .usage("[sound] <key> [volume] [pitch] [-volume|-v:<n>] [-pitch|-p:<n>] [-source|-s:<source>] "
                        + "[-all|-world]")
                .description("Play a sound to the player; flags override the positional volume/pitch")
                .argument(ActionType.ArgumentMode.COMMAND)
                .flags(ActionFlag.decimal("volume", "Volume (default 1)", "v", "vol"),
                        ActionFlag.decimal("pitch", "Pitch 0.5..2 (default 1)", "p"),
                        ActionFlag.text("source", "master, music, record, weather, block, hostile, neutral, "
                                + "player, ambient, voice, ui", "s", "category"),
                        all, world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    ActionArgs args = ctx.args();
                    Optional<Sound> parsed = Sounds.parse(ctx.argument());
                    if (parsed.isEmpty()) {
                        warn(core, "sound", ctx, "bad sound '" + ctx.argument() + "'");
                        return;
                    }
                    Sound base = parsed.get();
                    Sound.Source source = args.flag("source")
                            .map(v -> ActionArgs.parseEnum(v, Sound.Source.class).orElseGet(() -> {
                                warn(core, "sound", ctx, "unknown -source:" + v);
                                return base.source();
                            }))
                            .orElse(base.source());
                    Sound sound = Sound.sound(base.name(), source, args.decimal("volume", base.volume()),
                            args.decimal("pitch", base.pitch()));
                    receivers(ctx, args, false).forEach(p -> p.playSound(sound, Sound.Emitter.self()));
                })
                .build());

        r.registerBuiltin(ActionType.builder("bossbar")
                .usage("[bossbar] <text> [-color|-c:<color>] [-style|-o:<overlay>] [-progress|-p:<0..1>] "
                        + "[-duration|-d:<duration>] [-countdown] [-id:<id>] [-all|-world]")
                .description("Timed boss bar; the same -id replaces the previous bar")
                .argument(ActionType.ArgumentMode.TEMPLATE)
                .flags(ActionFlag.text("color", "pink, blue, red, green, yellow, purple, white", "c", "colour"),
                        ActionFlag.text("style", "progress, 6, 10, 12, 20 (notches)", "o", "overlay"),
                        ActionFlag.decimal("progress", "Fill 0..1 (default 1)", "p"),
                        ActionFlag.duration("duration", "How long (default 5s, 0 = until [bossbar_hide])", "d"),
                        ActionFlag.toggle("countdown", "Progress runs down to 0 over the duration"),
                        ActionFlag.text("id", "Bar id for replacing/hiding (default 'default')"),
                        all, world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    ActionArgs args = ctx.args();
                    BossBar.Color color = args.flag("color").map(v -> ActionArgs.parseEnum(v, BossBar.Color.class)
                            .orElseGet(() -> {
                                warn(core, "bossbar", ctx, "unknown -color:" + v);
                                return BossBar.Color.WHITE;
                            })).orElse(BossBar.Color.WHITE);
                    BossBar.Overlay overlay = args.flag("style").map(v -> overlay(v).orElseGet(() -> {
                        warn(core, "bossbar", ctx, "unknown -style:" + v);
                        return BossBar.Overlay.PROGRESS;
                    })).orElse(BossBar.Overlay.PROGRESS);
                    float progress = Math.max(0f, Math.min(1f, args.decimal("progress", 1f)));
                    int ticks = args.ticks("duration", 100);
                    boolean countdown = args.has("countdown");
                    String id = args.string("id", "default");
                    Component name = ctx.text(ctx.argument()); // resolved for the acting player
                    for (Player p : receivers(ctx, args, false)) {
                        core.displays().showBar(p, id, BossBar.bossBar(name, progress, color, overlay), ticks,
                                countdown);
                    }
                })
                .build());

        r.registerBuiltin(ActionType.builder("bossbar_hide")
                .usage("[bossbar_hide] [id] [-all|-world]")
                .description("Hide a boss bar shown by [bossbar] (all of them without an id)")
                .argument(ActionType.ArgumentMode.COMMAND)
                .flags(all, world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    String id = ctx.argument().trim();
                    receivers(ctx, ctx.args(), false).forEach(p -> {
                        if (id.isEmpty()) {
                            core.displays().hideBars(p);
                        } else {
                            core.displays().hideBar(p, id);
                        }
                    });
                })
                .build());

        r.registerBuiltin("chat", ctx -> {
            String text = ctx.argument();
            if (!text.isEmpty()) {
                ctx.player().chat(text);
            }
        }, "[chat] <message> — make the player say something in chat", Escape.COMMAND);

        r.registerBuiltin(ActionType.builder("effect")
                .usage("[effect] <type> [-duration|-d:<duration>] [-amplifier|-a:<n>] [-infinite] [-ambient] "
                        + "[-hide-particles] [-hide-icon] [-all|-world]")
                .description("Give a potion effect (default 30s, amplifier 0 = level I)")
                .argument(ActionType.ArgumentMode.COMMAND)
                .flags(ActionFlag.duration("duration", "Duration (default 30s)", "d"),
                        ActionFlag.integer("amplifier", "Amplifier, 0 = level I", "a", "amp"),
                        ActionFlag.toggle("infinite", "Never runs out"),
                        ActionFlag.toggle("ambient", "Beacon-style ambient effect"),
                        ActionFlag.toggle("hide-particles", "No particles", "noparticles"),
                        ActionFlag.toggle("hide-icon", "No HUD icon", "noicon"),
                        all, world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    ActionArgs args = ctx.args();
                    String name = args.word(0).orElse("");
                    Optional<PotionEffectType> type = effect(name);
                    if (type.isEmpty()) {
                        warn(core, "effect", ctx, "unknown effect '" + name + "'");
                        return;
                    }
                    int ticks = args.has("infinite") ? PotionEffect.INFINITE_DURATION : args.ticks("duration", 600);
                    PotionEffect effect = new PotionEffect(type.get(), ticks, Math.max(0, args.integer("amplifier", 0)),
                            args.has("ambient"), !args.has("hide-particles"), !args.has("hide-icon"));
                    receivers(ctx, args, false).forEach(p -> p.addPotionEffect(effect));
                })
                .build());

        r.registerBuiltin(ActionType.builder("remove_effect")
                .usage("[remove_effect] <type|all> [-all|-world]")
                .description("Remove a potion effect, or all of them")
                .argument(ActionType.ArgumentMode.COMMAND)
                .flags(all, world, perm)
                .handler(c -> {
                    Ctx ctx = (Ctx) c;
                    String name = ctx.args().word(0).orElse("all");
                    if (name.equalsIgnoreCase("all")) {
                        receivers(ctx, ctx.args(), false).forEach(p ->
                                p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType())));
                        return;
                    }
                    Optional<PotionEffectType> type = effect(name);
                    if (type.isEmpty()) {
                        warn(core, "remove_effect", ctx, "unknown effect '" + name + "'");
                        return;
                    }
                    receivers(ctx, ctx.args(), false).forEach(p -> p.removePotionEffect(type.get()));
                })
                .build());

        r.registerBuiltin("open", ctx -> {
            String[] parts = ctx.argument().trim().split("\\s+");
            if (parts.length == 0 || parts[0].isEmpty()) {
                return;
            }
            MenuId id;
            try {
                id = MenuId.parse(parts[0].toLowerCase(Locale.ROOT), ctx.menu().id().namespace());
            } catch (IllegalArgumentException e) {
                core.plugin().getLogger().warning("[open] " + e.getMessage());
                return;
            }
            Optional<MenuDefinition> target = core.menus().find(id);
            if (target.isEmpty()) {
                core.plugin().getLogger().warning("[open] menu " + id + " not found (from " + ctx.menu().id() + ")");
                return;
            }
            String[] values = Arrays.copyOfRange(parts, 1, parts.length);
            core.menus().open(ctx.player(), target.get(), argsContext(target.get(), values));
        }, "[open] <menu|plugin:menu> [args...]", Escape.COMMAND);

        r.registerBuiltin("back", ctx -> ctx.sessionImpl().ifPresent(s -> core.menus().back(s)),
                "[back] — reopen the previous menu", Escape.NONE);

        r.registerBuiltin("close", ctx -> {
            Optional<MenuSessionImpl> s = ctx.sessionImpl();
            if (s.isPresent()) {
                s.get().close();
            } else {
                core.menus().close(ctx.player());
            }
        }, "[close] — close the menu", Escape.NONE);

        r.registerBuiltin("refresh", ctx -> ctx.sessionImpl().ifPresent(MenuSessionImpl::refresh),
                "[refresh] — re-render the menu", Escape.NONE);

        r.registerBuiltin("page", ctx -> ctx.sessionImpl().ifPresent(s -> {
            String a = ctx.argument().trim().toLowerCase(Locale.ROOT);
            switch (a) {
                case "next", "+" -> s.nextPage();
                case "prev", "previous", "-" -> s.previousPage();
                case "first" -> s.setPage(1);
                case "last" -> s.setPage(s.maxPage());
                default -> {
                    try {
                        s.setPage(Integer.parseInt(a));
                    } catch (NumberFormatException e) {
                        core.plugin().getLogger().warning("[page] expects next/prev/first/last/<n>, got '" + a + "'");
                    }
                }
            }
        }), "[page] next|prev|first|last|<n>", Escape.COMMAND);

        r.registerBuiltin("connect", ctx -> {
            try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                 DataOutputStream out = new DataOutputStream(bytes)) {
                out.writeUTF("Connect");
                out.writeUTF(ctx.argument().trim());
                ctx.player().sendPluginMessage(core.plugin(), BUNGEE_CHANNEL, bytes.toByteArray());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }, "[connect] <server> — BungeeCord/Velocity server switch", Escape.COMMAND);

        r.registerBuiltin("give_money", ctx -> money(core, ctx, true), "[give_money] <amount> — Vault", Escape.COMMAND);
        r.registerBuiltin("take_money", ctx -> money(core, ctx, false), "[take_money] <amount> — Vault", Escape.COMMAND);

        r.registerBuiltin("set_state", ctx -> ctx.sessionImpl().ifPresent(s -> {
            String a = ctx.argument();
            int eq = a.indexOf('=');
            if (eq <= 0) {
                core.plugin().getLogger().warning("[set_state] expects key=value, got '" + a + "'");
                return;
            }
            String value = a.substring(eq + 1).trim();
            s.setState(a.substring(0, eq).trim(), value.isEmpty() ? null : value);
        }), "[set_state] <key>=<value> — session variable {state:key}; empty value removes it", Escape.COMMAND);
    }

    /**
     * Who receives a display action: the player, or {@code -all} / {@code -world} players, filtered by {@code -perm}.
     *
     * @param everyone default to all online players (broadcast)
     */
    static List<Player> receivers(Ctx ctx, ActionArgs args, boolean everyone) {
        List<Player> out;
        if (args.has("all") || (everyone && !args.has("world"))) {
            out = new ArrayList<>(Bukkit.getOnlinePlayers());
        } else if (args.has("world")) {
            out = new ArrayList<>(ctx.player().getWorld().getPlayers());
        } else {
            out = new ArrayList<>(List.of(ctx.player()));
        }
        Optional<String> perm = args.flag("perm").filter(p -> !p.isBlank());
        perm.ifPresent(p -> out.removeIf(pl -> !pl.hasPermission(p)));
        return out;
    }

    private static Optional<BossBar.Overlay> overlay(String v) {
        String s = v.trim().toLowerCase(Locale.ROOT);
        return switch (s) {
            case "progress", "solid", "0", "1" -> Optional.of(BossBar.Overlay.PROGRESS);
            case "6", "notched_6", "segmented_6" -> Optional.of(BossBar.Overlay.NOTCHED_6);
            case "10", "notched_10", "segmented_10" -> Optional.of(BossBar.Overlay.NOTCHED_10);
            case "12", "notched_12", "segmented_12" -> Optional.of(BossBar.Overlay.NOTCHED_12);
            case "20", "notched_20", "segmented_20" -> Optional.of(BossBar.Overlay.NOTCHED_20);
            default -> Optional.empty();
        };
    }

    private static Optional<PotionEffectType> effect(String name) {
        NamespacedKey key = NamespacedKey.fromString(name.trim().toLowerCase(Locale.ROOT));
        return key == null ? Optional.empty() : Optional.ofNullable(Registry.EFFECT.get(key));
    }

    private static void warn(Core core, String action, Ctx ctx, String message) {
        core.actions().warnOnce(action + ":" + message, core.plugin(),
                "[" + action + "] " + message + " (menu " + ctx.menu().id() + ")");
    }

    private static int ticksOr(String s, int def) {
        return ActionArgs.parseTicks(s).orElse(def);
    }

    private static void money(Core core, Ctx ctx, boolean give) {
        if (!core.vault().available()) {
            core.plugin().getLogger().warning("[" + (give ? "give" : "take") + "_money] needs Vault with an economy");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(ctx.argument().trim());
        } catch (NumberFormatException e) {
            core.plugin().getLogger().warning("Money action needs a number, got '" + ctx.argument() + "'");
            return;
        }
        if (give) {
            core.vault().give(ctx.player(), amount);
        } else {
            core.vault().take(ctx.player(), amount);
        }
    }

    /** Maps positional values onto the target menu's declared {@code args}. Extra values join the last arg. */
    public static MenuContext argsContext(MenuDefinition target, String[] values) {
        MenuContext.Builder b = MenuContext.builder();
        for (int i = 0; i < target.args().size() && i < values.length; i++) {
            boolean last = i == target.args().size() - 1;
            String value = last ? String.join(" ", Arrays.copyOfRange(values, i, values.length)) : values[i];
            b.arg(target.args().get(i), TextPipeline.sanitizeCommand(value));
        }
        return b.build();
    }
}
