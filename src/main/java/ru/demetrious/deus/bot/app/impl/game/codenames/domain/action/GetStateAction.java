package ru.demetrious.deus.bot.app.impl.game.codenames.domain.action;

import lombok.Builder;
import org.jspecify.annotations.NonNull;
import ru.demetrious.deus.bot.app.impl.game.codenames.domain.CodeNamesAction;
import ru.demetrious.deus.bot.app.impl.game.codenames.domain.CodeNamesActionContext;
import ru.demetrious.deus.bot.app.impl.game.codenames.domain.CodeNamesInstance;
import ru.demetrious.deus.bot.app.impl.game.codenames.domain.CodeNamesPlayer;
import ru.demetrious.deus.bot.app.impl.game.common.domain.ActionEvent;

@Builder
public record GetStateAction() implements CodeNamesAction {
    @Override
    public void perform(@NonNull CodeNamesInstance gameSession, @NonNull CodeNamesPlayer player, @NonNull CodeNamesActionContext ctx, @NonNull ActionEvent<CodeNamesAction, CodeNamesPlayer> event) {
    }
}
