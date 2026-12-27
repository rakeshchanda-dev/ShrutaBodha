package com.shrutabodha.backend.video;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@WebMvcTest(VideoController.class)
public class VideoControllerTest {

    @Autowired
     MockMvcTester mvc;

    @MockitoBean
    VideoService videoService;

    @Test
    void uploadReturnsAcceptedAndVideoDetails(){
        //Arrange
        MockMultipartFile file = new MockMultipartFile(
                "file","talk.mp4","video/mp4","fake video".getBytes());
        Video video = Video.uploaded("talk.mp4","video/mp4",10L,"videos/abc.mp4");
        when(videoService.upload(any(InputStream.class),eq("talk.mp4"),eq("video/mp4"),eq(10L))).thenReturn(video);

        //Act
        MvcTestResult result = mvc.post().uri("/api/videos").multipart().file(file).exchange();

        //Assert
        assertThat(result).hasStatus(HttpStatus.ACCEPTED);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("UPLOADED");

    }

    @Test
    void uploadWithoutFileReturnsBadRequest(){
        //Act
        MvcTestResult result= mvc.post().uri("/api/videos").multipart().exchange();

        //Assert
        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getVideoReturnsNotFoundForUnknownId(){
        //Arrange
        UUID id = UUID.randomUUID();
        when(videoService.getVideo(id)).thenThrow(new VideoNotFoundException("Video not found"));

        //Act
        MvcTestResult result = mvc.get().uri("/api/videos/"+id).exchange();

        //Assert
        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    }

}
