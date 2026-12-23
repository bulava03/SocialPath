package com.socialpath.dto.request;

import com.socialpath.entity.Report;

/**
 * Why something is reported.
 * @param reason the reason
 * @param comment the reporter's words, up to 500 characters; needed when the
 *                reason is OTHER
 */
public record ReportForm(Report.Reason reason, String comment) {
}
