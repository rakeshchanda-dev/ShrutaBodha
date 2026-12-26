package com.shrutabodha.backend.video;

import com.shrutabodha.backend.storage.StorageService;
import org.springframework.stereotype.Service;

import java.io.InputStream;


@Service
class VideoService {

    private final VideoRepository videoRepository;
    private final StorageService storageService;

    VideoService(VideoRepository videoRepository,StorageService storageService){
        this.videoRepository=videoRepository;
        this.storageService=storageService;
    }

    Video upload(InputStream content,String originalFileName,String contentType,long fileSizeBytes){
        String extension=extensionOf(originalFileName);
        String storageKey=storageService.store(content, extension);

        Video video = Video.uploaded(originalFileName,contentType,fileSizeBytes,storageKey);
        try {
            return videoRepository.save(video);
        } catch(RuntimeException e){
            storageService.delete(storageKey);
            throw e;
        }
    }
    private String extensionOf(String filename){
        int dot=filename.lastIndexOf('.');
        return filename.substring(dot+1).toLowerCase();
    }

}
