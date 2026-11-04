package dev.claudelib.api.item;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.banner.Pattern;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.potion.PotionEffect;

/**
 * Immutable description of an item, rendered per viewer (placeholders in name/lore are resolved
 * for each player). Every {@code with}-style method returns a modified copy.
 *
 * <pre>{@code
 * ItemTemplate yes = ItemTemplate.of(Material.LIME_WOOL)
 *         .name("<green>Yes")
 *         .lore("<gray>Click to confirm", "<gray>Player: {player}")
 *         .glow(true);
 * }</pre>
 *
 * Text uses MiniMessage or legacy {@code &} codes (see {@code text_format}); italics are disabled by default.
 */
public final class ItemTemplate {

    private final Material material;
    private final String special;
    private final ItemStack base;
    private final int amount;
    private final String dynamicAmount;
    private final String name;
    private final List<String> lore;
    private final Map<Enchantment, Integer> enchantments;
    private final Set<ItemFlag> flags;
    private final boolean unbreakable;
    private final Boolean glow;
    private final boolean hideTooltip;
    private final NamespacedKey tooltipStyle;
    private final Integer customModelData;
    private final NamespacedKey itemModel;
    private final String skullOwner;
    private final Color color;
    private final List<PotionEffect> potionEffects;
    private final List<Pattern> bannerPatterns;
    private final ArmorTrim trim;
    private final Map<NamespacedKey, String> pdc;

