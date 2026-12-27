package com.tomato.live.support;

import com.tomato.live.auth.ActorIdentity;
import com.tomato.live.tracking.TrackingService;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
class SupportService {
    private final TrackingService tracking;
    private final GeminiToolRouter router;
    private final SupportTools tools;

    SupportService(TrackingService tracking, GeminiToolRouter router, SupportTools tools) {
        this.tracking = tracking;
        this.router = router;
        this.tools = tools;
    }

    SupportAnswer ask(ActorIdentity actor, UUID orderId, String question) {
        tracking.forSupport(orderId, actor);
        String validated = SupportPolicy.validate(question);
        var choice = router.choose(validated);
        var tool = choice.orElseGet(() -> SupportTool.localChoice(question));
        if (tool == SupportTool.HELP) {
            throw SupportPolicy.unsupported();
        }
        var result = tools.execute(tool, orderId, actor);
        return new SupportAnswer(result.answer(), result.snapshot().status(), result.snapshot().etaSeconds(),
                result.delay(), tool.functionName(), choice.isPresent() ? "gemini" : "local");
    }
}
