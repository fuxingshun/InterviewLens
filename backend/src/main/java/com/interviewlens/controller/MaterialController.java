package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.request.JdTextMaterialRequest;
import com.interviewlens.dto.response.MaterialFileResponse;
import com.interviewlens.enums.FileType;
import com.interviewlens.service.MaterialService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/tasks/{taskId}/materials")
public class MaterialController {

    private final MaterialService materialService;

    public MaterialController(MaterialService materialService) {
        this.materialService = materialService;
    }

    @PostMapping
    public ApiResponse<MaterialFileResponse> uploadMaterial(
            @PathVariable String taskId,
            @RequestParam FileType fileType,
            @RequestParam("file") MultipartFile file
    ) throws IOException {
        return ApiResponse.ok(MaterialFileResponse.from(materialService.uploadMaterial(taskId, fileType, file)));
    }

    @PostMapping("/jd-text")
    public ApiResponse<MaterialFileResponse> uploadJdText(
            @PathVariable String taskId,
            @Valid @RequestBody JdTextMaterialRequest request
    ) throws IOException {
        return ApiResponse.ok(MaterialFileResponse.from(materialService.uploadJdText(taskId, request.jdText())));
    }

    @GetMapping
    public ApiResponse<List<MaterialFileResponse>> listMaterials(@PathVariable String taskId) {
        List<MaterialFileResponse> materials = materialService.listMaterials(taskId).stream()
                .map(MaterialFileResponse::from)
                .toList();
        return ApiResponse.ok(materials);
    }
}
