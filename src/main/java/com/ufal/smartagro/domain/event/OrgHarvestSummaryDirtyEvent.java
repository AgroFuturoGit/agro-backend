package com.ufal.smartagro.domain.event;

/**
 * Evento disparado quando uma entidade que compõe a visão materializada
 * {@code mv_org_harvest_summary} sofre alteração ou exclusão.
 */
public record OrgHarvestSummaryDirtyEvent(String sourceTable) {
}
