package io.github.schware.archive.auth;

import io.github.schware.archive.user.User;
import io.github.schware.archive.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * GitHub 로그인 결과를 받아 소유자만 통과시킨다 (AUTH-01, AUTH-02, AUTH-04).
 *
 * <ol>
 *   <li>GitHub 사용자 정보의 숫자 {@code id}를 내부 키로 쓴다. 로그인명은 표시용이다.</li>
 *   <li>{@code id}가 {@code BOOTSTRAP_ADMIN_GITHUB_ID}와 다르면 거부한다. 사용자 행을 만들지 않는다.</li>
 *   <li>소유자 행이 없거나 {@code ACTIVE}가 아니면 거부한다. 로그인으로 행을 만들지 않는다(행은 bootstrap만 만든다).</li>
 *   <li>통과하면 표시용 로그인명만 갱신하고, 역할에 맞는 권한을 붙인다.</li>
 * </ol>
 *
 * <p>거부하면 {@link OAuth2AuthenticationException}을 던지고, error code로 이유를 남긴다:
 * {@code not_owner}, {@code owner_not_provisioned}, {@code account_disabled}, {@code invalid_user_info}.
 * log에는 토큰과 다른 사람의 GitHub 정보를 남기지 않는다.
 */
public class OwnerOnlyOAuth2UserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

    /** GitHub 사용자 정보에서 숫자 ID가 들어 있는 속성 이름 */
    public static final String ID_ATTRIBUTE = "id";
    private static final String LOGIN_ATTRIBUTE = "login";

    private static final Logger log = LoggerFactory.getLogger(OwnerOnlyOAuth2UserService.class);

    private final OAuth2UserService<OAuth2UserRequest, OAuth2User> delegate;
    private final UserRepository users;
    private final AuthProperties properties;
    private final Clock clock;

    /**
     * GitHub API를 부르는 기본 구현을 감싸 만든다.
     *
     * @param users      사용자 저장소
     * @param properties 로그인 설정
     */
    public OwnerOnlyOAuth2UserService(UserRepository users, AuthProperties properties) {
        this(new DefaultOAuth2UserService(), users, properties, Clock.systemUTC());
    }

    /**
     * 테스트용. GitHub API 대신 쓸 delegate와 시계를 받는다.
     *
     * @param delegate   사용자 정보를 가져오는 구현
     * @param users      사용자 저장소
     * @param properties 로그인 설정
     * @param clock      현재 시각
     */
    public OwnerOnlyOAuth2UserService(OAuth2UserService<OAuth2UserRequest, OAuth2User> delegate,
                                      UserRepository users, AuthProperties properties, Clock clock) {
        this.delegate = delegate;
        this.users = users;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * GitHub 사용자 정보를 가져와 소유자인지 확인한다.
     *
     * @param request OAuth2 사용자 정보 요청
     * @return 소유자의 principal. 이름은 GitHub 숫자 ID 문자열
     * @throws OAuth2AuthenticationException 소유자가 아니거나 계정이 없거나 {@code ACTIVE}가 아닐 때
     */
    @Override
    @Transactional
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User githubUser = delegate.loadUser(request);
        long githubId = githubId(githubUser.getAttributes());

        if (githubId != properties.bootstrapAdminGithubId()) {
            throw reject("not_owner", "GitHub account is not the owner");
        }
        User user = users.findById(githubId)
                .orElseThrow(() -> reject("owner_not_provisioned", "owner user row does not exist"));
        if (!user.isActive()) {
            throw reject("account_disabled", "owner account is not ACTIVE");
        }

        Object login = githubUser.getAttributes().get(LOGIN_ATTRIBUTE);
        if (user.updateLogin(login instanceof String s ? s : null, Instant.now(clock))) {
            users.save(user);
        }

        Map<String, Object> attributes = Map.of(
                ID_ATTRIBUTE, githubId,
                LOGIN_ATTRIBUTE, user.getLogin() != null ? user.getLogin() : "");
        log.info("login accepted githubId={} role={}", githubId, user.getRole());
        return new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())),
                attributes,
                ID_ATTRIBUTE);
    }

    private static long githubId(Map<String, Object> attributes) {
        Object id = attributes.get(ID_ATTRIBUTE);
        if (id instanceof Number n && n.longValue() > 0) {
            return n.longValue();
        }
        throw reject("invalid_user_info", "GitHub user info has no numeric id");
    }

    private static OAuth2AuthenticationException reject(String code, String description) {
        log.warn("login rejected reason={}", code);
        return new OAuth2AuthenticationException(new OAuth2Error(code, description, null));
    }
}
