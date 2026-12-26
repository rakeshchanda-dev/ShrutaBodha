package com.shrutabodha.backend.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

public class LocalDiskStorageServiceTest {

    @TempDir
    Path tempDir;

    StorageService storageService;

    @BeforeEach
    void setUp(){
        storageService = new LocalDiskStorageService(new StorageProperties(tempDir));
    }

    @Test
    void storesContentAndLoadsItsBack() throws IOException {
        //Arrange
        byte[] content = "fake video".getBytes();

        //Act
        String key = storageService.store(new ByteArrayInputStream(content),"mp4");

        //Assert
        assertThat(key).startsWith("videos/").endsWith(".mp4");
        try(InputStream loaded = storageService.load(key)){
            assertThat(loaded.readAllBytes()).isEqualTo(content);
        }
    }

    @Test
    void rejectsKeyOutsideRoot(){
        //Arrange
        String badKey = "../secret.txt";
        StorageException thrown =null;

        //Act
        try{
            storageService.load(badKey);
        }catch(StorageException e){
            thrown = e;
        }

        //Assert
        assertThat(thrown).isNotNull();
        assertThat(thrown.getMessage()).contains("Invalid storage key");

    }

    @Test
    void deleteRemovesTheFile(){
        //Arrange
        //1. store a small file and keep its key
        byte[] content = "fake video".getBytes();
        String key = storageService.store(new ByteArrayInputStream(content),"mp4");

        StorageException thrown = null;

        //Act
        //3. delete the key
        storageService.delete(key);
        //4. try to load the key, and save the exception in thrown
        try {
            storageService.load(key);
        }catch(StorageException e){
            thrown = e;
        }

        //Assert
        //5. thrown is not null
        assertThat(thrown).isNotNull();
        //6 its message contains
        assertThat(thrown.getMessage()).contains("Could not load");



    }

}
