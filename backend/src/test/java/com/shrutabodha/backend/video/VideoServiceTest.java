package com.shrutabodha.backend.video;

import com.shrutabodha.backend.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;


public class VideoServiceTest {
    VideoRepository videoRepository;
    StorageService storageService;
    VideoService videoService;

    @BeforeEach
    void setup(){
        videoRepository = mock(VideoRepository.class);
        storageService = mock(StorageService.class);
        videoService = new VideoService(videoRepository,storageService);
    }

    @Test
    void storesFileAndSavesVideo(){
        // Arrange
        InputStream content= new ByteArrayInputStream("fake video".getBytes());
        when(storageService.store(content,"mp4")).thenReturn("videos/abc.mp4");
        when(videoRepository.save(any(Video.class))).thenAnswer(returnsFirstArg());

        //Act
        Video result = videoService.upload(content,"Talk.Mp4","video/mp4",10L);

        //Assert
        assertThat(result.getStorageKey()).isEqualTo("videos/abc.mp4");
        assertThat(result.getStatus()).isEqualTo(VideoStatus.UPLOADED);
        verify(storageService,times(1)).store(content,"mp4");
        verify(storageService,times(0)).delete("videos/abc.mp4");
    }

    @Test
    void deletesFileWhenSaveFails(){
        //Arrange
        InputStream content =new ByteArrayInputStream("fake video".getBytes());
        when(storageService.store(content,"mp4")).thenReturn("videos/abc.mp4");
        when(videoRepository.save(any(Video.class))).thenThrow(new RuntimeException("db down"));
        RuntimeException thrown=null;

        //Act
        try {
            videoService.upload(content, "Talk.mp4", "video/mp4", 10L);
        }
        catch(RuntimeException e){
            thrown=e;
        }

        //Assert
        assertThat(thrown).isNotNull();
        verify(storageService,times(1)).delete("videos/abc.mp4");

    }

    @Test
    void rejectsEmptyFile(){
        //Arrange
        InputStream content = new ByteArrayInputStream(new byte[0]);
        InvalidVideoException thrown = null;

        //Act
        try{
            videoService.upload(content, "talk.mp4","video/mp4",0L);
        }catch(InvalidVideoException e){
            thrown =e;
        }

        //Assert
        assertThat(thrown).isNotNull();
        verifyNoInteractions(storageService, videoRepository);

    }

    @Test
    void rejectUnsupportedFile(){
        //Arrange
        InputStream content =new ByteArrayInputStream("fake pdf".getBytes());
        UnsupportedVideoTypeException thrown =null;

        //Act
        try{
            videoService.upload(content,"abc.pdf","application/pdf",2L);
        }catch(UnsupportedVideoTypeException e){
            thrown = e;
        }

        //Assert
        assertThat(thrown).isNotNull();
        verifyNoInteractions(storageService, videoRepository);
    }

    @Test
    void getVideoThrowsWhenNotFound(){
        //Arrange
        UUID id= UUID.randomUUID();
        when(videoRepository.findById(id)).thenReturn(Optional.empty());
        VideoNotFoundException thrown =null;


        //Act
        try {
            videoService.getVideo(id);
        }catch(VideoNotFoundException e){
            thrown = e;
        }

        //Assert
        assertThat(thrown).isNotNull();
    }


}