    private ItemTemplate(Builder b) {
        this.material = b.material;
        this.special = b.special;
        this.base = b.base == null ? null : b.base.clone();
        this.amount = b.amount;
        this.dynamicAmount = b.dynamicAmount;
        this.name = b.name;
        this.lore = List.copyOf(b.lore);
        this.enchantments = Collections.unmodifiableMap(new LinkedHashMap<>(b.enchantments));
        this.flags = b.flags.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(b.flags));
        this.unbreakable = b.unbreakable;
        this.glow = b.glow;
        this.hideTooltip = b.hideTooltip;
        this.tooltipStyle = b.tooltipStyle;
        this.customModelData = b.customModelData;
        this.itemModel = b.itemModel;
        this.skullOwner = b.skullOwner;
        this.color = b.color;
        this.potionEffects = List.copyOf(b.potionEffects);
        this.bannerPatterns = List.copyOf(b.bannerPatterns);
        this.trim = b.trim;
        this.pdc = Collections.unmodifiableMap(new LinkedHashMap<>(b.pdc));
    }

    /**
     * Template for a plain material.
     *
     * <pre>{@code ItemTemplate.of(Material.DIAMOND_SWORD).name("<gold>VIP Kit"); }</pre>
     *
     * @param material material
     * @return template
     */
    public static ItemTemplate of(Material material) {
        return builder().material(material).build();
    }

    /**
     * Template based on an existing stack (copied). Name/lore set on the template override the stack's.
     *
     * <pre>{@code ItemTemplate.of(kit.icon()).lore("<gray>Click to select"); }</pre>
     *
     * @param base stack
     * @return template
     */
    public static ItemTemplate of(ItemStack base) {
        return builder().base(base).build();
    }

    /**
     * Template for a special material: {@code head-<name>}, {@code basehead-<base64>},
     * {@code placeholder-<%papi%>} or {@code source}.
     *
     * <pre>{@code ItemTemplate.special("head-{player}"); }</pre>
     *
     * @param spec special material spec
     * @return template
     */
    public static ItemTemplate special(String spec) {
        return builder().special(spec).build();
    }

    /**
     * Pagination entry template ({@code material: source}).
     *
     * <pre>{@code ItemTemplate.source().lore("<gray>{item:description}"); }</pre>
     *
     * @return template
     */
    public static ItemTemplate source() {
        return special("source");
    }

    /**
     * New empty builder.
     *
     * <pre>{@code ItemTemplate.builder().material(Material.STONE).amount(16).build(); }</pre>
     *
     * @return builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder pre-filled with this template.
     *
     * <pre>{@code template.toBuilder().customModelData(5).build(); }</pre>
     *
     * @return builder
     */
    public Builder toBuilder() {
        Builder b = new Builder();
        b.material = material;
        b.special = special;
        b.base = base;
        b.amount = amount;
        b.dynamicAmount = dynamicAmount;
        b.name = name;
        b.lore.addAll(lore);
        b.enchantments.putAll(enchantments);
        b.flags.addAll(flags);
        b.unbreakable = unbreakable;
        b.glow = glow;
        b.hideTooltip = hideTooltip;
        b.tooltipStyle = tooltipStyle;
        b.customModelData = customModelData;
        b.itemModel = itemModel;
        b.skullOwner = skullOwner;
        b.color = color;
        b.potionEffects.addAll(potionEffects);
        b.bannerPatterns.addAll(bannerPatterns);
        b.trim = trim;
        b.pdc.putAll(pdc);
        return b;
    }

    // ---- withers --------------------------------------------------------------------------

    /**
     * Copy with a display name ({@code display_name}).
     *
     * <pre>{@code template.name("<aqua>{player}"); }</pre>
     *
     * @param name text
     * @return copy
     */
    public ItemTemplate name(String name) {
        return toBuilder().name(name).build();
    }

    /**
     * Copy with lore lines (replaces existing lore).
     *
     * <pre>{@code template.lore("<gray>Line 1", "<gray>Line 2"); }</pre>
     *
     * @param lines lines
     * @return copy
     */
    public ItemTemplate lore(String... lines) {
        return toBuilder().lore(Arrays.asList(lines)).build();
    }

    /**
     * Copy with lore lines (replaces existing lore).
     *
     * <pre>{@code template.lore(List.of("<gray>Line")); }</pre>
     *
     * @param lines lines
     * @return copy
     */
    public ItemTemplate lore(List<String> lines) {
        return toBuilder().lore(lines).build();
    }

    /**
     * Copy with a stack amount (1..99).
     *
     * <pre>{@code template.amount(16); }</pre>
     *
     * @param amount amount
     * @return copy
     */
    public ItemTemplate amount(int amount) {
        return toBuilder().amount(amount).build();
    }

    /**
     * Copy with an enchantment glint override.
     *
     * <pre>{@code template.glow(true); }</pre>
     *
     * @param glow glint
     * @return copy
     */
    public ItemTemplate glow(boolean glow) {
        return toBuilder().glow(glow).build();
    }

    /**
     * Copy with an enchantment (unsafe levels allowed).
     *
     * <pre>{@code template.enchant(Enchantment.SHARPNESS, 5); }</pre>
     *
     * @param enchantment enchantment
     * @param level       level
     * @return copy
     */
    public ItemTemplate enchant(Enchantment enchantment, int level) {
        return toBuilder().enchant(enchantment, level).build();
    }

    /**
     * Copy with additional item flags.
     *
     * <pre>{@code template.flags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES); }</pre>
     *
     * @param flags flags
     * @return copy
     */
    public ItemTemplate flags(ItemFlag... flags) {
        return toBuilder().flags(Arrays.asList(flags)).build();
    }

    /**
     * Copy with custom model data.
     *
     * <pre>{@code template.customModelData(1001); }</pre>
     *
     * @param data model data
     * @return copy
     */
    public ItemTemplate customModelData(int data) {
        return toBuilder().customModelData(data).build();
    }

    /**
     * Copy with an item model (1.21.4 {@code item_model}).
     *
     * <pre>{@code template.itemModel(NamespacedKey.fromString("claudeduels:vip_sword")); }</pre>
     *
     * @param model model key
     * @return copy
     */
    public ItemTemplate itemModel(NamespacedKey model) {
        return toBuilder().itemModel(model).build();
    }

    /**
     * Copy with a skull owner (name, uuid, {@code texture:<base64>} or {@code url:<textures url>}).
     *
     * <pre>{@code ItemTemplate.of(Material.PLAYER_HEAD).skullOwner("{player}"); }</pre>
     *
     * @param owner owner spec, placeholders allowed
     * @return copy
     */
    public ItemTemplate skullOwner(String owner) {
        return toBuilder().skullOwner(owner).build();
    }

    /**
     * Copy with the tooltip hidden.
     *
     * <pre>{@code ItemTemplate.of(Material.GRAY_STAINED_GLASS_PANE).hideTooltip(true); }</pre>
     *
     * @param hide hide
     * @return copy
     */
    public ItemTemplate hideTooltip(boolean hide) {
        return toBuilder().hideTooltip(hide).build();
    }

    // ---- accessors -------------------------------------------------------------------------

    /** @return plain material, empty for special/base templates */
    public Optional<Material> material() {
        return Optional.ofNullable(material);
    }

    /** @return special material spec such as {@code head-Notch} */
    public Optional<String> special() {
        return Optional.ofNullable(special);
    }

    /** @return whether this is a pagination entry template ({@code material: source}) */
    public boolean isSource() {
        return "source".equals(special);
    }

    /** @return base stack copy */
    public Optional<ItemStack> base() {
        return Optional.ofNullable(base).map(ItemStack::clone);
    }

    /** @return stack amount */
    public int amount() {
        return amount;
    }

    /** @return {@code dynamic_amount} placeholder text */
    public Optional<String> dynamicAmount() {
        return Optional.ofNullable(dynamicAmount);
    }

    /** @return display name text */
    public Optional<String> name() {
        return Optional.ofNullable(name);
    }

    /** @return lore text lines */
    public List<String> lore() {
        return lore;
    }

    /** @return enchantments with levels */
    public Map<Enchantment, Integer> enchantments() {
        return enchantments;
    }

    /** @return item flags */
    public Set<ItemFlag> flags() {
        return flags;
    }

    /** @return unbreakable */
    public boolean unbreakable() {
        return unbreakable;
    }

    /** @return glint override */
    public Optional<Boolean> glow() {
        return Optional.ofNullable(glow);
    }

    /** @return hide tooltip */
    public boolean hideTooltip() {
        return hideTooltip;
    }

    /** @return tooltip style */
    public Optional<NamespacedKey> tooltipStyle() {
        return Optional.ofNullable(tooltipStyle);
    }

    /** @return custom model data */
    public Optional<Integer> customModelData() {
        return Optional.ofNullable(customModelData);
    }

    /** @return item model */
    public Optional<NamespacedKey> itemModel() {
        return Optional.ofNullable(itemModel);
    }

    /** @return skull owner spec */
    public Optional<String> skullOwner() {
        return Optional.ofNullable(skullOwner);
    }

    /** @return leather/potion colour */
    public Optional<Color> color() {
        return Optional.ofNullable(color);
    }

    /** @return potion effects */
    public List<PotionEffect> potionEffects() {
        return potionEffects;
    }

    /** @return banner patterns */
    public List<Pattern> bannerPatterns() {
        return bannerPatterns;
    }

    /** @return armor trim */
    public Optional<ArmorTrim> trim() {
        return Optional.ofNullable(trim);
    }

    /** @return persistent data (string values) */
    public Map<NamespacedKey, String> pdc() {
        return pdc;
    }

    @Override
    public String toString() {
        return "ItemTemplate{" + (material != null ? material : special != null ? special : "base") + ", name=" + name + "}";
    }

    /**
     * Mutable builder for {@link ItemTemplate}.
     *
     * <pre>{@code
     * ItemTemplate t = ItemTemplate.builder()
     *         .material(Material.DIAMOND_SWORD)
     *         .name("<gold>VIP")
     *         .unbreakable(true)
     *         .build();
     * }</pre>
     */
    public static final class Builder {
        private Material material;
        private String special;
        private ItemStack base;
        private int amount = 1;
        private String dynamicAmount;
        private String name;
        private final List<String> lore = new ArrayList<>();
        private final Map<Enchantment, Integer> enchantments = new LinkedHashMap<>();
        private final Set<ItemFlag> flags = EnumSet.noneOf(ItemFlag.class);
        private boolean unbreakable;
        private Boolean glow;
        private boolean hideTooltip;
        private NamespacedKey tooltipStyle;
        private Integer customModelData;
        private NamespacedKey itemModel;
        private String skullOwner;
        private Color color;
        private final List<PotionEffect> potionEffects = new ArrayList<>();
        private final List<Pattern> bannerPatterns = new ArrayList<>();
        private ArmorTrim trim;
        private final Map<NamespacedKey, String> pdc = new LinkedHashMap<>();

        private Builder() {
        }

        /** @param material material (clears special/base) @return this */
        public Builder material(Material material) {
            this.material = Objects.requireNonNull(material, "material");
            this.special = null;
            this.base = null;
            return this;
        }

        /** @param spec special material spec (clears material/base) @return this */
        public Builder special(String spec) {
            this.special = Objects.requireNonNull(spec, "spec");
            this.material = null;
            this.base = null;
            return this;
        }

        /** @param base base stack, copied (clears material/special) @return this */
        public Builder base(ItemStack base) {
            this.base = Objects.requireNonNull(base, "base").clone();
            this.material = null;
            this.special = null;
            return this;
        }

        /** @param amount 1..99 @return this */
        public Builder amount(int amount) {
            if (amount < 1 || amount > 99) {
                throw new IllegalArgumentException("amount must be 1..99, got " + amount);
            }
            this.amount = amount;
            return this;
        }

        /** @param text placeholder text resolving to a number, clamped 1..99 @return this */
        public Builder dynamicAmount(String text) {
            this.dynamicAmount = text;
            return this;
        }

        /** @param name display name @return this */
        public Builder name(String name) {
            this.name = name;
            return this;
        }

        /** @param lines lore lines (replaces) @return this */
        public Builder lore(List<String> lines) {
            this.lore.clear();
            this.lore.addAll(lines);
            return this;
        }

        /** @param enchantment enchantment @param level level @return this */
        public Builder enchant(Enchantment enchantment, int level) {
            this.enchantments.put(Objects.requireNonNull(enchantment, "enchantment"), level);
            return this;
        }

        /** @param flags flags to add @return this */
        public Builder flags(Collection<ItemFlag> flags) {
            this.flags.addAll(flags);
            return this;
        }

        /** @param unbreakable unbreakable @return this */
        public Builder unbreakable(boolean unbreakable) {
            this.unbreakable = unbreakable;
            return this;
        }

        /** @param glow glint override @return this */
        public Builder glow(boolean glow) {
            this.glow = glow;
            return this;
        }

        /** @param hide hide tooltip @return this */
        public Builder hideTooltip(boolean hide) {
            this.hideTooltip = hide;
            return this;
        }

        /** @param style tooltip style key @return this */
        public Builder tooltipStyle(NamespacedKey style) {
            this.tooltipStyle = style;
            return this;
        }

        /** @param data custom model data @return this */
        public Builder customModelData(int data) {
            this.customModelData = data;
            return this;
        }

        /** @param model item model key @return this */
        public Builder itemModel(NamespacedKey model) {
            this.itemModel = model;
            return this;
        }

        /** @param owner skull owner spec @return this */
        public Builder skullOwner(String owner) {
            this.skullOwner = owner;
            return this;
        }

        /** @param color leather/potion colour @return this */
        public Builder color(Color color) {
            this.color = color;
            return this;
        }

        /** @param effect potion effect to add @return this */
        public Builder potionEffect(PotionEffect effect) {
            this.potionEffects.add(Objects.requireNonNull(effect, "effect"));
            return this;
        }

        /** @param pattern banner pattern to add @return this */
        public Builder bannerPattern(Pattern pattern) {
            this.bannerPatterns.add(Objects.requireNonNull(pattern, "pattern"));
            return this;
        }

        /** @param trim armor trim @return this */
        public Builder trim(ArmorTrim trim) {
            this.trim = trim;
            return this;
        }

        /** @param key PDC key @param value string value @return this */
        public Builder pdc(NamespacedKey key, String value) {
            this.pdc.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
            return this;
        }

        /**
         * Builds the template.
         *
         * <pre>{@code ItemTemplate t = builder.build(); }</pre>
         *
         * @return template
         * @throws IllegalStateException if no material, special or base was set
         */
        public ItemTemplate build() {
            if (material == null && special == null && base == null) {
                throw new IllegalStateException("ItemTemplate needs a material, special material or base item");
            }
            return new ItemTemplate(this);
        }
    }
}
