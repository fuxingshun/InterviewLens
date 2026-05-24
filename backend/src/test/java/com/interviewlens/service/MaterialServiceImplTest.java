package com.interviewlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.mapper.MaterialFileMapper;
import com.interviewlens.enums.FileType;
import com.interviewlens.enums.TargetRole;
import com.interviewlens.service.impl.MaterialServiceImpl;
import com.interviewlens.storage.StoredFile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

class MaterialServiceImplTest {

    private static final long MB = 1024L * 1024L;

    private final InterviewTaskService interviewTaskService = mock(InterviewTaskService.class);
    private final FileStorageService fileStorageService = mock(FileStorageService.class);
    private final MaterialFileMapper materialFileMapper = mock(MaterialFileMapper.class);
    private final MaterialServiceImpl materialService =
            new MaterialServiceImpl(interviewTaskService, fileStorageService, materialFileMapper);

    @Test
    void sourceZipAllowsFilesUpTo400Mb() throws Exception {
        String taskId = "task-1";
        MultipartFile sourcePackage = sourceZipWithDeclaredSize(300L * MB);
        when(interviewTaskService.getTask(taskId))
                .thenReturn(new InterviewTask(taskId, "Java backend", TargetRole.JAVA_BACKEND));
        when(fileStorageService.store(taskId, sourcePackage))
                .thenReturn(new StoredFile("task-1/source.zip", "checksum", 300L * MB));

        var materialFile = materialService.uploadMaterial(taskId, FileType.SOURCE_ZIP, sourcePackage);

        assertThat(materialFile.getFileSize()).isEqualTo(300L * MB);
        verify(fileStorageService).store(taskId, sourcePackage);
        verify(interviewTaskService).markUploaded(taskId);
    }

    @Test
    void sourceZipRejectsFilesLargerThan400Mb() {
        String taskId = "task-1";
        MultipartFile sourcePackage = sourceZipWithDeclaredSize(401L * MB);
        when(interviewTaskService.getTask(taskId))
                .thenReturn(new InterviewTask(taskId, "Java backend", TargetRole.JAVA_BACKEND));

        assertThatThrownBy(() -> materialService.uploadMaterial(taskId, FileType.SOURCE_ZIP, sourcePackage))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("400MB");
    }

    private static MultipartFile sourceZipWithDeclaredSize(long declaredSize) {
        return new MultipartFile() {
            @Override
            public String getName() {
                return "file";
            }

            @Override
            public String getOriginalFilename() {
                return "source.zip";
            }

            @Override
            public String getContentType() {
                return "application/zip";
            }

            @Override
            public boolean isEmpty() {
                return false;
            }

            @Override
            public long getSize() {
                return declaredSize;
            }

            @Override
            public byte[] getBytes() {
                return new byte[] {'P', 'K'};
            }

            @Override
            public InputStream getInputStream() {
                return new ByteArrayInputStream(getBytes());
            }

            @Override
            public void transferTo(java.io.File dest) throws IOException, IllegalStateException {
                throw new UnsupportedOperationException("Not needed by this test");
            }
        };
    }
}
