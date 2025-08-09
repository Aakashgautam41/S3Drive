package com.s3drive.controller;

import com.s3drive.dto.FileResponse;
import com.s3drive.entity.File;
import com.s3drive.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@Slf4j
public class FileController {

    private final FileService fileService;

    @PostMapping("/upload")
    public ResponseEntity<FileResponse> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "folderId", required = false) String folderId) throws IOException {

        log.info("File upload request received - Filename: {}, Size: {}, Type: {}, FolderId: {}",
                file.getOriginalFilename(), file.getSize(), file.getContentType(), folderId);

        try {
            File uploadedFile = fileService.uploadFile(file, folderId);
            FileResponse response = convertToFileResponse(uploadedFile);

            log.info("File upload completed successfully - ID: {}, Filename: {}",
                    uploadedFile.getId(), uploadedFile.getFilename());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("File upload failed - Filename: {}", file.getOriginalFilename(), e);
            throw e;
        }
    }

    @GetMapping
    public ResponseEntity<Page<FileResponse>> getFiles(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String search) {

        log.debug("File list request received - Page: {}, Size: {}, Type: {}, Search: {}",
                page, size, type, search);

        try {
            Pageable pageable = PageRequest.of(page, size);
            Page<File> files = fileService.getUserFiles(pageable, type, search);
            Page<FileResponse> response = files.map(this::convertToFileResponse);

            log.debug("File list retrieved successfully - Total: {}, Page: {}, Size: {}",
                    files.getTotalElements(), page, size);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error retrieving file list - Page: {}, Size: {}", page, size, e);
            throw e;
        }
    }

    @GetMapping("/{fileId}/download")
    public ResponseEntity<String> getDownloadUrl(@PathVariable String fileId) {
        log.info("Download URL request received for file: {}", fileId);

        try {
            String downloadUrl = fileService.generateDownloadUrl(fileId);
            log.info("Download URL generated successfully for file: {}", fileId);
            return ResponseEntity.ok(downloadUrl);
        } catch (Exception e) {
            log.error("Error generating download URL for file: {}", fileId, e);
            throw e;
        }
    }

    @DeleteMapping("/{fileId}")
    public ResponseEntity<Void> deleteFile(@PathVariable String fileId) {
        log.info("File delete request received for file: {}", fileId);

        try {
            fileService.softDeleteFile(fileId);
            log.info("File soft deleted successfully: {}", fileId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error soft deleting file: {}", fileId, e);
            throw e;
        }
    }

    @GetMapping("/trash")
    public ResponseEntity<List<FileResponse>> getTrash() {
        log.debug("Trash list request received");

        try {
            List<File> trashFiles = fileService.getUserTrash();
            List<FileResponse> response = trashFiles.stream()
                    .map(this::convertToFileResponse)
                    .collect(Collectors.toList());

            log.debug("Trash list retrieved successfully - Count: {}", trashFiles.size());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error retrieving trash list", e);
            throw e;
        }
    }

    @PostMapping("/{fileId}/restore")
    public ResponseEntity<Void> restoreFile(@PathVariable String fileId) {
        log.info("File restore request received for file: {}", fileId);

        try {
            fileService.restoreFile(fileId);
            log.info("File restored successfully: {}", fileId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error restoring file: {}", fileId, e);
            throw e;
        }
    }

    @DeleteMapping("/{fileId}/permanent")
    public ResponseEntity<Void> permanentlyDeleteFile(@PathVariable String fileId) {
        log.info("Permanent delete request received for file: {}", fileId);

        try {
            fileService.permanentlyDeleteFile(fileId);
            log.info("File permanently deleted successfully: {}", fileId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error permanently deleting file: {}", fileId, e);
            throw e;
        }
    }

    private FileResponse convertToFileResponse(File file) {
        FileResponse response = new FileResponse();
        response.setId(file.getId());
        response.setFilename(file.getFilename());
        response.setS3Key(file.getS3Key());
        response.setS3Url(file.getS3Url());
        response.setType(file.getType());
        response.setSize(file.getSize());
        response.setUploadedAt(file.getUploadedAt());
        response.setDeleted(file.getDeleted());
        response.setDeletedAt(file.getDeletedAt());

        if (file.getFolder() != null) {
            response.setFolderId(file.getFolder().getId());
            response.setFolderName(file.getFolder().getName());
        }

        return response;
    }
}
