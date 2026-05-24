package com.interviewlens.service;

import com.interviewlens.entity.MaterialFile;
import com.interviewlens.enums.FileType;
import java.io.IOException;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface MaterialService {

    MaterialFile uploadMaterial(String taskId, FileType fileType, MultipartFile file) throws IOException;

    MaterialFile uploadJdText(String taskId, String jdText) throws IOException;

    List<MaterialFile> listMaterials(String taskId);
}
