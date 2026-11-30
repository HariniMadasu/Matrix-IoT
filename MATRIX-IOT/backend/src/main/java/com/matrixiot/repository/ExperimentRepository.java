
package com.matrixiot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.matrixiot.model.ExperimentRun;

@Repository
public interface ExperimentRepository
        extends JpaRepository<ExperimentRun, Long> {
}

