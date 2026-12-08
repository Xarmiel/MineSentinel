package com.sentinelmine.repository;

import com.sentinelmine.entity.RegistroAccion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RegistroAccionRepository extends JpaRepository<RegistroAccion, Long> {

    List<RegistroAccion> findTop200ByOrderByFechaHoraDesc();
}
