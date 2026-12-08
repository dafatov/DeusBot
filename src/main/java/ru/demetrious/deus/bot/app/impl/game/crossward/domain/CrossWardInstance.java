package ru.demetrious.deus.bot.app.impl.game.crossward.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Synchronized;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import ru.demetrious.deus.bot.app.impl.game.common.domain.Instance;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.instance.Cell;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.instance.Position;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.instance.State;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.instance.Tag;
import ru.demetrious.deus.bot.app.impl.game.crossward.domain.instance.Word;

import static ru.demetrious.deus.bot.app.impl.game.crossward.domain.instance.State.Phase.FINISHED;
import static ru.demetrious.deus.bot.app.impl.game.crossward.utils.CrosswordUtils.tryPlaceWord;

@Slf4j
@EqualsAndHashCode(callSuper = true)
@Data
public class CrossWardInstance extends Instance<CrossWardSetting, CrossWardPlayer> {
    private final List<CrossWardPlayer> activePlayers = new ArrayList<>();
    private final State state = new State();
    private final Queue<String> availableWords = new ArrayDeque<>();
    private final Map<Tag, Set<Character>> letterTags = new EnumMap<>(Tag.class);
    private final Map<Position, Cell> grid = new HashMap<>();
    private final List<Word> words = new ArrayList<>();

    public CrossWardInstance(String key, String hostId, CrossWardSetting setting) {
        super(key, setting, hostId);
    }

    @Override
    public boolean isFinished() {
        return state.getPhase() == FINISHED;
    }

    @Override
    public void removePlayer(CrossWardPlayer player) {
        activePlayers.remove(player);
        super.removePlayer(player);
    }

    public void placeStartWords() {
        placeWord(3, null, true);
    }

    public void placeWord() {
        placeWord(1, state.getCurrentPlayer(), false);
    }

    // =========================================================================================================================================================
    // = Implementation
    // =========================================================================================================================================================

    @Synchronized
    private void placeWord(int count, @Nullable CrossWardPlayer owner, boolean revealed) {
        int placed = 0;

        while (placed < count) {
            int attempts = getAvailableWords().size();

            if (attempts == 0) {
                log.info("No more words available (placed {}/{})", placed, count);
                break;
            }

            boolean success = false;
            for (int i = 0; i < attempts; i++) {
                String text = getAvailableWords().poll();
                Optional<Word> result = tryPlaceWord(text, getWords(), getGrid());

                if (result.isPresent()) {
                    Word word = result.get();

                    log.trace("[Added] {}", word.getText());
                    word.setOwner(owner);
                    word.setRevealed(revealed);
                    word.getCells().forEach(cell -> cell.setRevealed(cell.isRevealed() || revealed));
                    placed++;
                    success = true;
                    break;
                }

                getAvailableWords().add(text);
            }

            if (!success) {
                log.info("Could not place more words (placed {}/{})", placed, count);
                break;
            }
        }
    }
}
