package com.sportstech.programme.jpa.repository.data;

import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleWeekData;

@RepositoryRestResource(exported = false)
public interface UserTrainingProgrammeScheduleWeekDataRepository
		extends SportstechRepository<UserTrainingProgrammeScheduleWeekData, Long> {

}
