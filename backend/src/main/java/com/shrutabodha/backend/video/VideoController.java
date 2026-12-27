package com.shrutabodha.backend.video;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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

    @GetMapping("/{id}")
    VideoResponseDTO getVideo(@PathVariable UUID id){
        Video video = videoService.getVideo(id);
        return VideoResponseDTO.from(video);
    }

    @GetMapping
    VideoPageDTO getAllVideos(@RequestParam(defaultValue="0") @Min(0) int page,
                              @RequestParam(defaultValue="20") @Min(1) @Max(100) int size){
        return VideoPageDTO.from(videoService.getAllVideos(page,size));
    }

    @GetMapping("/all")
    List<VideoResponseDTO> getEveryVideo() {
        List<VideoResponseDTO> response = new ArrayList<>();
        for (Video video : videoService.getAllVideos()) {
            response.add(VideoResponseDTO.from(video));
        }
        return response;
    }
}
