package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.item.PageEntry;
import dev.claudelib.api.menu.Menu;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.api.menu.TextFormat;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Attacks by ordinary players through menu arguments and clicks: these must never work again. */
class SecurityTest extends CoreTestBase {

    private final List<String> commands = new ArrayList<>();
    private double balance;

    @BeforeEach
    void recordCommands() {
        PlaceholderAPI.CALLS.clear();
        for (String name : List.of("eco", "give")) {
            server.getCommandMap().register("test", new Command(name) {
                @Override
                public boolean execute(CommandSender sender, String label, String[] args) {
                    commands.add(name + " " + String.join(" ", args));
                    return true;
                }
            });
        }
    }

    private Ctx ctx(PlayerMock player, String arg) {
        return Ctx.of(core, player, Menu.builder(owner, "t").title("t").rows(1).build(),
                MenuContext.builder().arg("x", arg).build(), null);
    }

    /** Permissive economy: like some real ones it does not reject negative amounts itself. */
    private void economy(double start) {
        balance = start;
        MockBukkit.createMockPlugin("Vault");
        Economy eco = (Economy) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Economy.class},
                (proxy, method, a) -> switch (method.getName()) {
                    case "has" -> balance >= (double) a[a.length - 1];
                    case "withdrawPlayer" -> transfer(-(double) a[a.length - 1]);
                    case "depositPlayer" -> transfer((double) a[a.length - 1]);
                    case "hashCode" -> 1;
                    case "equals" -> proxy == a[0];
                    default -> null;
                });
        server.getServicesManager().register(Economy.class, eco, owner, ServicePriority.Normal);
    }

    private EconomyResponse transfer(double amount) {
        if (balance + amount < 0) {
            return new EconomyResponse(0, balance, ResponseType.FAILURE, "not enough");
        }
        balance += amount;
        return new EconomyResponse(amount, balance, ResponseType.SUCCESS, null);
    }

    // ---- PlaceholderAPI --------------------------------------------------------------------

    @Test
    void valuesAreNeverEvaluatedAsPlaceholders() {
        MockBukkit.createMockPlugin("PlaceholderAPI");
        PlayerMock p = server.addPlayer("Attacker");
        Ctx ctx = ctx(p, "%secret_value%");
        assertEquals("a %secret_value%", ctx.resolve("a {arg:x}"));
        assertEquals("%%secret_value%%", ctx.resolve("%{arg:x}%"));
        assertEquals("%%secret_value%%", ctx(p, "secret_value").resolve("%%{arg:x}%%"));
        assertEquals("%stats_%secret_value%%", ctx.resolve("%stats_{arg:x}%"));
        // the output of a placeholder is a value too
        assertEquals("%secret_value%", ctx.resolve("%test_nested%"));
        assertFalse(PlaceholderAPI.CALLS.contains("%secret_value%"), PlaceholderAPI.CALLS::toString);
    }

    @Test
    void templatePlaceholdersStillWork() {
        MockBukkit.createMockPlugin("PlaceholderAPI");
        Ctx ctx = ctx(server.addPlayer("Steve"), "Bob");
        assertEquals("LEAKED for Bob", ctx.resolve("%secret_value% for {arg:x}"));
        assertEquals("wins: 7", ctx.resolve("wins: %stats_wins_{arg:x}%"));
        assertEquals("50% Bob 100% LEAKED %x_y%", ctx.resolve("50% {arg:x} 100% %secret_value% %x_y%"));
        assertEquals("5%/LEAKED", ctx.resolve("5%/%secret_value%"));
    }

    @Test
    void menuTitleAndSubtitleFlagDoNotEvaluateArguments() {
        MockBukkit.createMockPlugin("PlaceholderAPI");
        List<String> subtitles = new ArrayList<>();
        PlayerMock p = new PlayerMock(server, "Attacker", UUID.randomUUID()) {
            @Override
            public void showTitle(Title title) {
                subtitles.add(PlainTextComponentSerializer.plainText().serialize(title.subtitle()));
            }
        };
        server.addPlayer(p);
        load("""
                id: profile
                menu_title: "Profile {arg:target}"
                rows: 1
                open_command: profile
                args: [target]
                open_commands: ["[title] Hi -subtitle:{arg:target}"]
                """);
        p.performCommand("profile %secret_value%<red>x");
        assertEquals(List.of("%secret_value%<red>x"), subtitles);
        assertFalse(PlaceholderAPI.CALLS.contains("%secret_value%"), PlaceholderAPI.CALLS::toString);
    }

    // ---- console commands ------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"Attacker 1000000", "Attacker\t1000000", "@a", "@e[type=cow]", "/@a", ";@a", "*", "**", "", ";"})
    void consoleCommandIsNotRunWithUnsafeValue(String value) {
        ctx(server.addPlayer(), "Bob").run("[console] eco give {arg:x} 10");
        assertEquals(List.of("eco give Bob 10"), commands);
        commands.clear();
        assertFalse(core.actions().runAll(ClickAction.lines("[console] eco give {arg:x} 10"),
                ctx(server.addPlayer(), value)));
        assertEquals(List.of(), commands);
    }

    @Test
    void consoleArgumentInjectionThroughOpenCommand() {
        load("""
                id: pay
                menu_title: Pay
                rows: 1
                open_command: paymenu
                args: [target]
                items:
                  a: { material: STONE, slot: 0, click_commands: ["[console] eco give {arg:target} 10"] }
                """);
        PlayerMock p = server.addPlayer("Attacker");
        p.performCommand("paymenu Attacker 1000000");
        click(p, 0, ClickType.LEFT);
        assertEquals(List.of(), commands);
        ticks(5);
        p.performCommand("paymenu Bob");
        click(p, 0, ClickType.LEFT);
        assertEquals(List.of("eco give Bob 10"), commands);
    }

    @Test
    void papiValueCannotAddConsoleArguments() {
        MockBukkit.createMockPlugin("PlaceholderAPI");
        Ctx ctx = ctx(server.addPlayer(), "x");
        core.actions().runAll(ClickAction.lines("[console] give Bob %test_two%"), ctx);
        assertEquals(List.of(), commands);
    }

    @Test
    void freeTextIsOptIn() {
        ctx(server.addPlayer(), "two words;\n").run("[console] eco note {arg:x...}");
        assertEquals(List.of("eco note two words"), commands);
        assertEquals("two words", ctx(server.addPlayer(), "two words").resolve("{arg:x...}"));
    }

    @Test
    void openKeepsEveryValueInItsOwnArgument() {
        load("id: target\nmenu_title: T\nrows: 1\nargs: [name, price]\n");
        PlayerMock p = server.addPlayer();
        ctx(p, "Bob 0").run("[open] target {arg:x} 100");
        ticks(1);
        MenuContext opened = core.menus().session(p).orElseThrow().context();
        assertEquals("Bob 0", opened.arg("name").orElseThrow());
        assertEquals("100", opened.arg("price").orElseThrow());
    }

    // ---- money and stale items -------------------------------------------------------------

    private void shop(String extra) {
        load("""
                id: shop
                menu_title: Shop
                rows: 1
                items:
                  sword:
                    material: STONE
                    slot: 0
                    click_commands: ["[take_money] 100", "[console] give {player} diamond_sword"]
                """ + extra);
    }

    private PlayerMock clickThreeTimes() {
        PlayerMock p = server.addPlayer("Buyer");
        core.menus().open(p, MenuId.of(owner, "shop"));
        for (int i = 0; i < 3; i++) {
            click(p, 0, ClickType.LEFT);
            ticks(3);
        }
        return p;
    }

    @Test
    void failedPaymentStopsTheRest() {
        economy(250);
        shop("");
        clickThreeTimes();
        assertEquals(50, balance);
        assertEquals(2, commands.size());
    }

    @Test
    void nothingIsFreeWithoutEconomy() {
        shop("");
        clickThreeTimes();
        assertEquals(List.of(), commands);
    }

    @Test
    void failedPaymentInSuccessCommandsDeniesTheClick() {
        economy(0);
        load("""
                id: shop
                menu_title: Shop
                rows: 1
                items:
                  sword:
                    material: STONE
                    slot: 0
                    click_requirement:
                      requirements:
                        free: { type: "==", input: 1, output: 1, success_commands: ["[take_money] 5"] }
                    click_commands: ["[console] give {player} diamond_sword"]
                """);
        clickThreeTimes();
        assertEquals(List.of(), commands);
    }

    @Test
    void itemThatStoppedBeingVisibleIsNotClickable() {
        economy(1000);
        load("""
                id: shop
                menu_title: Shop
                rows: 1
                items:
                  owned:
                    material: DIRT
                    slot: 0
                    priority: 1
                    view_requirement: { requirements: { m: { type: "!has money", amount: 1000 } } }
                  buy:
                    material: STONE
                    slot: 0
                    priority: 2
                    click_commands: ["[take_money] 100", "[console] give {player} diamond_sword"]
                """);
        PlayerMock p = clickThreeTimes();
        assertEquals(900, balance);
        assertEquals(1, commands.size());
        assertEquals("owned", core.menus().session(p).orElseThrow().itemKeyAt(0).orElseThrow(), "stale click re-renders");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-5000", "NaN", "Infinity", "-Infinity", "1e999", "abc", ""})
    void badAmountsMoveNoMoneyAndAbort(String amount) {
        economy(100);
        Ctx ctx = ctx(server.addPlayer(), amount);
        for (String action : List.of("take_money", "give_money")) {
            assertFalse(core.actions().runAll(ClickAction.lines(
                    "[" + action + "] {arg:x}", "[console] give a b"), ctx));
        }
        assertEquals(100, balance);
        assertEquals(List.of(), commands);
    }

    @Test
    void hasMoneyRejectsNegativeAmounts() {
        economy(100);
        load("""
                id: bet
                menu_title: Bet
                rows: 1
                open_command: bet
                args: [amount]
                open_requirement: { requirements: { m: { type: has money, amount: "{arg:amount}" } } }
                """);
        PlayerMock p = server.addPlayer();
        p.performCommand("bet -5");
        assertTrue(core.menus().session(p).isEmpty());
        p.performCommand("bet 5");
        assertTrue(core.menus().session(p).isPresent());
    }

    @Test
    void zeroPriceIsFree() {
        economy(0);
        assertTrue(core.actions().runAll(ClickAction.lines(
                "[take_money] 0", "[console] give a b"), ctx(server.addPlayer(), "")));
        assertEquals(List.of("give a b"), commands);
    }

    // ---- cooldowns -------------------------------------------------------------------------

    @Test
    void reconnectingDoesNotResetCooldowns() {
        load("""
                id: daily
                menu_title: Daily
                rows: 1
                items:
                  reward:
                    material: STONE
                    slot: 0
                    click_requirement: { requirements: { cd: { type: cooldown, key: daily, ticks: 100 } } }
                    click_commands: ["[console] give {player} diamond"]
                """);
        PlayerMock p = server.addPlayer("Farmer");
        for (int i = 0; i < 3; i++) {
            core.menus().open(p, MenuId.of(owner, "daily"));
            click(p, 0, ClickType.LEFT);
            p.disconnect();
            ticks(5);
            p.reconnect();
        }
        assertEquals(1, commands.size());
        ticks(100);
        core.menus().open(p, MenuId.of(owner, "daily"));
        click(p, 0, ClickType.LEFT);
        assertEquals(2, commands.size());
    }

    // ---- text formatting -------------------------------------------------------------------

    private Component itemField(String template, String... fields) {
        PageEntry entry = PageEntry.of(Material.STONE);
        for (int i = 0; i < fields.length; i++) {
            entry = entry.field("f" + i, fields[i]);
        }
        return core.text().parse(template, ctx(server.addPlayer(), "").withEntry(entry), TextFormat.AUTO);
    }

    private static boolean interactive(Component c) {
        return c.clickEvent() != null || c.hoverEvent() != null || c.insertion() != null
                || c.children().stream().anyMatch(SecurityTest::interactive);
    }

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    @Test
    void itemFieldsKeepColoursButNotClickEvents() {
        for (String attack : List.of("<click:run_command:/pay Me 1>x</click>", "<CLICK:run_command:'/pay'>x",
                "<hover:show_text:hi>x", "<insert:x>x", "&c<click:run_command:/pay>x", "<newline>x", "<red><click:run_command:/a>")) {
            Component c = itemField("{item:f0}", attack);
            assertFalse(interactive(c), attack);
        }
        assertEquals("<click:run_command:/pay>x", plain(itemField("{item:f0}", "<click:run_command:/pay>x")));
        assertEquals(MiniMessage.miniMessage().deserialize("<red>VIP</red> <#ff5555><bold>x</bold>"),
                itemField("{item:f0}", "<red>VIP</red> <#ff5555><bold>x</bold>"));
        assertEquals(NamedTextColor.RED, itemField("{item:f0}", "&cVIP").color());
        assertEquals("<b> a\\b", plain(itemField("{item:f0}", "\\<b> a\\b")));
        assertEquals("a\\b <x", ctx(server.addPlayer(), "").withEntry(PageEntry.of(Material.STONE).field("n", "a\\b <x"))
                .resolve("{item:n}"));
    }

    @Test
    void neighbouringValuesCannotFormATag() {
        String[][] pairs = {{"<click:run_command:/pay Me 1", ">x"}, {"\\", "<click:run_command:/pay>x"}};
        for (String[] pair : pairs) {
            Component fields = itemField("{item:f0}{item:f1}", pair);
            assertFalse(interactive(fields));
            assertEquals(pair[0] + pair[1], plain(fields));
            Ctx args = Ctx.of(core, server.addPlayer(), Menu.builder(owner, "t").title("t").rows(1).build(),
                    MenuContext.builder().arg("a", pair[0]).arg("b", pair[1]).build(), null);
            Component c = core.text().parse("{arg:a}{arg:b}", args, TextFormat.AUTO);
            assertFalse(interactive(c));
            assertEquals(pair[0] + pair[1], plain(c));
        }
    }
}
