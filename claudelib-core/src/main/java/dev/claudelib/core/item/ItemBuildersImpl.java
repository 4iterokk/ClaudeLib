package dev.claudelib.core.item;

import dev.claudelib.api.item.ItemBuilder;
import dev.claudelib.api.item.ItemBuilders;
import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.core.text.ColorizerImpl;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;

/** {@link ItemBuilders} implementation. */
public final class ItemBuildersImpl implements ItemBuilders {

    private final ColorizerImpl colors;
    private final ProfileCache profiles;

    public ItemBuildersImpl(ColorizerImpl colors, ProfileCache profiles) {
        this.colors = colors;
        this.profiles = profiles;
    }

    @Override
    public ItemBuilder of(Material material) {
        Objects.requireNonNull(material, "material");
        if (!material.isItem() || material.isAir()) {
            throw new IllegalArgumentException("Not an item material: " + material);
        }
        return new ItemBuilderImpl(colors, profiles, new ItemStack(material));
    }

    @Override
    public ItemBuilder of(ItemStack base) {
        return new ItemBuilderImpl(colors, profiles, Objects.requireNonNull(base, "base").clone());
    }

    @Override
    public ItemBuilder of(ItemTemplate t) {
        Objects.requireNonNull(t, "template");
        ItemBuilder b;
        if (t.base().isPresent()) {
            b = of(t.base().get());
        } else if (t.material().isPresent()) {
            b = of(t.material().get());
        } else {
            throw new IllegalArgumentException("Special templates cannot be built outside menus: " + t);
        }
        b.amount(t.amount());
        t.name().ifPresent(b::name);
        if (!t.lore().isEmpty()) {
            b.lore(t.lore());
        }
        t.enchantments().forEach(b::enchant);
        b.flags(t.flags());
        if (t.unbreakable()) {
            b.unbreakable(true);
        }
        t.glow().ifPresent(b::glow);
        if (t.hideTooltip()) {
            b.hideTooltip(true);
        }
        t.customModelData().ifPresent(b::customModelData);
        t.itemModel().ifPresent(b::itemModel);
        t.color().ifPresent(b::color);
        t.skullOwner().ifPresent(b::skullOwner);
        t.tooltipStyle().ifPresent(style -> b.meta(m -> m.setTooltipStyle(style)));
        if (!t.potionEffects().isEmpty()) {
            b.meta(m -> {
                if (m instanceof PotionMeta potion) {
                    t.potionEffects().forEach(e -> potion.addCustomEffect(e, true));
                }
            });
        }
        if (!t.bannerPatterns().isEmpty()) {
            b.meta(m -> {
                if (m instanceof BannerMeta banner) {
                    t.bannerPatterns().forEach(banner::addPattern);
                }
            });
        }
        t.trim().ifPresent(trim -> b.meta(m -> {
            if (m instanceof ArmorMeta armor) {
                armor.setTrim(trim);
            }
        }));
        for (Map.Entry<NamespacedKey, String> e : t.pdc().entrySet()) {
            b.pdc(e.getKey(), PersistentDataType.STRING, e.getValue());
        }
        return b;
    }

    @Override
    public ItemBuilder fromConfig(ConfigurationSection s, Material fallback) {
        Objects.requireNonNull(fallback, "fallback");
        if (s == null) {
            return of(fallback);
        }
        Material material = Material.matchMaterial(s.getString("material", ""));
        if (material == null || material.isAir() || !material.isItem()) {
            material = fallback;
        }
        ItemBuilder b = of(material);
        if (s.contains("amount")) {
            b.amount(s.getInt("amount", 1));
        }
        String name = s.getString("name", s.getString("display_name"));
        if (name != null) {
            b.name(name);
        }
        if (s.contains("lore")) {
            b.lore(s.getStringList("lore"));
        }
        if (s.contains("glow")) {
            b.glow(s.getBoolean("glow"));
        } else if (s.contains("enchanted")) {
            b.glow(s.getBoolean("enchanted"));
        }
        readEnchantments(s, b);
        for (String flag : s.getStringList("flags")) {
            try {
                b.flags(ItemFlag.valueOf(flag.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                // unknown flag: skipped
            }
        }
        if (s.getBoolean("unbreakable", false)) {
            b.unbreakable(true);
        }
        if (s.getBoolean("hide_tooltip", false)) {
            b.hideTooltip(true);
        }
        if (s.contains("custom_model_data")) {
            b.customModelData(s.getInt("custom_model_data"));
        }
        String model = s.getString("item_model");
        NamespacedKey modelKey = model == null ? null : NamespacedKey.fromString(model);
        if (modelKey != null) {
            b.itemModel(modelKey);
        }
        Color color = parseColor(s.getString("color"));
        if (color != null) {
            b.color(color);
        }
        String owner = s.getString("skull_owner");
        if (owner != null) {
            b.skullOwner(owner);
        }
        return b;
    }

    private static void readEnchantments(ConfigurationSection s, ItemBuilder b) {
        ConfigurationSection map = s.getConfigurationSection("enchantments");
        if (map != null) {
            for (String key : map.getKeys(false)) {
                Enchantment e = enchantment(key);
                if (e != null) {
                    b.enchant(e, map.getInt(key, 1));
                }
            }
            return;
        }
        for (String entry : s.getStringList("enchantments")) {
            String[] parts = entry.split(":");
            String key = parts.length > 2 ? parts[0] + ":" + parts[1] : parts[0];
            int level = 1;
            try {
                level = Integer.parseInt(parts[parts.length - 1].trim());
            } catch (NumberFormatException ex) {
                key = entry;
            }
            Enchantment e = enchantment(key);
            if (e != null) {
                b.enchant(e, level);
            }
        }
    }

    private static Enchantment enchantment(String key) {
        NamespacedKey ns = NamespacedKey.fromString(key.trim().toLowerCase(Locale.ROOT));
        return ns == null ? null : Registry.ENCHANTMENT.get(ns);
    }

    static Color parseColor(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String v = raw.trim();
        try {
            if (v.startsWith("#")) {
                return Color.fromRGB(Integer.parseInt(v.substring(1), 16));
            }
            String[] rgb = v.split(",");
            if (rgb.length == 3) {
                return Color.fromRGB(Integer.parseInt(rgb[0].trim()), Integer.parseInt(rgb[1].trim()),
                        Integer.parseInt(rgb[2].trim()));
            }
        } catch (IllegalArgumentException ignored) {
            // invalid colour: skipped
        }
        return null;
    }
}
