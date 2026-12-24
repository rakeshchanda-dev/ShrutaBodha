package com.shrutabodha.backend.video;

import com.shrutabodha.backend.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class VideoRepositoryTest {

    @Autowired
    VideoRepository videoRepository;

    @Autowired
    EntityManager entityManager;

    @Test
    void savesVideoAndLoadsItBackFromTheDatabase(){
        // Arrange
        Video video = Video.uploaded("talk.mp4","video/mp4",1_000L,"videos/talk.mp4");

        //Act
        Video saved = videoRepository.saveAndFlush(video);  //INSERT runs now => saveAndFlush forces the insert ( a wrong non null would fail right here)
        entityManager.clear();      //forget cached objects=> if we dont do this same object will be returned from the persistence context.
        Video loaded = videoRepository.findById(saved.getId()).orElseThrow();//select the video

        //Assert
        assertThat(loaded).isNotSameAs(saved); //proves it came from postgres
        assertThat(loaded.getId().version()).isEqualTo(7);// checks whether uuid u7 is used
        assertThat(loaded.getOriginalFilename()).isEqualTo("talk.mp4");
        assertThat(loaded.getFileSizeBytes()).isEqualTo(1_000L);
        assertThat(loaded.getStatus()).isEqualTo(VideoStatus.UPLOADED);
        assertThat(loaded.getErrorMessage()).isNull();
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getUpdatedAt()).isNotNull();

    }

    @Test
    void storeStatusAsTextNotNumber(){
        Video saved =videoRepository.saveAndFlush(
                Video.uploaded("talk.mp4","video/mp4",1_000L,"videos/talk.mp4"));
        Object raw=entityManager
                .createNativeQuery("SELECT status FROM videos where id=:id")
                .setParameter("id",saved.getId())
                .getSingleResult();

        assertThat(raw).isEqualTo("UPLOADED");
    }

}
