package dev.claudelib.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

/** Names in {@code skull_owner} may be typed by players: they must not flood Mojang or the memory. */
class ProfileCacheTest {

    private final List<String> lookups = new ArrayList<>();
    private final AtomicLong clock = new AtomicLong();
    private ProfileCache cache;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        cache = new ProfileCache(MockBukkit.createMockPlugin("TestOwner"), Runnable::run, profile -> {
            lookups.add(profile.getName());
            return !profile.getName().startsWith("bad");
        }, clock::get);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void lookupsAreRateLimitedAndResume() {
        for (int i = 0; i < 1000; i++) {
            cache.resolve("name" + i);
        }
        assertEquals(ProfileCache.BURST, lookups.size());

        cache.resolve("name999");
        assertEquals(ProfileCache.BURST, lookups.size());
        clock.addAndGet(ProfileCache.MILLIS_PER_LOOKUP);
        cache.resolve("name999"); // refused before, but not forgotten for good
        assertEquals("name999", lookups.getLast());
        assertEquals(ProfileCache.BURST + 1, lookups.size());
    }

    @Test
    void resultsAreCachedAndFailuresRetriedLater() {
        cache.resolve("Good");
        cache.resolve("good");
        cache.resolve("bad");
        cache.resolve("bad");
        assertEquals(List.of("Good", "bad"), lookups);
        clock.addAndGet(ProfileCache.RETRY_MILLIS);
        cache.resolve("good");
        cache.resolve("bad");
        assertEquals(List.of("Good", "bad", "bad"), lookups);
    }
}
