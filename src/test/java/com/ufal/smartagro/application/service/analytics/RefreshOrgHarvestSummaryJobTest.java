package com.ufal.smartagro.application.service.analytics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshOrgHarvestSummaryJobTest {

    private static final long ADVISORY_LOCK_ID = 88234710293847L;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private Connection connection;

    @Mock
    private PreparedStatement lockStmt;

    @Mock
    private PreparedStatement unlockStmt;

    @Mock
    private ResultSet lockResultSet;

    @Mock
    private Statement refreshStatement;

    @InjectMocks
    private RefreshOrgHarvestSummaryJob job;

    private void stubExecuteWithSingleConnection() {
        when(jdbcTemplate.execute(any(ConnectionCallback.class))).thenAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            ConnectionCallback<Void> callback = invocation.getArgument(0);
            return callback.doInConnection(connection);
        });
    }

    @Test
    @DisplayName("Quando adquire o lock na conexão, deve executar refresh concorrente e liberar o lock na mesma conexão")
    void whenLockAcquired_shouldExecuteRefreshAndReleaseLockOnSameConnection() throws Exception {
        stubExecuteWithSingleConnection();
        when(connection.prepareStatement("SELECT pg_try_advisory_lock(?)")).thenReturn(lockStmt);
        when(lockStmt.executeQuery()).thenReturn(lockResultSet);
        when(lockResultSet.next()).thenReturn(true);
        when(lockResultSet.getBoolean(1)).thenReturn(true);

        when(connection.createStatement()).thenReturn(refreshStatement);

        ResultSet unlockResultSet = mock(ResultSet.class);
        when(connection.prepareStatement("SELECT pg_advisory_unlock(?)")).thenReturn(unlockStmt);
        when(unlockStmt.executeQuery()).thenReturn(unlockResultSet);

        job.refreshMaterializedView();

        verify(lockStmt).setLong(1, ADVISORY_LOCK_ID);
        verify(refreshStatement).execute("REFRESH MATERIALIZED VIEW CONCURRENTLY mv_org_harvest_summary");
        verify(unlockStmt).setLong(1, ADVISORY_LOCK_ID);
        verify(unlockStmt).executeQuery();
    }

    @Test
    @DisplayName("Quando não adquire o lock, não deve executar refresh nem liberar lock")
    void whenLockNotAcquired_shouldSkipExecutionAndNotUnlock() throws Exception {
        stubExecuteWithSingleConnection();
        when(connection.prepareStatement("SELECT pg_try_advisory_lock(?)")).thenReturn(lockStmt);
        when(lockStmt.executeQuery()).thenReturn(lockResultSet);
        when(lockResultSet.next()).thenReturn(true);
        when(lockResultSet.getBoolean(1)).thenReturn(false);

        job.refreshMaterializedView();

        verify(connection, never()).createStatement();
        verify(connection, never()).prepareStatement("SELECT pg_advisory_unlock(?)");
    }

    @Test
    @DisplayName("Quando refresh falha com exceção, não deve propagar o erro e deve liberar o lock na mesma conexão")
    void whenRefreshFails_shouldNotRethrowAndReleaseLock() throws Exception {
        stubExecuteWithSingleConnection();
        when(connection.prepareStatement("SELECT pg_try_advisory_lock(?)")).thenReturn(lockStmt);
        when(lockStmt.executeQuery()).thenReturn(lockResultSet);
        when(lockResultSet.next()).thenReturn(true);
        when(lockResultSet.getBoolean(1)).thenReturn(true);

        when(connection.createStatement()).thenReturn(refreshStatement);
        doThrow(new SQLException("Connection reset"))
                .when(refreshStatement).execute("REFRESH MATERIALIZED VIEW CONCURRENTLY mv_org_harvest_summary");

        ResultSet unlockResultSet = mock(ResultSet.class);
        when(connection.prepareStatement("SELECT pg_advisory_unlock(?)")).thenReturn(unlockStmt);
        when(unlockStmt.executeQuery()).thenReturn(unlockResultSet);

        assertThatCode(() -> job.refreshMaterializedView())
                .doesNotThrowAnyException();

        verify(unlockStmt).setLong(1, ADVISORY_LOCK_ID);
        verify(unlockStmt).executeQuery();
    }

    @Test
    @DisplayName("Quando obtenção de conexão falha no pool, não deve propagar exceção")
    void whenPoolConnectionFails_shouldNotRethrow() {
        when(jdbcTemplate.execute(any(ConnectionCallback.class)))
                .thenThrow(new DataAccessException("HikariPool timeout") {});

        assertThatCode(() -> job.refreshMaterializedView())
                .doesNotThrowAnyException();
    }
}
