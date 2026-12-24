package com.tomato.live.support;

import java.util.Locale;

enum SupportTool {
    ORDER_STATUS("get_order_status"), DELAY_REASON("get_delay_reason");

    private final String functionName;

    SupportTool(String functionName) {
        this.functionName = functionName;
    }

    String functionName() {
        return functionName;
    }

    static SupportTool localChoice(String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        return lower.contains("late") || lower.contains("delay") || lower.contains("why")
                ? DELAY_REASON : ORDER_STATUS;
    }
}
