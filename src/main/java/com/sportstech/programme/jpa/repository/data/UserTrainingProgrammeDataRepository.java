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

	@Query(value = """
			SELECT EXISTS (
				SELECT id
				FROM training_programme_view
				WHERE user_id = :userId
				  AND status = 'ACTIVE'
				  AND type NOT IN ('MOVE_RECOMMENDED', 'MOVE_NORMAL')
			)
			""", nativeQuery = true)
	boolean userHasActiveNonMoveProgram(@Param("userId") Long userId);

	@Query(value = """
			SELECT EXISTS (
				SELECT id
				FROM training_programme_view
				WHERE user_id = :userId
				  AND status = 'ACTIVE'
				  AND type IN ('MOVE_RECOMMENDED', 'MOVE_NORMAL')
			)
			""", nativeQuery = true)
	boolean userHasActiveMoveProgram(@Param("userId") Long userId);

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
			+ "WHERE tsd.status = 'ACTIVE' AND userdata.user_id = :userId AND userdata.status = 'ACTIVE' AND programme.type NOT IN ('MOVE_RECOMMENDED', 'MOVE_NORMAL')\n"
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
			+ "WHERE tsd.status = 'LOCKED' AND userdata.user_id = :userId AND userdata.status = 'ACTIVE' AND programme.type NOT IN ('MOVE_RECOMMENDED', 'MOVE_NORMAL')\n"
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
			+ "WHERE tsd.status = 'COMPLETED' AND userdata.user_id = :userId AND userdata.status = 'ACTIVE' AND programme.type NOT IN ('MOVE_RECOMMENDED', 'MOVE_NORMAL')\n"
			+ "ORDER BY programme.id desc, week.week desc, day.day desc, ts.activity_order desc LIMIT 1", nativeQuery = true)
	Optional<UserTimeSlotDataDTO> findLastCompletedTimeslotData(@Param("userId") Long userId);

	@Query(value = """
			    SELECT
			        utpsts.id,
			        utpd.id AS userdataid,
			        week.week AS week,
			        utpsw.id AS weekid,
			        day.day AS day,
			        day.rest_day AS restday,
			        utpsd.id AS dayid,
			        tpsts.activity_order AS activityorder,
			        tpsts.activity_type AS activitytype,
			        tpsts.workout_id AS workoutid,
			        utpsts.status
			    FROM user_training_programme_schedule_time_slot_data utpsts
			    JOIN user_training_programme_schedule_day_data utpsd
			        ON utpsts.user_training_prog_day_id = utpsd.id
			    JOIN user_training_programme_schedule_week_data utpsw
			        ON utpsd.user_training_prog_week_id = utpsw.id
			    JOIN user_training_programme_data utpd
			        ON utpsw.user_training_programme_data_id = utpd.id
			    JOIN training_programme_schedule_time_slot tpsts
			        ON utpsts.time_slot_id = tpsts.id
			    JOIN training_programme_schedule_day day
			        ON tpsts.day_id = day.id
			    JOIN training_programme_schedule_week week
			        ON day.week_id = week.id
			    JOIN training_programme programme
			        ON week.programme_id = programme.id
			    WHERE utpsts.status = 'LOCKED'
			    	AND programme.type IN ('MOVE_RECOMMENDED', 'MOVE_NORMAL')
						AND utpd.user_id = :userId
			    	AND  utpd.status = 'ACTIVE'
			    ORDER BY programme.id, week.week, day.day, tpsts.activity_order
			    LIMIT 1
			""", nativeQuery = true)
	Optional<UserTimeSlotDataDTO> findMoveNextLockedTimeslotData(@Param("userId") Long userId);

	@Query(value = """
			SELECT
			    tsd.id,
			    userdata.id AS userdataid,
			    week.week,
			    weekdata.id AS weekid,
			    day.day,
			    day.rest_day AS restday,
			    daydata.id AS dayid,
			    ts.activity_order AS activityorder,
			    ts.activity_type AS activitytype,
			    ts.workout_id AS workoutid,
			    tsd.status
			FROM user_training_programme_schedule_time_slot_data tsd
			JOIN user_training_programme_schedule_day_data daydata
			    ON tsd.user_training_prog_day_id = daydata.id
			JOIN user_training_programme_schedule_week_data weekdata
			    ON daydata.user_training_prog_week_id = weekdata.id
			JOIN user_training_programme_data userdata
			    ON weekdata.user_training_programme_data_id = userdata.id
			JOIN training_programme_schedule_time_slot ts
			    ON tsd.time_slot_id = ts.id
			JOIN training_programme_schedule_day day
			    ON ts.day_id = day.id
			JOIN training_programme_schedule_week week
			    ON day.week_id = week.id
			JOIN training_programme programme
			    ON week.programme_id = programme.id
			WHERE tsd.status = 'COMPLETED'
					AND programme.type IN ('MOVE_RECOMMENDED', 'MOVE_NORMAL')
					AND userdata.user_id = :userId
			    AND  userdata.status = 'ACTIVE'
			ORDER BY
			    programme.id DESC,
			    week.week DESC,
			    day.day DESC,
			    ts.activity_order DESC
			LIMIT 1
			""", nativeQuery = true)
	Optional<UserTimeSlotDataDTO> findMoveLastCompletedTimeslotData(@Param("userId") Long userId);

}
