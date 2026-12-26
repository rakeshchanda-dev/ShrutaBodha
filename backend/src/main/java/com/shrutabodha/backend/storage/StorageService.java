package com.shrutabodha.backend.storage;

import java.io.InputStream;

public interface StorageService {

    String store(InputStream content,String extension);

    InputStream load(String storageKey);

    void delete(String storageKey);
}
