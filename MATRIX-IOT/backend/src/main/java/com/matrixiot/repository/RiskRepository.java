package com.matrixiot.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.matrixiot.model.RiskAssessment;

@Repository
public interface RiskRepository
        extends JpaRepository<RiskAssessment, Long> {

    List<RiskAssessment> findByDeviceIdOrderByAssessedAtDesc(
            Long deviceId
    );

    List<RiskAssessment> findAllByOrderByAssessedAtDesc();

    long countByDeviceId(Long deviceId);
}
