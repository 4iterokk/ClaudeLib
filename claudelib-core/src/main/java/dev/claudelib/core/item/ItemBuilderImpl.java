package dev.claudelib.core.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import dev.claudelib.api.item.ItemBuilder;
import dev.claudelib.core.text.ColorizerImpl;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

/** {@link ItemBuilder} implementation: edits a meta copy, colours name/lore and resolves skulls on build. */
final class ItemBuilderImpl implements ItemBuilder {

    private final ColorizerImpl colors;
    private final ProfileCache profiles;
    private Material material;
    private int amount;
    private ItemMeta meta;
    private String name;
    private final List<String> lore = new ArrayList<>();
    private boolean loreSet;
    private String skullOwner;
    private Player viewer;
    private final List<Consumer<ItemMeta>> editors = new ArrayList<>();

    ItemBuilderImpl(ColorizerImpl colors, ProfileCache profiles, ItemStack base) {
        if (base == null || base.getType().isAir()) {
            throw new IllegalArgumentException("ItemBuilder needs a non-air item");
        }
        this.colors = colors;
        this.profiles = profiles;
        this.material = base.getType();
        this.amount = base.getAmount();
        this.meta = base.getItemMeta();
    }

    private ItemBuilderImpl(ItemBuilderImpl other) {
        this.colors = other.colors;
        this.profiles = other.profiles;
        this.material = other.material;
        this.amount = other.amount;
        this.meta = other.meta.clone();
        this.name = other.name;
        this.lore.addAll(other.lore);
        this.loreSet = other.loreSet;
        this.skullOwner = other.skullOwner;
        this.viewer = other.viewer;
        this.editors.addAll(other.editors);
    }

    @Override
    public ItemBuilder material(Material material) {
        Objects.requireNonNull(material, "material");
        if (material.isAir() || !material.isItem()) {
            throw new IllegalArgumentException("Not an item material: " + material);
        }
        ItemMeta converted = Bukkit.getItemFactory().asMetaFor(meta, material);
        this.meta = converted != null ? converted : new ItemStack(material).getItemMeta();
        this.material = material;
        return this;
    }

    @Override
    public ItemBuilder amount(int amount) {
        this.amount = Math.max(1, Math.min(99, amount));
        return this;
    }

    @Override
    public ItemBuilder name(String name) {
        this.name = name;
        return this;
    }

    @Override
    public ItemBuilder lore(List<String> lines) {
        lore.clear();
        if (lines != null) {
            lore.addAll(lines);
        }
        loreSet = true;
        return this;
    }

    @Override
    public ItemBuilder lore(String... lines) {
        return lore(Arrays.asList(lines));
    }

    @Override
    public ItemBuilder addLore(String... lines) {
        lore.addAll(Arrays.asList(lines));
        loreSet = true;
        return this;
    }

    @Override
    public ItemBuilder glow(boolean glow) {
        meta.setEnchantmentGlintOverride(glow);
        return this;
    }

    @Override
    public ItemBuilder enchant(Enchantment enchantment, int level) {
        meta.addEnchant(Objects.requireNonNull(enchantment, "enchantment"), level, true);
        return this;
    }

    @Override
    public ItemBuilder flags(ItemFlag... flags) {
        meta.addItemFlags(flags);
        return this;
    }

    @Override
    public ItemBuilder flags(Collection<ItemFlag> flags) {
        return flags(flags.toArray(new ItemFlag[0]));
    }

    @Override
    public ItemBuilder unbreakable(boolean unbreakable) {
        meta.setUnbreakable(unbreakable);
        return this;
    }

    @Override
    public ItemBuilder hideTooltip(boolean hide) {
        meta.setHideTooltip(hide);
        return this;
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemBuilder customModelData(int data) {
        meta.setCustomModelData(data);
        return this;
    }

    @Override
    public ItemBuilder itemModel(NamespacedKey model) {
        meta.setItemModel(model);
        return this;
    }

    @Override
    public ItemBuilder color(Color color) {
        if (meta instanceof LeatherArmorMeta leather) {
            leather.setColor(color);
        } else if (meta instanceof PotionMeta potion) {
            potion.setColor(color);
        }
        return this;
    }

    @Override
    public ItemBuilder skullOwner(String owner) {
        this.skullOwner = owner;
        return this;
    }

    @Override
    public <P, C> ItemBuilder pdc(NamespacedKey key, PersistentDataType<P, C> type, C value) {
        meta.getPersistentDataContainer().set(key, type, value);
        return this;
    }

    @Override
    public ItemBuilder meta(Consumer<ItemMeta> editor) {
        editors.add(Objects.requireNonNull(editor, "editor"));
        return this;
    }

    @Override
    public ItemBuilder viewer(Player viewer) {
        this.viewer = viewer;
        return this;
    }

    @Override
    public ItemBuilder copy() {
        return new ItemBuilderImpl(this);
    }

    @Override
    public ItemStack build() {
        ItemStack stack = new ItemStack(material, amount);
        ItemMeta out = meta.clone();
        if (name != null) {
            out.displayName(text(name));
        }
        if (loreSet) {
            List<Component> lines = new ArrayList<>(lore.size());
            for (String line : lore) {
                if (line != null) {
                    for (String part : line.split("\n", -1)) {
                        lines.add(text(part));
                    }
                }
            }
            out.lore(lines);
        }
        if (skullOwner != null && out instanceof SkullMeta skull) {
            PlayerProfile profile = profiles.resolve(skullOwner);
            if (profile != null) {
                skull.setPlayerProfile(profile);
            }
        }
        for (Consumer<ItemMeta> editor : editors) {
            editor.accept(out);
        }
        stack.setItemMeta(out);
        return stack;
    }

    private Component text(String raw) {
        Component c = viewer == null ? colors.colorize(raw) : colors.colorize(viewer, raw);
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
