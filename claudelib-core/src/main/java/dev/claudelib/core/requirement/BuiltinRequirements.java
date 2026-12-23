package dev.claudelib.core.requirement;

import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.requirement.Requirement;
import dev.claudelib.api.requirement.RequirementConfig;
import dev.claudelib.api.requirement.RequirementConfigException;
import dev.claudelib.core.Core;
import dev.claudelib.core.text.TextPipeline;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.DoubleBinaryOperator;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Registers the built-in requirement types. */
public final class BuiltinRequirements {

    private BuiltinRequirements() {
    }

    /** Per-player cooldowns keyed by {@code key}; values are server tick of expiry. They survive a rejoin. */
    public static final class Cooldowns {
        private final Map<UUID, Map<String, Long>> map = new ConcurrentHashMap<>();

        public boolean tryUse(UUID player, String key, int ticks) {
            int now = Bukkit.getCurrentTick();
            Map<String, Long> m = map.computeIfAbsent(player, k -> new ConcurrentHashMap<>());
            Long until = m.get(key);
            if (until != null && until > now) {
                return false;
            }
            m.put(key, (long) now + ticks);
            return true;
        }

        /** Drops expired entries of all players; running ones stay, so reconnecting does not reset them. */
        public void purgeExpired() {
            int now = Bukkit.getCurrentTick();
            map.values().removeIf(m -> {
                m.values().removeIf(until -> until <= now);
                return m.isEmpty();
            });
        }
    }

    public static void register(Core core) {
        RequirementRegistryImpl r = core.requirements();

        r.registerBuiltin("has permission", cfg -> {
            String perm = cfg.requireString("permission");
            return ctx -> ctx.player().hasPermission(ctx.resolve(perm));
        }, "permission: <node>");

        stringReq(r, "string equals", String::equals);
        stringReq(r, "string equals ignorecase", String::equalsIgnoreCase);
        stringReq(r, "string contains", String::contains);

        r.registerBuiltin("regex matches", cfg -> {
            String input = cfg.requireString("input");
            String regex = cfg.string("regex").orElseGet(() -> cfg.requireString("output"));
            Pattern fixed = null;
            if (!regex.contains("{") && !regex.contains("%")) {
                try {
                    fixed = Pattern.compile(regex);
                } catch (PatternSyntaxException e) {
                    throw new RequirementConfigException("Invalid regex '" + regex + "': " + e.getDescription());
                }
            }
            Pattern compiled = fixed;
            return ctx -> {
                Pattern p = compiled;
                if (p == null) {
                    try {
                        p = Pattern.compile(ctx.resolve(regex));
                    } catch (PatternSyntaxException e) {
                        return false;
                    }
                }
                return p.matcher(ctx.resolve(input)).matches();
            };
        }, "input: <text>, regex: <pattern> (or output:)");

        compare(r, "==", (a, b) -> Double.compare(a, b) == 0 ? 1 : 0, true);
        compare(r, "!=", (a, b) -> Double.compare(a, b) != 0 ? 1 : 0, true);
        compare(r, ">", (a, b) -> a > b ? 1 : 0, false);
        compare(r, ">=", (a, b) -> a >= b ? 1 : 0, false);
        compare(r, "<", (a, b) -> a < b ? 1 : 0, false);
        compare(r, "<=", (a, b) -> a <= b ? 1 : 0, false);

        r.registerBuiltin("has item", cfg -> {
            Material material = Material.matchMaterial(cfg.requireString("material"));
            if (material == null) {
                throw new RequirementConfigException("Unknown material '" + cfg.requireString("material") + "'");
            }
            int amount = cfg.getInt("amount", 1);
            String name = cfg.string("name").orElse(null);
            String lore = cfg.string("lore").orElse(null);
            return ctx -> {
                String wantName = name == null ? null : ctx.resolve(name);
                String wantLore = lore == null ? null : ctx.resolve(lore);
                int found = 0;
                for (ItemStack stack : ctx.player().getInventory().getContents()) {
                    if (stack == null || stack.getType() != material) {
                        continue;
                    }
                    if (wantName != null || wantLore != null) {
                        ItemMeta meta = stack.getItemMeta();
                        if (wantName != null && (meta == null || meta.displayName() == null
                                || !TextPipeline.plain(meta.displayName()).contains(wantName))) {
                            continue;
                        }
                        if (wantLore != null) {
                            List<Component> l = meta == null ? null : meta.lore();
                            if (l == null || l.stream().noneMatch(c -> TextPipeline.plain(c).contains(wantLore))) {
                                continue;
                            }
                        }
                    }
                    found += stack.getAmount();
                    if (found >= amount) {
                        return true;
                    }
                }
                return false;
            };
        }, "material: <MATERIAL>, amount: <n>, name: <contains>, lore: <contains>");

        r.registerBuiltin("has exp", cfg -> {
            String amount = cfg.requireString("amount");
            boolean levels = cfg.getBoolean("level", false);
            return ctx -> {
                double need = number(ctx.resolve(amount));
                Player p = ctx.player();
                return !Double.isNaN(need) && (levels ? p.getLevel() : p.getTotalExperience()) >= need;
            };
        }, "amount: <n>, level: true|false (default points)");

        r.registerBuiltin("has money", cfg -> {
            String amount = cfg.requireString("amount");
            return ctx -> {
                double need = number(ctx.resolve(amount));
                return Double.isFinite(need) && need >= 0 && core.vault().has(ctx.player(), need);
            };
        }, "amount: <n> (needs Vault)");

        r.registerBuiltin("is near", cfg -> {
            String world;
            String x;
            String y;
            String z;
            if (cfg.has("location")) {
                String[] parts = cfg.requireString("location").split(",");
                if (parts.length != 4) {
                    throw new RequirementConfigException("location must be 'world,x,y,z'");
                }
                world = parts[0].trim();
                x = parts[1].trim();
                y = parts[2].trim();
                z = parts[3].trim();
            } else {
                world = cfg.requireString("world");
                x = cfg.requireString("x");
                y = cfg.requireString("y");
                z = cfg.requireString("z");
            }
            double distance = cfg.getDouble("distance", 5);
            return ctx -> {
                World w = Bukkit.getWorld(ctx.resolve(world));
                Location loc = ctx.player().getLocation();
                if (w == null || !w.equals(loc.getWorld())) {
                    return false;
                }
                double dx = number(ctx.resolve(x)) - loc.getX();
                double dy = number(ctx.resolve(y)) - loc.getY();
                double dz = number(ctx.resolve(z)) - loc.getZ();
                return dx * dx + dy * dy + dz * dz <= distance * distance;
            };
        }, "location: world,x,y,z (or world/x/y/z), distance: <blocks>");

        r.registerBuiltin("cooldown", cfg -> {
            String key = cfg.requireString("key");
            int ticks = cfg.requireInt("ticks");
            return ctx -> core.cooldowns().tryUse(ctx.player().getUniqueId(), ctx.menu().id() + ":" + key, ticks);
        }, "key: <name>, ticks: <n> — passes at most once per <ticks>");

        r.registerBuiltin("has next page", cfg -> ctx -> ctx.findSession()
                .map(s -> s.page() < s.maxPage()).orElse(false), "");
        r.registerBuiltin("has previous page", cfg -> ctx -> ctx.findSession()
                .map(MenuSession::page).map(p -> p > 1).orElse(false), "");
    }

