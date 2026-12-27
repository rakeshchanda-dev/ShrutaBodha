package com.shrutabodha.backend.video;

public class InvalidVideoException extends RuntimeException{
    public InvalidVideoException(String message){
        super(message);
    }
}
