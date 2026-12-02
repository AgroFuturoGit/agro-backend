package com.ufal.smartagro.application.service.analytics;

import com.ufal.smartagro.domain.event.OrgHarvestSummaryDirtyEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OrgHarvestSummaryRefreshListenerTest {

    @Mock
    private RefreshOrgHarvestSummaryJob refreshJob;

    private OrgHarvestSummaryRefreshListener listener;

    @BeforeEach
    void setUp() {
        listener = new OrgHarvestSummaryRefreshListener(refreshJob);
        listener.setDebounceMs(25L);
    }

    @AfterEach
    void tearDown() {
        listener.shutdown();
    }

    @Test
    @DisplayName("Deve agrupar rajada de múltiplos eventos em um único refresh após janela de debounce")
    void shouldCoalesceBurstOfDirtyEventsIntoSingleRefresh() throws Exception {
        CountDownLatch refreshed = new CountDownLatch(1);
        doAnswer(invocation -> {
            refreshed.countDown();
            return null;
        }).when(refreshJob).refreshMaterializedView();

        for (int i = 0; i < 15; i++) {
            listener.onDirtyEvent(new OrgHarvestSummaryDirtyEvent("production_plans"));
        }

        assertThat(refreshed.await(2, TimeUnit.SECONDS)).isTrue();
        Thread.sleep(60L);
        verify(refreshJob, times(1)).refreshMaterializedView();
    }

    @Test
    @DisplayName("Quando novo evento chega durante execução do refresh, deve reagendar exatamente mais um ciclo")
    void whenEventArrivesMidRefresh_shouldScheduleFollowUpRefresh() throws Exception {
        CountDownLatch firstRefreshStarted = new CountDownLatch(1);
        CountDownLatch releaseFirstRefresh = new CountDownLatch(1);
        CountDownLatch secondRefreshDone = new CountDownLatch(1);
        AtomicInteger callCount = new AtomicInteger(0);

        doAnswer(invocation -> {
            int current = callCount.incrementAndGet();
            if (current == 1) {
                firstRefreshStarted.countDown();
                assertThat(releaseFirstRefresh.await(2, TimeUnit.SECONDS)).isTrue();
            } else if (current == 2) {
                secondRefreshDone.countDown();
            }
            return null;
        }).when(refreshJob).refreshMaterializedView();

        listener.onDirtyEvent(new OrgHarvestSummaryDirtyEvent("production_plans"));
        assertThat(firstRefreshStarted.await(2, TimeUnit.SECONDS)).isTrue();

        // Nova alteração ocorre enquanto o primeiro refresh ainda está em execução
        listener.onDirtyEvent(new OrgHarvestSummaryDirtyEvent("production_executions"));
        releaseFirstRefresh.countDown();

        assertThat(secondRefreshDone.await(2, TimeUnit.SECONDS)).isTrue();
        assertThat(callCount.get()).isEqualTo(2);
    }

    @Test
    @DisplayName("Quando app.analytics.refresh.on-change.enabled=false, deve ignorar eventos")
    void whenOnChangeDisabled_shouldIgnoreEvents() throws Exception {
        listener.setOnChangeEnabled(false);

        listener.onDirtyEvent(new OrgHarvestSummaryDirtyEvent("production_plans"));
        Thread.sleep(60L);

        verify(refreshJob, never()).refreshMaterializedView();
    }

    @Test
    @DisplayName("Após shutdown, eventos tardios devem ser ignorados sem lançar exceção")
    void afterShutdown_shouldIgnoreEventsGracefully() {
        listener.shutdown();

        assertThatCode(() -> listener.onDirtyEvent(new OrgHarvestSummaryDirtyEvent("farmers")))
                .doesNotThrowAnyException();
        verify(refreshJob, never()).refreshMaterializedView();
    }
}
