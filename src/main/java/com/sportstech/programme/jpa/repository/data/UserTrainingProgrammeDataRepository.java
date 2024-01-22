package com.sportstech.programme.jpa.repository.data;

import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import com.sportstech.config.jpa.repository.SportstechRepository;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.programme.jpa.repository.dto.UserTimeSlotDataDTO;

@RepositoryRestResource(exported = false)
public interface UserTrainingProgrammeDataRepository extends SportstechRepository<UserTrainingProgrammeData, Long> {

	@Query(value = "SELECT EXISTS (SELECT id FROM user_training_programme_data WHERE user_id = :userId AND status = 'ACTIVE')", nativeQuery = true)
	boolean userHasActiveProgram(@Param("userId") Long userId);

	@Query(value = "SELECT * FROM user_training_programme_data WHERE user_id = :userId AND status = 'ACTIVE'", nativeQuery = true)
	Optional<UserTrainingProgrammeData> findActiveProgram(@Param("userId") Long userId);

	@Query(value = "SELECT * FROM user_training_programme_data WHERE programme_id = :programmeId AND status = 'ACTIVE' LIMIT 1", nativeQuery = true)
	Optional<UserTrainingProgrammeData> findActiveProgramByProgrammeId(@Param("programmeId") Long programmeId);

	@Query(value = "SELECT tsd.id, userdata.id AS userdataid, week.week, weekdata.id AS weekid, day.day, day.rest_day AS restday, daydata.id AS dayid, ts.activity_order AS activityorder, ts.activity_type AS activitytype, ts.workout_id AS workoutid, tsd.status\n"
			+ "FROM user_training_programme_schedule_time_slot_data tsd\n"
			+ "	JOIN user_training_programme_schedule_day_data  daydata ON tsd.user_training_prog_day_id = daydata.id\n"
			+ "	JOIN user_training_programme_schedule_week_data weekdata ON daydata.user_training_prog_week_id = weekdata.id\n"
			+ "	JOIN user_training_programme_data userdata ON weekdata.user_training_programme_data_id = userdata.id\n"
			+ "	JOIN training_programme_schedule_time_slot ts ON tsd.time_slot_id = ts.id \n"
			+ "	JOIN training_programme_schedule_day day ON ts.day_id = day.id\n"
			+ "	JOIN training_programme_schedule_week week ON day.week_id = week.id\n"
			+ "	JOIN training_programme programme ON week.programme_id = programme.id\n"
			+ "WHERE tsd.status = 'ACTIVE' AND userdata.id = (SELECT id FROM user_training_programme_data WHERE user_id = :userId AND status = 'ACTIVE')\n"
			+ "ORDER BY programme.id, week.week, day.day, ts.activity_order\n" + "LIMIT 1", nativeQuery = true)
	Optional<UserTimeSlotDataDTO> findActiveTimeslotData(@Param("userId") Long userId);

	@Query(value = "SELECT tsd.id, userdata.id AS userdataid, week.week, weekdata.id AS weekid, day.day, day.rest_day AS restday, daydata.id AS dayid, ts.activity_order AS activityorder, ts.activity_type AS activitytype, ts.workout_id AS workoutid, tsd.status\n"
			+ "FROM user_training_programme_schedule_time_slot_data tsd\n"
			+ "	JOIN user_training_programme_schedule_day_data  daydata ON tsd.user_training_prog_day_id = daydata.id\n"
			+ "	JOIN user_training_programme_schedule_week_data weekdata ON daydata.user_training_prog_week_id = weekdata.id\n"
			+ "	JOIN user_training_programme_data userdata ON weekdata.user_training_programme_data_id = userdata.id\n"
			+ "	JOIN training_programme_schedule_time_slot ts ON tsd.time_slot_id = ts.id \n"
			+ "	JOIN training_programme_schedule_day day ON ts.day_id = day.id\n"
			+ "	JOIN training_programme_schedule_week week ON day.week_id = week.id\n"
			+ "	JOIN training_programme programme ON week.programme_id = programme.id\n"
			+ "WHERE tsd.status = 'LOCKED' AND userdata.id = (SELECT id FROM user_training_programme_data WHERE user_id = :userId AND status = 'ACTIVE')\n"
			+ "ORDER BY programme.id, week.week, day.day, ts.activity_order\n" + "LIMIT 1", nativeQuery = true)
	Optional<UserTimeSlotDataDTO> findNextLockedTimeslotData(@Param("userId") Long userId);

	@Query(value = "SELECT tsd.id, userdata.id AS userdataid, week.week, weekdata.id AS weekid, day.day, day.rest_day AS restday, daydata.id AS dayid, ts.activity_order AS activityorder, ts.activity_type AS activitytype, ts.workout_id AS workoutid, tsd.status\n"
			+ "FROM user_training_programme_schedule_time_slot_data tsd\n"
			+ "	JOIN user_training_programme_schedule_day_data  daydata ON tsd.user_training_prog_day_id = daydata.id\n"
			+ "	JOIN user_training_programme_schedule_week_data weekdata ON daydata.user_training_prog_week_id = weekdata.id\n"
			+ "	JOIN user_training_programme_data userdata ON weekdata.user_training_programme_data_id = userdata.id\n"
			+ "	JOIN training_programme_schedule_time_slot ts ON tsd.time_slot_id = ts.id \n"
			+ "	JOIN training_programme_schedule_day day ON ts.day_id = day.id\n"
			+ "	JOIN training_programme_schedule_week week ON day.week_id = week.id\n"
			+ "	JOIN training_programme programme ON week.programme_id = programme.id\n"
			+ "WHERE tsd.status = 'COMPLETED' AND userdata.id = (SELECT id FROM user_training_programme_data WHERE user_id = :userId AND status = 'ACTIVE')\n"
			+ "ORDER BY programme.id desc, week.week desc, day.day desc, ts.activity_order desc LIMIT 1", nativeQuery = true)
	Optional<UserTimeSlotDataDTO> findLastCompletedTimeslotData(@Param("userId") Long userId);

}
