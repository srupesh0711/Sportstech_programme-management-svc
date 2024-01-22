package com.sportstech.programme.jpa.repository.data;

import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleTimeSlotData;

@RepositoryRestResource(exported = false)
public interface UserTrainingProgrammeScheduleTimeSlotDataRepository
		extends SportstechRepository<UserTrainingProgrammeScheduleTimeSlotData, Long> {

	@Query(value = "SELECT * FROM user_training_programme_schedule_time_slot_data WHERE user_id = :userId AND status = 'ACTIVE'", nativeQuery = true)
	Optional<UserTrainingProgrammeScheduleTimeSlotData> findActiveProgram(@Param("userId") Long userId);

}
