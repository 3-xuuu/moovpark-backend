/*
 * @(#) $(NAME).java    1.0     3/31/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */

package com.moovpark.moovparkbackend.utils;

/*
 * @description
 * @author: Tran Tan Dat
 * @version: 1.0
 * @created: 31-March-2026 4:24 PM
 */

import java.time.LocalDate;

public class ResolveDateRange {
    public static LocalDate[] resolveDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null) {
            return new LocalDate[]{fromDate, toDate};
        }
        LocalDate today = LocalDate.now();
        // Trong C#: Sunday = 0, Monday = 1. Trong Java: Monday = 1, Sunday = 7.
        // Mẹo: today.getDayOfWeek().getValue() % 7 -> Sunday = 0, Monday = 1...
        int diff = today.getDayOfWeek().getValue() % 7;
        LocalDate startOfWeek = today.minusDays(diff);
        return new LocalDate[]{startOfWeek, startOfWeek.plusDays(6)};
    }
}
