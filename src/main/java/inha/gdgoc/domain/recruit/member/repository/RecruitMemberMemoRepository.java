package inha.gdgoc.domain.recruit.member.repository;

import inha.gdgoc.domain.recruit.member.entity.RecruitMemberMemo;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecruitMemberMemoRepository extends JpaRepository<RecruitMemberMemo, Long> {
    boolean existsByPhoneNumberAndSemester(String phoneNumber, AdmissionSemester semester);
}
