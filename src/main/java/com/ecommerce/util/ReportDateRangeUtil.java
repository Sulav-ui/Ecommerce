package com.ecommerce.util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.Locale;

import com.ecommerce.enums.ReportPeriod;

public final class ReportDateRangeUtil {

    private static final int DEFAULT_REPORT_DAYS = 30;

    private static final int MAX_REPORT_DAYS = 3660;

    private static final DateTimeFormatter DAILY_FORMATTER =
            DateTimeFormatter.ofPattern(
                    "MMM dd, yyyy", Locale.US
            );

    private static final DateTimeFormatter MONTHLY_FORMATTER =
            DateTimeFormatter.ofPattern(
                    "MMMM yyyy", Locale.US
            );


    private ReportDateRangeUtil() {
    }


    // ==========================================
    // 1. REPORT DATE RANGE RECORD
    // ==========================================

    public record DateRange(

            LocalDate startDate,

            LocalDate endDate,

            LocalDateTime startDateTime,

            LocalDateTime endDateTime

    ) {
    }


    // ==========================================
    // 2. RESOLVE REPORT DATE RANGE
    // ==========================================

    public static DateRange resolveDateRange(

            LocalDate startDate,

            LocalDate endDate

    ) {

        LocalDate today = LocalDate.now();

        LocalDate resolvedEndDate =
                endDate == null
                        ? today
                        : endDate;

        LocalDate resolvedStartDate =
                startDate == null
                        ? resolvedEndDate.minusDays(
                                DEFAULT_REPORT_DAYS - 1
                        )
                        : startDate;

        validateDateRange(
                resolvedStartDate,
                resolvedEndDate
        );

        return new DateRange(

                resolvedStartDate,

                resolvedEndDate,

                resolvedStartDate.atStartOfDay(),

                resolvedEndDate
                        .plusDays(1)
                        .atStartOfDay()
        );
    }


    // ==========================================
    // 3. VALIDATE DATE RANGE
    // ==========================================

    public static void validateDateRange(

            LocalDate startDate,

            LocalDate endDate

    ) {

        if (startDate == null || endDate == null) {

            throw new IllegalArgumentException(
                    "Start date and end date are required"
            );
        }

        if (startDate.isAfter(endDate)) {

            throw new IllegalArgumentException(
                    "Start date cannot be after end date"
            );
        }

        if (endDate.isAfter(LocalDate.now())) {

            throw new IllegalArgumentException(
                    "End date cannot be in the future"
            );
        }

        long totalDays = ChronoUnit.DAYS.between(
                startDate,
                endDate
        ) + 1;

        if (totalDays > MAX_REPORT_DAYS) {

            throw new IllegalArgumentException(
                    "Report date range cannot exceed "
                    + MAX_REPORT_DAYS
                    + " days"
            );
        }
    }


    // ==========================================
    // 4. RESOLVE REPORT PERIOD
    // ==========================================

    public static ReportPeriod resolveReportPeriod(

            ReportPeriod reportPeriod

    ) {

        return reportPeriod == null

                ? ReportPeriod.DAILY

                : reportPeriod;
    }


    // ==========================================
    // 5. GET PERIOD START DATE
    // ==========================================

    public static LocalDate getPeriodStart(

            LocalDate date,

            ReportPeriod reportPeriod

    ) {

        validateDate(date);

        ReportPeriod period =
                resolveReportPeriod(reportPeriod);

        return switch (period) {

            case DAILY -> date;

            case WEEKLY -> date.with(
                    TemporalAdjusters.previousOrSame(
                            DayOfWeek.MONDAY
                    )
            );

            case MONTHLY -> date.withDayOfMonth(1);

            case YEARLY -> date.withDayOfYear(1);
        };
    }


    // ==========================================
    // 6. GET PERIOD END DATE
    // ==========================================

    public static LocalDate getPeriodEnd(

            LocalDate date,

            ReportPeriod reportPeriod

    ) {

        validateDate(date);

        ReportPeriod period =
                resolveReportPeriod(reportPeriod);

        return switch (period) {

            case DAILY -> date;

            case WEEKLY -> date.with(
                    TemporalAdjusters.nextOrSame(
                            DayOfWeek.SUNDAY
                    )
            );

            case MONTHLY -> date.with(
                    TemporalAdjusters.lastDayOfMonth()
            );

            case YEARLY -> date.with(
                    TemporalAdjusters.lastDayOfYear()
            );
        };
    }


    // ==========================================
    // 7. GET NEXT REPORT PERIOD START
    // ==========================================

