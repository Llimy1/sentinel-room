package com.sentinelroom.incident.persistence.repository;

import com.sentinelroom.incident.persistence.entity.IncidentEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface IncidentEventRepository extends JpaRepository<IncidentEventEntity, UUID> {

    List<IncidentEventEntity> findAllByOrderByOccurredAtDesc();
}
