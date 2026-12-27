package com.shrutabodha.backend.video;

public class UnsupportedVideoTypeException extends RuntimeException{
    public UnsupportedVideoTypeException(String message){
        super(message);
    }
}
