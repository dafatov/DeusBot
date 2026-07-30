package ru.demetrious.deus.bot.app.impl.game.common.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.concurrent.CompletableFuture;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.Synchronized;
import lombok.ToString;
import lombok.experimental.Accessors;
import ru.demetrious.deus.bot.app.impl.game.codenames.domain.CodeNamesPlayer;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardPlayer;

import static com.fasterxml.jackson.annotation.JsonTypeInfo.As.PROPERTY;
import static com.fasterxml.jackson.annotation.JsonTypeInfo.Id.NAME;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static ru.demetrious.deus.bot.domain.game.GameType.CODE_NAMES;
import static ru.demetrious.deus.bot.domain.game.GameType.CROSS_WARD;

@JsonTypeInfo(use = NAME, include = PROPERTY, property = "game")
@JsonSubTypes({
    @Type(value = CodeNamesPlayer.class, name = CODE_NAMES),
    @Type(value = CrossWardPlayer.class, name = CROSS_WARD),
})
@ToString(of = {"id", "name"})
@EqualsAndHashCode(of = "id")
@Accessors(chain = true)
@RequiredArgsConstructor
public abstract class Player {
    @JsonIgnore
    public final Object lock = new Object();
    @Getter
    private final String id;
    @Getter
    private final String name;
    @Getter
    private final String avatar;
    /**
     * Volatile + всё чтение/запись — под player.lock (см. Processor.disconnect, cancelDisconnect, tryScheduleDisconnect).
     * Аксессоры не помечаем @Synchronized: атомарность «проверить-и-обнулить» обеспечивается внешним
     * synchronized(player.lock) в Processor'е, а не двумя независимыми synchronized-вызовами.
     */
    @Getter
    @Setter
    private volatile CompletableFuture<Void> disconnectCompletableFuture;

    public boolean isDisconnected() {
        return nonNull(disconnectCompletableFuture);
    }

    @Synchronized("lock")
    public boolean cancelDisconnect() {
        if (isNull(disconnectCompletableFuture)) {
            return false;
        }

        disconnectCompletableFuture.cancel(false);
        disconnectCompletableFuture = null;
        return true;
    }

    @Synchronized("lock")
    public boolean tryScheduleDisconnect(CompletableFuture<Void> timer) {
        if (nonNull(disconnectCompletableFuture)) {
            return false;
        }

        disconnectCompletableFuture = timer;
        return true;
    }
}
