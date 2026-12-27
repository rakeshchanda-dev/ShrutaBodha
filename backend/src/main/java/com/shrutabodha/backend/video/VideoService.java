package com.shrutabodha.backend.video;

import com.shrutabodha.backend.storage.StorageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class VideoService {

    private final VideoRepository videoRepository;
    private final StorageService storageService;

    // Pattern: Dependency Injection - Spring passes these in, tests pass mocks
    VideoService(VideoRepository videoRepository,StorageService storageService){
        this.videoRepository=videoRepository;
        this.storageService=storageService;
    }

    Video upload(InputStream content,String originalFileName,String contentType,long fileSizeBytes){
        if(fileSizeBytes==0){
            throw new InvalidVideoException("The file is empty");
        }
        if(contentType==null || !contentType.startsWith("video/")){
            throw new UnsupportedVideoTypeException("Only video files are allowed");
        }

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

    Video getVideo(UUID id){
        Optional<Video> found=videoRepository.findById(id);
        if(found.isEmpty()){
            throw new VideoNotFoundException("Video not found with id:"+id);
        }
        return found.get();
    }

    List<Video> getAllVideos(){
        return videoRepository.findAll();
    }

    Page<Video> getAllVideos(int page, int size){
        Pageable pageable = PageRequest.of(page,size, Sort.by("id").descending());
        return videoRepository.findAll(pageable);
    }

}
