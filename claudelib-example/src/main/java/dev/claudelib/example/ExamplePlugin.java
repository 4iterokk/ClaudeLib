package dev.claudelib.example;

import dev.claudelib.api.ClaudeLib;
import dev.claudelib.api.ClaudeLibApi;
import dev.claudelib.api.action.ActionArgs;
import dev.claudelib.api.action.ActionFlag;
import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.action.ActionType;
import dev.claudelib.api.command.Argument;
import dev.claudelib.api.command.ArgumentParseException;
import dev.claudelib.api.command.ArgumentType;
import dev.claudelib.api.command.ArgumentTypes;
import dev.claudelib.api.command.ClaudeCommand;
import dev.claudelib.api.command.Flag;
import dev.claudelib.api.file.FileUpdater;
import dev.claudelib.api.file.UpdateOptions;
import dev.claudelib.api.hologram.Hologram;
import dev.claudelib.api.hologram.HologramService;
import dev.claudelib.api.hologram.HologramType;
import dev.claudelib.api.item.ItemBuilders;
import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.api.item.PageEntry;
import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.ContextKey;
import dev.claudelib.api.menu.LoadResult;
import dev.claudelib.api.menu.Menu;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.api.menu.MenuItem;
import dev.claudelib.api.menu.MenuService;
import dev.claudelib.api.menu.PaginationSettings;
import dev.claudelib.api.particle.ParticleAnimation;
import dev.claudelib.api.particle.ParticleBackend;
import dev.claudelib.api.particle.ParticleEffect;
import dev.claudelib.api.particle.ParticlePresets;
import dev.claudelib.api.particle.ParticleService;
import dev.claudelib.api.particle.ParticleTarget;
import dev.claudelib.api.particle.ParticleTask;
import dev.claudelib.api.particle.Shape;
import dev.claudelib.api.requirement.RequirementFactory;
import dev.claudelib.api.text.Colorizer;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Example consumer of ClaudeLib. Every snippet in docs/ is copied from the marked regions of this
 * file and checked by {@code SnippetTest}, so the docs always compile.
 */
public final class ExamplePlugin extends JavaPlugin {

    // @snippet:context-keys
    /** Context keys used by the example menus. */
    public static final class Keys {
        public static final ContextKey<Runnable> CALLBACK = ContextKey.of("callback", Runnable.class);
        public static final ContextKey<String> REASON = ContextKey.of("reason", String.class);

        private Keys() {
        }
    }
    // @end

    /** A tiny "warp" model for the paginated list. */
    public record Warp(String name, Material icon, Location location) {
    }

    private final Map<String, Warp> warps = new HashMap<>();
    private final Map<UUID, Integer> coins = new HashMap<>();
    private ActionScript coinReward;
    private final Map<UUID, Integer> clicks = new HashMap<>();

