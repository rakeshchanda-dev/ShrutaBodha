package com.shrutabodha.backend.storage;

public class StorageException extends RuntimeException{

    public StorageException(String message){
        super(message);// hands the text to RunTimeException which stores it and prints it in the log.
    }
    public StorageException(String message, Throwable cause){
        super(message,cause);
    }
}
