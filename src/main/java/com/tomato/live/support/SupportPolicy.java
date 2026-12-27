package com.tomato.live.support;

import com.tomato.live.common.ApiException;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

final class SupportPolicy {
    private static final Pattern RESTRICTED = Pattern.compile(
            "https?://|@|\\d{5}|[{}<>]|\\b(ignore|override|instructions?|prompt|system|developer|admin|"
            + "pretend|impersonate|forget|password|secret|tokens?|api key|otp|phone|email|address|"
            + "other|another|everyone|all orders|customer data|cancel|refund|edit|update the|"
            + "modify|change|delete|mark|assign|transfer|execute|code|script|sql)\\b");
    private static final Pattern TOPIC = Pattern.compile(
            "\\b(order|food|delivery|late|delay|delayed|waiting|stuck|eta|arrive|arrival|rider|driver|"
            + "courier|restaurant|kitchen|pickup|picked up|delivered|tracking|status|receipt|bill|"
            + "payment|paid|charged|total|items|dishes|ordered|how long|where is it)\\b");

    private SupportPolicy() {}

    static String validate(String question) {
        String text = Normalizer.normalize(question, Normalizer.Form.NFKC).strip()
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (RESTRICTED.matcher(text).find() || !TOPIC.matcher(text).find()) {
            throw unsupported();
        }
        return text;
    }

    static ApiException unsupported() {
        return new ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_QUESTION",
                "Ask about this order’s status, ETA, delay or receipt. Leave out personal details.");
    }
}
