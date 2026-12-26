package com.shrutabodha.backend.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties(prefix = "storage")
//record: as short way to write a class that only holds data. java generates the constructor
record StorageProperties(Path root) {

}

