package com.s3drive.service;

import com.s3drive.entity.File;
import com.s3drive.entity.Folder;
import com.s3drive.entity.User;
import com.s3drive.repository.FileRepository;
import com.s3drive.repository.FolderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileService {

    private final FileRepository fileRepository;
    private final FolderRepository folderRepository;
    private final UserService userService;
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    private static final List<String> ALLOWED_IMAGE_TYPES = Arrays.asList(
            "image/jpeg", "image/png", "image/webp", "image/gif");
    private static final List<String> ALLOWED_AUDIO_TYPES = Arrays.asList(
            "audio/mpeg", "audio/wav", "audio/mp3");
    private static final List<String> ALLOWED_VIDEO_TYPES = Arrays.asList(
            "video/mp4", "video/webm", "video/quicktime");
    private static final long MAX_FILE_SIZE = 1024 * 1024 * 1024; // 1GB

    public File uploadFile(MultipartFile multipartFile, String folderId) throws IOException {
        log.info("Starting file upload - Filename: {}, Size: {}, Type: {}, FolderId: {}",
                multipartFile.getOriginalFilename(), multipartFile.getSize(),
                multipartFile.getContentType(), folderId);

        try {
            // Validate file
            validateFile(multipartFile);
            log.debug("File validation passed for: {}", multipartFile.getOriginalFilename());

            // Get current user
            String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
            User user = userService.findByEmail(userEmail);
            log.debug("Uploading file for user: {} with ID: {}", userEmail, user.getId());

            // Generate S3 key
            String s3Key = generateS3Key(user.getId(), multipartFile.getOriginalFilename());
            log.debug("Generated S3 key: {}", s3Key);

            // Upload to S3
            uploadToS3(s3Key, multipartFile);
            log.info("File uploaded to S3 successfully: {}", s3Key);

            // Save to database
            File file = new File();
            file.setFilename(multipartFile.getOriginalFilename());
            file.setS3Key(s3Key);
            file.setType(multipartFile.getContentType());
            file.setSize(multipartFile.getSize());
            file.setUser(user);

            if (folderId != null && !folderId.isEmpty()) {
                Folder folder = folderRepository.findById(folderId)
                        .orElseThrow(() -> new RuntimeException("Folder not found"));
                file.setFolder(folder);
                log.debug("File assigned to folder: {}", folder.getName());
            }

            File savedFile = fileRepository.save(file);
            log.info("File saved to database successfully - ID: {}, Filename: {}",
                    savedFile.getId(), savedFile.getFilename());

            return savedFile;
        } catch (Exception e) {
            log.error("Error uploading file: {}", multipartFile.getOriginalFilename(), e);
            throw e;
        }
    }

    private void validateFile(MultipartFile file) {
        log.debug("Validating file: {} with size: {} and type: {}",
                file.getOriginalFilename(), file.getSize(), file.getContentType());

        if (file.isEmpty()) {
            log.warn("File validation failed - Empty file: {}", file.getOriginalFilename());
            throw new RuntimeException("File cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            log.warn("File validation failed - Size exceeds limit: {} bytes (max: {} bytes)",
                    file.getSize(), MAX_FILE_SIZE);
            throw new RuntimeException("File size exceeds maximum limit of 1GB");
        }

        String contentType = file.getContentType();
        if (contentType == null ||
                (!ALLOWED_IMAGE_TYPES.contains(contentType) &&
                        !ALLOWED_AUDIO_TYPES.contains(contentType) &&
                        !ALLOWED_VIDEO_TYPES.contains(contentType))) {
            log.warn("File validation failed - Unsupported content type: {}", contentType);
            throw new RuntimeException("File type not allowed. Allowed types: images, audio, video");
        }

        log.debug("File validation passed: {}", file.getOriginalFilename());
    }

    private String generateS3Key(String userId, String originalFilename) {
        LocalDateTime now = LocalDateTime.now();
        String dateFolder = now.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String uniqueId = UUID.randomUUID().toString();
        String extension = originalFilename.substring(originalFilename.lastIndexOf("."));

        String s3Key = String.format("%s/%s/%s%s", userId, dateFolder, uniqueId, extension);
        log.debug("Generated S3 key: {} for file: {}", s3Key, originalFilename);
        return s3Key;
    }

    private void uploadToS3(String s3Key, MultipartFile file) throws IOException {
        log.debug("Uploading file to S3 - Key: {}, Size: {}", s3Key, file.getSize());

        try {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket("s3drive-bucket") // This should come from configuration
                    .key(s3Key)
                    .contentType(file.getContentType())
                    .build();

            s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(
                    file.getInputStream(), file.getSize()));

            log.info("File uploaded to S3 successfully: {}", s3Key);
        } catch (Exception e) {
            log.error("Error uploading file to S3: {}", s3Key, e);
            throw e;
        }
    }

    public Page<File> getUserFiles(Pageable pageable, String type, String searchTerm) {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.debug("Getting files for user: {} with filters - Type: {}, Search: {}, Page: {}",
                userEmail, type, searchTerm, pageable.getPageNumber());

        try {
            Page<File> files;
            if (type != null && !type.isEmpty()) {
                files = fileRepository.findByUserIdAndTypeAndNotDeleted(user.getId(), type, pageable);
                log.debug("Found {} files of type: {} for user: {}", files.getTotalElements(), type, userEmail);
            } else if (searchTerm != null && !searchTerm.isEmpty()) {
                files = fileRepository.findByUserIdAndFilenameContainingAndNotDeleted(user.getId(), searchTerm,
                        pageable);
                log.debug("Found {} files matching search: {} for user: {}", files.getTotalElements(), searchTerm,
                        userEmail);
            } else {
                files = fileRepository.findByUserIdAndNotDeleted(user.getId(), pageable);
                log.debug("Found {} total files for user: {}", files.getTotalElements(), userEmail);
            }

            return files;
        } catch (Exception e) {
            log.error("Error getting files for user: {}", userEmail, e);
            throw e;
        }
    }

    public List<File> getUserTrash() {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.debug("Getting trash files for user: {}", userEmail);

        try {
            List<File> trashFiles = fileRepository.findByUserIdAndDeleted(user.getId());
            log.debug("Found {} trash files for user: {}", trashFiles.size(), userEmail);
            return trashFiles;
        } catch (Exception e) {
            log.error("Error getting trash files for user: {}", userEmail, e);
            throw e;
        }
    }

    public String generateDownloadUrl(String fileId) {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.debug("Generating download URL for file: {} by user: {}", fileId, userEmail);

        try {
            File file = fileRepository.findById(fileId)
                    .orElseThrow(() -> new RuntimeException("File not found"));

            if (!file.getUser().getId().equals(user.getId())) {
                log.warn("Access denied - User: {} trying to access file: {} owned by: {}",
                        userEmail, fileId, file.getUser().getEmail());
                throw new RuntimeException("Access denied");
            }

            if (file.getDeleted()) {
                log.warn("Download denied - File is deleted: {}", fileId);
                throw new RuntimeException("File is deleted");
            }

            GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofMinutes(15))
                    .getObjectRequest(b -> b.bucket("s3drive-bucket").key(file.getS3Key()))
                    .build();

            PresignedGetObjectRequest presignedRequest = s3Presigner.presignGetObject(presignRequest);
            String downloadUrl = presignedRequest.url().toString();

            log.info("Generated download URL for file: {} - Expires in 15 minutes", fileId);
            return downloadUrl;
        } catch (Exception e) {
            log.error("Error generating download URL for file: {}", fileId, e);
            throw e;
        }
    }

    public void softDeleteFile(String fileId) {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.info("Soft deleting file: {} by user: {}", fileId, userEmail);

        try {
            File file = fileRepository.findById(fileId)
                    .orElseThrow(() -> new RuntimeException("File not found"));

            if (!file.getUser().getId().equals(user.getId())) {
                log.warn("Access denied - User: {} trying to delete file: {} owned by: {}",
                        userEmail, fileId, file.getUser().getEmail());
                throw new RuntimeException("Access denied");
            }

            file.setDeleted(true);
            file.setDeletedAt(LocalDateTime.now());
            fileRepository.save(file);

            log.info("File soft deleted successfully: {} - Filename: {}", fileId, file.getFilename());
        } catch (Exception e) {
            log.error("Error soft deleting file: {}", fileId, e);
            throw e;
        }
    }

    public void restoreFile(String fileId) {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.info("Restoring file: {} by user: {}", fileId, userEmail);

        try {
            File file = fileRepository.findById(fileId)
                    .orElseThrow(() -> new RuntimeException("File not found"));

            if (!file.getUser().getId().equals(user.getId())) {
                log.warn("Access denied - User: {} trying to restore file: {} owned by: {}",
                        userEmail, fileId, file.getUser().getEmail());
                throw new RuntimeException("Access denied");
            }

            file.setDeleted(false);
            file.setDeletedAt(null);
            fileRepository.save(file);

            log.info("File restored successfully: {} - Filename: {}", fileId, file.getFilename());
        } catch (Exception e) {
            log.error("Error restoring file: {}", fileId, e);
            throw e;
        }
    }

    public void permanentlyDeleteFile(String fileId) {
        String userEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userService.findByEmail(userEmail);

        log.info("Permanently deleting file: {} by user: {}", fileId, userEmail);

        try {
            File file = fileRepository.findById(fileId)
                    .orElseThrow(() -> new RuntimeException("File not found"));

            if (!file.getUser().getId().equals(user.getId())) {
                log.warn("Access denied - User: {} trying to permanently delete file: {} owned by: {}",
                        userEmail, fileId, file.getUser().getEmail());
                throw new RuntimeException("Access denied");
            }

            // Delete from S3
            log.debug("Deleting file from S3: {}", file.getS3Key());
            s3Client.deleteObject(b -> b.bucket("s3drive-bucket").key(file.getS3Key()));
            log.debug("File deleted from S3 successfully: {}", file.getS3Key());

            // Delete from database
            fileRepository.delete(file);

            log.info("File permanently deleted successfully: {} - Filename: {}", fileId, file.getFilename());
        } catch (Exception e) {
            log.error("Error permanently deleting file: {}", fileId, e);
            throw e;
        }
    }
}
