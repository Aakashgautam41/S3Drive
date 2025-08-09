package com.s3drive.repository;

import com.s3drive.entity.File;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FileRepository extends JpaRepository<File, String> {

    @Query("SELECT f FROM File f WHERE f.user.id = :userId AND f.deleted = false")
    Page<File> findByUserIdAndNotDeleted(@Param("userId") String userId, Pageable pageable);

    @Query("SELECT f FROM File f WHERE f.user.id = :userId AND f.deleted = true")
    List<File> findByUserIdAndDeleted(@Param("userId") String userId);

    @Query("SELECT f FROM File f WHERE f.user.id = :userId AND f.deleted = false AND f.type = :type")
    Page<File> findByUserIdAndTypeAndNotDeleted(@Param("userId") String userId, @Param("type") String type,
            Pageable pageable);

    @Query("SELECT f FROM File f WHERE f.user.id = :userId AND f.deleted = false AND f.filename LIKE %:searchTerm%")
    Page<File> findByUserIdAndFilenameContainingAndNotDeleted(@Param("userId") String userId,
            @Param("searchTerm") String searchTerm, Pageable pageable);

    @Query("SELECT f FROM File f WHERE f.user.id = :userId AND f.deleted = false AND f.folder.id = :folderId")
    Page<File> findByUserIdAndFolderIdAndNotDeleted(@Param("userId") String userId, @Param("folderId") String folderId,
            Pageable pageable);
}
