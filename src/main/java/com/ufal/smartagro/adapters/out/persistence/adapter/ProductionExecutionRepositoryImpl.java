package com.ufal.smartagro.adapters.out.persistence.adapter;

import com.ufal.smartagro.adapters.out.persistence.mapper.ProductionExecutionMapper;
import com.ufal.smartagro.adapters.out.persistence.repository.JpaProductionExecutionRepository;
import com.ufal.smartagro.domain.event.OrgHarvestSummaryDirtyEvent;
import com.ufal.smartagro.domain.model.ProductionExecution;
import com.ufal.smartagro.domain.port.out.ProductionExecutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ProductionExecutionRepositoryImpl implements ProductionExecutionRepository {

    private final JpaProductionExecutionRepository jpaRepository;
    private final ProductionExecutionMapper productionExecutionMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public ProductionExecution save(ProductionExecution productionExecution) {
        var entity = productionExecutionMapper.toEntity(productionExecution);
        var savedEntity = jpaRepository.save(entity);
        publishDirtyEvent();
        return productionExecutionMapper.toDomain(savedEntity);
    }

    @Override
    public Optional<ProductionExecution> findById(UUID id) {
        return jpaRepository.findById(id).map(productionExecutionMapper::toDomain);
    }

    @Override
    public List<ProductionExecution> findAllByProductionPlanId(UUID planId) {
        return jpaRepository.findAllByProductionPlanId(planId).stream()
                .map(productionExecutionMapper::toDomain)
                .toList();
    }

    @Override
    public List<ProductionExecution> findAllByProductionPlanIdIn(Collection<UUID> planIds) {
        if (planIds == null || planIds.isEmpty()) {
            return Collections.emptyList();
        }
        return jpaRepository.findAllByProductionPlanIdIn(planIds).stream()
                .map(productionExecutionMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<ProductionExecution> findByPlanIdAndClientId(UUID planId, UUID clientId) {
        return jpaRepository.findByProductionPlanIdAndClientId(planId, clientId)
                .map(productionExecutionMapper::toDomain);
    }

    @Override
    public long countByProductionPlanId(UUID planId) {
        return jpaRepository.countByProductionPlanId(planId);
    }

    @Override
    public void delete(UUID id) {
        jpaRepository.softDeleteById(id);
        publishDirtyEvent();
    }

    private void publishDirtyEvent() {
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new OrgHarvestSummaryDirtyEvent("production_executions"));
        }
    }
}
