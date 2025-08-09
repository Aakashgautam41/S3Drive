package com.s3drive.service;

import com.s3drive.entity.Folder;
import com.s3drive.entity.User;
import com.s3drive.repository.FolderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class FolderService {

    private final FolderRepository folderRepository;
    private final UserService userService;

    public Folder createFolder(String name) {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.info("Creating folder: '{}' for user: {}", name, userEmail);

        try {
            Folder folder = new Folder();
            folder.setName(name);
            folder.setUser(user);

            Folder savedFolder = folderRepository.save(folder);
            log.info("Folder created successfully - ID: {}, Name: {}, User: {}",
                    savedFolder.getId(), savedFolder.getName(), userEmail);

            return savedFolder;
        } catch (Exception e) {
            log.error("Error creating folder: '{}' for user: {}", name, userEmail, e);
            throw e;
        }
    }

    public List<Folder> getUserFolders() {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.debug("Getting folders for user: {}", userEmail);

        try {
            List<Folder> folders = folderRepository.findByUserId(user.getId());
            log.debug("Found {} folders for user: {}", folders.size(), userEmail);
            return folders;
        } catch (Exception e) {
            log.error("Error getting folders for user: {}", userEmail, e);
            throw e;
        }
    }

    public List<Folder> searchUserFolders(String searchTerm) {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.debug("Searching folders for user: {} with term: '{}'", userEmail, searchTerm);

        try {
            List<Folder> folders = folderRepository.findByUserIdAndNameContainingIgnoreCase(user.getId(), searchTerm);
            log.debug("Found {} folders matching '{}' for user: {}", folders.size(), searchTerm, userEmail);
            return folders;
        } catch (Exception e) {
            log.error("Error searching folders for user: {} with term: '{}'", userEmail, searchTerm, e);
            throw e;
        }
    }
}
