package com.techdesk.file.attachment.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.file.attachment.dto.response.FileMetadataResponse;
import com.techdesk.file.attachment.entity.FileAttachment;
import com.techdesk.file.attachment.service.FileService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

// REST API for file upload and download.
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequiresPermission("FILE_UPLOAD")
    public ResponseEntity<FileMetadataResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("parentType") String parentType,
            @RequestParam("parentId") UUID parentId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fileService.upload(file, parentType, parentId));
    }

    @GetMapping("/{id}")
    @RequiresPermission("FILE_READ")
    public ResponseEntity<Resource> download(@PathVariable UUID id) {
        FileAttachment meta = fileService.getMetadata(id);
        Resource resource = fileService.download(id);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(meta.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(meta.getOriginalFilename())
                                .build()
                                .toString())
                .body(resource);
    }
}
