package ru.demetrious.deus.bot.app.impl.game.crossward.utils;

import com.google.common.cache.LoadingCache;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Synchronized;
import lombok.experimental.UtilityClass;
import org.jspecify.annotations.NonNull;

import static com.google.common.cache.CacheBuilder.newBuilder;
import static com.google.common.cache.CacheLoader.from;
import static com.google.common.collect.FluentIterable.from;
import static com.google.common.hash.Hashing.murmur3_128;
import static java.awt.Color.decode;
import static java.lang.Long.parseUnsignedLong;
import static java.lang.Math.abs;
import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.lang.Math.pow;
import static java.lang.Math.round;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Arrays.stream;
import static java.util.Objects.nonNull;
import static java.util.concurrent.TimeUnit.HOURS;
import static java.util.stream.Collectors.toList;
import static java.util.stream.IntStream.range;
import static org.apache.commons.codec.binary.Hex.encodeHexString;

@UtilityClass
public final class PlayerColorRegistry {
    private static final Color BG = decode("#ffffa8");
    private static final double MIN_CONTRAST = 3.0;
    private static final double[] DIST_THRESHOLDS = {90.0, 70.0, 55.0, 40.0, 25.0, 0.0};
    private static final LoadingCache<String, GameColors> CACHE = newBuilder()
        .expireAfterAccess(6, HOURS)
        .build(from(GameColors::new));

    public static Color generateUniqueColor(String playerId, String gameId) {
        return CACHE.getUnchecked(gameId).getOrCreate(playerId, gameId);
    }

    /**
     * Явная очистка (опционально, кэш сам истечёт)
     */
    public static void invalidateGameColorRegistry(String gameId) {
        CACHE.invalidate(gameId);
    }

    // =========================================================================================================================================================
    // = Implementation
    // =========================================================================================================================================================

    private static final class GameColors {
        private final Map<String, Color> byPlayer = new HashMap<>();
        private final List<Color> used = new ArrayList<>();

        @Synchronized
        private Color getOrCreate(String playerId, String gameId) {
            Color cached = byPlayer.get(playerId);

            if (nonNull(cached)) {
                return cached;
            }

            @SuppressWarnings("UnstableApiUsage")
            var hashHex = encodeHexString(murmur3_128().newHasher()
                .putString(playerId, UTF_8)
                .putString(gameId, UTF_8)
                .hash()
                .asBytes());
            var base = parseUnsignedLong(hashHex.substring(0, 16), 16);
            var candidate = from(range(0, 2048).boxed().collect(toList()))
                .transform(i -> generateCandidate(base, i))
                .filter(this::isAcceptable)
                .firstMatch(_ -> true);

            if (!candidate.isPresent()) {
                throw new IllegalStateException("Не удалось подобрать уникальный цвет: gameId=%s, playerId=%s".formatted(gameId, playerId));
            }

            Color color = candidate.get();

            byPlayer.put(playerId, color);
            used.add(color);
            return color;

        }

        private @NonNull Color generateCandidate(long base, Integer attempt) {
            long h = base + attempt * 0x9E3779B97F4A7C15L;
            float hue = ((h >>> 40) & 0xFF) * 360f / 256f;
            float sat = 0.55f + ((h >>> 20) & 0xFF) / 255f * 0.40f;
            float lit = 0.25f + (h & 0xFF) / 255f * 0.30f;
            return hsl(hue, sat, lit);
        }

        private boolean isAcceptable(Color c) {
            if (c.getRed() == 0 && c.getGreen() == 0 && c.getBlue() == 0) {
                return false;
            }

            if (contrastRatio(c) < MIN_CONTRAST) {
                return false;
            }

            return stream(DIST_THRESHOLDS).noneMatch(threshold -> tooClose(c, threshold * threshold));
        }

        private boolean tooClose(Color c, double thresholdSq) {
            if (thresholdSq <= 0) {
                return false;
            }

            return used.stream().anyMatch(u -> distanceSq(c, u) < thresholdSq);
        }
    }

    private static double distanceSq(Color a, Color b) {
        int rmean = (a.getRed() + b.getRed()) / 2;
        int dr = a.getRed() - b.getRed();
        int dg = a.getGreen() - b.getGreen();
        int db = a.getBlue() - b.getBlue();
        return (((512 + rmean) * dr * dr) >> 8)
            + 4 * dg * dg
            + (((767 - rmean) * db * db) >> 8);
    }

    private static double contrastRatio(Color a) {
        double l1 = luminance(a);
        double l2 = luminance(BG);
        double hi = max(l1, l2);
        double lo = min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static double luminance(Color c) {
        return 0.2126 * channel(c.getRed())
            + 0.7152 * channel(c.getGreen())
            + 0.0722 * channel(c.getBlue());
    }

    private static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : pow((s + 0.055) / 1.055, 2.4);
    }

    private static Color hsl(float h, float s, float l) {
        h = ((h % 360f) + 360f) % 360f;
        float c = (1 - abs(2 * l - 1)) * s;
        float hp = h / 60f;
        float x = c * (1 - abs(hp % 2 - 1));

        float r1 = 0, g1 = 0, b1 = 0;
        if (hp < 1) {
            r1 = c;
            g1 = x;
        } else if (hp < 2) {
            r1 = x;
            g1 = c;
        } else if (hp < 3) {
            g1 = c;
            b1 = x;
        } else if (hp < 4) {
            g1 = x;
            b1 = c;
        } else if (hp < 5) {
            r1 = x;
            b1 = c;
        } else {
            r1 = c;
            b1 = x;
        }

        float m = l - c / 2f;
        return new Color(clamp((r1 + m) * 255f),
            clamp((g1 + m) * 255f),
            clamp((b1 + m) * 255f));
    }

    private static int clamp(float v) {
        int i = round(v);
        return i < 0 ? 0 : min(i, 255);
    }
}
