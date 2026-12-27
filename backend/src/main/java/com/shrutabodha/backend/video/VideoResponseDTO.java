package com.shrutabodha.backend.video;

import java.util.UUID;

// Pattern:DTO - send only what the user needs, hides the entity
record VideoResponseDTO(UUID id, String originalFilename, VideoStatus status) {
    // Pattern: static factory method - builds the response from a Video
    static VideoResponseDTO from(Video video){
        return new VideoResponseDTO(video.getId(), video.getOriginalFilename(), video.getStatus());
    }
}
