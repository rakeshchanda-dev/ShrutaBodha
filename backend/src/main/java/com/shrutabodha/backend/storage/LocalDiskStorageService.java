package com.shrutabodha.backend.storage;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

// Pattern: Strategy (one implementation) - stores files on the local disk
@Service
class LocalDiskStorageService implements StorageService{
    private final Path root;

    LocalDiskStorageService(StorageProperties properties){
        this.root = properties.root().toAbsolutePath().normalize();
    }

    @Override
    public String store(InputStream content, String extension) {
        if(extension == null || !extension.matches("[a-z0-9]{1,10}")){
            throw new StorageException("Invalid extension:"+ extension);
        }
        String key ="videos/" + UUID.randomUUID()+"."+extension;
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent()); // make videos folder if missing.
            Files.copy(content, target);
            return key;
        } catch(IOException e){
            throw new StorageException("Could not store"+ key, e);
        }
    }

    @Override
    public InputStream load(String storageKey){
        try{
            return Files.newInputStream(resolve(storageKey));
        } catch(IOException e){
            throw new StorageException("Could not load " + storageKey, e);
        }
    }

    @Override
    public void delete(String storageKey){
        try{
            Files.deleteIfExists(resolve(storageKey));
        }
        catch(IOException e){
            throw new StorageException("Could not delete " + storageKey, e);
        }
    }



    private Path resolve(String key){
        Path path =root.resolve(key).normalize();
        if(!path.startsWith(root)){
            throw new StorageException("Invalid storage key:"+ key);
        }
        return path;
    }
}
