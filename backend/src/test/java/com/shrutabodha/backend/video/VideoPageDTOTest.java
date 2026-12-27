package com.shrutabodha.backend.video;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;


public class VideoPageDTOTest {

    @Test
    void buildsPageWithTotals() {
        //Arrange
        Video first = Video.uploaded("a.mp4", "video/mp4", 10L, "videos/a.mp4");
        Video second = Video.uploaded("b.mp4", "video/mp4", 10L, "videos/b.mp4");
        Page<Video> found = new PageImpl<>(List.of(first, second), PageRequest.of(0, 2), 3);

        //Act
        VideoPageDTO result = VideoPageDTO.from(found);

        //Assert
        assertThat(result.videos()).hasSize(2);
        assertThat(result.totalVideos()).isEqualTo(3);
        assertThat(result.totalPages()).isEqualTo(2);
    }


    
}
