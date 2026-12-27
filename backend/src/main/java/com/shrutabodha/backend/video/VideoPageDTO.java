package com.shrutabodha.backend.video;

import org.springframework.data.domain.Page;

import java.util.ArrayList;
import java.util.List;

public record VideoPageDTO(List<VideoResponseDTO> videos, int page, int size,
                           long totalVideos, int totalPages) {

    static VideoPageDTO from(Page<Video> found){
        List<VideoResponseDTO> videos = new ArrayList<>();

        for(Video video: found.getContent()){
            videos.add(VideoResponseDTO.from(video));
        }

        return new VideoPageDTO(videos, found.getNumber(),found.getSize(),
                found.getTotalElements(),found.getTotalPages());
    }

}
