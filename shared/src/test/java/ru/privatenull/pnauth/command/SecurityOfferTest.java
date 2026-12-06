package ru.privatenull.pnauth.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.dialog.UnsupportedPlayerDialogs;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.display.model.BossBarOptions;
import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.flow.OfferHold;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

class SecurityOfferTest {
    private final UUID player = UUID.randomUUID();
    private final AtomicLong now = new AtomicLong(1_000);
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<String> sent = new ArrayList<>();
    private final List<String> shown = new ArrayList<>();
    private AuthMessages messages;
    private PnAuthYamlConfig files;
    private SecurityOffer offer;

    @BeforeEach
    void setUp() {
        PlayerDisplay display = (PlayerDisplay) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {PlayerDisplay.class},
            (proxy, method, args) -> {
                shown.add(method.getName() + (args.length > 2 && args[2] instanceof BossBarOptions options ? ":" + options.text() : ""));
                return method.getReturnType() == Optional.class ? Optional.empty() : method.getReturnType() == boolean.class ? Boolean.TRUE : null;
            });
        AuthEnvironment environment = new AuthEnvironment(
            (Audiences) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Audiences.class}, (p, m, a) -> null),
            (ModuleContext) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ModuleContext.class}, (p, m, a) -> null),
            new UnsupportedPlayerDialogs(), display, null, "auth");
        AuthApi api = (AuthApi) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {AuthApi.class},
            (proxy, method, args) -> "platform".equals(method.getName()) ? environment
                : method.getReturnType() == Optional.class ? Optional.empty() : null);
        messages = AuthMessages.load("ru", MessageFormat.MINI_MESSAGE);
        messages.passwordInChat(true);
        files = PnAuthYamlConfig.plain();
        offer = new SecurityOffer(api, messages, new LinkCommand(new CommandSupport(api, messages)), files,
            (delay, task) -> waiting.add(task), now::get);
        offer.sender((id, text) -> sent.add(text));
        messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        OfferHold.cancel(player);
    }

    private void enable() {
        files.methods.TOTP.OFFER.MODE = "register";
    }

    @Test
    void nothingIsHeldWhileTheOfferIsOff() {
        assertFalse(offer.hold(player));
        assertFalse(OfferHold.holding(player));
    }

    @Test
    void skipReleasesThePlayerWithTheFinalCard() {
        enable();
        assertTrue(offer.hold(player));
        String card = offer.begin(player, "Steve", "secret1");
        assertNotNull(card);
        assertTrue(card.contains("Защитить аккаунт") && card.contains("/pnauthmenu offer skip") && card.contains("/2fa setup"), card);
        assertTrue(OfferHold.holding(player) && offer.waiting(player));
        offer.skip(player);
        assertFalse(OfferHold.holding(player) || offer.waiting(player));
        assertEquals(1, sent.size());
        assertTrue(sent.get(0).contains("Вы в игре") && sent.get(0).contains("secret1"), sent.get(0));
        offer.skip(player);
        assertEquals(1, sent.size(), "второй раз ничего не приходит");
    }

    @Test
    void theWaitEndsByItself() {
        enable();
        files.methods.TOTP.OFFER.WAIT = Duration.ofSeconds(10);
        offer.hold(player);
        offer.begin(player, "Steve", "secret1");
        now.addAndGet(5_000);
        waiting.remove(0).run();
        assertTrue(offer.waiting(player), "ещё ждём");
        now.addAndGet(6_000);
        waiting.remove(0).run();
        assertFalse(offer.waiting(player) || OfferHold.holding(player));
        assertEquals(1, sent.size());
    }

    @Test
    void startedLinkingGetsMoreTimeAndKeepsTheSkipButton() {
        enable();
        files.methods.TOTP.OFFER.WAIT = Duration.ofSeconds(10);
        files.methods.TOTP.OFFER.LINK_WAIT = Duration.ofSeconds(60);
        offer.hold(player);
        offer.begin(player, "Steve", "secret1");
        offer.started(player);
        offer.started(player);
        assertEquals(2, waiting.size(), "опрос и одно напоминание про «пропустить»");
        waiting.remove(1).run();
        assertEquals(1, sent.size());
        assertTrue(sent.get(0).contains("/pnauthmenu offer skip") && sent.get(0).contains("ждём ответа"), sent.get(0));
        assertFalse(sent.get(0).contains("{skip}") || sent.get(0).contains("\\<"), "кнопка не текстом: " + sent.get(0));
        now.addAndGet(20_000);
        waiting.remove(0).run();
        assertTrue(offer.waiting(player) && OfferHold.holding(player), "по истечении wait не переводим: он подключает");
        now.addAndGet(41_000);
        waiting.remove(0).run();
        assertFalse(offer.waiting(player) || OfferHold.holding(player), "link-wait вышел");
    }

    @Test
    void messagesWaitUntilThePlayerIsFree() {
        enable();
        offer.hold(player);
        List<String> later = new ArrayList<>();
        OfferHold.whenFree(player, () -> later.add("alert"));
        assertTrue(later.isEmpty());
        offer.begin(player, "Steve", "secret1");
        offer.skip(player);
        assertEquals(List.of("alert"), later);
        OfferHold.whenFree(player, () -> later.add("now"));
        assertEquals(List.of("alert", "now"), later);
    }

    @Test
    void theBarCountsDownAndGoesAway() {
        enable();
        offer.hold(player);
        offer.begin(player, "Steve", "secret1");
        assertTrue(shown.stream().anyMatch(call -> call.startsWith("bossBar:") && call.contains("Защита аккаунта")), shown.toString());
        offer.started(player);
        assertTrue(shown.stream().anyMatch(call -> call.equals("findBossBar")), shown.toString());
        offer.skip(player);
        assertTrue(shown.contains("removeBossBar"), shown.toString());
    }

    @Test
    void leavingMidwayClearsEverythingAndTheNextVisitStartsFresh() {
        enable();
        offer.hold(player);
        offer.begin(player, "Steve", "secret1");
        Runnable stale = waiting.remove(0);
        offer.quit(player);
        assertFalse(offer.waiting(player) || OfferHold.holding(player));
        assertTrue(shown.contains("removeBossBar"), shown.toString());
        shown.clear();
        offer.hold(player);
        offer.begin(player, "Steve", "secret1");
        assertEquals("removeBossBar", shown.get(0), "полоса прошлого захода убрана до новой");
        assertTrue(shown.stream().anyMatch(call -> call.startsWith("bossBar:")), shown.toString());
        waiting.clear();
        stale.run();
        assertTrue(waiting.isEmpty(), "опрос прошлого захода не продолжается");
        assertTrue(offer.waiting(player));
    }

    @Test
    void failedRegistrationReleasesTheHold() {
        enable();
        offer.hold(player);
        offer.cancel(player);
        assertFalse(OfferHold.holding(player));
        assertNull(offer.begin(UUID.randomUUID(), "Alex", "x"), "без этапов карточки нет");
    }

    @Test
    void theTransferWaitsForTheDecision() {
        enable();
        offer.hold(player);
        List<String> events = new ArrayList<>();
        OfferHold.after(player, () -> events.add("transfer"));
        offer.begin(player, "Steve", "secret1");
        assertTrue(events.isEmpty());
        offer.skip(player);
        assertEquals(List.of("transfer"), events);
    }
}
