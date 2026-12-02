
package ru.demetrious.deus.bot.adapter.output.anilist;

import feign.FeignException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.demetrious.deus.bot.domain.graphql.Mutation;
import ru.demetrious.deus.bot.domain.graphql.Request;
import ru.demetrious.deus.bot.domain.graphql.Response;

import static java.lang.Integer.parseInt;
import static java.lang.Long.parseLong;
import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.lang.Thread.currentThread;
import static java.lang.Thread.sleep;
import static java.time.Duration.ofSeconds;
import static java.time.Instant.now;
import static java.util.Objects.nonNull;
import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static java.util.regex.Pattern.compile;
import static java.util.stream.Collectors.toMap;
import static org.apache.commons.collections4.MapUtils.isEmpty;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;
import static ru.demetrious.deus.bot.domain.graphql.Request.createMutations;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnilistRequestExecutor {
    private static final Pattern COST_PATTERN = compile("Query costs\\s+(\\d+);\\s+the rate limit allows at most\\s+(\\d+)", CASE_INSENSITIVE);

    private final AnilistClient anilistClient;

    @Value("${retry.anilist.max-attempts:5}")
    private int maxRetries;
    @Value("${retry.anilist.default-wait:60s}")
    private Duration defaultWait;

    public void execute(Map<String, ? extends Mutation> mutations, String stage) {
        if (isEmpty(mutations)) {
            return;
        }

        int total = mutations.size();
        int offset = 0;
        int batchSize = total;

        log.debug("Starting AniList mutations: {}", total);
        while (offset < total) {
            int currentSize = min(batchSize, total - offset);
            Map<String, Mutation> batch = getBatch(mutations, offset, currentSize);

            try {
                int progress = (int) (offset * 100L / total);
                String progressText = "%d%% (%d/%d)".formatted(progress, offset, total);

                execute(createMutations(batch), stage, progressText);
                log.debug("AniList mutations completed: {}/{}", offset + currentSize, total);
                offset += currentSize;

            } catch (GraphqlCostLimitException exception) {
                if (currentSize <= 1) {
                    log.error("Single AniList mutation exceeds GraphQL cost limit. Cost: {}, limit: {}", exception.cost, exception.limit);
                    throw exception;
                }

                int newBatchSize = calculateBatchSize(currentSize, exception.cost, exception.limit);

                log.warn("AniList GraphQL cost exceeded. Batch: {}, cost: {}, limit: {}, new batch: {}", currentSize, exception.cost, exception.limit, newBatchSize);
                batchSize = newBatchSize;
            }
        }
    }


    public Response execute(Request request, String stage) {
        return execute(request, stage, "N/A");
    }

    // =========================================================================================================================================================
    // = Implementation
    // =========================================================================================================================================================

    private Response execute(Request request, String stage, String progress) {
        for (int attempt = 0; ; attempt++) {
            try {
                return anilistClient.execute(request);
            } catch (FeignException exception) {
                GraphqlCostLimitException costException = parseCostException(exception);

                if (nonNull(costException)) {
                    throw costException;
                }

                if (exception.status() != TOO_MANY_REQUESTS.value() || attempt == maxRetries) {
                    throw exception;
                }

                Duration wait = getRetryDelay(exception);

                log.warn("AniList rate limit exceeded. Retry {}/{}. Stage: {}. Progress: {}. Waiting: {}", attempt + 1, maxRetries, stage, progress, wait);
                sleepSafety(wait);
            }
        }
    }

    private Map<String, Mutation> getBatch(Map<String, ? extends Mutation> mutations, int offset, int size) {
        return mutations.entrySet().stream()
            .skip(offset)
            .limit(size)
            .collect(toMap(Entry::getKey, Entry::getValue, (a, _) -> a, LinkedHashMap::new));
    }

    /**
     * Пропорционально уменьшает пачку на основании полученного cost.
     * Например:
     * 150 мутаций стоят 90, разрешено 30.
     * Новая пачка = 150 * 30 / 90 = 50.
     */
    private int calculateBatchSize(int currentSize, int cost, int limit) {
        if (cost <= 0 || limit <= 0) {
            return max(1, currentSize / 2);
        }

        int calculated = (int) ((long) currentSize * limit / cost);

        if (calculated >= currentSize) {
            calculated = currentSize - 1;
        }

        return max(1, calculated);
    }

    private GraphqlCostLimitException parseCostException(FeignException exception) {
        if (exception.status() != BAD_REQUEST.value()) {
            return null;
        }

        Matcher matcher = COST_PATTERN.matcher(exception.contentUTF8());

        if (!matcher.find()) {
            return null;
        }

        return new GraphqlCostLimitException(parseInt(matcher.group(1)), parseInt(matcher.group(2)), exception);
    }

    private Duration getRetryDelay(FeignException exception) {
        long retryAfter = getHeader(exception, "Retry-After")
            .map(this::parseLongSafety)
            .orElse(0L);
        long resetTimestamp = getHeader(exception, "X-RateLimit-Reset")
            .map(this::parseLongSafety)
            .orElse(0L);
        long resetDelay = max(0, resetTimestamp - now().getEpochSecond());
        long waitSeconds = max(retryAfter, resetDelay);

        if (waitSeconds <= 0) {
            log.warn("Retry-After or X-RateLimit-Reset header not found. Used default");
            return defaultWait;
        }

        return ofSeconds(waitSeconds);
    }

    private Optional<String> getHeader(FeignException exception, String headerName) {
        return exception.responseHeaders()
            .entrySet().stream()
            .filter(entry -> entry.getKey().equalsIgnoreCase(headerName))
            .flatMap(entry -> entry.getValue().stream())
            .findFirst();
    }

    private long parseLongSafety(String value) {
        try {
            return parseLong(value.trim());
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private void sleepSafety(Duration duration) {
        try {
            sleep(duration.toMillis());
        } catch (InterruptedException exception) {
            currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for AniList rate limit", exception);
        }
    }

    private static class GraphqlCostLimitException extends RuntimeException {
        private final int cost;
        private final int limit;

        private GraphqlCostLimitException(int cost, int limit, Throwable cause) {
            super("AniList GraphQL cost exceeded: %d > %d".formatted(cost, limit), cause);
            this.cost = cost;
            this.limit = limit;
        }
    }
}
