package ru.demetrious.deus.bot.app.impl.game.crossward.domain.action;

import lombok.Builder;
import org.jspecify.annotations.NonNull;
import ru.demetrious.deus.bot.app.impl.game.common.domain.ActionEvent;
import ru.demetrious.deus.bot.app.impl.game.common.domain.ActionException;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardActionContext;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardInstance;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardPlayer;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.instance.Spell;

import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction.checkPaused;
import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction.checkPhase;
import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction.checkTurn;
import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.CrossWardAction.endPlayerPhase;
import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.instance.State.Phase.PLAYING;

@Builder
public record UseSpellAction(Spell spell) implements CrossWardAction {
    @Override
    public void perform(@NonNull CrossWardInstance gameSession, @NonNull CrossWardPlayer player, @NonNull CrossWardActionContext ctx, @NonNull ActionEvent<CrossWardAction, CrossWardPlayer> event) throws ActionException {
        checkPaused(gameSession);
        checkPhase(gameSession, PLAYING);
        checkTurn(gameSession, player);
        checkSpellCost(gameSession, spell);

        boolean needEndTurn = spell.use(gameSession, player, ctx, event);

        gameSession.getState().setCurrentEnergy(gameSession.getState().getCurrentEnergy() - spell.getCost());
        if (needEndTurn) {
            endPlayerPhase(gameSession, ctx);
        }
    }

    // =========================================================================================================================================================
    // = Implementation
    // =========================================================================================================================================================

    private static void checkSpellCost(CrossWardInstance gameSession, Spell spell) throws ActionException {
        if (gameSession.getState().getCurrentEnergy() < spell.getCost()) {
            throw new ActionException("Can't use this action because the current energy is too low");
        }
    }
}