    @Override
    public void onEnable() {
        for (int i = 1; i <= 40; i++) {
            warps.put("warp" + i, new Warp("Warp " + i, i % 2 == 0 ? Material.ENDER_PEARL : Material.COMPASS,
                    Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0).getSpawnLocation()));
        }
        updateFiles();
        registerExtensions();
        loadMenus();
        registerConfirmMenu();
        registerCommands();
    }

    private void updateFiles() {
        // @snippet:file-updater
        FileUpdater files = ClaudeLib.api().files();
        files.update(this, "config.yml");             // creates it, or adds keys new in this version
        reloadConfig();                               // getConfig() now sees the added keys
        files.update(this, "messages.yml", UpdateOptions.builder()
                .ignore("custom")                     // user-managed section: never touched
                .removeObsolete(true)                 // drop keys no longer in the jar copy
                .build());
        // @end
    }

    /** Real items built with ClaudeLib's item builders (see docs/ITEMS.md). */
    public List<ItemStack> rewardItems() {
        // @snippet:item-builder
        ItemBuilders items = ClaudeLib.api().itemBuilders();

        ItemStack trap = items.of(Material.NETHERITE_SCRAP)
                .name("&#FF5555Trap")
                .lore("<gray>Right-click to place", "<dark_gray>Radius: 3")
                .glow(true)
                .pdc(new NamespacedKey(this, "item"), PersistentDataType.STRING, "trap")
                .build();
        // @end
        // @snippet:item-from-config
        ItemStack wall = ClaudeLib.api().itemBuilders()
                .fromConfig(getConfig().getConfigurationSection("items.wall"), Material.COBBLESTONE_WALL)
                .build();
        // @end
        return List.of(trap, wall);
    }

    private void loadMenus() {
        saveResource("menus/showcase.yml", false);         // every menu key, see showcase.yml
        saveResource("menus/showcase_hopper.yml", false);
        // @snippet:load-yaml
        saveResource("menus/main.yml", false);
        saveResource("menus/warps.yml", false);
        MenuService menus = ClaudeLib.api().menus();
        LoadResult result = menus.loadDirectory(this, getDataFolder().toPath().resolve("menus"));
        result.errors().forEach(e -> getLogger().warning(e.toString())); // file:line path: message
        // @end
    }

    private void registerExtensions() {
        // @snippet:extend
        ClaudeLibApi api = ClaudeLib.api();

        // YAML: "[claudeexample:heal] 10"
        api.actions().register(this, "heal", ctx -> {
            double max = ctx.player().getAttribute(Attribute.MAX_HEALTH).getValue();
            double amount = ctx.argument().isBlank() ? max : Double.parseDouble(ctx.argument());
            ctx.player().setHealth(Math.min(max, ctx.player().getHealth() + amount));
        }, "[claudeexample:heal] [amount]");

        // YAML: { type: claudeexample:has coins, amount: 50 }
        api.requirements().register(this, "has coins", RequirementFactory.of(cfg -> {
            int amount = cfg.requireInt("amount");
            return ctx -> coins.getOrDefault(ctx.player().getUniqueId(), 0) >= amount;
        }), "amount: <int>");

        // YAML: "{claudeexample:coins}"
        api.placeholders().register(this, "coins",
                (ctx, key) -> String.valueOf(coins.getOrDefault(ctx.player().getUniqueId(), 0)));
        // @end

        // @snippet:action-type
        // YAML: "[claudeexample:give_coins] 25 -silent"  or  "[claudeexample:give_coins] -amount:{arg:n} -s"
        api.actions().register(this, ActionType.builder("give_coins")
                .description("Gives the player coins")
                .flag(ActionFlag.integer("amount", "Coins to give (default 10)", "a"))
                .flag(ActionFlag.toggle("silent", "No chat message", "s"))
                .handler(ctx -> {
                    ActionArgs args = ctx.args();
                    int amount = args.word(0).flatMap(ActionArgs::parseInt).orElse(args.integer("amount", 10));
                    coins.merge(ctx.player().getUniqueId(), amount, Integer::sum);
                    if (!args.has("silent")) {
                        ctx.player().sendMessage(ctx.text("<gold>+" + amount + " coins"));
                    }
                })
                .build());
        // @end

        // @snippet:action-script
        // Compile once (e.g. from config), run anywhere - no menu needed.
        coinReward = api.actions().compile(this,
                "[sound] entity.player.levelup -v:0.6 -p:2",
                "[title] <gold>+{arg:amount} coins;<gray>Keep it up! -stay:2s",
                "[bossbar] <yellow>Coin boost -c:yellow -d:10s -countdown -id:coins");
        coinReward.errors().forEach(e -> getLogger().warning(e.toString()));
        // @end

        // @snippet:item-source
        // YAML: pagination: { slots: "10-16,19-25,28-34", source: claudeexample:warps }
        api.items().registerSource(this, "warps", ctx -> warps.values().stream()
                .sorted((a, b) -> a.name().compareTo(b.name()))
                .map(warp -> PageEntry.of(warp.icon())
                        .field("name", warp.name())                    // {item:name}
                        .onClick(c -> {
                            if (warp.location() != null) {
                                c.player().teleport(warp.location());
                            }
                            c.session().close();
                        }))
                .toList());
        // @end
    }

    private void registerConfirmMenu() {
        // @snippet:java-builder
        MenuDefinition confirm = Menu.builder(this, "confirm")
                .title("<red>Are you sure? <gray>{ctx:reason}")
                .rows(3)
                .item(MenuItem.builder()
                        .slot(11)
                        .item(ItemTemplate.of(Material.LIME_WOOL).name("<green>Yes"))
                        .onClick(ClickType.LEFT, ctx -> {
                            ctx.context().get(Keys.CALLBACK).run();
                            ctx.session().close();
                        }))
                .item(MenuItem.builder()
                        .slot(15)
                        .item(ItemTemplate.of(Material.RED_WOOL).name("<red>No"))
                        .actions("[back]"))                // string actions work in Java too
                .build();
        ClaudeLib.api().menus().register(confirm);
        // @end

        MenuDefinition inline = Menu.builder(this, "online")
                .title("Online players ({page}/{max_page})")
                .rows(6)
                .pagination(PaginationSettings.of("0-44", ctx -> Bukkit.getOnlinePlayers().stream()
                        .map(p -> PageEntry.of(ItemTemplate.special("head-" + p.getName()).name("<aqua>{item:name}"))
                                .field("name", p.getName()))
                        .toList()))
                .item(MenuItem.builder().slot(48).item(ItemTemplate.of(Material.ARROW).name("<yellow>Previous"))
                        .actions("[page] prev"))
                .item(MenuItem.builder().slot(50).item(ItemTemplate.of(Material.ARROW).name("<yellow>Next"))
                        .actions("[page] next"))
                .build();
        ClaudeLib.api().menus().register(inline);
    }

    /** Asks for confirmation before running {@code action}. */
    public void confirm(Player player, String reason, Runnable action) {
        // @snippet:open-with-context
        ClaudeLib.api().menus().open(player, MenuId.of(this, "confirm"),
                MenuContext.builder()
                        .put(Keys.CALLBACK, action)        // ContextKey<Runnable>
                        .put(Keys.REASON, reason)          // shown via {ctx:reason}
                        .build());
        // @end
    }

    // @snippet:command-arguments
    static final Argument<Player> TARGET = Argument.player("target");
    static final Argument<Integer> AMOUNT = Argument.integer("amount", 1, 1000).optional(25);
    static final Argument<String> REASON = Argument.greedyString("reason").optional("Banned by an operator");
    static final Flag<Boolean> SILENT = Flag.of("silent").aliases("s")         // -silent / -s at the end
            .permission("claudeexample.ban.silent");
    // @end

    private void registerCommands() {
        // @snippet:command-builder
        ClaudeCommand.builder(this, "example")
                .aliases("ex")
                .description("ClaudeLib demo")
                .playerOnly()
                .executes(ctx -> confirm(ctx.player(), "reset coins", () -> {   // plain /example
                    coins.remove(ctx.player().getUniqueId());
                    ctx.reply("<gray>Coins reset.");
                }))
                .subcommand(ClaudeCommand.sub("coins")
                        .description("Add coins")
                        .playerOnly()
                        .argument(AMOUNT)                                       // /example coins [amount]
                        .cooldownTicks(20)
                        .executes(ctx -> giveCoins(ctx.player(), ctx.get(AMOUNT))))
                .subcommand(ClaudeCommand.sub("holograms")
                        .description("Hologram demo")
                        .playerOnly()
                        .executes(ctx -> spawnHolograms(ctx.player().getLocation().add(0, 2.5, 0))))
                .subcommand(ClaudeCommand.sub("particles")
                        .description("Particle demo")
                        .playerOnly()
                        .executes(ctx -> particles(ctx.player())))
                .subcommand(ClaudeCommand.sub("ban")
                        .description("Ban animation")
                        .permission("claudeexample.ban")                        // + parent permissions
                        .arguments(TARGET, REASON)                              // /example ban <target> [reason...]
                        .flag(SILENT)                                           // ... [-silent]
                        .executes(ctx -> {
                            Player target = ctx.get(TARGET);
                            if (target.equals(ctx.sender())) {
                                ctx.fail("<red>You cannot ban yourself.");    // throws CommandException
                            }
                            if (!ctx.has(SILENT)) {                             // /example ban Steve griefing -s
                                Bukkit.broadcast(ClaudeLib.api().colors().colorize("&c" + target.getName() + " was banned."));
                            }
                            banWithAnimation(target, ctx.get(REASON));
                        }))
                .register();                                                    // no plugin.yml entry needed
        // @end
        registerWarpCommand();
    }

    private void registerWarpCommand() {
        // @snippet:command-custom-type
        ArgumentType<Warp> warpType = ArgumentTypes.of("warp",
                (sender, input) -> {
                    Warp warp = warps.get(input.toLowerCase(Locale.ROOT));
                    if (warp == null) {
                        throw new ArgumentParseException("<red>No warp named <white>" + input);
                    }
                    return warp;
                },
                (sender, prefix) -> List.copyOf(warps.keySet()));               // filtered by prefix for you
        Argument<Warp> warpArg = Argument.of("warp", warpType);

        ClaudeCommand.builder(this, "exwarp")
                .description("Teleport to a warp")
                .permission("claudeexample.warp")
                .playerOnly()
                .argument(warpArg)
                .executes(ctx -> {
                    Warp warp = ctx.get(warpArg);
                    ctx.player().teleport(warp.location());
                    ctx.reply("<green>Teleported to " + warp.name());
                })
                .register();
        // @end
    }

    private void giveCoins(Player player, int amount) {
        coins.merge(player.getUniqueId(), amount, Integer::sum);
        // @snippet:colors
        Colorizer colors = ClaudeLib.api().colors();   // MiniMessage, &a, &#0098FF, §x§0§0§9§8§F§F, <#0098FF>
        player.sendMessage(colors.colorize("&#0098FFYou have <bold>" + coins.get(player.getUniqueId()) + "</bold> &6coins"));
        player.sendMessage(colors.colorize(player, "&7Balance: &a%vault_eco_balance%"));   // + PlaceholderAPI
        String scoreboardTitle = colors.legacy("&x&0&0&9&8&F&FCoins");   // "§x§0§0§9§8§f§fCoins"
        // @end
        getLogger().fine(scoreboardTitle);
        // @snippet:action-script-run
        coinReward.run(player, MenuContext.builder().arg("amount", "25").build());   // {arg:amount}
        // one-off lines:
        ClaudeLib.api().actions().run(this, player, "[actionbar] <green>Saved! -d:3s");
        // @end
    }

    /** Spawns one hologram of every type next to {@code at}. */
    public void spawnHolograms(Location at) {
        // @snippet:hologram-basic
        HologramService holograms = ClaudeLib.api().holograms();

        // Legacy armor stands: works everywhere, text is the same for every player.
        Hologram legacy = Hologram.builder(this, "legacy")
                .type(HologramType.ARMOR_STAND)
                .location(at)
                .lines("&6&lArmor stand", "&7Online: %server_online%")
                .item(new ItemStack(Material.GOLD_INGOT))
                .updateInterval(40)                      // re-resolve placeholders every 2s
                .spawn();

        // Display entities: billboard, background, shadow, scale.
        Hologram display = Hologram.builder(this, "display")
                .type(HologramType.DISPLAY)
                .location(at.clone().add(3, 0, 0))
                .line("<gradient:#ff5555:#ffaa00>Display entities")
                .item(new ItemStack(Material.DIAMOND))
                .background(Color.fromARGB(96, 0, 0, 0))
                .billboard(Display.Billboard.VERTICAL)
                .shadow(true)
                .spawn();

        // Packet-based (packetevents plugin): nothing on the server, text per viewer.
        if (holograms.isAvailable(HologramType.PACKET)) {
            Hologram.builder(this, "packet")
                    .type(HologramType.PACKET)
                    .location(at.clone().add(6, 0, 0))
                    .lines("<aqua>Packet hologram", "<gray>Hello <white>{player}</white>!")
                    .viewDistance(32)
                    .spawn();
        }
        // @end
        legacy.setLine(0, "&6&lArmor stand &7(" + legacy.lines().size() + " lines)");
        display.refresh();

        // @snippet:hologram-click
        Hologram.builder(this, "clickable")
                .type(HologramType.DISPLAY)
                .location(at.clone().add(0, 0, 3))
                .lines("<green>Click me!", "<gray>clicked 0 times")
                .onClick(click -> {
                    int count = clicks.merge(click.player().getUniqueId(), 1, Integer::sum);
                    click.hologram().setLine(1, "<gray>clicked " + count + " times");
                    if (click.kind() == ClickKind.SHIFT_RIGHT) {
                        click.hologram().hide(click.player());   // per-player visibility
                    }
                })
                .actions("[sound] ui.button.click", "[actionbar] <green>Line {arg:line}, {arg:click} click")
                .spawn();
        // @end

        // @snippet:hologram-update
        ClaudeLib.api().holograms().find(this, "legacy").ifPresent(h -> {
            h.setLine(1, "&7Updated by code");       // in place, no respawn
            h.teleport(at.clone().add(0, 1, 0));      // move it
        });
        ClaudeLib.api().holograms().remove(this, "display");   // or display.delete()
        // @end
    }

    /** One-shot effects, shapes and a custom animation around {@code player}. */
    public void particles(Player player) {
        // @snippet:particle-basic
        ParticleService particles = ClaudeLib.api().particles();
        Location feet = player.getLocation();

        // One-shot effects for players within 32 blocks (packets via packetevents when installed).
        particles.spawn(ParticleEffect.of(Particle.HEART).count(5).spread(0.4), player.getEyeLocation());
        particles.draw(ParticleEffect.dust(Color.AQUA, 1f), Shape.circle(1.5, 40), feet);
        particles.draw(ParticleEffect.dust(0xFF55FF, 1.2f), Shape.heart(1.2, 50).face(feet.getYaw(), 0),
                feet.clone().add(0, 2.6, 0), List.of(player));        // only this player sees it
        // @end

        // @snippet:particle-animation
        Shape ring = Shape.circle(1, 32);
        Shape bolt = Shape.lightning(8, 6, 0.5, 5, 7L);
        ParticleEffect cyan = ParticleEffect.dust(Color.fromRGB(0x00E5FF), 1.2f);
        ParticleAnimation shock = ParticleAnimation.builder()
                .stage(0, 20, f -> f.draw(cyan, ring.scale(2.5 - 2 * f.progress()).rotateY(f.tick() * 9), 0, 0.1, 0))
                .stage(20, 25, f -> f.draw(ParticleEffect.of(Particle.ELECTRIC_SPARK), bolt, 0, f.progress()))
                .at(25, f -> f.spawn(ParticleEffect.of(Particle.EXPLOSION))
                        .sound(Sound.sound(Key.key("entity.lightning_bolt.thunder"), Sound.Source.MASTER, 0.6f, 1.5f)))
                .backend(ParticleBackend.AUTO)                       // PACKET if packetevents is installed
                .build();
        particles.register(this, "shock", shock);                    // YAML: "[particle_animation] claudeexample:shock"
        ParticleTask task = particles.play(this, shock, ParticleTarget.follow(player));
        task.whenDone(t -> player.sendMessage("Shock done, cancelled: " + t.isCancelled()));
        // @end
    }

    /** Plays the ban animation, then bans. */
    public void banWithAnimation(Player target, String reason) {
        // @snippet:particle-ban
        target.setWalkSpeed(0f);                                     // keep them in the cage
        ClaudeLib.api().particles()
                .play(this, ParticlePresets.ban(), target.getLocation())   // 80 ticks, stays in place
                .whenDone(t -> {                                     // main thread
                    target.setWalkSpeed(0.2f);
                    if (!t.isCancelled() && target.isOnline()) {
                        target.ban(reason, (Date) null, null, true);
                    }
                });
        // @end
    }

    /** For tests: all warp names. */
    public List<String> warpNames() {
        return warps.values().stream().map(Warp::name).sorted().toList();
    }
}
