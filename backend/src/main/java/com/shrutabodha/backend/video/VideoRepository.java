package com.shrutabodha.backend.video;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
interface VideoRepository extends JpaRepository<Video, UUID>{
}
