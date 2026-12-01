package io.github.schware.archive.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 로그인 설정 ({@code app.auth.*}). 값이 없거나 잘못되면 애플리케이션이 시작하지 않는다.
 *
 * @param baseUrl                브라우저가 보는 Next.js 주소. 예: {@code http://localhost:3000} (AUTH-08)
 * @param bootstrapAdminGithubId 로그인을 허용할 소유자의 GitHub 숫자 ID (AUTH-02, AUTH-05)
 */
@Validated
@ConfigurationProperties("app.auth")
public record AuthProperties(
        @NotBlank String baseUrl,
        @NotNull @Positive Long bootstrapAdminGithubId) {
}
