package io.github.schware.archive.auth;

import io.github.schware.archive.user.User;
import io.github.schware.archive.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * 로그인한 요청마다 DB에서 계정 상태를 다시 확인한다 (AUTH-04).
 *
 * <p>세션이 살아 있어도 사용자 행이 없거나 {@code ACTIVE}가 아니면 세션을 끊고 401을 돌려준다.
 * 로그인하지 않은 요청은 그대로 통과시킨다(접근 허용 여부는 {@link SecurityConfig}가 정한다).
 */
public class AccountStatusFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AccountStatusFilter.class);

    private final UserRepository users;

    /**
     * @param users 사용자 저장소
     */
    public AccountStatusFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof OAuth2AuthenticationToken token) {
            Optional<User> user = parseId(token.getName()).flatMap(users::findById);
            if (user.isEmpty() || !user.get().isActive()) {
                log.warn("session rejected: account missing or not ACTIVE path={}", request.getRequestURI());
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write("{\"error\":\"account_inactive\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static Optional<Long> parseId(String name) {
        try {
            return Optional.of(Long.parseLong(name));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
