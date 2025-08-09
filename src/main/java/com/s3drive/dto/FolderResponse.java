package com.s3drive.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FolderResponse {
    private String id;
    private String name;
    private LocalDateTime createdAt;
}
