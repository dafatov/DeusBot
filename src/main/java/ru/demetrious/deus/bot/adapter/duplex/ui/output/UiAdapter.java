package ru.demetrious.deus.bot.adapter.duplex.ui.output;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import ru.demetrious.deus.bot.adapter.duplex.ui.mapper.ErrorMapper;
import ru.demetrious.deus.bot.adapter.duplex.ui.mapper.InstanceMapper;
import ru.demetrious.deus.bot.app.api.game.NotifyGameErrorOutbound;
import ru.demetrious.deus.bot.app.api.game.NotifyGameStateOutbound;
import ru.demetrious.deus.bot.app.impl.game.common.domain.Instance;
import ru.demetrious.deus.bot.app.impl.game.common.domain.Player;

@Slf4j
@RequiredArgsConstructor
@Component
public class UiAdapter implements NotifyGameStateOutbound, NotifyGameErrorOutbound {
    private final SimpMessagingTemplate simpMessagingTemplate;
    private final InstanceMapper instanceMapper;
    private final ErrorMapper errorMapper;
    private final ConcurrentMap<String, Object> userLocks = new ConcurrentHashMap<>();

    @Override
    public void notifyGameState(Instance<?, ?> gameSession) {
        String destination = "/game/%s".formatted(gameSession.getKey());
        List<Notification> notifications;

        synchronized (gameSession.lock) {
            notifications = gameSession.getPlayerList().stream()
                .map(player -> Notification.of(player, gameSession, instanceMapper))
                .toList();
        }

        notifications.forEach(n -> sendToUser(n.userId(), destination, n.payload()));
    }

    @Override
    public void notifyGameError(String userId, Exception e) {
        sendToUser(userId, "/error", errorMapper.map(e));
    }

    // =========================================================================================================================================================
    // = Implementation
    // =========================================================================================================================================================

    private void sendToUser(String userId, String destination, Object payload) {
        Object lock = userLocks.computeIfAbsent(userId, _ -> new Object());

        try {
            synchronized (lock) {
                simpMessagingTemplate.convertAndSendToUser(userId, destination, payload);
            }
        } catch (RuntimeException ex) {
            log.warn("Failed to send to user {} on {}: {}", userId, destination, ex.toString());
        }
    }

    private record Notification(String userId, Object payload) {
        public static Notification of(Player player, Instance<?, ?> gameSession, InstanceMapper instanceMapper) {
            return new Notification(player.getId(), instanceMapper.map(gameSession, player, gameSession.isFinished()));
        }
    }
}
