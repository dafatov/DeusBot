package ru.demetrious.deus.bot.app.impl.game.common.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.ArrayList;
import java.util.List;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.Synchronized;
import lombok.ToString;
import ru.demetrious.deus.bot.app.impl.game.codenames.domain.CodeNamesInstance;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardInstance;

import static com.fasterxml.jackson.annotation.JsonTypeInfo.As.PROPERTY;
import static com.fasterxml.jackson.annotation.JsonTypeInfo.Id.NAME;
import static org.apache.commons.collections4.list.SetUniqueList.setUniqueList;
import static ru.demetrious.deus.bot.domain.game.GameType.CODE_NAMES;
import static ru.demetrious.deus.bot.domain.game.GameType.CROSS_WARD;

@JsonTypeInfo(use = NAME, include = PROPERTY, property = "game")
@JsonSubTypes({
    @Type(value = CodeNamesInstance.class, name = CODE_NAMES),
    @Type(value = CrossWardInstance.class, name = CROSS_WARD),
})
@ToString(of = {"key", "hostId"})
@EqualsAndHashCode(of = "key")
public abstract class Instance<S extends Setting, P extends Player> {
    @JsonIgnore
    public final Object lock = new Object();

    @Getter
    private final String key;
    @Getter
    private final S setting;
    /**
     * Живая коллекция. Читать и мутировать только под {@link #lock}
     * (в {@code Processor.performAction} и {@code UiAdapter.notifyGameState} этот лок уже держится).
     */
    @Getter
    private final List<P> playerList = setUniqueList(new ArrayList<>());
    /**
     * Живая коллекция. Читать и мутировать только под {@link #lock}.
     */
    @Getter
    private final List<Event> history = new ArrayList<>();
    @Getter
    private final Timer timer = new Timer();
    @Getter(onMethod_ = @Synchronized("lock"))
    @Setter(onMethod_ = @Synchronized("lock"))
    private String hostId;

    public Instance(String key, S setting, String hostId) {
        this.key = key;
        this.setting = setting;
        this.hostId = hostId;
    }

    public abstract boolean isFinished();

    @Synchronized("lock")
    public boolean addPlayer(P player) {
        return playerList.add(player);
    }

    @Synchronized("lock")
    public void removePlayer(P player) {
        playerList.remove(player);
    }

    @Synchronized("lock")
    public P findPlayer(String userId) {
        return playerList.stream()
            .filter(p -> p.getId().equals(userId))
            .findFirst()
            .orElse(null);

    }

    @Synchronized("lock")
    public P getFirstPlayer() {
        return playerList.isEmpty() ? null : playerList.getFirst();
    }

    @Synchronized("lock")
    public boolean isPlayersEmpty() {
        return playerList.isEmpty();
    }

    @Synchronized("lock")
    public int nextEventId() {
        if (history.isEmpty()) {
            return 0;
        }

        return history.getFirst().getId() + 1;
    }

    @Synchronized("lock")
    public <E extends Event> void addEvent(E event) {
        history.addFirst(event);
    }
}
