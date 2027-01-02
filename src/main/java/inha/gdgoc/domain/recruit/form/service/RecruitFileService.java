package inha.gdgoc.domain.recruit.form.service;

import inha.gdgoc.domain.recruit.form.dto.RecruitAnswerFile;
import inha.gdgoc.domain.resource.service.S3Service;
import inha.gdgoc.domain.resource.service.S3Service.PrivateFile;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.GlobalErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 운영진과 부원 지원서에 붙은 파일을 다룬다. 지원서를 볼 수 있는지는 부르는 쪽이 먼저 확인한다. */
@Service
@RequiredArgsConstructor
public class RecruitFileService {

    private final S3Service s3Service;

    /** @param stored 지원서에 저장된 값. S3 키, 또는 과거 데이터처럼 전체 URL */
    public RecruitAnswerFile describe(String stored) {
        return RecruitAnswerFile.of(stored, s3Service.getPrivateFileUrl(stored), s3Service.isForeignUrl(stored));
    }

    /**
     * 지원서에 붙은 파일 하나를 연다.
     *
     * @param storedFiles 볼 수 있는 것이 확인된 지원서의 파일. 이 밖의 파일은 열지 않는다
     */
    public PrivateFile open(List<String> storedFiles, String fileId) {
        return s3Service.openPrivateFile(find(storedFiles, fileId));
    }

    private static String find(List<String> storedFiles, String fileId) {
        return storedFiles.stream()
            .filter(stored -> RecruitAnswerFile.idOf(stored).equals(fileId))
            .findFirst()
            .orElseThrow(() -> new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND));
    }
}
