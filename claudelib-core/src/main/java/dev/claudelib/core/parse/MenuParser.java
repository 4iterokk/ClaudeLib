package dev.claudelib.core.parse;

import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.api.menu.ClickHandler;
import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.MenuAnimation;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.api.menu.MenuItemDefinition;
import dev.claudelib.api.menu.PaginationSettings;
import dev.claudelib.api.menu.Slots;
import dev.claudelib.api.menu.TextFormat;
import dev.claudelib.api.requirement.RequirementBlock;
import dev.claudelib.api.requirement.RequirementConfig;
import dev.claudelib.api.requirement.RequirementConfigException;
import dev.claudelib.api.requirement.RequirementEntry;
import dev.claudelib.core.action.ActionRegistryImpl;
import dev.claudelib.core.action.CompiledAction;
import dev.claudelib.core.item.ItemSourceRegistryImpl;
import dev.claudelib.core.parse.YNode.YList;
import dev.claudelib.core.parse.YNode.YMap;
import dev.claudelib.core.parse.YNode.YScalar;
import dev.claudelib.core.requirement.RequirementRegistryImpl;
import dev.claudelib.core.util.Keys;
import dev.claudelib.core.util.Sounds;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.banner.PatternType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * DeluxeMenus-style YAML → {@link MenuDefinition}. Never throws on bad input: problems are collected
 * as {@link ConfigError}s. A bad item is skipped; a bad menu-level key prevents registration.
 *
 * <p>The key sets below are the single source of truth together with {@code schema/menu.schema.json};
 * a unit test checks that both list the same keys.
 */
public final class MenuParser {

