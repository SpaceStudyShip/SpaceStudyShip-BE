package com.elipair.spacestudyship.study.social.constant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class RankingPeriodTest {

    @ParameterizedTest
    @DisplayName("기간 시작일: 일간=오늘, 주간=월요일, 월간=1일")
    @CsvSource({
            "DAILY,   2026-05-27, 2026-05-27",
            "WEEKLY,  2026-05-27, 2026-05-25",
            "WEEKLY,  2026-05-25, 2026-05-25",
            "WEEKLY,  2026-05-31, 2026-05-25",
            "WEEKLY,  2026-06-01, 2026-06-01",
            "MONTHLY, 2026-05-27, 2026-05-01",
            "MONTHLY, 2026-05-01, 2026-05-01"
    })
    void startDate(RankingPeriod period, LocalDate today, LocalDate expected) {
        assertThat(period.startDate(today)).isEqualTo(expected);
    }
}
