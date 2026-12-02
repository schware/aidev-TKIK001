package io.github.schware.archive.auth;

import io.github.schware.archive.user.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.savedrequest.NullRequestCache;

/**
 * 로그인·세션·CSRF 설정 (AUTH-01~05, AUTH-08, SEC-03, SEC-04, TKIK001-D007, D013, D014).
 *
 * <ul>
 *   <li>GitHub OAuth 로그인 경로는 {@code /api/auth} 아래에 둔다. Next.js가 {@code /api/*}를 넘겨 준다(D013).</li>
 *   <li>로그인 후에는 항상 {@code /}로, 거부되면 {@code /?login=denied}로 보낸다. 요청에서 이동할 주소를 받지 않는다(SEC-04).</li>
 *   <li>CSRF는 쿠키({@code XSRF-TOKEN}) + 헤더({@code X-XSRF-TOKEN}) 방식이다. GET이 아닌 요청은 헤더가 있어야 한다(SEC-03).</li>
 *   <li>로그인하지 않은 {@code /api} 요청에는 로그인 페이지로 보내지 않고 401을 돌려준다.</li>
 *   <li>비로그인에 여는 문서 경로는 {@code GET /api/public/documents/*}, {@code /api/public/documents}, {@code /api/public/tags}뿐이다(D024). 나머지 {@code /api}는 {@code ADMIN}만
 *       (AUTHZ-01~03, TKIK001-D016).</li>
 * </ul>
 */
@Configuration
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {

    /** 로그인 시작 경로. 뒤에 registration id({@code github})가 붙는다. */
    public static final String AUTHORIZATION_BASE_URI = "/api/auth/oauth2/authorization";
    /** GitHub가 돌려보내는 callback 경로 */
    public static final String CALLBACK_BASE_URI = "/api/auth/login/oauth2/code/*";
    /** 로그아웃 경로 (POST, CSRF 필요) */
    public static final String LOGOUT_URI = "/api/auth/logout";
    /** 로그인 없이 여는 공개 문서 읽기 경로 (GET만). 하위 경로는 열지 않는다. */
    public static final String PUBLIC_DOCUMENT_URI = "/api/public/documents/*";
    /** 로그인 없이 여는 공개 문서 목록·검색 (GET만, TKIK001-D024) */
    public static final String PUBLIC_LIST_URI = "/api/public/documents";
    /** 로그인 없이 여는 공개 Tag 모아보기 (GET만, TKIK001-D024) */
    public static final String PUBLIC_TAGS_URI = "/api/public/tags";

    @Bean
    OwnerOnlyOAuth2UserService ownerOnlyOAuth2UserService(UserRepository users, AuthProperties properties) {
        return new OwnerOnlyOAuth2UserService(users, properties);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, OwnerOnlyOAuth2UserService userService,
                                            UserRepository users) throws Exception {
        SimpleUrlAuthenticationSuccessHandler success = new SimpleUrlAuthenticationSuccessHandler("/");
        success.setAlwaysUseDefaultTargetUrl(true);

        http
                .authorizeHttpRequests(auth -> auth
                        // /error: Spring의 오류 응답 경로. 막으면 403 같은 오류가 401로 바뀌어 보인다.
                        .requestMatchers("/api/system/ping", "/actuator/health", "/error").permitAll()
                        .requestMatchers("/api/auth/me").permitAll()
                        .requestMatchers(AUTHORIZATION_BASE_URI + "/**", "/api/auth/login/**").permitAll()
                        // 비로그인에 여는 문서 경로는 공개 문서 읽기·목록·Tag GET뿐이다 (AUTHZ-03, TKIK001-D016, D024).
                        .requestMatchers(HttpMethod.GET, PUBLIC_DOCUMENT_URI, PUBLIC_LIST_URI, PUBLIC_TAGS_URI).permitAll()
                        // 그 밖의 /api는 소유자(ADMIN)만. ACTIVE 여부는 AccountStatusFilter가 요청마다 본다 (AUTHZ-01, AUTH-04).
                        .requestMatchers("/api/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2Login(oauth -> oauth
                        .authorizationEndpoint(e -> e.baseUri(AUTHORIZATION_BASE_URI))
                        .redirectionEndpoint(e -> e.baseUri(CALLBACK_BASE_URI))
                        .userInfoEndpoint(u -> u.userService(userService))
                        .successHandler(success)
                        .failureHandler(new SimpleUrlAuthenticationFailureHandler("/?login=denied")))
                .logout(logout -> logout
                        .logoutUrl(LOGOUT_URI)
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
                        .deleteCookies("ARCHIVE_SESSION"))
                // spa(): XSRF-TOKEN 쿠키(JavaScript가 읽음) + X-XSRF-TOKEN 헤더 방식 (Spring Security 7)
                .csrf(csrf -> csrf.spa())
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        // sendError 대신 상태만 정해 /error 재처리 없이 403을 그대로 돌려준다.
                        .accessDeniedHandler((req, res, e) -> res.setStatus(HttpServletResponse.SC_FORBIDDEN)))
                .addFilterAfter(new AccountStatusFilter(users), OAuth2LoginAuthenticationFilter.class);
        return http.build();
    }
}
