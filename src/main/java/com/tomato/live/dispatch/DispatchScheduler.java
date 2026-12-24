package com.tomato.live.dispatch;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "tomato.dispatch.enabled", matchIfMissing = true)
class DispatchScheduler {
    private final DispatchWorker worker;

    DispatchScheduler(DispatchWorker worker) {
        this.worker = worker;
    }

    @Scheduled(fixedDelay = 250)
    void drain() {
        for (int processed = 0; processed < 32; processed++) {
            if (!worker.processOne()) {
                return;
            }
        }
    }
}
