package com.matrixiot.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.matrixiot.model.TrustAssessment;

@Repository
public interface TrustRepository
        extends JpaRepository<TrustAssessment, Long> {

    List<TrustAssessment>
    findByDeviceIdOrderByAssessedAtDesc(Long deviceId);

    long countByDeviceId(Long deviceId);
}