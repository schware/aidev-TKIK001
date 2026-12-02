package io.github.schware.archive.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** 서버 시각은 UTC로 정한다 (DOC-07). 테스트에서 시각을 고정할 수 있게 Bean으로 둔다. */
@Configuration
public class ClockConfig {

    /**
     * @return UTC 시계
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
