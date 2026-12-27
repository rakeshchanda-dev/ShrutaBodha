package com.shrutabodha.backend.video;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="videos")
@Getter
@NoArgsConstructor(access=AccessLevel.PROTECTED)
public class Video{

    @Id
    @UuidGenerator(style=UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable=false, length=512)
    private String originalFilename;

    @Column(nullable=false, length=150)
    private String contentType;

    @Column(nullable=false)
    private long fileSizeBytes;

    @Column(nullable=false,length=1024)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable=false, length=30)
    private VideoStatus status;

    private String errorMessage;

    @CreationTimestamp
    @Column(nullable=false, updatable=false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable=false)
    private Instant updatedAt;

    // Pattern: Static factory method - a new video always starts as UPLOADED
    public static Video uploaded(String originalFilename, String contentType,
                                 long fileSizeBytes, String storageKey){
        Video video=new Video();
        video.originalFilename =originalFilename;
        video.contentType=contentType;
        video.fileSizeBytes=fileSizeBytes;
        video.storageKey =storageKey;
        video.status=VideoStatus.UPLOADED;
        return video;
    }


}