    public static final Set<String> MENU_KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(List.of(
            "id", "menu_title", "size", "rows", "inventory_type", "text_format", "open_command", "register_command",
            "args", "args_usage_message", "update_interval", "open_requirement", "open_commands", "close_commands",
            "open_sound", "pagination", "animation", "items")));

    public static final Set<String> ITEM_KEYS;

    public static final Set<String> PAGINATION_KEYS = Set.of("slots", "source", "empty_item");

    public static final Set<String> ANIMATION_KEYS = Set.of(
            "frames", "sound", "finish_sound", "placeholder", "skip_on_click", "finish_commands");

    public static final Set<String> REQUIREMENT_BLOCK_KEYS = Set.of(
            "requirements", "minimum_requirements", "stop_at_success", "deny_commands");

    /** Keys of a requirement entry that are not passed to the factory. */
    public static final Set<String> REQUIREMENT_ENTRY_KEYS = Set.of(
            "type", "optional", "success_commands", "deny_commands");

    /** Inventory types that can be used as menus. */
    public static final Set<InventoryType> SUPPORTED_TYPES = Collections.unmodifiableSet(EnumSet.of(
            InventoryType.CHEST, InventoryType.HOPPER, InventoryType.DISPENSER, InventoryType.DROPPER,
            InventoryType.BARREL, InventoryType.SHULKER_BOX));

    static {
        Set<String> keys = new LinkedHashSet<>(List.of(
                "material", "slot", "slots", "priority", "update", "amount", "dynamic_amount", "display_name", "lore",
                "enchantments", "item_flags", "unbreakable", "glow", "hide_tooltip", "tooltip_style",
                "custom_model_data", "item_model", "skull_owner", "color", "potion_effects", "banner_patterns", "trim",
                "nbt_pdc", "view_requirement"));
        for (ClickKind kind : ClickKind.values()) {
            keys.add(kind.yamlPrefix() + "_commands");
            keys.add(kind.yamlPrefix() + "_requirement");
        }
        ITEM_KEYS = Collections.unmodifiableSet(keys);
    }

    private static final Pattern COMMAND_NAME = Pattern.compile("[a-z0-9_-]+");
    private static final Pattern HEX = Pattern.compile("#?[0-9a-fA-F]{6}");

    /**
     * Parse outcome.
     *
     * @param menu   definition if it can be registered
     * @param id     resolved id (also when invalid), if determinable
     * @param errors problems
     */
    public record Outcome(Optional<MenuDefinition> menu, Optional<MenuId> id, List<ConfigError> errors) {
    }

    private final ActionRegistryImpl actions;
    private final RequirementRegistryImpl requirements;
    private final ItemSourceRegistryImpl sources;

    public MenuParser(ActionRegistryImpl actions, RequirementRegistryImpl requirements, ItemSourceRegistryImpl sources) {
        this.actions = actions;
        this.requirements = requirements;
        this.sources = sources;
    }

    // ---- entry points ----------------------------------------------------------------------

    public Outcome parse(Plugin owner, Path file) {
        String name = file.getFileName().toString();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return parse(owner, name, reader, Optional.of(file), defaultId(name));
        } catch (IOException e) {
            ErrorSink sink = new ErrorSink(name);
            sink.error("", 0, "Cannot read file: " + e.getMessage(), null);
            return new Outcome(Optional.empty(), Optional.empty(), sink.errors());
        }
    }

    public Outcome parse(Plugin owner, String fileName, Reader reader, Optional<Path> source, String defaultId) {
        ErrorSink sink = new ErrorSink(fileName);
        YNode root;
        try {
            root = YNode.parse(reader);
        } catch (MarkedYAMLException e) {
            int line = e.getProblemMark() == null ? 0 : e.getProblemMark().getLine() + 1;
            sink.error("", line, "YAML syntax error: " + e.getProblem(), "check indentation and quotes");
            return new Outcome(Optional.empty(), Optional.empty(), sink.errors());
        } catch (YAMLException e) {
            sink.error("", 0, "YAML syntax error: " + e.getMessage(), null);
            return new Outcome(Optional.empty(), Optional.empty(), sink.errors());
        }
        if (!(root instanceof YMap map)) {
            sink.error("", root.line(), "A menu file must be a map of keys", "start with 'menu_title: ...'");
            return new Outcome(Optional.empty(), Optional.empty(), sink.errors());
        }
        return new Run(owner, sink).menu(map, source, defaultId);
    }

    /** {@code Kits Menu.yml} → {@code kits_menu}. */
    public static String defaultId(String fileName) {
        String base = fileName.replaceFirst("(?i)\\.ya?ml$", "").toLowerCase(Locale.ROOT);
        return base.replaceAll("[^a-z0-9_-]", "_");
    }

    // ---- one parse run ---------------------------------------------------------------------

    private final class Run {
        private final Plugin owner;
        private final ErrorSink sink;

        Run(Plugin owner, ErrorSink sink) {
            this.owner = owner;
            this.sink = sink;
        }

        Outcome menu(YMap m, Optional<Path> source, String defaultId) {
            int before = sink.errorCount();
            unknownKeys(m, "", MENU_KEYS);

            String idText = str(m, "id", "id").orElse(defaultId);
            MenuId id = null;
            try {
                id = MenuId.of(owner, idText);
            } catch (IllegalArgumentException e) {
                sink.error("id", m.lineOf("id"), "Invalid menu id '" + idText + "'", "use lower-case [a-z0-9_-]");
            }

            Optional<String> title = str(m, "menu_title", "menu_title");
            if (title.isEmpty() && !m.has("menu_title")) {
                sink.error("menu_title", m.line(), "Missing required key 'menu_title'", "add menu_title: \"My menu\"");
            }

            InventoryType type = InventoryType.CHEST;
            Optional<String> typeText = str(m, "inventory_type", "inventory_type");
            if (typeText.isPresent()) {
                try {
                    type = InventoryType.valueOf(typeText.get().trim().toUpperCase(Locale.ROOT));
                    if (!SUPPORTED_TYPES.contains(type)) {
                        sink.error("inventory_type", m.lineOf("inventory_type"), "Unsupported inventory_type " + type,
                                "supported: " + SUPPORTED_TYPES);
                    }
                } catch (IllegalArgumentException e) {
                    sink.error("inventory_type", m.lineOf("inventory_type"), "Unknown inventory_type '"
                            + typeText.get() + "'", Keys.didYouMean(typeText.get().toUpperCase(Locale.ROOT),
                            SUPPORTED_TYPES.stream().map(Enum::name).toList()).orElse("supported: " + SUPPORTED_TYPES));
                }
            }

            int size = 27;
            Optional<Integer> sizeV = integer(m, "size", "size");
            Optional<Integer> rowsV = integer(m, "rows", "rows");
            if (sizeV.isPresent() && rowsV.isPresent()) {
                sink.error("rows", m.lineOf("rows"), "'size' and 'rows' are mutually exclusive", "keep only one");
            } else if (rowsV.isPresent()) {
                if (rowsV.get() < 1 || rowsV.get() > 6) {
                    sink.error("rows", m.lineOf("rows"), "rows must be 1..6, got " + rowsV.get(), null);
                } else {
                    size = rowsV.get() * 9;
                }
            } else if (sizeV.isPresent()) {
                int s = sizeV.get();
                if (s < 9 || s > 54 || s % 9 != 0) {
                    sink.error("size", m.lineOf("size"), "size must be 9..54 and a multiple of 9, got " + s, null);
                } else {
                    size = s;
                }
            }
            if (type != InventoryType.CHEST) {
                if (sizeV.isPresent() || rowsV.isPresent()) {
                    sink.warn("size", m.lineOf(sizeV.isPresent() ? "size" : "rows"),
                            "size/rows ignored because inventory_type is " + type, null);
                }
                size = type.getDefaultSize();
            }

            Optional<TextFormat> format = Optional.empty();
            Optional<String> fmt = str(m, "text_format", "text_format");
            if (fmt.isPresent()) {
                format = textFormat(fmt.get(), m.lineOf("text_format"));
            }

            List<String> commands = new ArrayList<>();
            for (String c : strList(m, "open_command", "open_command")) {
                String cmd = c.trim().toLowerCase(Locale.ROOT);
                if (cmd.startsWith("/")) {
                    cmd = cmd.substring(1);
                }
                if (!COMMAND_NAME.matcher(cmd).matches()) {
                    sink.error("open_command", m.lineOf("open_command"), "Invalid command name '" + c + "'",
                            "use [a-z0-9_-], no spaces");
                } else {
                    commands.add(cmd);
                }
            }
            boolean register = bool(m, "register_command", "register_command").orElse(!commands.isEmpty());
            List<String> args = strList(m, "args", "args");
            Optional<String> usage = str(m, "args_usage_message", "args_usage_message");
            int interval = integer(m, "update_interval", "update_interval").orElse(0);
            if (interval < 0) {
                sink.error("update_interval", m.lineOf("update_interval"), "update_interval must be >= 0", null);
            }
            Optional<String> sound = str(m, "open_sound", "open_sound");
            if (sound.isPresent() && Sounds.parse(sound.get()).isEmpty()) {
                sink.error("open_sound", m.lineOf("open_sound"), "Invalid sound '" + sound.get() + "'",
                        "use \"key volume pitch\", e.g. \"minecraft:block.chest.open 1 1\"");
            }

            Optional<RequirementBlock> openReq = m.has("open_requirement")
                    ? requirementBlock(m.get("open_requirement"), "open_requirement") : Optional.empty();
            List<ClickAction> openActions = actionList(m.get("open_commands"), "open_commands");
            List<ClickAction> closeActions = actionList(m.get("close_commands"), "close_commands");

            int menuLevelErrors = sink.errorCount() - before;

            // Items: errors here skip the item but do not prevent registration.
            List<MenuItemDefinition> items = new ArrayList<>();
            MenuItemDefinition entryTemplate = null;
            YNode itemsNode = m.get("items");
            if (itemsNode instanceof YMap itemsMap) {
                for (Map.Entry<String, YNode> e : itemsMap.entries().entrySet()) {
                    String path = "items." + e.getKey();
                    if (!(e.getValue() instanceof YMap im)) {
                        sink.error(path, itemsMap.lineOf(e.getKey()), "Item must be a map of keys", null);
                        continue;
                    }
                    Optional<MenuItemDefinition> item = item(e.getKey(), im, path, size, true);
                    if (item.isEmpty()) {
                        continue;
                    }
                    if (item.get().item().isSource()) {
                        if (entryTemplate != null) {
                            sink.error(path, im.line(), "Only one item may use 'material: source'", null);
                        } else {
                            entryTemplate = item.get();
                        }
                    } else {
                        items.add(item.get());
                    }
                }
            } else if (itemsNode != null && !(itemsNode instanceof YScalar s && s.isNull())) {
                sink.error("items", m.lineOf("items"), "'items' must be a map of item keys", null);
                menuLevelErrors++;
            }

            int pagErrorsBefore = sink.errorCount();
            Optional<PaginationSettings> pagination = Optional.empty();
            if (m.has("pagination")) {
                pagination = pagination(m.get("pagination"), size, entryTemplate);
            } else if (entryTemplate != null) {
                sink.warn("items." + entryTemplate.key(), entryTemplate.slots().isEmpty() ? m.lineOf("items")
                        : m.lineOf("items"), "'material: source' has no effect without a pagination block", null);
            }
            menuLevelErrors += sink.errorCount() - pagErrorsBefore;

            // Animation is optional and never prevents registration: bad parts are reported and skipped.
            Optional<MenuAnimation> animation = m.has("animation") ? animation(m.get("animation"), size)
                    : Optional.empty();

            if (menuLevelErrors > 0 || id == null || title.isEmpty()) {
                return new Outcome(Optional.empty(), Optional.ofNullable(id), sink.errors());
            }
            MenuDefinition def = new MenuDefinition(id, owner, title.get(), type, size, format, commands, register,
                    args, usage, Math.max(0, interval), openReq, openActions, closeActions, sound, pagination, items,
                    source, animation);
            return new Outcome(Optional.of(def), Optional.of(id), sink.errors());
        }

        Optional<TextFormat> textFormat(String raw, int line) {
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "auto" -> Optional.of(TextFormat.AUTO);
                case "minimessage", "mini_message", "mini" -> Optional.of(TextFormat.MINIMESSAGE);
                case "legacy" -> Optional.of(TextFormat.LEGACY);
                default -> {
                    sink.error("text_format", line, "Unknown text_format '" + raw + "'", "use auto, minimessage or legacy");
                    yield Optional.empty();
                }
            };
        }

        // ---- pagination ------------------------------------------------------------------

        Optional<PaginationSettings> pagination(YNode node, int size, MenuItemDefinition entryTemplate) {
            if (!(node instanceof YMap p)) {
                sink.error("pagination", node.line(), "'pagination' must be a map", "keys: slots, source, empty_item");
                return Optional.empty();
            }
            unknownKeys(p, "pagination", PAGINATION_KEYS);
            List<Integer> slots = slots(p, "slots", "pagination.slots");
            if (slots.isEmpty()) {
                sink.error("pagination.slots", p.line(), "Pagination needs 'slots'", "e.g. slots: \"10-16,19-25\"");
            }
            for (int s : slots) {
                if (s >= size) {
                    sink.error("pagination.slots", p.lineOf("slots"), "Slot " + s + " is outside the menu (size "
                            + size + ")", null);
                }
            }
            Optional<String> src = str(p, "source", "pagination.source").map(s -> s.trim().toLowerCase(Locale.ROOT));
            if (src.isEmpty()) {
                sink.error("pagination.source", p.line(), "Pagination needs 'source'",
                        "the plugin:key of an ItemSource registered via the API");
                return Optional.empty();
            }
            if (src.get().indexOf(':') < 0) {
                sink.error("pagination.source", p.lineOf("source"), "Source '" + src.get() + "' needs a namespace",
                        "use plugin:key");
                return Optional.empty();
            }
            if (sources.source(src.get()).isEmpty()) {
                sink.warn("pagination.source", p.lineOf("source"), "Item source '" + src.get()
                        + "' is not registered (yet)", Keys.didYouMean(src.get(), sources.keys()).orElse(null));
            }
            Optional<ItemTemplate> empty = Optional.empty();
            if (p.get("empty_item") instanceof YMap em) {
                empty = item("empty_item", em, "pagination.empty_item", size, false).map(MenuItemDefinition::item);
            } else if (p.has("empty_item")) {
                sink.error("pagination.empty_item", p.lineOf("empty_item"), "'empty_item' must be an item map", null);
            }
            if (slots.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new PaginationSettings(slots, src, Optional.empty(), empty,
                    Optional.ofNullable(entryTemplate)));
        }

        // ---- animation ---------------------------------------------------------------------

        Optional<MenuAnimation> animation(YNode node, int size) {
            if (node instanceof YScalar s && s.isNull()) {
                return Optional.empty();
            }
            if (!(node instanceof YMap a)) {
                sink.error("animation", node.line(), "'animation' must be a map", "keys: " + ANIMATION_KEYS);
                return Optional.empty();
            }
            unknownKeys(a, "animation", ANIMATION_KEYS);
            MenuAnimation.Builder b = MenuAnimation.builder();
            int frames = 0;
            YNode framesNode = a.get("frames");
            if (framesNode instanceof YMap fm) {
                Map<Integer, String> owners = new LinkedHashMap<>();
                for (String tickText : fm.entries().keySet()) {
                    String path = "animation.frames." + tickText;
                    int line = fm.lineOf(tickText);
                    int tick;
                    try {
                        tick = Integer.parseInt(tickText.trim());
                    } catch (NumberFormatException e) {
                        sink.error(path, line, "Frame key must be a tick number, got '" + tickText + "'",
                                "e.g. 0: [4] or 5: \"10-16\"");
                        continue;
                    }
                    if (tick < 0) {
                        sink.error(path, line, "Frame tick must be >= 0, got " + tick, null);
                        continue;
                    }
                    List<Integer> slots = new ArrayList<>();
                    for (int slot : slots(fm, tickText, path)) {
                        if (slot >= size) {
                            sink.error(path, line, "Slot " + slot + " is outside the menu (size " + size + ")",
                                    "slots are 0.." + (size - 1));
                            continue;
                        }
                        String other = owners.putIfAbsent(slot, tickText);
                        if (other != null) {
                            sink.warn(path, line, "Slot " + slot + " is already in frame " + other
                                    + "; the earliest tick wins", null);
                            continue;
                        }
                        slots.add(slot);
                    }
                    if (!slots.isEmpty()) {
                        b.frame(tick, slots.stream().mapToInt(Integer::intValue).toArray());
                        frames++;
                    }
                }
            } else if (framesNode != null && !(framesNode instanceof YScalar s && s.isNull())) {
                sink.error("animation.frames", a.lineOf("frames"), "'frames' must be a map of tick -> slots",
                        "e.g. frames: { 0: [13], 2: \"12,14\" }");
            }
            if (frames == 0) {
                sink.warn("animation", a.line(), "Animation has no frames (ignored)",
                        "add frames: { 0: [13], 2: \"12,14\" }");
                return Optional.empty();
            }
            str(a, "sound", "animation.sound").ifPresent(sound -> {
                if (Sounds.parse(sound).isEmpty()) {
                    sink.error("animation.sound", a.lineOf("sound"), "Invalid sound '" + sound + "' (ignored)",
                            "use \"key volume pitch\", e.g. \"minecraft:block.note_block.hat 1 2\"");
                } else {
                    b.sound(sound);
                }
            });
            str(a, "finish_sound", "animation.finish_sound").ifPresent(sound -> {
                if (Sounds.parse(sound).isEmpty()) {
                    sink.error("animation.finish_sound", a.lineOf("finish_sound"), "Invalid sound '" + sound
                            + "' (ignored)", "use \"key volume pitch\"");
                } else {
                    b.finishSound(sound);
                }
            });
            if (a.get("placeholder") instanceof YMap pm) {
                item("placeholder", pm, "animation.placeholder", size, false)
                        .map(MenuItemDefinition::item).ifPresent(b::placeholder);
            } else if (a.has("placeholder") && !(a.get("placeholder") instanceof YScalar s && s.isNull())) {
                sink.error("animation.placeholder", a.lineOf("placeholder"), "'placeholder' must be an item map",
                        "e.g. placeholder: { material: BLACK_STAINED_GLASS_PANE, display_name: \" \" }");
            }
            bool(a, "skip_on_click", "animation.skip_on_click").ifPresent(b::skipOnClick);
            actionList(a.get("finish_commands"), "animation.finish_commands").forEach(b::onFinish);
            return Optional.of(b.build());
        }

        // ---- items -------------------------------------------------------------------------

        Optional<MenuItemDefinition> item(String key, YMap m, String path, int size, boolean full) {
            int before = sink.errorCount();
            if (full) {
                unknownKeys(m, path, ITEM_KEYS);
            }
            ItemTemplate.Builder t = ItemTemplate.builder();
            boolean source = false;
            Optional<String> material = str(m, "material", path + ".material");
            if (material.isEmpty()) {
                sink.error(path + ".material", m.line(), "Item needs a 'material'", "e.g. material: STONE");
                return Optional.empty();
            }
            String mat = material.get().trim();
            String lowerMat = mat.toLowerCase(Locale.ROOT);
            if (lowerMat.startsWith("head-") || lowerMat.startsWith("basehead-") || lowerMat.startsWith("placeholder-")) {
                t.special(mat);
            } else if (lowerMat.equals("source")) {
                t.special("source");
                source = true;
            } else {
                Material mm = Material.matchMaterial(mat);
                if (mm == null || !(mm.isItem() || mm.isAir())) {
                    sink.error(path + ".material", m.lineOf("material"), "Unknown material '" + mat + "'",
                            Keys.didYouMean(mat.toUpperCase(Locale.ROOT), materialNames()).orElse(null));
                } else {
                    t.material(mm);
                }
            }

            List<Integer> slots = new ArrayList<>(slots(m, "slot", path + ".slot"));
            for (int s : slots(m, "slots", path + ".slots")) {
                if (!slots.contains(s)) {
                    slots.add(s);
                }
            }
            if (full && slots.isEmpty() && !source) {
                sink.error(path, m.line(), "Item needs 'slot' or 'slots'", "e.g. slot: 13");
            }
            for (int s : slots) {
                if (s >= size) {
                    sink.error(path + (m.has("slot") ? ".slot" : ".slots"), m.lineOf(m.has("slot") ? "slot" : "slots"),
                            "Slot " + s + " is outside the menu (size " + size + ")", "slots are 0.." + (size - 1));
                }
            }

            int priority = integer(m, "priority", path + ".priority").orElse(0);
            boolean update = bool(m, "update", path + ".update").orElse(false);
            integer(m, "amount", path + ".amount").ifPresent(a -> {
                if (a < 1 || a > 99) {
                    sink.error(path + ".amount", m.lineOf("amount"), "amount must be 1..99, got " + a, null);
                } else {
                    t.amount(a);
                }
            });
            str(m, "dynamic_amount", path + ".dynamic_amount").ifPresent(t::dynamicAmount);
            str(m, "display_name", path + ".display_name").ifPresent(t::name);
            if (m.has("lore")) {
                t.lore(strList(m, "lore", path + ".lore"));
            }
            for (String e : strList(m, "enchantments", path + ".enchantments")) {
                enchantment(e, path + ".enchantments", m.lineOf("enchantments"), t);
            }
            List<ItemFlag> flags = new ArrayList<>();
            for (String f : strList(m, "item_flags", path + ".item_flags")) {
                String up = f.trim().toUpperCase(Locale.ROOT);
                if (up.equals("ALL")) {
                    flags.addAll(Arrays.asList(ItemFlag.values()));
                    continue;
                }
                try {
                    flags.add(ItemFlag.valueOf(up));
                } catch (IllegalArgumentException ex) {
                    sink.error(path + ".item_flags", m.lineOf("item_flags"), "Unknown item flag '" + f + "'",
                            Keys.didYouMean(up, Arrays.stream(ItemFlag.values()).map(Enum::name).toList())
                                    .orElse("use ALL or a Bukkit ItemFlag name"));
                }
            }
            t.flags(flags);
            bool(m, "unbreakable", path + ".unbreakable").ifPresent(t::unbreakable);
            bool(m, "glow", path + ".glow").ifPresent(t::glow);
            bool(m, "hide_tooltip", path + ".hide_tooltip").ifPresent(t::hideTooltip);
            str(m, "tooltip_style", path + ".tooltip_style").flatMap(s -> key(s, path + ".tooltip_style",
                    m.lineOf("tooltip_style"))).ifPresent(t::tooltipStyle);
            integer(m, "custom_model_data", path + ".custom_model_data").ifPresent(t::customModelData);
            str(m, "item_model", path + ".item_model").flatMap(s -> key(s, path + ".item_model",
                    m.lineOf("item_model"))).ifPresent(t::itemModel);
            str(m, "skull_owner", path + ".skull_owner").ifPresent(t::skullOwner);
            str(m, "color", path + ".color").flatMap(c -> color(c, path + ".color", m.lineOf("color")))
                    .ifPresent(t::color);
            for (String p : strList(m, "potion_effects", path + ".potion_effects")) {
                potion(p, path + ".potion_effects", m.lineOf("potion_effects")).ifPresent(t::potionEffect);
            }
            for (String b : strList(m, "banner_patterns", path + ".banner_patterns")) {
                banner(b, path + ".banner_patterns", m.lineOf("banner_patterns")).ifPresent(t::bannerPattern);
            }
            str(m, "trim", path + ".trim").flatMap(s -> trim(s, path + ".trim", m.lineOf("trim"))).ifPresent(t::trim);
            if (m.get("nbt_pdc") instanceof YMap pdc) {
                for (Map.Entry<String, YNode> e : pdc.entries().entrySet()) {
                    Optional<NamespacedKey> k = key(e.getKey(), path + ".nbt_pdc", pdc.lineOf(e.getKey()));
                    if (k.isPresent() && e.getValue() instanceof YScalar s && !s.isNull()) {
                        t.pdc(k.get(), s.value());
                    } else if (k.isPresent()) {
                        sink.error(path + ".nbt_pdc." + e.getKey(), pdc.lineOf(e.getKey()), "PDC value must be text",
                                null);
                    }
                }
            } else if (m.has("nbt_pdc")) {
                sink.error(path + ".nbt_pdc", m.lineOf("nbt_pdc"), "'nbt_pdc' must be a map of namespace:key: value",
                        null);
            }

            Optional<RequirementBlock> view = Optional.empty();
            Optional<RequirementBlock> click = Optional.empty();
            Map<ClickKind, ClickHandler> handlers = new EnumMap<>(ClickKind.class);
            if (full) {
                if (m.has("view_requirement")) {
                    view = requirementBlock(m.get("view_requirement"), path + ".view_requirement");
                }
                for (ClickKind kind : ClickKind.values()) {
                    String cmdKey = kind.yamlPrefix() + "_commands";
                    String reqKey = kind.yamlPrefix() + "_requirement";
                    List<ClickAction> acts = actionList(m.get(cmdKey), path + "." + cmdKey);
                    Optional<RequirementBlock> req = m.has(reqKey)
                            ? requirementBlock(m.get(reqKey), path + "." + reqKey) : Optional.empty();
                    if (kind == ClickKind.ANY) {
                        click = req;
                        if (!acts.isEmpty()) {
                            handlers.put(kind, new ClickHandler(Optional.empty(), acts));
                        }
                    } else if (!acts.isEmpty() || req.isPresent()) {
                        handlers.put(kind, new ClickHandler(req, acts));
                    }
                }
            }

            if (sink.errorCount() > before) {
                if (full) {
                    sink.warn(path, m.line(), "Item '" + key + "' skipped because of the errors above", null);
                }
                return Optional.empty();
            }
            ItemTemplate template;
            try {
                template = t.build();
            } catch (IllegalStateException ex) {
                sink.error(path + ".material", m.line(), ex.getMessage(), null);
                return Optional.empty();
            }
            return Optional.of(new MenuItemDefinition(key, slots, priority, update, template, view, click, handlers));
        }

        void enchantment(String raw, String path, int line, ItemTemplate.Builder t) {
            String s = raw.trim().toLowerCase(Locale.ROOT);
            int level = 1;
            int last = s.lastIndexOf(':');
            if (last > 0) {
                String tail = s.substring(last + 1);
                if (tail.matches("-?\\d+")) {
                    level = Integer.parseInt(tail);
                    s = s.substring(0, last);
                }
            }
            NamespacedKey k = NamespacedKey.fromString(s);
            Enchantment ench = k == null ? null : Registry.ENCHANTMENT.get(k);
            if (ench == null) {
                sink.error(path, line, "Unknown enchantment '" + raw + "'",
                        Keys.didYouMean(s, registryKeys(Registry.ENCHANTMENT)).orElse("use key:level, e.g. sharpness:5"));
                return;
            }
            t.enchant(ench, level);
        }

        Optional<NamespacedKey> key(String raw, String path, int line) {
            NamespacedKey k = NamespacedKey.fromString(raw.trim().toLowerCase(Locale.ROOT));
            if (k == null) {
                sink.error(path, line, "Invalid namespaced key '" + raw + "'", "use namespace:key");
            }
            return Optional.ofNullable(k);
        }

        Optional<Color> color(String raw, String path, int line) {
            String s = raw.trim();
            try {
                if (HEX.matcher(s).matches()) {
                    return Optional.of(Color.fromRGB(Integer.parseInt(s.replace("#", ""), 16)));
                }
                String[] parts = s.split(",");
                if (parts.length == 3) {
                    return Optional.of(Color.fromRGB(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()),
                            Integer.parseInt(parts[2].trim())));
                }
            } catch (IllegalArgumentException e) {
                // fall through
            }
            sink.error(path, line, "Invalid color '" + raw + "'", "use #RRGGBB or r,g,b");
            return Optional.empty();
        }

        Optional<PotionEffect> potion(String raw, String path, int line) {
            String[] parts = raw.split(";");
            NamespacedKey k = NamespacedKey.fromString(parts[0].trim().toLowerCase(Locale.ROOT));
            PotionEffectType type = k == null ? null : Registry.EFFECT.get(k);
            if (type == null) {
                sink.error(path, line, "Unknown potion effect '" + parts[0] + "'",
                        Keys.didYouMean(parts[0].trim().toLowerCase(Locale.ROOT), registryKeys(Registry.EFFECT))
                                .orElse("use type;duration;amplifier"));
                return Optional.empty();
            }
            try {
                int duration = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 200;
                int amplifier = parts.length > 2 ? Integer.parseInt(parts[2].trim()) : 0;
                return Optional.of(new PotionEffect(type, duration, amplifier));
            } catch (NumberFormatException e) {
                sink.error(path, line, "Invalid potion effect '" + raw + "'", "use type;duration;amplifier");
                return Optional.empty();
            }
        }

        Optional<org.bukkit.block.banner.Pattern> banner(String raw, String path, int line) {
            String[] parts = raw.split(":");
            if (parts.length != 2) {
                sink.error(path, line, "Invalid banner pattern '" + raw + "'", "use COLOR:PATTERN, e.g. RED:STRIPE_TOP");
                return Optional.empty();
            }
            DyeColor color;
            try {
                color = DyeColor.valueOf(parts[0].trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                sink.error(path, line, "Unknown dye color '" + parts[0] + "'",
                        Keys.didYouMean(parts[0].toUpperCase(Locale.ROOT),
                                Arrays.stream(DyeColor.values()).map(Enum::name).toList()).orElse(null));
                return Optional.empty();
            }
            PatternType type = Registry.BANNER_PATTERN.get(NamespacedKey.minecraft(parts[1].trim().toLowerCase(Locale.ROOT)));
            if (type == null) {
                sink.error(path, line, "Unknown banner pattern '" + parts[1] + "'",
                        Keys.didYouMean(parts[1].trim().toLowerCase(Locale.ROOT), registryKeys(Registry.BANNER_PATTERN))
                                .orElse(null));
                return Optional.empty();
            }
            return Optional.of(new org.bukkit.block.banner.Pattern(color, type));
        }

        Optional<ArmorTrim> trim(String raw, String path, int line) {
            String[] parts = raw.trim().toLowerCase(Locale.ROOT).split(":");
            if (parts.length != 2) {
                sink.error(path, line, "Invalid trim '" + raw + "'", "use material:pattern, e.g. gold:sentry");
                return Optional.empty();
            }
            TrimMaterial material = Registry.TRIM_MATERIAL.get(NamespacedKey.minecraft(parts[0]));
            TrimPattern pattern = Registry.TRIM_PATTERN.get(NamespacedKey.minecraft(parts[1]));
            if (material == null) {
                sink.error(path, line, "Unknown trim material '" + parts[0] + "'",
                        Keys.didYouMean(parts[0], registryKeys(Registry.TRIM_MATERIAL)).orElse(null));
            }
            if (pattern == null) {
                sink.error(path, line, "Unknown trim pattern '" + parts[1] + "'",
                        Keys.didYouMean(parts[1], registryKeys(Registry.TRIM_PATTERN)).orElse(null));
            }
            return material == null || pattern == null ? Optional.empty() : Optional.of(new ArmorTrim(material, pattern));
        }

        // ---- actions & requirements --------------------------------------------------------

        List<ClickAction> actionList(YNode node, String path) {
            if (node == null || node instanceof YScalar s && s.isNull()) {
                return List.of();
            }
            List<YNode> lines = node instanceof YList l ? l.items() : List.of(node);
            List<ClickAction> out = new ArrayList<>();
            int i = 0;
            for (YNode n : lines) {
                String p = node instanceof YList ? path + "[" + i + "]" : path;
                i++;
                if (!(n instanceof YScalar s) || s.isNull()) {
                    sink.error(p, n.line(), "Action must be a text line", "e.g. \"[message] Hello\"");
                    continue;
                }
                try {
                    CompiledAction a = actions.parse(s.value());
                    if (!a.isKnown()) {
                        sink.warn(p, n.line(), "Action [" + a.key() + "] is not registered (yet)",
                                Keys.didYouMean(a.key(), actions.keys()).orElse("it will be looked up when it runs"));
                    }
                    for (String w : a.warnings()) {
                        sink.warn(p, n.line(), w, null);
                    }
                    out.add(a);
                } catch (ActionRegistryImpl.ActionParseException e) {
                    sink.errorOpt(p, n.line(), e.getMessage(), e.hint());
                }
            }
            return out;
        }

        Optional<RequirementBlock> requirementBlock(YNode node, String path) {
            if (!(node instanceof YMap m)) {
                sink.error(path, node.line(), "Requirement block must be a map", "put entries under 'requirements:'");
                return Optional.empty();
            }
            unknownKeys(m, path, REQUIREMENT_BLOCK_KEYS);
            if (!m.has("requirements")) {
                sink.error(path, m.line(), "Requirement block needs 'requirements'",
                        "requirements: { name: { type: has permission, permission: x } }");
                return Optional.empty();
            }
            if (!(m.get("requirements") instanceof YMap reqs)) {
                sink.error(path + ".requirements", m.lineOf("requirements"), "'requirements' must be a map of named entries",
                        null);
                return Optional.empty();
            }
            List<RequirementEntry> entries = new ArrayList<>();
            for (Map.Entry<String, YNode> e : reqs.entries().entrySet()) {
                String p = path + ".requirements." + e.getKey();
                if (!(e.getValue() instanceof YMap rm)) {
                    sink.error(p, reqs.lineOf(e.getKey()), "Requirement must be a map with a 'type'", null);
                    continue;
                }
                Optional<String> type = str(rm, "type", p + ".type");
                if (type.isEmpty()) {
                    sink.error(p, rm.line(), "Requirement needs a 'type'", "e.g. type: has permission");
                    continue;
                }
                Map<String, Object> values = new LinkedHashMap<>();
                rm.entries().forEach((k, v) -> {
                    if (!REQUIREMENT_ENTRY_KEYS.contains(k)) {
                        values.put(k, YNode.toJava(v));
                    }
                });
                RequirementConfig config = new RequirementConfig(Keys.normalize(type.get()), values);
                try {
                    RequirementRegistryImpl.Created created = requirements.create(type.get(), config);
                    if (!created.known()) {
                        sink.warn(p + ".type", rm.lineOf("type"), "Requirement type '" + type.get()
                                + "' is not registered (yet)", "it will be looked up when tested");
                    }
                    boolean optional = bool(rm, "optional", p + ".optional").orElse(false);
                    List<ClickAction> success = actionList(rm.get("success_commands"), p + ".success_commands");
                    List<ClickAction> deny = actionList(rm.get("deny_commands"), p + ".deny_commands");
                    entries.add(new RequirementEntry(e.getKey(), created.requirement(), optional, success, deny));
                } catch (RequirementRegistryImpl.UnknownTypeException ex) {
                    sink.errorOpt(p + ".type", rm.lineOf("type"), ex.getMessage(), ex.hint());
                } catch (RequirementConfigException ex) {
                    sink.error(p, rm.line(), ex.getMessage(), null);
                }
            }
            Optional<Integer> minimum = integer(m, "minimum_requirements", path + ".minimum_requirements");
            boolean stop = bool(m, "stop_at_success", path + ".stop_at_success").orElse(false);
            List<ClickAction> deny = actionList(m.get("deny_commands"), path + ".deny_commands");
            return Optional.of(new RequirementBlock(entries, minimum, stop, deny));
        }

        // ---- typed getters -----------------------------------------------------------------

        void unknownKeys(YMap m, String path, Set<String> known) {
            for (String k : m.entries().keySet()) {
                if (!known.contains(k)) {
                    sink.warn(path.isEmpty() ? k : path + "." + k, m.lineOf(k), "Unknown key '" + k + "' (ignored)",
                            Keys.didYouMean(k, known).orElse(null));
                }
            }
        }

        Optional<String> str(YMap m, String key, String path) {
            YNode n = m.get(key);
            if (n == null) {
                return Optional.empty();
            }
            if (n instanceof YScalar s) {
                return s.isNull() ? Optional.empty() : Optional.of(s.value());
            }
            sink.error(path, m.lineOf(key), "'" + key + "' must be text, got a " + n.typeName(), null);
            return Optional.empty();
        }

        Optional<Integer> integer(YMap m, String key, String path) {
            Optional<String> s = str(m, key, path);
            if (s.isEmpty()) {
                return Optional.empty();
            }
            try {
                return Optional.of(Integer.parseInt(s.get().trim()));
            } catch (NumberFormatException e) {
                sink.error(path, m.lineOf(key), "'" + key + "' must be a whole number, got '" + s.get() + "'", null);
                return Optional.empty();
            }
        }

        Optional<Boolean> bool(YMap m, String key, String path) {
            Optional<String> s = str(m, key, path);
            if (s.isEmpty()) {
                return Optional.empty();
            }
            String v = s.get().trim().toLowerCase(Locale.ROOT);
            if (v.equals("true") || v.equals("yes")) {
                return Optional.of(true);
            }
            if (v.equals("false") || v.equals("no")) {
                return Optional.of(false);
            }
            sink.error(path, m.lineOf(key), "'" + key + "' must be true or false, got '" + s.get() + "'", null);
            return Optional.empty();
        }

        List<String> strList(YMap m, String key, String path) {
            YNode n = m.get(key);
            if (n == null || n instanceof YScalar s0 && s0.isNull()) {
                return List.of();
            }
            if (n instanceof YScalar s) {
                return List.of(s.value());
            }
            if (n instanceof YList l) {
                List<String> out = new ArrayList<>();
                for (YNode item : l.items()) {
                    if (item instanceof YScalar s) {
                        out.add(s.isNull() ? "" : s.value());
                    } else {
                        sink.error(path, item.line(), "'" + key + "' entries must be text, got a " + item.typeName(),
                                null);
                    }
                }
                return out;
            }
            sink.error(path, m.lineOf(key), "'" + key + "' must be text or a list, got a map", null);
            return List.of();
        }

        List<Integer> slots(YMap m, String key, String path) {
            List<String> specs = strList(m, key, path);
            try {
                return specs.isEmpty() ? List.of() : Slots.parseAll(specs);
            } catch (IllegalArgumentException e) {
                sink.error(path, m.lineOf(key), e.getMessage(), "use numbers and ranges like \"10-16\"");
                return List.of();
            }
        }
    }

    // ---- registry helpers ------------------------------------------------------------------

    private static volatile List<String> materialNames;

    private static List<String> materialNames() {
        List<String> names = materialNames;
        if (names == null) {
            names = Arrays.stream(Material.values()).filter(m -> !m.isLegacy() && m.isItem()).map(Enum::name).toList();
            materialNames = names;
        }
        return names;
    }

    private static <T extends Keyed> List<String> registryKeys(Registry<T> registry) {
        List<String> out = new ArrayList<>();
        for (T t : registry) {
            out.add(t.getKey().getKey());
        }
        return out.stream().sorted().collect(Collectors.toList());
    }
}
