package com.s3drive.controller;

import com.s3drive.dto.FolderResponse;
import com.s3drive.entity.Folder;
import com.s3drive.service.FolderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/folders")
@RequiredArgsConstructor
@Slf4j
public class FolderController {

    private final FolderService folderService;

    @PostMapping
    public ResponseEntity<FolderResponse> createFolder(@RequestBody CreateFolderRequest request) {
        log.info("Folder creation request received - Name: '{}'", request.getName());

        try {
            Folder folder = folderService.createFolder(request.getName());
            FolderResponse response = convertToFolderResponse(folder);

            log.info("Folder created successfully - ID: {}, Name: '{}'", folder.getId(), folder.getName());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error creating folder - Name: '{}'", request.getName(), e);
            throw e;
        }
    }

    @GetMapping
    public ResponseEntity<List<FolderResponse>> getFolders(
            @RequestParam(required = false) String search) {

        log.debug("Folder list request received - Search: '{}'", search);

        try {
            List<Folder> folders;
            if (search != null && !search.isEmpty()) {
                folders = folderService.searchUserFolders(search);
                log.debug("Found {} folders matching search: '{}'", folders.size(), search);
            } else {
                folders = folderService.getUserFolders();
                log.debug("Found {} total folders", folders.size());
            }

            List<FolderResponse> response = folders.stream()
                    .map(this::convertToFolderResponse)
                    .collect(Collectors.toList());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error retrieving folder list - Search: '{}'", search, e);
            throw e;
        }
    }

    private FolderResponse convertToFolderResponse(Folder folder) {
        FolderResponse response = new FolderResponse();
        response.setId(folder.getId());
        response.setName(folder.getName());
        response.setCreatedAt(folder.getCreatedAt());
        return response;
    }

    public static class CreateFolderRequest {
        private String name;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }
}
