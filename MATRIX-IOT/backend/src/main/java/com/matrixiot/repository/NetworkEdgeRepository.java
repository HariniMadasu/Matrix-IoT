package com.matrixiot.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.matrixiot.model.NetworkEdge;

@Repository
public interface NetworkEdgeRepository
        extends JpaRepository<NetworkEdge, Long> {

    List<NetworkEdge> findBySourceDeviceId(Long sourceDeviceId);

    List<NetworkEdge> findByTargetDeviceId(Long targetDeviceId);

    List<NetworkEdge> findAllByOrderByObservedAtDesc();

    long countBySourceDeviceId(Long sourceDeviceId);
}