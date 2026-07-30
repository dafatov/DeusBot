package ru.demetrious.deus.bot.app.impl.game.common;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import ru.demetrious.deus.bot.app.api.game.NotifyGameStateOutbound;
import ru.demetrious.deus.bot.app.impl.game.common.domain.Action;
import ru.demetrious.deus.bot.app.impl.game.common.domain.ActionContext;
import ru.demetrious.deus.bot.app.impl.game.common.domain.ActionEvent;
import ru.demetrious.deus.bot.app.impl.game.common.domain.ActionException;
import ru.demetrious.deus.bot.app.impl.game.common.domain.Instance;
import ru.demetrious.deus.bot.app.impl.game.common.domain.Player;
import ru.demetrious.deus.bot.app.impl.game.common.domain.Setting;

import static java.util.Objects.isNull;
import static java.util.Optional.ofNullable;
import static java.util.concurrent.CompletableFuture.delayedExecutor;
import static java.util.concurrent.CompletableFuture.runAsync;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.apache.commons.lang3.RandomStringUtils.secure;
import static org.apache.commons.lang3.StringUtils.isNotBlank;
import static org.springframework.security.core.context.SecurityContextHolder.getContext;
import static ru.demetrious.deus.bot.app.impl.game.crossward.utils.PlayerColorRegistry.invalidateGameColorRegistry;

@Slf4j
public abstract class Processor<G extends Instance<S, P>, S extends Setting, P extends Player, C extends ActionContext<G>, A extends Action<P, G, C, A>> {
    private static final int MAX_KEY_GENERATION_ATTEMPTS = 5;

    private final ConcurrentMap<String, G> games = new ConcurrentHashMap<>();
    private final NotifyGameStateOutbound notifyGameStateOutbound;
    private final Class<A> actionClass;
    private final Class<S> settingClass;
    private final C context;

    protected Processor(NotifyGameStateOutbound notifyGameStateOutbound, Class<A> actionClass, Class<S> settingClass, C context) {
        this.notifyGameStateOutbound = notifyGameStateOutbound;
        this.actionClass = actionClass;
        this.settingClass = settingClass;
        this.context = context;
    }

    public abstract String getGame();

    public abstract G createNewGame(String key, String hostId, S setting);

    public abstract P createNewPlayer(G game, String id, String name, String avatar);

    public void onPlayerDisconnect(G game, P player) throws ActionException {
        if (!game.getHostId().equals(player.getId())) {
            return;
        }

        ofNullable(game.getFirstPlayer()).ifPresent(first -> game.setHostId(first.getId()));
    }

    public String createNewGame(Setting setting) {
        String userId = findPrincipal().getName();

        for (int attempt = 0; attempt < MAX_KEY_GENERATION_ATTEMPTS; attempt++) {
            String key = secure().nextAlphanumeric(6);

            if (games.containsKey(key)) {
                log.warn("Game key collision (pre-check), retrying: {}", key);
                continue;
            }

            G game = createNewGame(key, userId, settingClass.cast(setting));

            if (isNull(games.putIfAbsent(key, game))) {
                return key;
            }

            log.warn("Game key collision (putIfAbsent), retrying: {}", key);
        }

        throw new IllegalStateException("Failed to generate unique game key after %d attempts".formatted(MAX_KEY_GENERATION_ATTEMPTS));
    }

    public void joinGame(String key) {
        G game = games.get(key);
        OAuth2AuthenticatedPrincipal principal = findPrincipal();
        P newPlayer = createNewPlayer(game, principal.getName(), principal.getAttribute("global_name"), principal.getAttribute("avatar"));

        log.debug("Joined with id={}", newPlayer.getId());
        if (game.addPlayer(newPlayer)) {
            return;
        }

        throw new RuntimeException("Player is already in game");
    }

    public boolean containsGame(String key) {
        return games.containsKey(key);
    }

    public void removeGame(String key) {
        invalidateGameColorRegistry(key);
        games.remove(key);
    }

    public void connect(String userId) {
        games.values().forEach(game -> {
            P player = game.findPlayer(userId);

            if (isNull(player) || !player.cancelDisconnect()) {
                return;
            }

            log.debug("Cancel Disconnect Timer for {}", player.getId());
            notifyGameStateOutbound.notifyGameState(game);
        });
    }

    public void disconnect(String userId) {
        games.values().forEach(game -> {
            P player = game.findPlayer(userId);
            if (player == null) {
                return;
            }

            CompletableFuture<Void> token = new CompletableFuture<>();
            if (!player.tryScheduleDisconnect(token)) {
                return;
            }

            runAsync(() -> {
                synchronized (player.lock) {
                    if (player.getDisconnectCompletableFuture() != token) {
                        return;
                    }

                    player.setDisconnectCompletableFuture(null);

                    synchronized (game.lock) {
                        game.removePlayer(player);
                        log.debug("Disconnect for {}", player.getId());

                        if (game.isPlayersEmpty()) {
                            log.debug("Remove game cause no players: {}", game.getKey());
                            removeGame(game.getKey());
                            return;
                        }

                        try {
                            onPlayerDisconnect(game, player);
                        } catch (ActionException e) {
                            log.error("onPlayerDisconnect failed while disconnected for {}", player.getId(), e);
                        }
                    }
                }

                notifyGameStateOutbound.notifyGameState(game);
            }, delayedExecutor(30, SECONDS, context.getVirtualThreadPerTaskExecutor()));

            notifyGameStateOutbound.notifyGameState(game);
        });
    }

    public void performAction(String key, String userId, Action<?, ?, ?, ?> rawAction) throws ActionException {
        G game = games.get(key);

        if (isNull(game)) {
            throw new ActionException("Game not found: " + key);
        }

        synchronized (game.lock) {
            A action = actionClass.cast(rawAction);
            P player = game.findPlayer(userId);

            if (isNull(player)) {
                throw new ActionException("Player is not in game");
            }

            ActionEvent<A, P> event = new ActionEvent<>(game.nextEventId(), action, player);
            action.perform(game, player, context, event);
            game.addEvent(event);
        }

        notifyGameStateOutbound.notifyGameState(game);
    }

    // =========================================================================================================================================================
    // = Implementation
    // =========================================================================================================================================================

    private static OAuth2AuthenticatedPrincipal findPrincipal() {
        return ofNullable(getContext())
            .map(SecurityContext::getAuthentication)
            .map(Authentication::getPrincipal)
            .filter(OAuth2AuthenticatedPrincipal.class::isInstance)
            .map(OAuth2AuthenticatedPrincipal.class::cast)
            .filter(p -> isNotBlank(p.getName()))
            .orElseThrow(() -> new IllegalStateException("Could not find player"));
    }
}
