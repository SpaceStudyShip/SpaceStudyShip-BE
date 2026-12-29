package com.elipair.spacestudyship.study.social.constant;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

public enum RankingPeriod {
    DAILY,
    WEEKLY,
    MONTHLY;

    /** 기준일이 속한 기간의 첫째 날 (주간은 월요일 시작) */
    public LocalDate startDate(LocalDate today) {
        return switch (this) {
            case DAILY -> today;
            case WEEKLY -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTHLY -> today.withDayOfMonth(1);
        };
    }
}
