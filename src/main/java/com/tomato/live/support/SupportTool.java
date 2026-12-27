package com.tomato.live.support;

import java.util.Locale;

enum SupportTool {
    ORDER_STATUS("get_order_status"), DELAY_REASON("get_delay_reason"),
    RECEIPT("get_receipt"), HELP("show_help");

    private final String functionName;

    SupportTool(String functionName) {
        this.functionName = functionName;
    }

    String functionName() {
        return functionName;
    }

    static SupportTool localChoice(String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        if (lower.contains("why") || lower.matches(".*\\b(late|delayed|delay|waiting|stuck)\\b.*")) {
            return DELAY_REASON;
        }
        if (lower.matches(".*\\b(paid|payment|pay|bill|charged|total|cost|receipt|items|dishes|ordered|amount)\\b.*")) {
            return RECEIPT;
        }
        return lower.matches(".*\\b(status|where|when|eta|arrive|arrival|rider|driver|courier|ready|delivered|tracking|pickup|picked up|how long)\\b.*")
                ? ORDER_STATUS : HELP;
    }
}
