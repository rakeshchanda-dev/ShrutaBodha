package com.shrutabodha.backend.storage;

import java.io.InputStream;

// Pattern: Strategy - callers use this interface, so disk can be swapped for S3
public interface StorageService {

    String store(InputStream content,String extension);

    InputStream load(String storageKey);

    void delete(String storageKey);
}
