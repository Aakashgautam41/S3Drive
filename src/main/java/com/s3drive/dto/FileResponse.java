package com.s3drive.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FileResponse {
    private String id;
    private String filename;
    private String s3Key;
    private String s3Url;
    private String type;
    private Long size;
    private String folderId;
    private String folderName;
    private LocalDateTime uploadedAt;
    private Boolean deleted;
    private LocalDateTime deletedAt;
}
