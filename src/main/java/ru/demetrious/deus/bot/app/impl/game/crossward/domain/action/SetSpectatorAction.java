package ru.demetrious.deus.bot.app.impl.game.crossward.domain.action;

import org.jspecify.annotations.NonNull;
import ru.demetrious.deus.bot.app.impl.game.common.domain.ActionEvent;
import ru.demetrious.deus.bot.app.impl.game.common.domain.ActionException;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardActionContext;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardInstance;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardPlayer;

import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction.checkLocked;
import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction.endPlayerPhase;
import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction.finishGame;

public record SetSpectatorAction(boolean spectator) implements CrossWardAction {
    @Override
    public void perform(@NonNull CrossWardInstance gameSession, @NonNull CrossWardPlayer player, @NonNull CrossWardActionContext ctx, @NonNull ActionEvent<CrossWardAction, CrossWardPlayer> event) throws ActionException {
        checkLocked(gameSession);

        if (spectator) {
            player.setSpectator(true);
            player.setScore(0);
            gameSession.getActivePlayers().remove(player);
            gameSession.getWords().stream()
                .filter(f -> player.equals(f.getOwner()))
                .forEach(word -> word.setOwner(null));
        } else {
            player.setSpectator(false);
            gameSession.getActivePlayers().add(player);
        }

        if (gameSession.getActivePlayers().isEmpty()) {
            finishGame(gameSession, ctx);
            return;
        }

        if (spectator && player.equals(gameSession.getState().getCurrentPlayer())) {
            endPlayerPhase(gameSession, ctx);
        }
    }
}
