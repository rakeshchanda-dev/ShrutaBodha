package com.shrutabodha.backend.video;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

@RestController// @Controller and @ResponseBody
@RequestMapping("/api/videos")
class VideoController {

    private final VideoService videoService;

    // Pattern: Dependency Injection - Spring passes in the service
    VideoController(VideoService videoService){
        this.videoService=videoService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    VideoResponseDTO upload(@RequestParam("file") MultipartFile file) throws IOException{
        try(InputStream content = file.getInputStream()){
            Video video= videoService.upload(
                    content,
                    file.getOriginalFilename(),
                    file.getContentType(),
                    file.getSize()
                    );
            return VideoResponseDTO.from(video);
        }
    }
}