    private static void stringReq(RequirementRegistryImpl r, String type, BiPredicate<String, String> test) {
        r.registerBuiltin(type, cfg -> {
            String input = cfg.requireString("input");
            String output = cfg.requireString("output");
            return ctx -> test.test(ctx.resolve(input), ctx.resolve(output));
        }, "input: <text>, output: <text>");
    }

    private static void compare(RequirementRegistryImpl r, String type, DoubleBinaryOperator op, boolean stringFallback) {
        r.registerBuiltin(type, cfg -> comparison(cfg, op, stringFallback, type), "input: <number>, output: <number>");
    }

    private static Requirement comparison(RequirementConfig cfg, DoubleBinaryOperator op, boolean stringFallback,
                                          String type) {
        String input = cfg.requireString("input");
        String output = cfg.requireString("output");
        return ctx -> {
            String a = ctx.resolve(input);
            String b = ctx.resolve(output);
            double x = number(a);
            double y = number(b);
            if (Double.isNaN(x) || Double.isNaN(y)) {
                if (!stringFallback) {
                    return false;
                }
                boolean eq = a.trim().equals(b.trim());
                return type.equals("==") == eq;
            }
            return op.applyAsDouble(x, y) == 1;
        };
    }

    /** Number from a config or placeholder value ({@code 1,000} = 1000); NaN if it is not one. */
    public static double number(String s) {
        try {
            return Double.parseDouble(s.trim().replace(",", "").toLowerCase(Locale.ROOT));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
