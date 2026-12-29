package inha.gdgoc.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import inha.gdgoc.domain.auth.entity.AdminCredential;
import inha.gdgoc.domain.auth.repository.AdminCredentialRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/** 테스트에 @Transactional 을 붙이지 않는다. 바깥 트랜잭션이 있으면 저장되지 않던 버그가 가려진다. */
@ActiveProfiles("test")
@SpringBootTest(
    properties = {"app.admin.login-id=initializer-test", "app.admin.password=new-password"})
class AdminCredentialInitializerTest {

  private static final String LOGIN_ID = "initializer-test";

  @Autowired private ApplicationRunner initAdminCredentialRunner;
  @Autowired private AdminCredentialRepository adminCredentialRepository;
  @Autowired private PasswordEncoder passwordEncoder;

  @AfterEach
  void tearDown() {
    adminCredentialRepository.findByLoginId(LOGIN_ID).ifPresent(adminCredentialRepository::delete);
  }

  @Test
  void 설정한_비밀번호가_바뀌면_기존_계정에_반영된다() throws Exception {
    AdminCredential credential = adminCredentialRepository.findByLoginId(LOGIN_ID).orElseThrow();
    credential.updatePasswordHash(passwordEncoder.encode("old-password"));
    credential.updateEnabled(false);
    adminCredentialRepository.save(credential);

    initAdminCredentialRunner.run(null);

    AdminCredential updated = adminCredentialRepository.findByLoginId(LOGIN_ID).orElseThrow();
    assertThat(passwordEncoder.matches("new-password", updated.getPasswordHash())).isTrue();
    assertThat(passwordEncoder.matches("old-password", updated.getPasswordHash())).isFalse();
    assertThat(updated.isEnabled()).isTrue();
  }
}
