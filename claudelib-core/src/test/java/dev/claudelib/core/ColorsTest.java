package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.menu.Menu;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.TextFormat;
import dev.claudelib.api.text.Colorizer;
import dev.claudelib.core.text.Colors;
import dev.claudelib.core.text.TextPipeline;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.junit.jupiter.api.Test;

class ColorsTest extends CoreTestBase {

    private static final TextColor BLUE = TextColor.color(0x0098FF);

    /** Style of the first character of {@code text} in {@code c}. */
    private static Style styleAt(Component c, String text) {
        Style[] found = {null};
        walk(c, Style.empty(), text, found);
        return found[0];
    }

    private static void walk(Component c, Style parent, String text, Style[] found) {
        Style style = c.style().merge(parent, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (found[0] == null && c instanceof net.kyori.adventure.text.TextComponent t && t.content().contains(text)) {
            found[0] = style;
        }
        for (Component child : c.children()) {
            walk(child, style, text, found);
        }
    }

    private Colorizer colors() {
        return core.colors();
    }

    @Test
    void allHexFormatsGiveTheSameColour() {
        for (String s : List.of("&#0098FFx", "§#0098FFx", "§x§0§0§9§8§F§Fx", "&x&0&0&9&8&F&Fx", "<#0098FF>x",
                "&X&0&0&9&8&f&fx")) {
            Component c = colors().colorize(s);
            assertEquals("x", TextPipeline.plain(c), s);
            assertEquals(BLUE, styleAt(c, "x").color(), s);
        }
    }

    @Test
    void hexFollowedByLegacyColour() {
        Component c = colors().colorize("&#0098FFA&cB§x§0§0§9§8§F§FC");
        assertEquals("ABC", TextPipeline.plain(c));
        assertEquals(NamedTextColor.RED, styleAt(c, "B").color());
        assertEquals(BLUE, styleAt(c, "C").color());
    }

    @Test
    void decorationsEndAtColourAfterMiniMessageTag() {
        Component c = colors().colorize("&l<gray>A &cB");
        assertEquals("A B", TextPipeline.plain(c));
        assertEquals(TextDecoration.State.TRUE, styleAt(c, "A").decoration(TextDecoration.BOLD));
        assertEquals(TextDecoration.State.FALSE, styleAt(c, "B").decoration(TextDecoration.BOLD));
        assertEquals(NamedTextColor.RED, styleAt(c, "B").color());
    }

    @Test
    void legacyCodesAndReset() {
        Component c = colors().colorize("&a&lBold &bAqua &r&oItalic §cRed");
        assertEquals("Bold Aqua Italic Red", TextPipeline.plain(c));
        Style bold = styleAt(c, "Bold");
        assertEquals(NamedTextColor.GREEN, bold.color());
        assertEquals(TextDecoration.State.TRUE, bold.decoration(TextDecoration.BOLD));
        Style aqua = styleAt(c, "Aqua");
        assertEquals(NamedTextColor.AQUA, aqua.color());
        assertTrue(aqua.decoration(TextDecoration.BOLD) != TextDecoration.State.TRUE, "colour resets bold");
        Style italic = styleAt(c, "Italic");
        assertEquals(null, italic.color());
        assertEquals(TextDecoration.State.TRUE, italic.decoration(TextDecoration.ITALIC));
        assertEquals(NamedTextColor.RED, styleAt(c, "Red").color());
    }

    @Test
    void mixedMiniMessageAndLegacy() {
        Component c = colors().colorize("<bold>&#0098FFA &cB</bold> <gradient:red:gold>G</gradient> &aC");
        assertEquals("A B G C", TextPipeline.plain(c));
        assertEquals(BLUE, styleAt(c, "A").color());
        assertEquals(TextDecoration.State.TRUE, styleAt(c, "A").decoration(TextDecoration.BOLD));
        assertEquals(TextDecoration.State.TRUE, styleAt(c, "B").decoration(TextDecoration.BOLD),
                "legacy colour does not close MiniMessage tags");
        assertEquals(NamedTextColor.RED, styleAt(c, "B").color());
        assertEquals(NamedTextColor.GREEN, styleAt(c, "C").color());
    }

    @Test
    void conversionIsFlatAndReadable() {
        assertEquals("<green><bold>Hi </bold></green><#0098ff>there", Colors.toMiniMessage("&a&lHi &#0098FFthere"));
        assertEquals("Tom & Jerry &z &#12 &", Colors.toMiniMessage("Tom & Jerry &z &#12 &"));
        String plain = "no codes here";
        assertSame(plain, Colors.toMiniMessage(plain), "fast path returns the same instance");
    }

    @Test
    void formatsAndEscaping() {
        assertEquals("<b>x", TextPipeline.plain(colors().colorize("&a<b>x", TextFormat.LEGACY)));
        assertEquals("&ax", TextPipeline.plain(colors().colorize("&a<red>x", TextFormat.MINIMESSAGE)));
        // Player-controlled values still cannot inject tags or legacy codes into AUTO templates.
        Ctx ctx = Ctx.of(core, server.addPlayer("Steve"), Menu.builder(owner, "t").title("t").rows(1).build(),
                MenuContext.builder().arg("v", "&c<bold>x").build(), null);
        assertEquals("Hi &c<bold>x", TextPipeline.plain(core.text().parse("&aHi {arg:v}", ctx, TextFormat.AUTO)));
    }

    @Test
    void legacyOutputAndStrip() {
        String legacy = colors().legacy("<#0098FF>A&lB");
        assertEquals("§x§0§0§9§8§f§fA§lB", legacy);
        Component back = LegacyComponentSerializer.builder().character('§').hexColors()
                .useUnusualXRepeatedCharacterHexFormat().build().deserialize(legacy);
        assertEquals(BLUE, styleAt(back, "A").color());
        assertEquals("Hello world", colors().strip("&aHello <bold>&#0098FFworld"));
    }

    @Test
    void itemTextAndCache() {
        Component name = colors().colorizeItem("&6Sword");
        assertEquals(TextDecoration.State.FALSE, name.decoration(TextDecoration.ITALIC));
        assertEquals(3, colors().colorizeLore(List.of("&7a", "b\nc")).size());
        assertSame(colors().colorize("&aCached"), colors().colorize("&aCached"));
    }
}
