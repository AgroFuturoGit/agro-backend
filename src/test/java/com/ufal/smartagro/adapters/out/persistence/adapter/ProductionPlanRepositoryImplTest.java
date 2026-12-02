package com.ufal.smartagro.adapters.out.persistence.adapter;

import com.ufal.smartagro.adapters.out.persistence.entity.ProductionPlanEntity;
import com.ufal.smartagro.adapters.out.persistence.mapper.ProductionPlanMapper;
import com.ufal.smartagro.adapters.out.persistence.projection.FarmerPlanSummaryProjection;
import com.ufal.smartagro.adapters.out.persistence.projection.ManagementCommunityCensusProjection;
import com.ufal.smartagro.adapters.out.persistence.projection.ManagementOrgHarvestSummaryProjection;
import com.ufal.smartagro.adapters.out.persistence.projection.TechnicianAssistedFarmerProjection;
import com.ufal.smartagro.adapters.out.persistence.projection.TechnicianPlanSummaryProjection;
import com.ufal.smartagro.adapters.out.persistence.repository.JpaProductionPlanRepository;
import com.ufal.smartagro.domain.event.OrgHarvestSummaryDirtyEvent;
import com.ufal.smartagro.domain.model.FarmerPlanSummary;
import com.ufal.smartagro.domain.model.ManagementCommunityCensusRow;
import com.ufal.smartagro.domain.model.ManagementOrgHarvestSummaryRow;
import com.ufal.smartagro.domain.model.ProductionPlan;
import com.ufal.smartagro.domain.model.TechnicianAssistedFarmerRow;
import com.ufal.smartagro.domain.model.TechnicianPlanSummary;
import com.ufal.smartagro.domain.model.enums.HarvestType;
import com.ufal.smartagro.domain.model.enums.PlanStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductionPlanRepositoryImplTest {

    @Mock
    private JpaProductionPlanRepository jpaRepository;

    @Mock
    private ProductionPlanMapper mapper;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private ProductionPlanRepositoryImpl repository;

    private UUID farmerId;
    private UUID harvestId;
    private UUID planId;
    private UUID cropId;
    private UUID technicianId;
    private UUID communityId;

    @BeforeEach
    void setUp() {
        farmerId = UUID.randomUUID();
        harvestId = UUID.randomUUID();
        planId = UUID.randomUUID();
        cropId = UUID.randomUUID();
        technicianId = UUID.randomUUID();
        communityId = UUID.randomUUID();
    }

    private FarmerPlanSummaryProjection createProjection(
            UUID planId, UUID cropId, String cropName, String cropVariety,
            String harvestType, String unit, String status, String locationDescription,
            BigDecimal plantedAreaHa, BigDecimal targetKg, BigDecimal realizedKg, BigDecimal pendingKg,
            LocalDate plantingDate, LocalDate harvestStart, LocalDate harvestEnd, LocalDate lastExecutionDate
    ) {
        return new FarmerPlanSummaryProjection() {
            @Override public UUID getPlanId() { return planId; }
            @Override public UUID getCropId() { return cropId; }
            @Override public String getCropName() { return cropName; }
            @Override public String getCropVariety() { return cropVariety; }
            @Override public String getHarvestType() { return harvestType; }
            @Override public String getUnit() { return unit; }
            @Override public String getStatus() { return status; }
            @Override public String getLocationDescription() { return locationDescription; }
            @Override public BigDecimal getPlantedAreaHa() { return plantedAreaHa; }
            @Override public BigDecimal getTargetKg() { return targetKg; }
            @Override public BigDecimal getRealizedKg() { return realizedKg; }
            @Override public BigDecimal getPendingKg() { return pendingKg; }
            @Override public LocalDate getPlantingDate() { return plantingDate; }
            @Override public LocalDate getExpectedHarvestStart() { return harvestStart; }
            @Override public LocalDate getExpectedHarvestEnd() { return harvestEnd; }
            @Override public LocalDate getLastExecutionDate() { return lastExecutionDate; }
        };
    }

    @Test
    @DisplayName("findPlanSummariesByFarmer: deve mapear campos da projeção para FarmerPlanSummary")
    void findPlanSummariesByFarmer_deveMapearCamposCorretamente() {
        FarmerPlanSummaryProjection projection = createProjection(
                planId,
                cropId,
                "Milho",
                "Híbrido",
                "SINGLE",
                "KG",
                "ACTIVE",
                "Talhão Sul",
                new BigDecimal("5.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("7500.00"),
                new BigDecimal("500.00"),
                LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 7, 1),
                LocalDate.of(2026, 6, 20)
        );

        when(jpaRepository.findPlanSummariesByFarmer(farmerId, harvestId, false))
                .thenReturn(List.of(projection));

        List<FarmerPlanSummary> summaries = repository.findPlanSummariesByFarmer(farmerId, harvestId);

        assertThat(summaries).hasSize(1);
        FarmerPlanSummary summary = summaries.get(0);
        assertThat(summary.planId()).isEqualTo(planId);
        assertThat(summary.cropId()).isEqualTo(cropId);
        assertThat(summary.cropName()).isEqualTo("Milho");
        assertThat(summary.cropVariety()).isEqualTo("Híbrido");
        assertThat(summary.harvestType()).isEqualTo(HarvestType.SINGLE);
        assertThat(summary.unit()).isEqualTo("KG");
        assertThat(summary.status()).isEqualTo(PlanStatus.ACTIVE);
        assertThat(summary.locationDescription()).isEqualTo("Talhão Sul");
        assertThat(summary.plantedAreaHa()).isEqualByComparingTo("5.00");
        assertThat(summary.targetKg()).isEqualByComparingTo("10000.00");
        assertThat(summary.realizedKg()).isEqualByComparingTo("7500.00");
        assertThat(summary.pendingKg()).isEqualByComparingTo("500.00");
        assertThat(summary.plantingDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(summary.expectedHarvestStart()).isEqualTo(LocalDate.of(2026, 6, 1));
        assertThat(summary.expectedHarvestEnd()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(summary.lastExecutionDate()).isEqualTo(LocalDate.of(2026, 6, 20));
    }

    @Test
    @DisplayName("findPlanSummariesByFarmer: deve tratar valores nulos e inválidos com fallback seguro (SINGLE, KG, PLANNED)")
    void findPlanSummariesByFarmer_deveTratarNulosEInvalidosComFallback() {
        FarmerPlanSummaryProjection projection = createProjection(
                planId,
                cropId,
                "Mandioca",
                null,
                null, // harvestType nulo -> fallback para SINGLE
                null, // unit nula -> fallback para KG
                null, // status nulo -> fallback para PLANNED
                null,
                new BigDecimal("2.00"),
                null, // targetKg nulo
                null, // realizedKg nulo
                null, // pendingKg nulo
                null,
                null,
                null,
                null
        );

        when(jpaRepository.findPlanSummariesByFarmer(farmerId, null, true))
                .thenReturn(List.of(projection));

        List<FarmerPlanSummary> summaries = repository.findPlanSummariesByFarmer(farmerId, null, true);

        assertThat(summaries).hasSize(1);
        FarmerPlanSummary summary = summaries.get(0);
        assertThat(summary.harvestType()).isEqualTo(HarvestType.SINGLE);
        assertThat(summary.unit()).isEqualTo("KG");
        assertThat(summary.status()).isEqualTo(PlanStatus.PLANNED);
        assertThat(summary.targetKg()).isEqualTo(BigDecimal.ZERO);
        assertThat(summary.realizedKg()).isEqualTo(BigDecimal.ZERO);
        assertThat(summary.pendingKg()).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("save: deve mapear entidade e persistir plano")
    void save_deveMapearEPersistir() {
        ProductionPlan plan = mock(ProductionPlan.class);
        ProductionPlanEntity entity = new ProductionPlanEntity();
        when(mapper.toEntity(plan)).thenReturn(entity);
        when(jpaRepository.save(entity)).thenReturn(entity);
        when(mapper.toDomain(entity)).thenReturn(plan);

        ProductionPlan saved = repository.save(plan);

        assertThat(saved).isEqualTo(plan);
        verify(jpaRepository).save(entity);
    }

    @Test
    @DisplayName("findById: deve retornar plano quando existir")
    void findById_quandoExistir_deveRetornarPlano() {
        ProductionPlan plan = mock(ProductionPlan.class);
        ProductionPlanEntity entity = new ProductionPlanEntity();
        when(jpaRepository.findById(planId)).thenReturn(Optional.of(entity));
        when(mapper.toDomain(entity)).thenReturn(plan);

        Optional<ProductionPlan> result = repository.findById(planId);

        assertThat(result).contains(plan);
    }

    @Test
    @DisplayName("findAllByFarmerId: deve retornar lista mapeada")
    void findAllByFarmerId_deveRetornarListaMapeada() {
        ProductionPlan plan = mock(ProductionPlan.class);
        ProductionPlanEntity entity = new ProductionPlanEntity();
        when(jpaRepository.findAllByFarmerId(farmerId)).thenReturn(List.of(entity));
        when(mapper.toDomain(entity)).thenReturn(plan);

        List<ProductionPlan> result = repository.findAllByFarmerId(farmerId);

        assertThat(result).containsExactly(plan);
    }

    @Test
    @DisplayName("delete: deve invocar softDeleteById no repository JPA")
    void delete_deveInvocarSoftDelete() {
        repository.delete(planId);

        verify(jpaRepository).softDeleteById(planId);
    }

    private TechnicianAssistedFarmerProjection createAssistedFarmerProjection(
            UUID communityId, String communityName, UUID farmerId, String farmerName, Boolean isCompliant
    ) {
        return new TechnicianAssistedFarmerProjection() {
            @Override public UUID getCommunityId() { return communityId; }
            @Override public String getCommunityName() { return communityName; }
            @Override public UUID getFarmerId() { return farmerId; }
            @Override public String getFarmerName() { return farmerName; }
            @Override public Boolean getIsCompliant() { return isCompliant; }
        };
    }

    private TechnicianPlanSummaryProjection createTechnicianPlanProjection(
            UUID planId, UUID farmerId, String farmerName, UUID communityId, String communityName,
            UUID cropId, String cropName, String cropVariety, String harvestType, String unit, String status,
            BigDecimal plantedAreaHa, BigDecimal targetKg, BigDecimal realizedKg, BigDecimal pendingKg,
            Long pendingExecutionsCount, LocalDate plantingDate, LocalDate harvestStart, LocalDate harvestEnd,
            LocalDate lastExecutionDate
    ) {
        return new TechnicianPlanSummaryProjection() {
            @Override public UUID getPlanId() { return planId; }
            @Override public UUID getFarmerId() { return farmerId; }
            @Override public String getFarmerName() { return farmerName; }
            @Override public UUID getCommunityId() { return communityId; }
            @Override public String getCommunityName() { return communityName; }
            @Override public UUID getCropId() { return cropId; }
            @Override public String getCropName() { return cropName; }
            @Override public String getCropVariety() { return cropVariety; }
            @Override public String getHarvestType() { return harvestType; }
            @Override public String getUnit() { return unit; }
            @Override public String getStatus() { return status; }
            @Override public BigDecimal getPlantedAreaHa() { return plantedAreaHa; }
            @Override public BigDecimal getTargetKg() { return targetKg; }
            @Override public BigDecimal getRealizedKg() { return realizedKg; }
            @Override public BigDecimal getPendingKg() { return pendingKg; }
            @Override public Long getPendingExecutionsCount() { return pendingExecutionsCount; }
            @Override public LocalDate getPlantingDate() { return plantingDate; }
            @Override public LocalDate getExpectedHarvestStart() { return harvestStart; }
            @Override public LocalDate getExpectedHarvestEnd() { return harvestEnd; }
            @Override public LocalDate getLastExecutionDate() { return lastExecutionDate; }
        };
    }

    @Test
    @DisplayName("findAssistedFarmersByTechnician: deve mapear projeção para TechnicianAssistedFarmerRow")
    void findAssistedFarmersByTechnician_deveMapearCamposCorretamente() {
        TechnicianAssistedFarmerProjection projection = createAssistedFarmerProjection(
                communityId, "Comunidade São José", farmerId, "Severino", true
        );

        when(jpaRepository.findAssistedFarmersByTechnician(technicianId, communityId))
                .thenReturn(List.of(projection));

        List<TechnicianAssistedFarmerRow> result = repository.findAssistedFarmersByTechnician(technicianId, communityId);

        assertThat(result).hasSize(1);
        TechnicianAssistedFarmerRow row = result.get(0);
        assertThat(row.communityId()).isEqualTo(communityId);
        assertThat(row.communityName()).isEqualTo("Comunidade São José");
        assertThat(row.farmerId()).isEqualTo(farmerId);
        assertThat(row.farmerName()).isEqualTo("Severino");
        assertThat(row.isCompliant()).isTrue();
    }

    @Test
    @DisplayName("findPlanSummariesByTechnician: deve mapear todos os campos da projeção para TechnicianPlanSummary")
    void findPlanSummariesByTechnician_deveMapearCamposCorretamente() {
        TechnicianPlanSummaryProjection projection = createTechnicianPlanProjection(
                planId, farmerId, "Severino", communityId, "Comunidade São José",
                cropId, "Tomate", "Cereja", "CONTINUOUS", "CX", "ACTIVE",
                new BigDecimal("3.50"), new BigDecimal("7000.00"), new BigDecimal("4200.00"), new BigDecimal("500.00"),
                3L, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 8, 1),
                LocalDate.of(2026, 5, 20)
        );

        when(jpaRepository.findPlanSummariesByTechnician(technicianId, communityId, cropId, harvestId, true))
                .thenReturn(List.of(projection));

        List<TechnicianPlanSummary> summaries = repository.findPlanSummariesByTechnician(
                technicianId, communityId, cropId, harvestId, true
        );

        assertThat(summaries).hasSize(1);
        TechnicianPlanSummary summary = summaries.get(0);
        assertThat(summary.planId()).isEqualTo(planId);
        assertThat(summary.farmerId()).isEqualTo(farmerId);
        assertThat(summary.farmerName()).isEqualTo("Severino");
        assertThat(summary.communityId()).isEqualTo(communityId);
        assertThat(summary.communityName()).isEqualTo("Comunidade São José");
        assertThat(summary.cropId()).isEqualTo(cropId);
        assertThat(summary.cropName()).isEqualTo("Tomate");
        assertThat(summary.cropVariety()).isEqualTo("Cereja");
        assertThat(summary.harvestType()).isEqualTo(HarvestType.CONTINUOUS);
        assertThat(summary.unit()).isEqualTo("CX");
        assertThat(summary.status()).isEqualTo(PlanStatus.ACTIVE);
        assertThat(summary.plantedAreaHa()).isEqualByComparingTo("3.50");
        assertThat(summary.targetKg()).isEqualByComparingTo("7000.00");
        assertThat(summary.realizedKg()).isEqualByComparingTo("4200.00");
        assertThat(summary.pendingKg()).isEqualByComparingTo("500.00");
        assertThat(summary.pendingExecutionsCount()).isEqualTo(3L);
        assertThat(summary.plantingDate()).isEqualTo(LocalDate.of(2026, 1, 15));
        assertThat(summary.expectedHarvestStart()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(summary.expectedHarvestEnd()).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(summary.lastExecutionDate()).isEqualTo(LocalDate.of(2026, 5, 20));
    }

    @Test
    @DisplayName("findPlanSummariesByTechnician: deve aplicar fallbacks seguros quando valores forem nulos ou inválidos")
    void findPlanSummariesByTechnician_deveAplicarFallbacks() {
        TechnicianPlanSummaryProjection projection = createTechnicianPlanProjection(
                planId, farmerId, "Severino", communityId, "Comunidade São José",
                cropId, "Feijão", null, null, null, null,
                null, null, null, null,
                null, null, null, null, null
        );

        when(jpaRepository.findPlanSummariesByTechnician(technicianId, null, null, null, false))
                .thenReturn(List.of(projection));

        List<TechnicianPlanSummary> summaries = repository.findPlanSummariesByTechnician(
                technicianId, null, null, null
        );

        assertThat(summaries).hasSize(1);
        TechnicianPlanSummary summary = summaries.get(0);
        assertThat(summary.harvestType()).isEqualTo(HarvestType.SINGLE);
        assertThat(summary.unit()).isEqualTo("KG");
        assertThat(summary.status()).isEqualTo(PlanStatus.PLANNED);
        assertThat(summary.plantedAreaHa()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.targetKg()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.realizedKg()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.pendingKg()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.pendingExecutionsCount()).isZero();
    }

    @Test
    @DisplayName("findCommunityCensus: deve mapear campos da projeção para ManagementCommunityCensusRow")
    void findCommunityCensus_deveMapearCamposCorretamente() {
        UUID organizationId = UUID.randomUUID();
        ManagementCommunityCensusProjection projection = new ManagementCommunityCensusProjection() {
            @Override public UUID getOrganizationId() { return organizationId; }
            @Override public String getOrganizationName() { return "COOPAFAL"; }
            @Override public UUID getCommunityId() { return communityId; }
            @Override public String getCommunityName() { return "Comunidade São José"; }
            @Override public Long getActiveFarmersCount() { return 18L; }
            @Override public Long getCompliantFarmersCount() { return 17L; }
        };

        when(jpaRepository.findCommunityCensus(organizationId, communityId))
                .thenReturn(List.of(projection));

        List<ManagementCommunityCensusRow> result = repository.findCommunityCensus(organizationId, communityId);

        assertThat(result).hasSize(1);
        ManagementCommunityCensusRow row = result.get(0);
        assertThat(row.organizationId()).isEqualTo(organizationId);
        assertThat(row.organizationName()).isEqualTo("COOPAFAL");
        assertThat(row.communityId()).isEqualTo(communityId);
        assertThat(row.communityName()).isEqualTo("Comunidade São José");
        assertThat(row.activeFarmersCount()).isEqualTo(18L);
        assertThat(row.compliantFarmersCount()).isEqualTo(17L);
    }

    @Test
    @DisplayName("findCommunityCensus: deve aplicar fallback para contagens nulas")
    void findCommunityCensus_deveAplicarFallbackNulos() {
        UUID organizationId = UUID.randomUUID();
        ManagementCommunityCensusProjection projection = new ManagementCommunityCensusProjection() {
            @Override public UUID getOrganizationId() { return organizationId; }
            @Override public String getOrganizationName() { return "COOPAFAL"; }
            @Override public UUID getCommunityId() { return communityId; }
            @Override public String getCommunityName() { return "Comunidade São José"; }
            @Override public Long getActiveFarmersCount() { return null; }
            @Override public Long getCompliantFarmersCount() { return null; }
        };

        when(jpaRepository.findCommunityCensus(organizationId, null))
                .thenReturn(List.of(projection));

        List<ManagementCommunityCensusRow> result = repository.findCommunityCensus(organizationId, null);

        assertThat(result).hasSize(1);
        ManagementCommunityCensusRow row = result.get(0);
        assertThat(row.activeFarmersCount()).isZero();
        assertThat(row.compliantFarmersCount()).isZero();
    }

    @Test
    @DisplayName("findManagementHarvestSummary: deve mapear campos da projeção para ManagementOrgHarvestSummaryRow")
    void findManagementHarvestSummary_deveMapearCamposCorretamente() {
        UUID organizationId = UUID.randomUUID();
        LocalDate lastExec = LocalDate.of(2026, 9, 15);
        ManagementOrgHarvestSummaryProjection projection = new ManagementOrgHarvestSummaryProjection() {
            @Override public UUID getOrganizationId() { return organizationId; }
            @Override public String getOrganizationName() { return "COOPAFAL"; }
            @Override public UUID getCommunityId() { return communityId; }
            @Override public String getCommunityName() { return "Comunidade São José"; }
            @Override public UUID getCropId() { return cropId; }
            @Override public String getCropName() { return "Mandioca"; }
            @Override public String getCropVariety() { return "Branca"; }
            @Override public String getUnit() { return "TONELADA"; }
            @Override public UUID getHarvestId() { return harvestId; }
            @Override public Long getPlanCount() { return 25L; }
            @Override public Long getFarmerCount() { return 15L; }
            @Override public BigDecimal getPlantedAreaHa() { return new BigDecimal("50.00"); }
            @Override public BigDecimal getTargetKg() { return new BigDecimal("100000.00"); }
            @Override public BigDecimal getRealizedKg() { return new BigDecimal("85000.00"); }
            @Override public LocalDate getLastExecutionDate() { return lastExec; }
        };

        when(jpaRepository.findManagementHarvestSummary(organizationId, communityId, harvestId))
                .thenReturn(List.of(projection));

        List<ManagementOrgHarvestSummaryRow> result = repository.findManagementHarvestSummary(organizationId, communityId, harvestId);

        assertThat(result).hasSize(1);
        ManagementOrgHarvestSummaryRow row = result.get(0);
        assertThat(row.organizationId()).isEqualTo(organizationId);
        assertThat(row.organizationName()).isEqualTo("COOPAFAL");
        assertThat(row.communityId()).isEqualTo(communityId);
        assertThat(row.communityName()).isEqualTo("Comunidade São José");
        assertThat(row.cropId()).isEqualTo(cropId);
        assertThat(row.cropName()).isEqualTo("Mandioca");
        assertThat(row.cropVariety()).isEqualTo("Branca");
        assertThat(row.unit()).isEqualTo("TONELADA");
        assertThat(row.harvestId()).isEqualTo(harvestId);
        assertThat(row.planCount()).isEqualTo(25L);
        assertThat(row.farmerCount()).isEqualTo(15L);
        assertThat(row.plantedAreaHa()).isEqualByComparingTo("50.00");
        assertThat(row.targetKg()).isEqualByComparingTo("100000.00");
        assertThat(row.realizedKg()).isEqualByComparingTo("85000.00");
        assertThat(row.lastExecutionDate()).isEqualTo(lastExec);
    }

    @Test
    @DisplayName("findManagementHarvestSummary: deve aplicar fallbacks para campos nulos")
    void findManagementHarvestSummary_deveAplicarFallbacks() {
        UUID organizationId = UUID.randomUUID();
        ManagementOrgHarvestSummaryProjection projection = new ManagementOrgHarvestSummaryProjection() {
            @Override public UUID getOrganizationId() { return organizationId; }
            @Override public String getOrganizationName() { return "COOPAFAL"; }
            @Override public UUID getCommunityId() { return communityId; }
            @Override public String getCommunityName() { return "Comunidade São José"; }
            @Override public UUID getCropId() { return cropId; }
            @Override public String getCropName() { return "Milho"; }
            @Override public String getCropVariety() { return null; }
            @Override public String getUnit() { return null; }
            @Override public UUID getHarvestId() { return harvestId; }
            @Override public Long getPlanCount() { return null; }
            @Override public Long getFarmerCount() { return null; }
            @Override public BigDecimal getPlantedAreaHa() { return null; }
            @Override public BigDecimal getTargetKg() { return null; }
            @Override public BigDecimal getRealizedKg() { return null; }
            @Override public LocalDate getLastExecutionDate() { return null; }
        };

        when(jpaRepository.findManagementHarvestSummary(organizationId, null, null))
                .thenReturn(List.of(projection));

        List<ManagementOrgHarvestSummaryRow> result = repository.findManagementHarvestSummary(organizationId, null, null);

        assertThat(result).hasSize(1);
        ManagementOrgHarvestSummaryRow row = result.get(0);
        assertThat(row.unit()).isEqualTo("KG");
        assertThat(row.planCount()).isZero();
        assertThat(row.farmerCount()).isZero();
        assertThat(row.plantedAreaHa()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(row.targetKg()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(row.realizedKg()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(row.lastExecutionDate()).isNull();
    }

    @Test
    @DisplayName("save e delete: devem publicar evento OrgHarvestSummaryDirtyEvent('production_plans')")
    void saveAndDelete_devemPublicarDirtyEvent() {
        ProductionPlan domainPlan = mock(ProductionPlan.class);
        ProductionPlanEntity entityPlan = mock(ProductionPlanEntity.class);
        when(mapper.toEntity(domainPlan)).thenReturn(entityPlan);
        when(jpaRepository.save(entityPlan)).thenReturn(entityPlan);
        when(mapper.toDomain(entityPlan)).thenReturn(domainPlan);

        repository.save(domainPlan);
        repository.delete(planId);

        verify(eventPublisher, times(2)).publishEvent(new OrgHarvestSummaryDirtyEvent("production_plans"));
    }
}
