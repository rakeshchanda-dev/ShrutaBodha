package com.shrutabodha.backend.common;


import com.shrutabodha.backend.storage.StorageException;
import com.shrutabodha.backend.video.InvalidVideoException;
import com.shrutabodha.backend.video.UnsupportedVideoTypeException;
import com.shrutabodha.backend.video.VideoNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Turns exceptions into HTTP replies, so status codes live in one place
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    @ExceptionHandler(InvalidVideoException.class)
    ProblemDetail handleInvalidVideo(InvalidVideoException e){
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,e.getMessage());
    }

    @ExceptionHandler(UnsupportedVideoTypeException.class)
    ProblemDetail handleUnsupportedVideoType(UnsupportedVideoTypeException e){
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNSUPPORTED_MEDIA_TYPE,e.getMessage());
    }

    @ExceptionHandler(StorageException.class)
    ProblemDetail handleStorage(StorageException e){
        log.error("Storage failed", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Could not process the file. Please try again later");
    }

    @ExceptionHandler(VideoNotFoundException.class)
    ProblemDetail handleVideoNotFound(VideoNotFoundException e){
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,e.getMessage());
    }

}
