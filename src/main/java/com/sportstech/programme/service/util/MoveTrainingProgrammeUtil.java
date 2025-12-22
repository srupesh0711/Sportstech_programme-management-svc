package com.sportstech.programme.service.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.common.File;
import com.sportstech.model.common.Translation;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.TrainingProgrammeAnalytics;
import com.sportstech.model.programme.TrainingProgrammeImage;
import com.sportstech.model.programme.TrainingProgrammeScheduleDay;
import com.sportstech.model.programme.TrainingProgrammeScheduleTimeSlot;
import com.sportstech.model.programme.TrainingProgrammeScheduleWeek;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleDayData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleWeekData;
import com.sportstech.model.workout.Workout;
import com.sportstech.model.workout.kafka.WorkoutSessionCompletedEventData;
import com.sportstech.model.workout.move.MoveWorkoutConfig;
import com.sportstech.programme.client.WorkoutManagementClient;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleDayDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleTimeSlotDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleWeekDataRepository;
import com.sportstech.programme.jpa.repository.dto.ActiveProgrammeWithScoreDTO;
import com.sportstech.programme.jpa.repository.dto.ProgrammeWeekDayProjection;
import com.sportstech.programme.jpa.repository.dto.UserTimeSlotDataDTO;
import com.sportstech.programme.jpa.repository.dto.WorkoutPositionProjection;
import com.sportstech.programme.service.util.dto.MoveCapConfiguration;
import com.sportstech.programme.service.util.dto.MoveProgrammeDefaultScore;
import com.sportstech.programme.service.util.dto.MoveProgrammeLevelTransitionDTO;
import com.sportstech.programme.service.util.dto.MoveProgrammeProgressScalingRuleDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class MoveTrainingProgrammeUtil {

	private final MoveProgrammeDefaultScoreConfig defaultProgrammeConfig;

	private final MoveCapConfig moveCapConfig;

	private final MoveProgrammeLevelTransitionConfig levelTransitionConfig;

	private final MoveProgrammeProgressScalingRule weekProgress;

	private final TrainingProgrammeRepository trainingProgrammeRepository;

	private final UserTrainingProgrammeDataRepository userTrainingProgrammeDataRepository;

	private final UserTrainingProgrammeScheduleTimeSlotDataRepository timeSlotDataRepository;

	private final UserTrainingProgrammeDataRepository programmeDataRepository;

	private final UserTrainingProgrammeScheduleWeekDataRepository weekDataRepository;

	private final UserTrainingProgrammeScheduleDayDataRepository dayDataRepository;

	private final RedissonClient redissonClient;

	private final NotificationUtil notificationUtil;

	private final WorkoutManagementClient workoutManagementClient;

	@Value("${workout.config.warmup.duration}")
	private Long warmupDuration;

	@Value("${workout.config.cooldown.duration}")
	private Long cooldownDuration;

	public void generateNormalPlansForOtherLevels(String recommendedLevel, Long moveQuickStartId, String planGenerated) {
		List<String> allLevels = List.of("BEGINNER", "INTERMEDIATE", "ADVANCED");
		List<String> remainingLevels = allLevels.stream().filter(level -> !level.equalsIgnoreCase(recommendedLevel))
				.toList();

		for (String level : remainingLevels) {
			MoveProgrammeDefaultScore normalProgramme = defaultProgrammeConfig.getConfigurationForLevelAndCap(level, "MIN");
			MoveCapConfiguration normalProgrammeCap = moveCapConfig.getByLevel(normalProgramme.getLevel());
			if (normalProgramme != null) {
				generateDefaultPlan(moveQuickStartId, normalProgramme, normalProgrammeCap, "MOVE_NORMAL", planGenerated);
			}
		}
	}

	public void generateDefaultPlan(long moveQuickStartId, MoveProgrammeDefaultScore defaultProgramme,
			MoveCapConfiguration capConfig, String type, String planGenerated) {

		try {
			TrainingProgramme programme = TrainingProgramme.builder().published(true).level(defaultProgramme.getLevel())
					.supportedLanguage("en").totalNumberOfWeeks(4L).type(type).contentAccessLevel(0L).status("NEW")
					.analytics(new TrainingProgrammeAnalytics()).userId(AuthUtil.getUserPrincipal().getUserId()).build();

			Translation enTitle = Translation.builder().language("en").text(capConfig.getTitle().getEn()).build();
			Translation deTitle = Translation.builder().language("de").text(capConfig.getTitle().getDe()).build();
			Translation frTitle = Translation.builder().language("fr").text(capConfig.getTitle().getFr()).build();
			programme.getTitleTranslations().add(enTitle);
			programme.getTitleTranslations().add(deTitle);
			programme.getTitleTranslations().add(frTitle);

			Translation enDesc = Translation.builder().language("en").text(capConfig.getDesc().getEn()).build();
			Translation deDesc = Translation.builder().language("de").text(capConfig.getDesc().getDe()).build();
			Translation frDesc = Translation.builder().language("fr").text(capConfig.getDesc().getFr()).build();
			programme.getDescriptionTranslations().add(enDesc);
			programme.getDescriptionTranslations().add(deDesc);
			programme.getDescriptionTranslations().add(frDesc);

			if ("INITIAL_PLAN".equalsIgnoreCase(planGenerated)) {
				programme.getContentAccessTypes().add("MOVE_RECOMMENDED".equalsIgnoreCase(type) ? "FREEMIUM" : "STLPLUS");
				programme.setContentAccessLevel("MOVE_RECOMMENDED".equalsIgnoreCase(type) ? 0L : 1L);
			} else {
				programme.getContentAccessTypes().add("STLPLUS");
				programme.setContentAccessLevel(1L);
			}

			TrainingProgrammeImage img = new TrainingProgrammeImage();
			img.setType("TRAINING_PROGRAMME");
			File imgFile = new File();
			imgFile.setUrl(capConfig.getImgUrl());
			imgFile.setName("Training Programme Image");
			img.setFile(imgFile);
			programme.getImageList().add(img);

			List<TrainingProgrammeScheduleWeek> weekList = new ArrayList<>();

			for (int weekNum = 1; weekNum <= programme.getTotalNumberOfWeeks(); weekNum++) {
				TrainingProgrammeScheduleWeek week = new TrainingProgrammeScheduleWeek();
				week.setWeek((long) weekNum);
				week.setRecommendedDuration(defaultProgramme.getDuration());
				week.setRecommendedSession(defaultProgramme.getSession());
				List<TrainingProgrammeScheduleDay> days = new ArrayList<>();
				int totalDays = 7;
				int restDaysNeeded = totalDays - defaultProgramme.getSession();
				Set<Integer> restDayPositions = new HashSet<>();

				if (restDaysNeeded > 0) {
					double spacing = (double) totalDays / (restDaysNeeded + 1);
					for (int i = 1; i <= restDaysNeeded; i++) {
						int pos = (int) Math.round(i * spacing);
						restDayPositions.add(pos);
					}
				}

				for (int dayNum = 1; dayNum <= 7; dayNum++) {
					TrainingProgrammeScheduleDay day = new TrainingProgrammeScheduleDay();
					day.setDay((long) dayNum);

					boolean isRestDay = restDayPositions.contains(dayNum);
					day.setRestDay(isRestDay);

					List<TrainingProgrammeScheduleTimeSlot> slots = new ArrayList<>();
					TrainingProgrammeScheduleTimeSlot slot = new TrainingProgrammeScheduleTimeSlot();
					if (!isRestDay) {
						slot.setActivityType("WORKOUT");
						slot.setWorkout(Workout.builder().id(moveQuickStartId).build());
						MoveWorkoutConfig moveConfig = buildMoveWorkoutConfig((long) defaultProgramme.getDuration());
						slot.setMoveWorkoutConfig(moveConfig);
					} else {
						slot.setActivityType("REST");
						MoveWorkoutConfig moveConfig = buildMoveWorkoutConfig(0l);
						slot.setMoveWorkoutConfig(moveConfig);
					}
					slots.add(slot);
					day.setTimeSlots(slots);
					days.add(day);
				}

				week.setDays(days);
				weekList.add(week);
			}

			programme.setSchedule(weekList);
			trainingProgrammeRepository.save(programme);
		} catch (Exception e) {
			log.error("Error during transaction", e);
		}

	}

	public int calculateAdherenceScore(double adherencePercentage) {
		Long startTime2c = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry2c :{}", startTime2c);
		if (adherencePercentage >= 94 && adherencePercentage <= 100) {
			Long startTime2d = Instant.now().toEpochMilli();
			log.info("session completion calculateAvgWRS entry2d :{}", startTime2d - startTime2c);
			return 5;
		} else if (adherencePercentage >= 87) {
			Long startTime2d = Instant.now().toEpochMilli();
			log.info("session completion calculateAvgWRS entry2d :{}", startTime2d - startTime2c);
			return 3;
		} else if (adherencePercentage >= 80) {
			Long startTime2d = Instant.now().toEpochMilli();
			log.info("session completion calculateAvgWRS entry2d :{}", startTime2d - startTime2c);
			return 1;
		}
		Long startTime2d = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry2d :{}", startTime2d - startTime2c);
		return 0; // below 80%
	}

	private MoveWorkoutConfig buildMoveWorkoutConfig(Long duration) {
		long warmup = warmupDuration;
		long cooldown = cooldownDuration;
		long main = duration - (warmup + cooldown);
		if (main < 0) {
			main = 0;
		}
		MoveWorkoutConfig config = new MoveWorkoutConfig();
		config.setWarmupDurationMin(warmup);
		config.setMainWorkoutDurationMin(main);
		config.setCoolDownDurationMin(cooldown);
		config.setTotalDurationMin(duration);
		return config;
	}

	public void updateWorkoutPosition(WorkoutSessionCompletedEventData data, String source) {
		log.info("session completion source:{}", source);
		Long uesrId = AuthUtil.getUserPrincipal().getUserId();
		log.info("session completion trying to acquire :{}", uesrId);
		RLock lock = redissonClient.getFairLock("MoveProgrammeCompletionEvent-" + uesrId);
		log.info("session completion lock:{}", lock.getName());
		try {
			lock.lock(3, TimeUnit.SECONDS);

			log.info("session completion lock acquired for MoveProgrammeCompletionEvent-{}", uesrId);
			ProgrammeWeekDayProjection weekDay = trainingProgrammeRepository.getProgrammeWeekDay(data.getMoveConfigId());
			WorkoutPositionProjection workoutPosition = trainingProgrammeRepository
					.getWorkoutPosition(weekDay.getProgrammeId(), weekDay.getWeekNo(), weekDay.getDayNo());
			ActiveProgrammeWithScoreDTO activeProgrammeScore = timeSlotDataRepository
					.findActiveProgrammeAndAvgScore(data.getMoveConfigId());
			if (workoutPosition.getIsMiddleOfWeek()) {
				log.info("session completion is middle of the week");
				completeCurrentDay(activeProgrammeScore, data.getWorkoutHistoryId());
				unlockNextDay();

			} else if (workoutPosition.getIsLastFirst3Weeks()) {
				log.info("session completion is last first 3 weeks");
				UserTrainingProgrammeData userTrainingProgrammeData = userTrainingProgrammeDataRepository
						.findById(activeProgrammeScore.getUserProgrammeId()).orElseThrow(() -> new IllegalStateException(
								"UserProgramme not found for id: " + activeProgrammeScore.getUserProgrammeId()));
				UserTrainingProgrammeScheduleWeekData userActiveWeekData = userTrainingProgrammeData.getWeekData().stream()
						.filter(wd -> wd.getId().equals(activeProgrammeScore.getUserActiveWeekId())).findFirst()
						.orElseThrow(() -> new IllegalStateException(
								"WeekData not found for id: " + activeProgrammeScore.getUserActiveWeekId()));
				for (UserTrainingProgrammeScheduleDayData dayData : userActiveWeekData.getDayData()) {
					if ("COMPLETED".equalsIgnoreCase(dayData.getStatus())) {
						continue;
					}
					dayData.getTimeSlotData().forEach(ts -> ts.setWorkoutHistoryId(data.getWorkoutHistoryId()));
					log.info("session completion historyId : {}", data.getWorkoutHistoryId());
					break;
				}
				userTrainingProgrammeData.setIsWeekFeedbackPending(true);
				userTrainingProgrammeData.setPendingFeedbackWorkoutId(data.getWorkoutHistoryId());
				userTrainingProgrammeDataRepository.save(userTrainingProgrammeData);

			} else if (workoutPosition.getIsLastProgramme()) {
				log.info("session completion is last programme");
				UserTrainingProgrammeData userTrainingProgrammeData = userTrainingProgrammeDataRepository
						.findById(activeProgrammeScore.getUserProgrammeId()).orElseThrow(() -> new IllegalStateException(
								"UserProgramme not found for id: " + activeProgrammeScore.getUserProgrammeId()));
				UserTrainingProgrammeScheduleWeekData lastWeekData = userTrainingProgrammeData.getWeekData().stream()
						.max(Comparator.comparing(w -> w.getWeek().getWeek())).orElse(null);
				currentPlanUpdate(userTrainingProgrammeData, data.getWorkoutHistoryId());
				log.info("session completion current plan updated");
				boolean planLimitReached = planLimit(userTrainingProgrammeData, lastWeekData);
				log.info("session completion planLimitReached:{}", planLimitReached);
				Long startTime = Instant.now().toEpochMilli();
				log.info("session completion calculateAvgWRS start :{} ", startTime);
				BigDecimal avgWRS = calculateAvgWRS(userTrainingProgrammeData);

				Long endTime = Instant.now().toEpochMilli();
				log.info("session completion calculateAvgWRS end :{} ", endTime - startTime);
				log.info("session completion avgWRS:{} ", avgWRS);
				MoveProgrammeLevelTransitionDTO levelTransition = levelTransitionConfig.getConfigurationForLevel(
						userTrainingProgrammeData.getProgramme().getLevel(), avgWRS != null ? avgWRS.doubleValue() : 0.0);
				log.info("session completion levelTransition : from:{} to:{}", levelTransition.getLevel(),
						levelTransition.getNextLevel());
				String planProgress = levelTransition.getAction();
				boolean shouldUpgrade = planLimitReached && "UPGRADE".equalsIgnoreCase(planProgress);
				boolean shouldDowngrade = "DOWNGRADE".equalsIgnoreCase(planProgress);

				MoveProgrammeDefaultScore recommendedProgramme = new MoveProgrammeDefaultScore();
				recommendedProgramme.setLevel(levelTransition.getNextLevel());
				MoveCapConfiguration recommendedCap = moveCapConfig.getByLevel(levelTransition.getNextLevel());
				int newSession = lastWeekData.getWeek().getRecommendedSession();
				int newDuration = lastWeekData.getWeek().getRecommendedDuration();
				if (shouldUpgrade) {
					newDuration = newDuration + 5;
					log.info("upgrade : {} {}", newSession, newDuration);
				} else if (shouldDowngrade) {
					newSession = recommendedCap.getMaxSession();
					newDuration = recommendedCap.getMaxDuration();
					log.info("downgrade : {} {}", newSession, newDuration);
				} else {
					BigDecimal weekScore = timeSlotDataRepository.getAvgWorkoutScoreByWeek(weekDay.getWeekId());
					MoveProgrammeProgressScalingRuleDTO weekProgressRule = weekProgress
							.getConfigurationForLevel(activeProgrammeScore.getProgrammeLevel(), weekScore.doubleValue());
					if (weekProgressRule.isAdjustment()) {
						if ("REGRESS".equalsIgnoreCase(weekProgressRule.getAction())) {
							if (newDuration > recommendedCap.getMinDuration() && weekProgressRule.getDuration() != 0) {
								newDuration = clamp(newDuration - weekProgressRule.getDuration(), recommendedCap.getMinDuration(),
										recommendedCap.getMaxDuration());
							} else if (newSession > recommendedCap.getMinSession() && weekProgressRule.getSession() != 0) {
								newSession = clamp(newSession - weekProgressRule.getSession(), recommendedCap.getMinSession(),
										recommendedCap.getMaxSession());
							}
						} else {
							if (newDuration < recommendedCap.getMaxDuration() && weekProgressRule.getDuration() != 0) {
								newDuration = clamp(newDuration + weekProgressRule.getDuration(), recommendedCap.getMinDuration(),
										recommendedCap.getMaxDuration());
							} else if (newSession < recommendedCap.getMaxSession() && weekProgressRule.getSession() != 0) {
								newSession = clamp(newSession + weekProgressRule.getSession(), recommendedCap.getMinSession(),
										recommendedCap.getMaxSession());
							}
						}
					}
					log.info("session completion new duration : {} {}", newSession, newDuration);
				}
				recommendedProgramme.setDuration(newDuration);
				recommendedProgramme.setSession(newSession);
				generateDefaultPlan(data.getWorkoutId(), recommendedProgramme, recommendedCap, "MOVE_RECOMMENDED",
						"REVISED_PLAN");
				generateNormalPlansForOtherLevels(levelTransition.getNextLevel(), getMoveQuickstartWorkout().getId(),
						"REVISED_PLAN");
			}

		} catch (Exception e) {
			log.error("Error processing event for programme mgmt completed {}: ", e.getMessage());
		} finally {
			log.info("session completion lock unlock : {} {}", lock.isLocked(), uesrId);
			if (Objects.nonNull(lock) && lock.isLocked() && lock.isHeldByCurrentThread()) {
				lock.unlock(); // Release the lock in doFinally
				log.info("Released lock for programme mgmt completed: {}", uesrId);
			}
		}

	}

	private boolean planLimit(UserTrainingProgrammeData userTrainingProgramme,
			UserTrainingProgrammeScheduleWeekData lastweekData) {
		String level = userTrainingProgramme.getProgramme().getLevel();
		int lastWeekDuration = lastweekData.getWeek().getRecommendedDuration();
		int lastWeekSession = lastweekData.getWeek().getRecommendedSession();
		MoveCapConfiguration recommendedCap = moveCapConfig.getByLevel(level);
		log.info("session completion recommendedCap:{}", recommendedCap.getLevel());
		if (lastWeekDuration == recommendedCap.getMaxDuration() && lastWeekSession == recommendedCap.getMaxSession()) {
			return true;
		}
		return false;
	}

	private BigDecimal calculateAvgWRS(UserTrainingProgrammeData userTrainingProgrammeData) {
		Long userTrainingProgrammeId = userTrainingProgrammeData.getId();
		Long startTime = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry :{} {}", startTime, userTrainingProgrammeId);
		BigDecimal feedbackScore = BigDecimal.valueOf(userTrainingProgrammeData.getAvgScore());
		Long startTime1 = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry1 :{}", startTime1 - startTime);
		if (feedbackScore == null) {
			feedbackScore = BigDecimal.ZERO;
		}
		Long startTime2 = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry2 :{}", startTime2 - startTime1);
		int adherenceScore = adherenceScore(userTrainingProgrammeId);
		Long startTime3 = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry3 :{}", startTime3 - startTime2);
		BigDecimal adherenceBD = BigDecimal.valueOf(adherenceScore);
		Long startTime4 = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry4 :{}", startTime4 - startTime3);
		log.info("session completion calculateAvgWRS:{} {}", adherenceBD, feedbackScore);
		return adherenceBD.multiply(BigDecimal.valueOf(0.7)) // 70% weight
				.add(feedbackScore.multiply(BigDecimal.valueOf(0.3))) // 30% weight
				.setScale(2, RoundingMode.HALF_UP);
	}

	@Transactional(readOnly = true)
	private int adherenceScore(Long userTrainingProgrammeId) {
		Long startTime2a = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry2a :{}", startTime2a);
		BigDecimal workoutCompletionPercentage = timeSlotDataRepository
				.getMainWorkoutCompletionPercentage(userTrainingProgrammeId);
		Long startTime2b = Instant.now().toEpochMilli();
		log.info("session completion calculateAvgWRS entry2b :{}", startTime2b - startTime2a);
		return calculateAdherenceScore(workoutCompletionPercentage.doubleValue());
	}

	public static boolean is80PercentMainCompleted(int warmUp, int mainWorkout, int coolDown, int elapsed) {
		int mainElapsed = Math.max(0, elapsed - warmUp);
		mainElapsed = Math.min(mainElapsed, mainWorkout);
		return mainElapsed >= (mainWorkout * 0.80);
	}

	public Workout getMoveQuickstartWorkout() {
		Workout moveWorkout = workoutManagementClient.getMoveQuickStartWorkout().getData();
		return moveWorkout;
	}

	private void currentPlanUpdate(UserTrainingProgrammeData userTrainingProgrammeData, Long workoutHistoryId) {

		UserTrainingProgrammeScheduleWeekData weekData = userTrainingProgrammeData.getWeekData().stream()
				.max(Comparator.comparing(w -> w.getWeek().getWeek())).orElse(null);
		completeCurrentWeek(weekData, workoutHistoryId);
		userTrainingProgrammeData.setStatus("COMPLETED");
		userTrainingProgrammeDataRepository.save(userTrainingProgrammeData);

		TrainingProgramme trainingProgramme = userTrainingProgrammeData.getProgramme();
		trainingProgramme.setStatus("COMPLETED");
		trainingProgrammeRepository.save(trainingProgramme);
		log.info("session completion plan completed");
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		List<TrainingProgramme> programmeList = trainingProgrammeRepository.findMoveNewByUserId(userId);
		List<Long> programmeIds = programmeList.stream().map(TrainingProgramme::getId).toList();
		trainingProgrammeRepository.deleteAllById(programmeIds);
		log.info("session completion deleted unused plans");
	}

	private int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private void completeCurrentWeek(UserTrainingProgrammeScheduleWeekData userWeekData, Long historyId) {
		userWeekData.setStatus("COMPLETED");
		for (UserTrainingProgrammeScheduleDayData dayData : userWeekData.getDayData()) {
			if ("COMPLETED".equalsIgnoreCase(dayData.getStatus())) {
				continue;
			}
			dayData.setStatus("COMPLETED");
			dayData.getTimeSlotData().forEach(ts -> ts.setStatus("COMPLETED"));
			dayData.getTimeSlotData().forEach(ts -> ts.setWorkoutHistoryId(historyId));
		}
	}

	private void completeCurrentDay(ActiveProgrammeWithScoreDTO activeProgrammeDTO, Long historyId) {
		UserTrainingProgrammeScheduleDayData userActiveDayData = dayDataRepository
				.findById(activeProgrammeDTO.getUserActiveDayId())
				.orElseThrow(() -> new IllegalArgumentException("Day data not found"));
		log.info("session completion current day:{}, current-week:{},  historyId : {}", userActiveDayData.getId(),
				userActiveDayData.getWeekData().getId(), historyId);
		userActiveDayData.setStatus("COMPLETED");
		userActiveDayData.getTimeSlotData().forEach(ts -> ts.setStatus("COMPLETED"));
		userActiveDayData.getTimeSlotData().forEach(ts -> ts.setWorkoutHistoryId(historyId));
		userActiveDayData = dayDataRepository.save(userActiveDayData);
		log.info("session completion current day:{}, current-week:{}, latest status:{}", userActiveDayData.getId(),
				userActiveDayData.getWeekData().getId(), userActiveDayData.getStatus());
		notificationUtil.deleteMissedSessionNotificationSchedule(
				userActiveDayData.getTimeSlotData().get(0).getDayData().getWeekData().getUserTrainingProgrammeData());

	}

	private void unlockNextDay() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		Optional<UserTimeSlotDataDTO> nextLockedTimeSlot = programmeDataRepository.findMoveNextLockedTimeslotData(userId);
		if (nextLockedTimeSlot.isPresent()) {
			UserTrainingProgrammeScheduleWeekData userWeekData = weekDataRepository
					.findById(nextLockedTimeSlot.get().getWeekid())
					.orElseThrow(() -> new IllegalArgumentException("Week data not found"));

			log.info("session completion unlockNextDay locked-current-week:{}, current-week:{}, latest status:{}",
					nextLockedTimeSlot.get().getWeekid(), userWeekData.getId(), userWeekData.getStatus());

			List<UserTrainingProgrammeScheduleDayData> days = userWeekData.getDayData();
			days.sort(Comparator.comparing(d -> d.getDay().getDay()));
			for (UserTrainingProgrammeScheduleDayData dayData : days) {
				log.info("unlockNextDay order id:{} order:{}", dayData.getId(), dayData.getDay().getDay());
				// REST DAY → auto complete
				if (Boolean.TRUE.equals(dayData.getDay().getRestDay())) {
					if ("LOCKED".equalsIgnoreCase(dayData.getStatus())) {
						dayData.setStatus("COMPLETED");
						dayData.getTimeSlotData().forEach(ts -> ts.setStatus("COMPLETED"));
					}
					continue;
				} else if ("COMPLETED".equalsIgnoreCase(dayData.getStatus())) {
					log.info("session completion completed dayId:{}", dayData.getId());
					continue;
				}
				dayData.setStatus("ACTIVE");
				dayData.getTimeSlotData().get(0).setStatus("ACTIVE");
				notificationUtil.scheduleMissedMoveSessionNotification(dayData.getWeekData().getUserTrainingProgrammeData());
				break;
			}
			weekDataRepository.save(userWeekData);
		}
	}

}
