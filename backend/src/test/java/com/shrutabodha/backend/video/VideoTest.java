package com.shrutabodha.backend.video;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class VideoTest {

    @Test
    void newUploadVideoHasUploadedStatusAndGivenDetails(){
        Video video=Video.uploaded("talk.mp4","video/mp4",1_000L,"videos/talk.mp4");

        assertThat(video.getStatus()).isEqualTo(VideoStatus.UPLOADED);
        assertThat(video.getOriginalFilename()).isEqualTo("talk.mp4");
        assertThat(video.getContentType()).isEqualTo("video/mp4");
        assertThat(video.getFileSizeBytes()).isEqualTo(1_000L);
        assertThat(video.getStorageKey()).isEqualTo("videos/talk.mp4");
        assertThat(video.getErrorMessage()).isNull();
        assertThat(video.getId()).isNull(); //assigned only on persist.
    }
}
