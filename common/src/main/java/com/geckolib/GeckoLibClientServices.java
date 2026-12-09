package com.geckolib;

import com.geckolib.service.GeckoLibClient;
import com.geckolib.service.GeckoLibEvents;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.ServiceLoader;
import java.util.function.Supplier;

/// Service holder class for access to the various SPI platforms that GeckoLib uses for client-specific functionality
public class GeckoLibClientServices {
    public static final GeckoLibEvents EVENTS = load(GeckoLibEvents.class);
    public static final GeckoLibClient CLIENT_PLATFORM = load(GeckoLibClient.class);

    public static void init() {}

    private static <T> T load(Class<T> clazz) {
        return load(clazz, null);
    }

    private static <T> T load(Class<T> clazz, @Nullable Supplier<T> defaultInstance) {
        final T loadedService = ServiceLoader.load(clazz)
                .findFirst()
                .or(defaultInstance == null ? Optional::empty : () -> Optional.of(defaultInstance.get()))
                .orElseThrow(() -> new NullPointerException("Failed to load service for " + clazz.getName()));

        GeckoLibConstants.LOGGER.debug("Loaded {} for service {}", loadedService, clazz);

        return loadedService;
    }
}
