package com.s3drive.dto;

import lombok.Data;

@Data
public class FileUploadRequest {
    private String folderId; // Optional, can be null for root folder
}
