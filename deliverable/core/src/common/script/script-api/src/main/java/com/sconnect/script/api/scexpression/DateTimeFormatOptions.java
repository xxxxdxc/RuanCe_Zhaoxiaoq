// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.StringUtils;

import java.time.format.FormatStyle;
import java.util.TimeZone;

@NoArgsConstructor
@Data
class DateTimeFormatOptions {
    private static final TimeZone DEFAULT_TZ = TimeZone.getDefault();

    private String timeZone;
    private String dateStyle;
    private String timeStyle;
    @Getter
    private String pattern;

    public DateTimeFormatOptions(String timeZone) {
        this.timeZone = timeZone;
    }

    TimeZone getTimeZone() {
        return StringUtils.isNotEmpty(timeZone) ? TimeZone.getTimeZone(timeZone) : TimeZone.getDefault();
    }

    FormatStyle getDateStyle() {
        return getFormatStyle(dateStyle, FormatStyle.SHORT);
    }

    FormatStyle getTimeStyle() {
        return getFormatStyle(timeStyle, FormatStyle.MEDIUM);
    }

    private static FormatStyle getFormatStyle(String style, FormatStyle defaultStyle) {
        if (StringUtils.isNotEmpty(style)) {
            try {
                return FormatStyle.valueOf(style.toUpperCase());
            } catch (IllegalArgumentException e) {
                return defaultStyle;
            }
        } else {
            return defaultStyle;
        }
    }

}
