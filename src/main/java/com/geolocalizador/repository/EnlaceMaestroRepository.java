package com.geolocalizador.repository;

import com.geolocalizador.model.EnlaceMaestro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnlaceMaestroRepository extends JpaRepository<EnlaceMaestro, Long> {

    Optional<EnlaceMaestro> findByToken(String token);

    List<EnlaceMaestro> findAllByOrderByFechaCreacionDesc();
}
