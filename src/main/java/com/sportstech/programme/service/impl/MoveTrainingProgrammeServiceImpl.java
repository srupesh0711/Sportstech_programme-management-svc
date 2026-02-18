package com.sportstech.programme.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import com.sportstech.config.exception.SportstechException;
import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.TrainingProgrammeScheduleDay;
import com.sportstech.model.programme.TrainingProgrammeScheduleTimeSlot;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleDayData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleTimeSlotData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleWeekData;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.model.user.User;
import com.sportstech.model.workout.Workout;
import com.sportstech.model.workout.kafka.WorkoutSessionCompletedEventData;
import com.sportstech.model.workout.move.MoveWorkoutConfig;
import com.sportstech.programme.controller.dto.MoveDefaultProgrammeScore;
import com.sportstech.programme.controller.dto.TrainingProgrammeListMobileDTO;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.programme.jpa.repository.data.TrainingProgrammeScheduleDayRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleDayDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleTimeSlotDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleWeekDataRepository;
import com.sportstech.programme.jpa.repository.dto.ActiveProgrammeWithScoreDTO;
import com.sportstech.programme.jpa.repository.dto.ProgrammeWeekDayProjection;
import com.sportstech.programme.jpa.repository.dto.UserTimeSlotDataDTO;
import com.sportstech.programme.jpa.repository.dto.WorkoutPositionProjection;
import com.sportstech.programme.jpa.repository.view.UserTrainingProgrammeViewRepository;
import com.sportstech.programme.service.MoveTrainingProgrammeService;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;
import com.sportstech.programme.service.util.MoveCapConfig;
import com.sportstech.programme.service.util.MoveProgrammeDefaultScoreConfig;
import com.sportstech.programme.service.util.MoveProgrammeProgressScalingRule;
import com.sportstech.programme.service.util.MoveTrainingProgrammeUtil;
import com.sportstech.programme.service.util.NotificationUtil;
import com.sportstech.programme.service.util.dto.MoveCapConfiguration;
import com.sportstech.programme.service.util.dto.MoveProgrammeDefaultScore;
import com.sportstech.programme.service.util.dto.MoveProgrammeProgressScalingRuleDTO;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class MoveTrainingProgrammeServiceImpl implements MoveTrainingProgrammeService {

	final private String ACTIVE = "ACTIVE";

	final private String COMPLETED = "COMPLETED";

	final private String CANCELLED = "CANCELLED";

	final private String WORKOUT = "WORKOUT";

	final private String REST = "REST";

	final private String NEW = "NEW";

	private final MoveProgrammeDefaultScoreConfig defaultProgrammeConfig;

	private final MoveCapConfig moveCapConfig;

	private final MoveProgrammeProgressScalingRule weekProgress;

	private final UserTrainingProgrammeDataService userTrainingProgrammeDataService;

	private final MoveTrainingProgrammeUtil moveTrainingProgrammeUtil;

	private final TrainingProgrammeRepository trainingProgrammeRepository;

	private final TrainingProgrammeScheduleDayRepository trainingProgrammeScheduleDayRepository;

	private final UserTrainingProgrammeDataRepository programmeDataRepository;

	private final UserTrainingProgrammeViewRepository trainingProgrammeViewRepository;

	private final UserTrainingProgrammeScheduleWeekDataRepository weekDataRepository;

	private final UserTrainingProgrammeScheduleDayDataRepository dayDataRepository;

	private final UserTrainingProgrammeScheduleTimeSlotDataRepository timeSlotDataRepository;

	private final NotificationUtil notificationUtil;

	private final ExecutorService executor = Executors.newFixedThreadPool(4);

	@Value("${workout.config.warmup.duration}")
	private Long warmupDuration;

	@Value("${workout.config.cooldown.duration}")
	private Long cooldownDuration;

	@Override
	@SuppressWarnings("unchecked")
	public TrainingProgrammeListMobileDTO ListTrainingProgrammes(SptRsqlArgs args) {

		Long userId = AuthUtil.getUserPrincipal().getUserId();
		Page<TrainingProgramme> trainingProgramme = null;

		UserTrainingProgramme activeTrainingProgramme = trainingProgrammeViewRepository.findActiveSmoveProgram(userId)
				.orElse(null);

		// Combine Specifications
		Specification<TrainingProgramme> isPublished = (root, query, builder) -> builder.equal(root.get("published"), true);
		Specification<TrainingProgramme> forUserId = (root, query, builder) -> builder.equal(root.get("userId"), userId);
		Specification<TrainingProgramme> typeIsMoveRecommended = (root, query, builder) -> builder.equal(root.get("type"),
				"MOVE_RECOMMENDED");
		Specification<TrainingProgramme> typeIsMoveNormal = (root, query, builder) -> builder.equal(root.get("type"),
				"MOVE_NORMAL");

		if (Objects.nonNull(activeTrainingProgramme)) {
			populateStats(activeTrainingProgramme);
			Specification<TrainingProgramme> withoutActive = (root, query, builder) -> builder.notEqual(root.get("id"),
					activeTrainingProgramme.getTrainingProgrammeId());

			if (StringUtils.isNotBlank(args.getSearch())) {
				trainingProgramme = trainingProgrammeRepository.findAll(
						isPublished.and(withoutActive).and(forUserId).and((Specification<TrainingProgramme>) args.getSpec()),
						args.getPageable());
				log.info("active trainingProgramme with search {}", trainingProgramme.getTotalElements());
			} else {
				trainingProgramme = trainingProgrammeRepository.findAll(
						isPublished.and(withoutActive).and(forUserId).and((typeIsMoveRecommended).or(typeIsMoveNormal)),
						args.getPageable());
				log.info("active trainingProgramme without search {}", trainingProgramme.getTotalElements());
			}
		} else {
			if (StringUtils.isNotBlank(args.getSearch())) {
				trainingProgramme = trainingProgrammeRepository.findAll(
						isPublished.and(forUserId).and((Specification<TrainingProgramme>) args.getSpec()), args.getPageable());

				log.info("active trainingProgramme with search {}", trainingProgramme.getTotalElements());

			} else {
				trainingProgramme = trainingProgrammeRepository
						.findAll(isPublished.and(forUserId).and((typeIsMoveRecommended).or(typeIsMoveNormal)), args.getPageable());
				log.info("active trainingProgramme without search {}", trainingProgramme.getTotalElements());

			}
		}

		return TrainingProgrammeListMobileDTO.builder().activeProgramme(activeTrainingProgramme)
				.trainingProgrammes(trainingProgramme).build();
	}

	@Transactional
	@Override
	public String cancelProgramme(Long userTrainingProgrammeDataId) {
		UserTrainingProgrammeData userTrainingProgrammeData = programmeDataRepository.findById(userTrainingProgrammeDataId)
				.orElseThrow(() -> new ResourceNotFoundException("User Training Programme Data not found"));
		cancelProgram(userTrainingProgrammeData);
		// notificationUtil.deleteMissedSessionNotificationSchedule(userTrainingProgrammeData);
		return "Cancelled successfully";
	}

	@Override
	public String cancelCurrentProgramme() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		UserTrainingProgramme userTrainingProgrammeView = trainingProgrammeViewRepository.findActiveSmoveProgram(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Active Programme Not Found"));
		UserTrainingProgrammeData userTrainingProgrammeData = programmeDataRepository
				.findById(userTrainingProgrammeView.getId())
				.orElseThrow(() -> new ResourceNotFoundException("User Training Programme Data not found"));
		userTrainingProgrammeData.setStatus(CANCELLED);
		programmeDataRepository.save(userTrainingProgrammeData);
		cancelProgram(userTrainingProgrammeData);
		return "Cancelled successfully";
	}

	@Override
	@Transactional
	@SuppressWarnings("unchecked")
	public Page<UserTrainingProgramme> getCompletedTrainingProgrammes(SptRsqlArgs args) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		Pageable pageable = args.getPageable();
		Page<UserTrainingProgramme> completedProgrammesPage = trainingProgrammeViewRepository
				.findCompletedSmovePrograms(userId, pageable);
		completedProgrammesPage.getContent().forEach(this::populateStats);
		return completedProgrammesPage;
	}

	@Override
	public UserTrainingProgramme joinProgramme(Long programmeId) {

		Long userId = AuthUtil.getUserPrincipal().getUserId();

		TrainingProgramme trainingProgramme = trainingProgrammeRepository.findById(programmeId).orElseThrow(() -> {
			throw new ResourceNotFoundException("Training Programme not found");
		});

		if (!trainingProgramme.isPublished()) {
			throw new IllegalArgumentException("Cannot join unpublished training programme.");
		}
		if (trainingProgrammeViewRepository.findActiveSmoveProgram(userId).isPresent()) {
			throw new IllegalArgumentException("User already has an active S-move training programme.");
		}

		List<UserTrainingProgrammeScheduleWeekData> weekData = trainingProgramme.getSchedule().stream().map(week -> {

			List<UserTrainingProgrammeScheduleDayData> dayData = week.getDays().stream().map(day -> {

				List<UserTrainingProgrammeScheduleTimeSlotData> timeSlotData = day.getTimeSlots().stream().map(timeSlot -> {
					return UserTrainingProgrammeScheduleTimeSlotData.builder().timeSlot(timeSlot).build();
				}).collect(Collectors.toList());

				return UserTrainingProgrammeScheduleDayData.builder().day(day).timeSlotData(timeSlotData).build();
			}).collect(Collectors.toList());

			return UserTrainingProgrammeScheduleWeekData.builder().week(week).dayData(dayData).build();
		}).collect(Collectors.toList());

		UserTrainingProgrammeData userTrainingProgrammeData = programmeDataRepository.save(UserTrainingProgrammeData
				.builder().programme(trainingProgramme).user(User.builder().id(userId).build()).weekData(weekData).build());

		setNextActiveTimeslot();

		if ("NEW".equals(trainingProgramme.getStatus()) && "AI-RECOMMENDED".equals(trainingProgramme.getType())) {
			trainingProgramme.setStatus("ACTIVE");
		}

		if ("NEW".equals(trainingProgramme.getStatus()) && ("MOVE_RECOMMENDED".equals(trainingProgramme.getType())
				|| "MOVE_NORMAL".equals(trainingProgramme.getType()))) {
			trainingProgramme.setStatus("ACTIVE");
		}
		trainingProgramme.getAnalytics().setStartedCount(trainingProgramme.getAnalytics().getStartedCount() + 1);
		trainingProgrammeRepository.save(trainingProgramme);

		// TODO: Start User session missed data scheduler
		// notificationUtil.scheduleMissedMoveSessionNotification(userTrainingProgrammeData);

		// Day 0 nudge
		String authToken = AuthUtil.getAuthToken();
		try {
			notificationUtil.scheduleDay0NudgeNotification(userTrainingProgrammeData);
			log.info("Day 0 nudge reminder scheduled for user: {}", userId);
		} catch (HttpClientErrorException e) {
			log.error("HTTP error while scheduling Day 0 nudge reminder for user: {}. Status: {}", userId, e.getStatusCode(),
					e);
		} catch (Exception e) {
			log.error("Failed to schedule Day 0 nudge reminder for user: {}", userId, e);
		}

		try {
			notificationUtil.schedule48HourInactivityReminder(userTrainingProgrammeData);
			log.info("48-hour inactivity reminder scheduled for user: {}", userId);
		} catch (HttpClientErrorException e) {
			log.error("HTTP error while scheduling 48-hour inactivity reminder for user: {}. Status: {}", userId,
					e.getStatusCode(), e);
		} catch (Exception e) {
			log.error("Failed to schedule 48-hour inactivity reminder for user: {}", userId, e);
		}

		return userTrainingProgrammeDataService.getOne(userTrainingProgrammeData.getId());
	}

	public void generateScoreBasedPlan(MoveDefaultProgrammeScore request) {
		calculateFitnessScore(request.getOnboadringScore(), request.getActivityScore(), request.isUserActive(),
				request.getMoveQuickStartId());
	}

	private void calculateFitnessScore(double onboardingScore, double activityScore, boolean activityEligible,
			Long moveQuickStartId) {
		double finalScore = 0.0;
		finalScore = activityEligible ? (0.5 * onboardingScore) + (0.5 * activityScore) : onboardingScore;
		MoveProgrammeDefaultScore recommendedProgramme = defaultProgrammeConfig.getConfigurationForScore((int) finalScore);
		String recommendedLevel = recommendedProgramme.getLevel();
		MoveCapConfiguration recommendedCap = moveCapConfig.getByLevel(recommendedLevel);
		moveTrainingProgrammeUtil.generateDefaultPlan(moveQuickStartId, recommendedProgramme, recommendedCap,
				"MOVE_RECOMMENDED", "INITIAL_PLAN");
		moveTrainingProgrammeUtil.generateNormalPlansForOtherLevels(recommendedLevel, moveQuickStartId, "INITIAL_PLAN");
	}

	@Transactional
	public TrainingProgrammeScheduleDay updateTrainingProgrammeScheduleDay(TrainingProgrammeScheduleDay requestBody) {
		TrainingProgrammeScheduleDay day = trainingProgrammeScheduleDayRepository.findById(requestBody.getId())
				.orElseThrow(() -> new ResourceNotFoundException(
						"Training programme schedule day not found with ID: " + requestBody.getId()));
		TrainingProgrammeScheduleTimeSlot existingTimeSlot = day.getTimeSlots().get(0);
		String requestBodyActivityType = requestBody.getTimeSlots().get(0).getActivityType();
		existingTimeSlot.setActivityType(requestBodyActivityType);
		day.setRestDay(requestBody.getRestDay());
		if (requestBodyActivityType.equals(REST)) {
			existingTimeSlot.setWorkout(null);
			MoveWorkoutConfig config = existingTimeSlot.getMoveWorkoutConfig();
			config.setWarmupDurationMin(0l);
			config.setMainWorkoutDurationMin(0l);
			config.setCoolDownDurationMin(0l);
			config.setTotalDurationMin(0l);
		} else if (requestBodyActivityType.equals(WORKOUT)) {
			TrainingProgrammeScheduleTimeSlot requestTimeSlot = requestBody.getTimeSlots().get(0);
			Workout workout = requestTimeSlot.getWorkout();
			if (Objects.isNull(workout)) {
				Workout moveWorkout = moveTrainingProgrammeUtil.getMoveQuickstartWorkout();
				log.info("move workout: {}", moveWorkout.getId().toString());
				existingTimeSlot.setWorkout(moveWorkout);
			}
			Long totalDuration = requestTimeSlot.getMoveWorkoutConfig().getTotalDurationMin();
			MoveWorkoutConfig config = existingTimeSlot.getMoveWorkoutConfig();
			config.setTotalDurationMin(totalDuration);
			config.setWarmupDurationMin(warmupDuration);
			config.setCoolDownDurationMin(cooldownDuration);
			config.setMainWorkoutDurationMin(totalDuration - (warmupDuration + cooldownDuration));
		} else {
			throw new SportstechException(HttpStatus.BAD_REQUEST, "Invalid workout activity type");
		}
		return trainingProgrammeScheduleDayRepository.save(day);
	}

	@Transactional
	public void updateFeedbackScore(WorkoutSessionCompletedEventData request) {

		Long moveConfigId = request.getMoveConfigId();
		Long moveQuickStartId = request.getWorkoutId();
		Long workoutHistoryId = request.getWorkoutHistoryId();
		int feedbackScore = request.getWorkoutFeedbackScore();
		Optional<UserTrainingProgrammeScheduleTimeSlotData> userTimeSlot = timeSlotDataRepository
				.findMoveTimeslotDataByHistory(workoutHistoryId);
		if (userTimeSlot.isPresent()) { // completed kafka event consumed
			log.info("active time slot  present");
			scoreBasedUnlock(request, userTimeSlot.get(), feedbackScore, moveConfigId, moveQuickStartId);
		} else {
			log.info("active time slot not present");
			moveTrainingProgrammeUtil.updateWorkoutPosition(request, "feedback");
			Optional<UserTrainingProgrammeScheduleTimeSlotData> userFeedbackTimeSlot = timeSlotDataRepository
					.findMoveTimeslotDataByHistory(workoutHistoryId);
			if (userFeedbackTimeSlot.isPresent()) {
				log.info("active time slot  present");
				scoreBasedUnlock(request, userFeedbackTimeSlot.get(), feedbackScore, moveConfigId, moveQuickStartId);
			} else {
				log.info("active time slot not present");
			}
		}

	}

	public String skipRecommendedWeek() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		UserTrainingProgramme userTrainingProgrammeView = trainingProgrammeViewRepository.findActiveSmoveProgram(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Active Programme Not Found"));
		UserTrainingProgrammeData userTrainingProgrammeData = programmeDataRepository
				.findById(userTrainingProgrammeView.getId())
				.orElseThrow(() -> new ResourceNotFoundException("User Training Programme Data not found"));
		UserTrainingProgrammeScheduleWeekData activeWeek = userTrainingProgrammeData.getWeekData().stream()
				.filter(week -> "ACTIVE".equalsIgnoreCase(week.getStatus())).findFirst()
				.orElseThrow(() -> new IllegalStateException("No ACTIVE week found"));
		Long activeWeekNumber = activeWeek.getWeek().getWeek();
		UserTrainingProgrammeScheduleWeekData previousWeek = userTrainingProgrammeData.getWeekData().stream()
				.filter(w -> w.getWeek().getWeek() < activeWeekNumber).max(Comparator.comparing(w -> w.getWeek().getWeek()))
				.orElse(null); // null if first week

		activeWeek.setRecommendationAccepted(false);
		Workout moveWorkout = moveTrainingProgrammeUtil.getMoveQuickstartWorkout();
		updateNextWeek(activeWeek.getId(), previousWeek.getWeek().getRecommendedSession(),
				previousWeek.getWeek().getRecommendedDuration(), moveWorkout.getId());

		return "Success";

	}

	private void populateStats(UserTrainingProgramme trainingProgramme) {

		trainingProgramme.getSchedule().forEach(week -> {
			trainingProgramme.setTotalWeeks(trainingProgramme.getTotalWeeks() + 1);
			if (ACTIVE.equals(week.getStatus())) {
				trainingProgramme.setActiveWeek(week.getWeek());
			} else if (COMPLETED.equals(week.getStatus())) {
				trainingProgramme.setCompletedWeeks(trainingProgramme.getCompletedWeeks() + 1);
			}
			week.getDays().forEach(day -> {
				trainingProgramme.setTotalDays(trainingProgramme.getTotalDays() + 1);
				if (ACTIVE.equals(day.getStatus())) {
					trainingProgramme.setActiveDay(day.getDay());
				} else if (COMPLETED.equals(day.getStatus())) {
					trainingProgramme.setCompletedDays(trainingProgramme.getCompletedDays() + 1);
				}
				if (!day.getRestDay()) {
					day.getTimeSlots().forEach(timeSlot -> {
						if (WORKOUT.equals(timeSlot.getActivityType())) {
							trainingProgramme.setTotalWorkouts(trainingProgramme.getTotalWorkouts() + 1);
							if (COMPLETED.equals(timeSlot.getStatus())) {
								trainingProgramme.setCompletedWorkouts(trainingProgramme.getCompletedWorkouts() + 1);
							}
						}
					});
				}
			});
		});
	}

	private void cancelProgram(UserTrainingProgrammeData userTrainingProgrammeData) {
		userTrainingProgrammeData.setStatus(CANCELLED);

		userTrainingProgrammeData.getWeekData().forEach(week -> {
			week.setStatus(CANCELLED);

			week.getDayData().forEach(day -> {
				day.setStatus(CANCELLED);

				day.getTimeSlotData().forEach(slot -> {
					slot.setStatus(CANCELLED);
				});
			});
		});

		programmeDataRepository.save(userTrainingProgrammeData);
		TrainingProgramme trainingProgramme = userTrainingProgrammeData.getProgramme();
		trainingProgramme.setStatus(NEW);
		trainingProgrammeRepository.save(trainingProgramme);
		try {
			notificationUtil.delete48HourInactivityReminder(userTrainingProgrammeData);
			log.info("Deleted 48h notification for user training programme {}", userTrainingProgrammeData.getId());
		} catch (HttpClientErrorException.NotFound e) {
			log.debug("Already deleted 48h notification for user training programme {}", userTrainingProgrammeData.getId());
		} catch (Exception e) {
			log.error("Could not delete 48h notification for user training programme {}", userTrainingProgrammeData.getId(),
					e);
		}

		try {
			notificationUtil.deleteUsualTimeNotificationJob(userTrainingProgrammeData);
			log.info("Deleted usual time notification for user training programme {}", userTrainingProgrammeData.getId());
		} catch (HttpClientErrorException.NotFound e) {
			log.debug("Already deleted usual time notification for user training programme {}",
					userTrainingProgrammeData.getId());
		} catch (Exception e) {
			log.error("Could not delete usual time notification for user training programme {}",
					userTrainingProgrammeData.getId(), e);
		}

		try {
			notificationUtil.deleteDay0NudgeNotificationSchedule(userTrainingProgrammeData);
			log.info("Deleted day 0 nudge notification for user training programme {}", userTrainingProgrammeData.getId());
		} catch (HttpClientErrorException.NotFound e) {
			log.debug("Already deleted day 0 nudge notification for user training programme {}",
					userTrainingProgrammeData.getId());
		} catch (Exception e) {
			log.error("Could not delete day 0 nudge notification for user training programme {}",
					userTrainingProgrammeData.getId(), e);
		}

	}

	private void setNextActiveTimeslot() {

		Long userId = AuthUtil.getUserPrincipal().getUserId();

		log.info("userId : {}", userId);
		Optional<UserTimeSlotDataDTO> nextLockedTimeSlot = programmeDataRepository.findMoveNextLockedTimeslotData(userId);

		if (nextLockedTimeSlot.isPresent()) {
			UserTrainingProgrammeScheduleTimeSlotData timeSlotData = timeSlotDataRepository
					.findById(nextLockedTimeSlot.get().getId()).orElseThrow(() -> {
						throw new ResourceNotFoundException("Timeslot not found");
					});

			Optional<UserTimeSlotDataDTO> lastCompletedTimeSlot = programmeDataRepository
					.findMoveLastCompletedTimeslotData(userId);

			if (lastCompletedTimeSlot.isPresent()
					&& nextLockedTimeSlot.get().getWeek() == lastCompletedTimeSlot.get().getWeek()) {
				if (nextLockedTimeSlot.get().getDay() != lastCompletedTimeSlot.get().getDay()) {
					// set last completed time slot day to completed
					UserTrainingProgrammeScheduleDayData dayData = dayDataRepository
							.findById(lastCompletedTimeSlot.get().getDayid()).orElseThrow(() -> {
								throw new ResourceNotFoundException("Day data not found");
							});
					dayData.setStatus(COMPLETED);
					dayDataRepository.save(dayData);

					// set next Locked time slot day to active
					dayData = dayDataRepository.findById(nextLockedTimeSlot.get().getDayid()).orElseThrow(() -> {
						throw new ResourceNotFoundException("Day data not found");
					});
					dayData.setStatus(ACTIVE);
					dayDataRepository.save(dayData);
				}
			} else if (lastCompletedTimeSlot.isPresent()
					&& nextLockedTimeSlot.get().getWeek() != lastCompletedTimeSlot.get().getWeek()) {
				// set last completed time slot week and day to completed
				UserTrainingProgrammeScheduleWeekData weekData = weekDataRepository
						.findById(lastCompletedTimeSlot.get().getWeekid()).orElseThrow(() -> {
							throw new ResourceNotFoundException("Week data not found");
						});
				final Long completedDayId = lastCompletedTimeSlot.get().getDayid();
				weekData.getDayData().stream().filter(day -> completedDayId.equals(day.getId()))
						.forEach(day -> day.setStatus(COMPLETED));
				weekData.setStatus(COMPLETED);
				weekDataRepository.save(weekData);

				// set next Locked time slot week and day to active
				weekData = weekDataRepository.findById(nextLockedTimeSlot.get().getWeekid()).orElseThrow(() -> {
					throw new ResourceNotFoundException("Week data not found");
				});
				final Long dayId = nextLockedTimeSlot.get().getDayid();
				weekData.getDayData().stream().filter(day -> dayId.equals(day.getId())).forEach(day -> day.setStatus(ACTIVE));
				weekData.setStatus(ACTIVE);
				weekDataRepository.save(weekData);
			} else {

				log.info("nextLockedTimeSlot.get().getWeekid() : {}", nextLockedTimeSlot.get().getWeekid());
				log.info("nextLockedTimeSlot.get().getDayid() : {}", nextLockedTimeSlot.get().getDayid());
				// set next Locked time slot week and day to active
				UserTrainingProgrammeScheduleWeekData weekData = weekDataRepository
						.findById(nextLockedTimeSlot.get().getWeekid()).orElseThrow(() -> {
							throw new ResourceNotFoundException("Week data not found");
						});
				final Long dayId = nextLockedTimeSlot.get().getDayid();
				weekData.getDayData().stream().filter(day -> dayId.equals(day.getId())).forEach(day -> day.setStatus(ACTIVE));
				weekData.setStatus(ACTIVE);
				weekDataRepository.save(weekData);
			}

			if (StringUtils.equals("WORKOUT", nextLockedTimeSlot.get().getActivitytype())
					&& !nextLockedTimeSlot.get().getRestday()) {
				timeSlotData.setStatus(ACTIVE);
				timeSlotDataRepository.save(timeSlotData);
			} else if (StringUtils.equals("WORKOUT", nextLockedTimeSlot.get().getActivitytype())
					&& nextLockedTimeSlot.get().getRestday()) {
				timeSlotData.setStatus(COMPLETED);
				timeSlotDataRepository.save(timeSlotData);
				setNextActiveTimeslot();

			}
		} else {
			Optional<UserTimeSlotDataDTO> lastCompletedTimeSlot = programmeDataRepository
					.findLastCompletedTimeslotData(userId);
			if (lastCompletedTimeSlot.isPresent()) {
				// set last completed time slot week and day to completed
				UserTrainingProgrammeScheduleWeekData weekData = weekDataRepository
						.findById(lastCompletedTimeSlot.get().getWeekid()).orElseThrow(() -> {
							throw new ResourceNotFoundException("Week data not found");
						});
				final Long completedDayId = lastCompletedTimeSlot.get().getDayid();
				weekData.getDayData().stream().filter(day -> completedDayId.equals(day.getId()))
						.forEach(day -> day.setStatus(COMPLETED));
				weekData.setStatus(COMPLETED);
				weekDataRepository.save(weekData);
			}
			// set program to completed
			Optional<UserTrainingProgrammeData> programmeData = programmeDataRepository.findActiveProgram(userId);
			if (programmeData.isPresent()) {
				programmeData.get().setStatus(COMPLETED);
				programmeDataRepository.save(programmeData.get());
			}

		}
	}

	private void scoreBasedUnlock(WorkoutSessionCompletedEventData req,
			UserTrainingProgrammeScheduleTimeSlotData timeSlot, int feedbackScore, Long moveConfigId, Long moveQuickStartId) {

		timeSlot.setWorkouFeedbackScore(feedbackScore);
		if (req.getPlannedMainWorkoutDuration() != null && req.getPlannedMainWorkoutDuration() > 0
				&& req.getCompletedMainWorkoutDuration() != null && req.getCompletedMainWorkoutDuration() > 0) {

			double adherence = moveTrainingProgrammeUtil.calculateEffortAdjustedAdherence(req.getPlannedMainWorkoutDuration(),
					req.getCompletedMainWorkoutDuration(), req.getAvgSpeed(), req.getAvgIncline());
			timeSlot.setAdherencePercentage(adherence);
			log.info("scoreBasedUnlock updated adherence to {} based on duration planned:{} completed:{}", adherence,
					req.getPlannedMainWorkoutDuration(), req.getCompletedMainWorkoutDuration());
		} else {
			log.info("Skipping adherence calculation in scoreBasedUnlock as duration data is missing");
		}
		timeSlotDataRepository.save(timeSlot);

		Optional<UserTrainingProgrammeData> userTrainingProgrammeData = programmeDataRepository
				.findById(timeSlot.getDayData().getWeekData().getUserTrainingProgrammeData().getId());
		if (userTrainingProgrammeData.isPresent()) {
			UserTrainingProgrammeData utp = userTrainingProgrammeData.get();
			int prevCount = utp.getTotalWorkouts() == null ? 0 : utp.getTotalWorkouts();
			Double prevAvgDouble = utp.getAvgScore();

			if (prevCount == 0 || prevAvgDouble == null) {
				utp.setTotalWorkouts(1);
				utp.setAvgScore((double) feedbackScore);
			} else {
				int newCount = prevCount + 1;

				BigDecimal prevAvg = BigDecimal.valueOf(prevAvgDouble);
				BigDecimal newScore = BigDecimal.valueOf(feedbackScore);

				BigDecimal newAvg = prevAvg.multiply(BigDecimal.valueOf(prevCount)).add(newScore)
						.divide(BigDecimal.valueOf(newCount), 2, RoundingMode.HALF_UP);

				utp.setTotalWorkouts(newCount);
				utp.setAvgScore(newAvg.doubleValue());
			}

			programmeDataRepository.save(utp);
		}

		// Almost There Reminder (Check if user completed >= 70% of week)
		// Trigger if >= 70% completed AND exactly 1 session remaining
		if (timeSlot.getDayData() != null && timeSlot.getDayData().getWeekData() != null) {
			checkAndSendAlmostThereReminder(timeSlot.getDayData().getWeekData(), timeSlot.getId());
		}

		findSessionPosition(moveConfigId, moveQuickStartId);
	}

	@Override
	public void stopDay0Nudge(Long userTrainingProgrammeDataId) {
		UserTrainingProgrammeData userTrainingProgrammeData = programmeDataRepository.findById(userTrainingProgrammeDataId)
				.orElseThrow(() -> new ResourceNotFoundException("User Training Programme Data not found"));
		notificationUtil.deleteDay0NudgeNotificationSchedule(userTrainingProgrammeData);
	}

	private void findSessionPosition(Long moveConfigId, Long moveQuickStartId) {
		ProgrammeWeekDayProjection weekDay = trainingProgrammeRepository.getProgrammeWeekDay(moveConfigId);
		WorkoutPositionProjection workoutPosition = trainingProgrammeRepository.getWorkoutPosition(weekDay.getProgrammeId(),
				weekDay.getWeekNo(), weekDay.getDayNo());
		if (workoutPosition.getIsLastFirst3Weeks()) {
			ActiveProgrammeWithScoreDTO activeProgrammeScore = timeSlotDataRepository
					.findActiveProgrammeAndAvgScore(moveConfigId);
			BigDecimal feedbackScore = timeSlotDataRepository.getAvgWorkoutScoreByWeek(weekDay.getWeekId());
			if (feedbackScore == null) {
				feedbackScore = BigDecimal.ZERO;
			}

			int adherenceScore = adherenceScore(activeProgrammeScore.getUserActiveWeekId());
			BigDecimal adherenceBD = BigDecimal.valueOf(adherenceScore);

			BigDecimal weekScore = adherenceBD.multiply(BigDecimal.valueOf(0.7)) // 70% weight
					.add(feedbackScore.multiply(BigDecimal.valueOf(0.3))) // 30% weight
					.setScale(2, RoundingMode.HALF_UP);

			log.info("level : {},feedbackScore:{},adherenceBD:{}, weekScore : {}", activeProgrammeScore.getProgrammeLevel(),
					feedbackScore, adherenceBD, weekScore);
			MoveProgrammeProgressScalingRuleDTO weekProgressRule = weekProgress
					.getConfigurationForLevel(activeProgrammeScore.getProgrammeLevel(), weekScore.doubleValue());
			UserTrainingProgrammeData userActiveProgramme = programmeDataRepository
					.findById(activeProgrammeScore.getUserProgrammeId()).orElseThrow();
			weekAdjustment(userActiveProgramme, activeProgrammeScore, weekProgressRule, weekScore.doubleValue(),
					moveQuickStartId);
		}
	}

	private int adherenceScore(Long userWeekId) {
		BigDecimal workoutCompletionPercentage = timeSlotDataRepository
				.getMainWorkoutCompletionPercentageByWeek(userWeekId);
		log.info("week workout completion percentage week:{}, {}", userWeekId, workoutCompletionPercentage);
		return moveTrainingProgrammeUtil.calculateAdherenceScore(workoutCompletionPercentage.doubleValue());
	}

	private void weekAdjustment(UserTrainingProgrammeData userActiveProgramme,
			ActiveProgrammeWithScoreDTO activeProgrammeScore, MoveProgrammeProgressScalingRuleDTO weekProgressRule,
			double weekScore, Long moveQuickStartId) {
		MoveCapConfiguration recommendedCap = moveCapConfig.getByLevel(activeProgrammeScore.getProgrammeLevel());
		UserTrainingProgrammeScheduleWeekData userActiveWeek = userActiveProgramme.getWeekData().stream()
				.filter(wd -> wd.getId().equals(activeProgrammeScore.getUserActiveWeekId())).findFirst()
				.orElseThrow(() -> new IllegalStateException(
						"WeekData not found for id: " + activeProgrammeScore.getUserActiveWeekId()));
		int recommendedSession = userActiveWeek.getWeek().getRecommendedSession();
		int recommendedDuration = userActiveWeek.getWeek().getRecommendedDuration();
		int newWeekSession = recommendedSession;
		int newWeekDuration = recommendedDuration;
		if (weekProgressRule.isAdjustment()) {
			if ("REGRESS".equalsIgnoreCase(weekProgressRule.getAction())) {
				if (recommendedDuration > recommendedCap.getMinDuration() && weekProgressRule.getDuration() != 0) {
					newWeekDuration = clamp(newWeekDuration - weekProgressRule.getDuration(), recommendedCap.getMinDuration(),
							recommendedCap.getMaxDuration());
				} else if (recommendedSession > recommendedCap.getMinSession() && weekProgressRule.getSession() != 0) {
					newWeekSession = clamp(newWeekSession - weekProgressRule.getSession(), recommendedCap.getMinSession(),
							recommendedCap.getMaxSession());
				}

			} else {
				if (recommendedDuration < recommendedCap.getMaxDuration() && weekProgressRule.getDuration() != 0) {
					newWeekDuration = clamp(newWeekDuration + weekProgressRule.getDuration(), recommendedCap.getMinDuration(),
							recommendedCap.getMaxDuration());
				} else if (recommendedSession < recommendedCap.getMaxSession() && weekProgressRule.getSession() != 0) {
					newWeekSession = clamp(newWeekSession + weekProgressRule.getSession(), recommendedCap.getMinSession(),
							recommendedCap.getMaxSession());
				}
			}
		}

		userActiveWeek.setStatus("COMPLETED");
		for (UserTrainingProgrammeScheduleDayData dayData : userActiveWeek.getDayData()) {
			if ("COMPLETED".equalsIgnoreCase(dayData.getStatus())) {
				continue;
			}
			dayData.setStatus("COMPLETED");
			dayData.getTimeSlotData().forEach(ts -> ts.setStatus("COMPLETED"));
			break;
		}
		userActiveProgramme.setIsWeekFeedbackPending(false);
		userActiveProgramme.setPendingFeedbackWorkoutId(null);
		programmeDataRepository.save(userActiveProgramme);

		// Send progress scaling notification
		try {
			notificationUtil.sendProgressScalingNotification(userActiveProgramme, weekProgressRule.getAction(), weekScore);
			log.info("Progress scaling notification sent - programme: {}, action: {}, WRS: {}", userActiveProgramme.getId(),
					weekProgressRule.getAction(), weekScore);
		} catch (Exception e) {
			log.error("Failed to send progress scaling notification", e);
		}

		unloclNextWeek(newWeekSession, newWeekDuration, moveQuickStartId);
	}

	private void unloclNextWeek(int newWeekSession, int newWeekDuration, long moveQuickStartId) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		Optional<UserTimeSlotDataDTO> nextLockedTimeSlot = programmeDataRepository.findMoveNextLockedTimeslotData(userId);
		if (nextLockedTimeSlot.isPresent()) {
			updateNextWeek(nextLockedTimeSlot.get().getWeekid(), newWeekSession, newWeekDuration, moveQuickStartId);
			// start notification for next week
			Optional<UserTrainingProgrammeData> userTrainingprogrammeData = programmeDataRepository
					.findById(nextLockedTimeSlot.get().getUserdataid());
			userTrainingprogrammeData.ifPresent(programmeData -> {
				log.info("Scheduling usual time remainder notification for active programme while unlocking  next week: {}",
						programmeData.getId());
				try {
					notificationUtil.scheduleUsualTimeReminder(programmeData);
					log.info("Usual time reminder scheduled for user {} while unlocking next week", userId);
				} catch (Exception e) {
					log.error("Failed to schedule usual time reminder for user {} while unlocking next week", userId, e);
				}
			});
		}
	}

	private void updateNextWeek(Long nextWeekId, int newSession, int newDuration, long moveQuickStartId) {

		UserTrainingProgrammeScheduleWeekData userWeekData = weekDataRepository.findById(nextWeekId)
				.orElseThrow(() -> new IllegalArgumentException("Week data not found"));
		List<TrainingProgrammeScheduleDay> days = userWeekData.getWeek().getDays();
		int totalDays = days.size();
		int restDaysNeeded = totalDays - newSession;

		Set<Integer> restDayPositions = new HashSet<>();
		if (restDaysNeeded > 0) {
			double spacing = (double) totalDays / (restDaysNeeded + 1);
			for (int i = 1; i <= restDaysNeeded; i++) {
				int pos = (int) Math.round(i * spacing);
				restDayPositions.add(pos);
			}
		}

		for (TrainingProgrammeScheduleDay day : days) {
			int dayNum = day.getDay().intValue();
			boolean isRestDay = restDayPositions.contains(dayNum);
			day.setRestDay(isRestDay);

			if (day.getTimeSlots() == null || day.getTimeSlots().isEmpty()) {
				day.setTimeSlots(new ArrayList<>());
				day.getTimeSlots().add(new TrainingProgrammeScheduleTimeSlot());
			}

			TrainingProgrammeScheduleTimeSlot slot = day.getTimeSlots().get(0);
			MoveWorkoutConfig moveConfig = slot.getMoveWorkoutConfig();
			if (!isRestDay) {
				slot.setActivityType("WORKOUT");
				slot.setWorkout(Workout.builder().id(moveQuickStartId).build());

				long warmup = warmupDuration;
				long cooldown = cooldownDuration;
				long main = (long) newDuration - (warmup + cooldown);
				if (main < 0) {
					main = 0;
				}
				moveConfig.setWarmupDurationMin(warmup);
				moveConfig.setMainWorkoutDurationMin(main);
				moveConfig.setCoolDownDurationMin(cooldown);
				moveConfig.setTotalDurationMin((long) newDuration);

				slot.setMoveWorkoutConfig(moveConfig);
			} else {
				slot.setActivityType("REST");
				moveConfig.setCoolDownDurationMin(0l);
				moveConfig.setWarmupDurationMin(0l);
				moveConfig.setMainWorkoutDurationMin(0l);
				moveConfig.setTotalDurationMin(0l);
				slot.setMoveWorkoutConfig(moveConfig);
				slot.setWorkout(null);
			}
		}

		userWeekData.getWeek().setRecommendedDuration(newDuration);
		userWeekData.getWeek().setRecommendedSession(newSession);

		userWeekData.setStatus("ACTIVE");
		for (UserTrainingProgrammeScheduleDayData dayData : userWeekData.getDayData()) {
			// REST DAY → auto complete
			if (Boolean.TRUE.equals(dayData.getDay().getRestDay())) {
				dayData.setStatus("COMPLETED");
				dayData.getTimeSlotData().forEach(ts -> ts.setStatus("COMPLETED"));
				continue;
			}
			dayData.setStatus("ACTIVE");
			dayData.getTimeSlotData().get(0).setStatus("ACTIVE");
			break;
		}
		weekDataRepository.save(userWeekData);
	}

	private int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private void checkAndSendAlmostThereReminder(UserTrainingProgrammeScheduleWeekData weekData,
			Long currentCompletedTimeSlotId) {
		try {
			long totalSessions = 0;
			long completedSessions = 0;

			for (UserTrainingProgrammeScheduleDayData day : weekData.getDayData()) {
				if (!day.getDay().getRestDay()) {
					for (UserTrainingProgrammeScheduleTimeSlotData ts : day.getTimeSlotData()) {
						if (WORKOUT.equalsIgnoreCase(ts.getTimeSlot().getActivityType())) {
							totalSessions++;
							if (COMPLETED.equalsIgnoreCase(ts.getStatus()) || ts.getId().equals(currentCompletedTimeSlotId)) {
								completedSessions++;
							}
						}
					}
				}
			}

			if (totalSessions > 0) {
				double completionPercentage = (double) completedSessions / totalSessions;
				// Trigger if >= 70% completed AND exactly 1 session remaining (to avoid
				// duplicates and ensure "Almost There" context)
				// Note: completedSessions count includes the one just completed because status
				// is updated before calling scoreBasedUnlock
				if (completionPercentage >= 0.70 && completedSessions == (totalSessions - 1)) {
					log.info("Triggering Almost There Reminder - Week: {}, Progress: {}/{} ({:.2f}%)", weekData.getId(),
							completedSessions, totalSessions, completionPercentage * 100);

					// Need to fetch full programme data for notification
					UserTrainingProgrammeData programmeData = programmeDataRepository
							.findById(weekData.getUserTrainingProgrammeData().getId()).orElse(null);

					if (programmeData != null) {
						notificationUtil.sendAlmostThereReminder(programmeData);
					}
				}
			}
		} catch (Exception e) {
			log.error("Error checking Almost There Reminder conditions", e);
		}
	}

}
