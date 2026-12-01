package io.github.schware.archive.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인 상태 API.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /**
     * 지금 요청이 로그인한 소유자인지 알려 준다. 로그인하지 않아도 부를 수 있다.
     *
     * <p>CSRF 토큰을 읽어서 {@code XSRF-TOKEN} 쿠키가 만들어지게 한다. 화면은 첫 화면에서 이 API를 불러
     * 이후 POST 요청에 쓸 쿠키를 받는다(SEC-03). 요청 파라미터는 읽지 않는다(T-06).
     *
     * @param authentication 현재 인증. 로그인하지 않았으면 null
     * @param csrfToken      현재 CSRF 토큰
     * @return 로그인했으면 GitHub ID·로그인명·역할, 아니면 {@code authenticated=false}
     */
    @GetMapping("/me")
    public Me me(Authentication authentication, CsrfToken csrfToken) {
        csrfToken.getToken();
        if (authentication instanceof OAuth2AuthenticationToken token) {
            OAuth2User user = token.getPrincipal();
            String role = token.getAuthorities().stream()
                    .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""))
                    .findFirst().orElse(null);
            Object login = user.getAttribute("login");
            return new Me(true, token.getName(), login != null ? login.toString() : null, role);
        }
        return new Me(false, null, null, null);
    }

    /**
     * {@link #me}의 응답.
     *
     * @param authenticated 로그인 여부
     * @param githubId      GitHub 숫자 ID (문자열). 로그인하지 않았으면 null
     * @param login         GitHub 로그인명(표시용). 없으면 null
     * @param role          역할. 예: {@code ADMIN}
     */
    public record Me(boolean authenticated, String githubId, String login, String role) {
    }
}
