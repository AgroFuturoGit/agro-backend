package com.ufal.smartagro.adapters.out.persistence.adapter;

import com.ufal.smartagro.adapters.out.persistence.entity.CommunityEntity;
import com.ufal.smartagro.adapters.out.persistence.mapper.CommunityMapper;
import com.ufal.smartagro.adapters.out.persistence.repository.JpaCommunityRepository;
import com.ufal.smartagro.domain.event.OrgHarvestSummaryDirtyEvent;
import com.ufal.smartagro.domain.model.Community;
import com.ufal.smartagro.domain.port.out.CommunityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class CommunityRepositoryImpl implements CommunityRepository {

    private final JpaCommunityRepository jpaRepository;
    private final CommunityMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public Community save(Community community) {
        CommunityEntity entity = mapper.toEntity(community);
        CommunityEntity savedEntity = jpaRepository.save(entity);
        publishDirtyEvent();
        return mapper.toDomain(savedEntity);
    }

    @Override
    public Optional<Community> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Community> findAll() {
        return jpaRepository.findAll().stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<Community> findAllByOrganizationId(UUID organizationId) {
        return jpaRepository.findAllByOrganizationId(organizationId).stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long countByOrganizationId(UUID organizationId) {
        return jpaRepository.countByOrganizationId(organizationId);
    }

    @Override
    public void delete(UUID id) {
        jpaRepository.softDeleteById(id);
        publishDirtyEvent();
    }

    private void publishDirtyEvent() {
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new OrgHarvestSummaryDirtyEvent("communities"));
        }
    }
}
