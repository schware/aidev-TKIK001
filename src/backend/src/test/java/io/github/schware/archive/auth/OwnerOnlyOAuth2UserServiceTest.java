package io.github.schware.archive.auth;

import io.github.schware.archive.TestcontainersConfiguration;
import io.github.schware.archive.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static io.github.schware.archive.auth.AuthTestSupport.OWNER_ID;
import static io.github.schware.archive.auth.AuthTestSupport.STRANGER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T-02 등: GitHub 로그인 결과에서 소유자만 통과한다 (AUTH-01, AUTH-02, AUTH-04). */
@Tag("security")
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class OwnerOnlyOAuth2UserServiceTest {

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    UserRepository users;
    @Autowired
    AuthProperties properties;

    @BeforeEach
    void reset() {
        AuthTestSupport.resetUsers(jdbc);
    }

    /** GitHub API 대신 주어진 속성을 돌려주는 서비스를 만든다. */
    private OwnerOnlyOAuth2UserService serviceReturning(Map<String, Object> githubAttributes) {
        return new OwnerOnlyOAuth2UserService(
                request -> new DefaultOAuth2User(List.of(), githubAttributes, "id"),
                users, properties, Clock.systemUTC());
    }

    private static OAuth2UserRequest request() {
        ClientRegistration registration = ClientRegistration.withRegistrationId("github")
                .clientId("test-client-id")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost:3000/api/auth/login/oauth2/code/github")
                .authorizationUri("https://github.com/login/oauth/authorize")
                .tokenUri("https://github.com/login/oauth/access_token")
                .userInfoUri("https://api.github.com/user")
                .userNameAttributeName("id")
                .build();
        OAuth2AccessToken token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "fake-token",
                Instant.now(), Instant.now().plusSeconds(60));
        return new OAuth2UserRequest(registration, token);
    }

    @Test
    void t02_nonOwnerIsRejectedAndNoUserRowIsCreated() {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "ACTIVE");
        OwnerOnlyOAuth2UserService service = serviceReturning(Map.<String, Object>of("id", (int) STRANGER_ID, "login", "stranger"));

        assertThatThrownBy(() -> service.loadUser(request()))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .extracting(e -> ((OAuth2AuthenticationException) e).getError().getErrorCode())
                .isEqualTo("not_owner");
        assertThat(AuthTestSupport.countUsers(jdbc)).isEqualTo(1);
        assertThat(users.findById(STRANGER_ID)).isEmpty();
    }

    @Test
    void nonOwnerIsRejectedEvenWhenTableIsEmpty() {
        OwnerOnlyOAuth2UserService service = serviceReturning(Map.<String, Object>of("id", (int) STRANGER_ID, "login", "stranger"));

        assertThatThrownBy(() -> service.loadUser(request())).isInstanceOf(OAuth2AuthenticationException.class);
        assertThat(AuthTestSupport.countUsers(jdbc)).isZero();
    }

    @Test
    void ownerWithoutRowIsRejectedAndLoginDoesNotCreateRow() {
        OwnerOnlyOAuth2UserService service = serviceReturning(Map.<String, Object>of("id", (int) OWNER_ID, "login", "owner"));

        assertThatThrownBy(() -> service.loadUser(request()))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .extracting(e -> ((OAuth2AuthenticationException) e).getError().getErrorCode())
                .isEqualTo("owner_not_provisioned");
        assertThat(AuthTestSupport.countUsers(jdbc)).isZero();
    }

    @Test
    void disabledOwnerIsRejected() {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "DISABLED");
        OwnerOnlyOAuth2UserService service = serviceReturning(Map.<String, Object>of("id", (int) OWNER_ID, "login", "owner"));

        assertThatThrownBy(() -> service.loadUser(request()))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .extracting(e -> ((OAuth2AuthenticationException) e).getError().getErrorCode())
                .isEqualTo("account_disabled");
        assertThat(AuthTestSupport.statusOf(jdbc, OWNER_ID)).isEqualTo("DISABLED");
    }

    @Test
    void activeOwnerIsAcceptedByNumericIdAndOnlyLoginNameIsUpdated() {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "ACTIVE");
        // GitHub 응답에 role 같은 속성이 섞여 있어도 권한은 DB 역할에서만 나온다(T-06).
        OwnerOnlyOAuth2UserService service = serviceReturning(
                Map.<String, Object>of("id", (int) OWNER_ID, "login", "owner-new", "role", "SUPERUSER", "site_admin", true));

        OAuth2User principal = service.loadUser(request());

        assertThat(principal.getName()).isEqualTo(String.valueOf(OWNER_ID));
        assertThat(principal.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_ADMIN");
        assertThat(principal.getAttributes()).doesNotContainKeys("role", "site_admin");
        assertThat(jdbc.queryForMap("SELECT login, role, status FROM users WHERE github_id = ?", OWNER_ID))
                .containsEntry("login", "owner-new")
                .containsEntry("role", "ADMIN")
                .containsEntry("status", "ACTIVE");
    }

    @Test
    void userInfoWithoutNumericIdIsRejected() {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "ACTIVE");
        OwnerOnlyOAuth2UserService service = serviceReturning(Map.<String, Object>of("id", "1001", "login", "owner"));

        assertThatThrownBy(() -> service.loadUser(request()))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .extracting(e -> ((OAuth2AuthenticationException) e).getError().getErrorCode())
                .isEqualTo("invalid_user_info");
    }
}
