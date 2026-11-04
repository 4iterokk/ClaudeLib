package dev.claudelib.core.action;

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
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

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

        r.registerBuiltin("message", ctx -> ctx.player().sendMessage(text(ctx, ctx.argument())),
                "[message] <text> — chat message to the player", null);

        r.registerBuiltin("broadcast", ctx -> Bukkit.getServer().broadcast(text(ctx, ctx.argument())),
                "[broadcast] <text> — chat message to everyone", null);

        r.registerBuiltin("actionbar", ctx -> ctx.player().sendActionBar(text(ctx, ctx.argument())),
                "[actionbar] <text> — action bar message", null);

        r.registerBuiltin("title", ctx -> {
            String[] parts = ctx.argument().split(";", -1);
            Component title = text(ctx, parts[0]);
            Component sub = parts.length > 1 ? text(ctx, parts[1]) : Component.empty();
            int in = parts.length > 2 ? intOr(parts[2], 10) : 10;
            int stay = parts.length > 3 ? intOr(parts[3], 40) : 40;
            int out = parts.length > 4 ? intOr(parts[4], 10) : 10;
            ctx.player().showTitle(Title.title(title, sub, Title.Times.times(
                    Duration.ofMillis(in * 50L), Duration.ofMillis(stay * 50L), Duration.ofMillis(out * 50L))));
        }, "[title] <title>;<subtitle>;<fadeIn>;<stay>;<fadeOut> — ticks", null);

        r.registerBuiltin("sound", ctx -> Sounds.parse(ctx.argument())
                        .ifPresentOrElse(s -> ctx.player().playSound(s, net.kyori.adventure.sound.Sound.Emitter.self()),
                                () -> core.plugin().getLogger().warning("Bad sound '" + ctx.argument() + "' in "
                                        + ctx.menu().id())),
                "[sound] <key> [volume] [pitch]", Escape.COMMAND);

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

    private static Component text(Ctx ctx, String template) {
        return ctx.core().text().parse(template, ctx, ctx.format());
    }

    private static int intOr(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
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
