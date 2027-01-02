package inha.gdgoc.domain.recruit.form.service;

import inha.gdgoc.domain.recruit.form.dto.RecruitAnswerFile;
import inha.gdgoc.domain.resource.service.S3Service;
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
}