    public static LocalDate getNextPeriodStart(

            LocalDate date,

            ReportPeriod reportPeriod

    ) {

        LocalDate periodStart =
                getPeriodStart(date, reportPeriod);

        ReportPeriod period =
                resolveReportPeriod(reportPeriod);

        return switch (period) {

            case DAILY -> periodStart.plusDays(1);

            case WEEKLY -> periodStart.plusWeeks(1);

            case MONTHLY -> periodStart.plusMonths(1);

            case YEARLY -> periodStart.plusYears(1);
        };
    }


    // ==========================================
    // 8. GET PERIOD LABEL
    // ==========================================

    public static String getPeriodLabel(

            LocalDate date,

            ReportPeriod reportPeriod

    ) {

        validateDate(date);

        ReportPeriod period =
                resolveReportPeriod(reportPeriod);

        return switch (period) {

            case DAILY ->
                    date.format(DAILY_FORMATTER);

            case WEEKLY ->
                    getWeeklyPeriodLabel(date);

            case MONTHLY ->
                    date.format(MONTHLY_FORMATTER);

            case YEARLY ->
                    String.valueOf(date.getYear());
        };
    }


    // ==========================================
    // 9. GET ISO WEEK LABEL
    // ==========================================

    private static String getWeeklyPeriodLabel(

            LocalDate date

    ) {

        int weekNumber = date.get(
                WeekFields.ISO.weekOfWeekBasedYear()
        );

        int weekBasedYear = date.get(
                WeekFields.ISO.weekBasedYear()
        );

        return String.format(

                Locale.US,

                "%d-W%02d",

                weekBasedYear,

                weekNumber
        );
    }


    // ==========================================
    // 10. GET TODAY DATE RANGE
    // ==========================================

    public static DateRange getTodayRange() {

        LocalDate today = LocalDate.now();

        return resolveDateRange(today, today);
    }


    // ==========================================
    // 11. GET CURRENT WEEK DATE RANGE
    // ==========================================

    public static DateRange getCurrentWeekRange() {

        LocalDate today = LocalDate.now();

        LocalDate weekStart = today.with(

                TemporalAdjusters.previousOrSame(
                        DayOfWeek.MONDAY
                )
        );

        return resolveDateRange(
                weekStart,
                today
        );
    }


    // ==========================================
    // 12. GET CURRENT MONTH DATE RANGE
    // ==========================================

    public static DateRange getCurrentMonthRange() {

        LocalDate today = LocalDate.now();

        LocalDate monthStart =
                today.withDayOfMonth(1);

        return resolveDateRange(
                monthStart,
                today
        );
    }


    // ==========================================
    // 13. GET CURRENT YEAR DATE RANGE
    // ==========================================

    public static DateRange getCurrentYearRange() {

        LocalDate today = LocalDate.now();

        LocalDate yearStart =
                today.withDayOfYear(1);

        return resolveDateRange(
                yearStart,
                today
        );
    }


    // ==========================================
    // 14. GET LAST N DAYS DATE RANGE
    // ==========================================

    public static DateRange getLastDaysRange(

            int numberOfDays

    ) {

        if (numberOfDays <= 0) {

            throw new IllegalArgumentException(
                    "Number of days must be greater than zero"
            );
        }

        if (numberOfDays > MAX_REPORT_DAYS) {

            throw new IllegalArgumentException(
                    "Number of days cannot exceed "
                    + MAX_REPORT_DAYS
            );
        }

        LocalDate today = LocalDate.now();

        return resolveDateRange(

                today.minusDays(numberOfDays - 1),

                today
        );
    }


    // ==========================================
    // 15. GET EFFECTIVE PERIOD START
    // ==========================================

    public static LocalDate getEffectivePeriodStart(

            LocalDate periodStart,

            LocalDate reportStart

    ) {

        validateDate(periodStart);

        validateDate(reportStart);

        return periodStart.isBefore(reportStart)

                ? reportStart

                : periodStart;
    }


    // ==========================================
    // 16. GET EFFECTIVE PERIOD END
    // ==========================================

    public static LocalDate getEffectivePeriodEnd(

            LocalDate periodEnd,

            LocalDate reportEnd

    ) {

        validateDate(periodEnd);

        validateDate(reportEnd);

        return periodEnd.isAfter(reportEnd)

                ? reportEnd

                : periodEnd;
    }


    // ==========================================
    // 17. VALIDATE INDIVIDUAL DATE
    // ==========================================

    private static void validateDate(LocalDate date) {

        if (date == null) {

            throw new IllegalArgumentException(
                    "Report date cannot be null"
            );
        }
    }

}