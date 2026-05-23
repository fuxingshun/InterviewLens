package com.interviewlens.service;

import com.interviewlens.storage.StoredFile;
import java.io.IOException;
import java.nio.file.Path;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    StoredFile store(String taskId, MultipartFile file) throws IOException;

    Path resolve(String storagePath);
}
