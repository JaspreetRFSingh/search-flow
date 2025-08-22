package com.searchflow.common.storage;

import java.util.List;
import java.util.Optional;

public interface StorageProviderRegistry {

    void register(StorageProvider provider);

    StorageProvider getProvider(StorageType type);

    StorageProvider getProvider(String name);

    Optional<StorageProvider> findProvider(StorageType type);

    List<StorageProvider> getAllProviders();

    List<StorageType> getSupportedTypes();

    boolean isRegistered(StorageType type);

    boolean isRegistered(String name);
}
