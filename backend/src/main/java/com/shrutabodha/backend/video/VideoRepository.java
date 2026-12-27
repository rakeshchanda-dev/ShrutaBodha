package com.shrutabodha.backend.video;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
// Pattern: Repository - hides database access; Spring creates the code using a Proxy
interface VideoRepository extends JpaRepository<Video, UUID>{
}
