package inha.gdgoc.domain.audit.repository;

import inha.gdgoc.domain.audit.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.Repository;

/** 추가와 조회만 있다. 삭제 메서드가 딸려 오지 않도록 JpaRepository 를 상속하지 않는다. */
public interface AuditLogRepository extends Repository<AuditLog, Long> {

  AuditLog save(AuditLog auditLog);

  Page<AuditLog> findAll(Specification<AuditLog> specification, Pageable pageable);
}
