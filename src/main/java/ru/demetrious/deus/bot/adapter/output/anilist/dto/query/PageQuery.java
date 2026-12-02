package ru.demetrious.deus.bot.adapter.output.anilist.dto.query;

import lombok.AllArgsConstructor;
import ru.demetrious.deus.bot.domain.graphql.Query;

@AllArgsConstructor
public class PageQuery implements Query {
    public static final int MAX_PER_PAGE = 50;

    private Query query;
    private Integer page;
    private Integer perPage;

    @Override
    public String serialize() {
        if (perPage > MAX_PER_PAGE) {
            throw new IllegalArgumentException("perPage > MAX_PER_PAGE");
        }

        return "Page(page:%d,perPage:%d){%s,pageInfo{hasNextPage}}".formatted(page, perPage, query.serialize());
    }
}
