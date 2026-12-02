package com.ufal.smartagro.application.service.analytics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

@Component
public class RefreshOrgHarvestSummaryJob {

    private static final Logger log = LoggerFactory.getLogger(RefreshOrgHarvestSummaryJob.class);
    static final long ADVISORY_LOCK_ID = 88234710293847L;

    private final JdbcTemplate jdbcTemplate;

    public RefreshOrgHarvestSummaryJob(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(fixedDelayString = "${app.analytics.refresh.interval-ms:300000}")
    public void refreshMaterializedView() {
        try {
            jdbcTemplate.execute((ConnectionCallback<Void>) this::refreshOnSingleConnection);
        } catch (Exception ex) {
            log.error("Erro ao obter conexão para refresh da mv_org_harvest_summary: {}", ex.getMessage(), ex);
        }
    }

    private Void refreshOnSingleConnection(Connection connection) throws SQLException {
        if (!tryAdvisoryLock(connection)) {
            log.debug("Outra instância já está atualizando a view materializada. Ciclo ignorado.");
            return null;
        }

        long start = System.currentTimeMillis();
        try (Statement stmt = connection.createStatement()) {
            log.info("Iniciando REFRESH MATERIALIZED VIEW CONCURRENTLY mv_org_harvest_summary...");
            stmt.execute("REFRESH MATERIALIZED VIEW CONCURRENTLY mv_org_harvest_summary");
            log.info(
                    "Refresh da mv_org_harvest_summary concluído com sucesso em {} ms.",
                    System.currentTimeMillis() - start);
        } catch (Exception ex) {
            log.error("Erro durante o refresh concorrente da mv_org_harvest_summary: {}", ex.getMessage(), ex);
        } finally {
            unlockAdvisoryLock(connection);
        }
        return null;
    }

    private boolean tryAdvisoryLock(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
            ps.setLong(1, ADVISORY_LOCK_ID);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    private void unlockAdvisoryLock(Connection connection) {
        try (PreparedStatement ps = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
            ps.setLong(1, ADVISORY_LOCK_ID);
            try (ResultSet ignored = ps.executeQuery()) {
                // consome resultado para liberar o lock de sessão na mesma conexão
            }
        } catch (SQLException ex) {
            log.warn("Não foi possível liberar advisory lock da mv_org_harvest_summary: {}", ex.getMessage());
        }
    }
}
