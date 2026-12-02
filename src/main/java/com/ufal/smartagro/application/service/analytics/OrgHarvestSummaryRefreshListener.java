package com.ufal.smartagro.application.service.analytics;

import com.ufal.smartagro.domain.event.OrgHarvestSummaryDirtyEvent;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coordenador de atualização sob demanda da {@code mv_org_harvest_summary}.
 *
 * <p>Escuta eventos {@link OrgHarvestSummaryDirtyEvent} somente após o {@code COMMIT}
 * da transação e agrupa rajadas de alterações (debounce) em uma única execução em
 * background, preservando o pool HikariCP (Render Free) e evitando queries ociosas (Neon Free).
 */
@Component
public class OrgHarvestSummaryRefreshListener {

    private static final Logger log = LoggerFactory.getLogger(OrgHarvestSummaryRefreshListener.class);

    private final RefreshOrgHarvestSummaryJob refreshJob;
    private final ScheduledExecutorService executor;
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private final AtomicBoolean workerScheduledOrRunning = new AtomicBoolean(false);

    @Value("${app.analytics.refresh.on-change.enabled:true}")
    private boolean onChangeEnabled = true;

    @Value("${app.analytics.refresh.debounce-ms:2000}")
    private long debounceMs = 2000L;

    public OrgHarvestSummaryRefreshListener(RefreshOrgHarvestSummaryJob refreshJob) {
        this.refreshJob = refreshJob;
        this.executor = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().daemon(true).name("mv-summary-refresh").factory());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDirtyEvent(OrgHarvestSummaryDirtyEvent event) {
        if (!onChangeEnabled || executor.isShutdown()) {
            return;
        }
        log.debug("Alteração detectada em '{}' após commit; agendando refresh com debounce de {} ms.",
                event != null ? event.sourceTable() : "unknown", debounceMs);
        dirty.set(true);
        scheduleDrainIfNeeded();
    }

    private void scheduleDrainIfNeeded() {
        if (workerScheduledOrRunning.compareAndSet(false, true)) {
            try {
                executor.schedule(this::drainRefreshQueue, Math.max(0L, debounceMs), TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException ex) {
                workerScheduledOrRunning.set(false);
                log.debug("Agendamento de refresh da mv_org_harvest_summary ignorado durante encerramento.");
            }
        }
    }

    void drainRefreshQueue() {
        try {
            if (dirty.compareAndSet(true, false)) {
                refreshJob.refreshMaterializedView();
            }
        } catch (Exception ex) {
            log.error("Erro inesperado ao processar refresh sob demanda da mv_org_harvest_summary: {}", ex.getMessage(), ex);
        } finally {
            workerScheduledOrRunning.set(false);
            if (dirty.get() && !executor.isShutdown()) {
                scheduleDrainIfNeeded();
            }
        }
    }

    void setOnChangeEnabled(boolean onChangeEnabled) {
        this.onChangeEnabled = onChangeEnabled;
    }

    void setDebounceMs(long debounceMs) {
        this.debounceMs = debounceMs;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
