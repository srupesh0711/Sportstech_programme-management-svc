package com.sportstech.programme.jpa.repository.view;

import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.view.UserTrainingProgramme;

@RepositoryRestResource(exported = false)
public interface UserTrainingProgrammeViewRepository extends SportstechRepository<UserTrainingProgramme, Long> {

	@Query(value = "SELECT EXISTS (SELECT id FROM training_programme_view WHERE user_id = :userId AND status = 'ACTIVE')", nativeQuery = true)
	boolean userHasActiveProgram(@Param("userId") Long userId);

	@Query(value = "SELECT * FROM training_programme_view WHERE user_id = :userId AND status = 'ACTIVE'", nativeQuery = true)
	Optional<UserTrainingProgramme> findActiveProgram(@Param("userId") Long userId);

}
