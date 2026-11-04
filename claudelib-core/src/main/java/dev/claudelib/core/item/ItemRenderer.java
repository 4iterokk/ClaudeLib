package dev.claudelib.core.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.api.item.PageEntry;
import dev.claudelib.api.menu.TextFormat;
import dev.claudelib.core.Ctx;
import dev.claudelib.core.text.TextPipeline;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.banner.Pattern;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

/** Renders {@link ItemTemplate}s into {@link ItemStack}s for one viewer. */
public final class ItemRenderer {

    private final TextPipeline text;
    private final ProfileCache profiles;

    public ItemRenderer(TextPipeline text, ProfileCache profiles) {
        this.text = text;
        this.profiles = profiles;
    }

    /** @return the stack, or {@code null} for air */
    public ItemStack render(ItemTemplate t, Ctx ctx) {
        ItemStack stack = base(t, ctx);
        if (stack == null) {
            return null;
        }
        applyAmount(stack, t, ctx);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        apply(meta, t, ctx);
        MenuItemMarker.mark(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    /** Renders a pagination entry, optionally overlaid with the menu's {@code material: source} template. */
    public ItemStack renderEntry(PageEntry entry, Optional<ItemTemplate> overlay, Ctx ctx) {
        Ctx entryCtx = ctx.withEntry(entry);
        ItemStack stack = base(entry.item(), entryCtx);
        if (stack == null) {
            return null;
        }
        applyAmount(stack, entry.item(), entryCtx);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        apply(meta, entry.item(), entryCtx);
        overlay.ifPresent(o -> apply(meta, o, entryCtx));
        MenuItemMarker.mark(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack base(ItemTemplate t, Ctx ctx) {
        Optional<ItemStack> base = t.base();
        if (base.isPresent()) {
            ItemStack b = base.get();
            return b.getType().isAir() ? null : b;
        }
        if (t.material().isPresent()) {
            Material m = t.material().get();
            return m.isAir() ? null : new ItemStack(m, 1);
        }
        String special = t.special().orElse("");
        String lower = special.toLowerCase(Locale.ROOT);
        if (lower.startsWith("head-")) {
            return head(profiles.resolve(text.resolve(special.substring(5), ctx, TextPipeline.Escape.NONE)));
        }
        if (lower.startsWith("basehead-")) {
            return head(ProfileCache.textured(special.substring(9).trim()));
        }
        if (lower.startsWith("placeholder-")) {
            String resolved = text.resolve(special.substring(12), ctx, TextPipeline.Escape.NONE).trim();
            Material m = Material.matchMaterial(resolved);
            if (m == null || !m.isItem()) {
                m = Material.BARRIER;
            }
            return m.isAir() ? null : new ItemStack(m, 1);
        }
        // 'source' rendered on its own (no entry): show nothing.
        return null;
    }

    private static ItemStack head(PlayerProfile profile) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD, 1);
        if (profile != null && stack.getItemMeta() instanceof SkullMeta meta) {
            meta.setPlayerProfile(profile);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private void applyAmount(ItemStack stack, ItemTemplate t, Ctx ctx) {
        int amount = t.amount();
        if (t.dynamicAmount().isPresent()) {
            String v = text.resolve(t.dynamicAmount().get(), ctx, TextPipeline.Escape.NONE).trim();
            try {
                amount = (int) Math.floor(Double.parseDouble(v));
            } catch (NumberFormatException e) {
                amount = 1;
            }
        }
        if (amount != 1 || t.base().isEmpty()) {
            stack.setAmount(Math.max(1, Math.min(99, amount)));
        }
    }

    /** Applies everything the template sets; unset values leave the meta untouched. */
    private void apply(ItemMeta meta, ItemTemplate t, Ctx ctx) {
        TextFormat format = ctx.format();
        t.name().ifPresent(n -> meta.displayName(text.parseItemLine(n, ctx, format)));
        if (!t.lore().isEmpty()) {
            List<Component> lore = text.parseLore(t.lore(), ctx, format);
            meta.lore(lore);
        }
        for (Map.Entry<Enchantment, Integer> e : t.enchantments().entrySet()) {
            meta.addEnchant(e.getKey(), e.getValue(), true);
        }
        if (!t.flags().isEmpty()) {
            meta.addItemFlags(t.flags().toArray(new ItemFlag[0]));
        }
        if (t.unbreakable()) {
            meta.setUnbreakable(true);
        }
        t.glow().ifPresent(meta::setEnchantmentGlintOverride);
        if (t.hideTooltip()) {
            meta.setHideTooltip(true);
        }
        t.tooltipStyle().ifPresent(meta::setTooltipStyle);
        t.customModelData().ifPresent(meta::setCustomModelData);
        t.itemModel().ifPresent(meta::setItemModel);
        if (t.skullOwner().isPresent() && meta instanceof SkullMeta skull) {
            PlayerProfile profile = profiles.resolve(text.resolve(t.skullOwner().get(), ctx, TextPipeline.Escape.NONE));
            if (profile != null) {
                skull.setPlayerProfile(profile);
            }
        }
        if (t.color().isPresent()) {
            if (meta instanceof LeatherArmorMeta leather) {
                leather.setColor(t.color().get());
            } else if (meta instanceof PotionMeta potion) {
                potion.setColor(t.color().get());
            }
        }
        if (!t.potionEffects().isEmpty() && meta instanceof PotionMeta potion) {
            for (PotionEffect effect : t.potionEffects()) {
                potion.addCustomEffect(effect, true);
            }
        }
        if (!t.bannerPatterns().isEmpty() && meta instanceof BannerMeta banner) {
            for (Pattern p : t.bannerPatterns()) {
                banner.addPattern(p);
            }
        }
        if (t.trim().isPresent() && meta instanceof ArmorMeta armor) {
            armor.setTrim(t.trim().get());
        }
        for (Map.Entry<NamespacedKey, String> e : t.pdc().entrySet()) {
            meta.getPersistentDataContainer().set(e.getKey(), PersistentDataType.STRING,
                    text.resolve(e.getValue(), ctx, TextPipeline.Escape.NONE));
        }
    }
}
