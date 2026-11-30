package com.devsage.evaluation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface EvalRunRepository extends JpaRepository<EvalRun, Long> {
    List<EvalRun> findAllByOrderByStartedAtDesc();
    boolean existsByStatus(EvalRun.Status status);
}

interface EvalResultRepository extends JpaRepository<EvalResult, Long> {
    List<EvalResult> findByRunIdOrderByIdAsc(Long runId);
}
