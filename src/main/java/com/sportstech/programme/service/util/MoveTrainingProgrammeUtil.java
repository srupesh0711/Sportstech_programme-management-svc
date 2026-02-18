package com.sportstech.programme.service.util;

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
import java.util.concurrent.TimeUnit;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;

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
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleTimeSlotData;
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

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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

	@PersistenceContext
	private EntityManager entityManager;

	private final ExecutorService executor = Executors.newFixedThreadPool(4);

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
		if (adherencePercentage >= 94 && adherencePercentage <= 100) {
			return 5;
		} else if (adherencePercentage >= 87) {
			return 3;
		} else if (adherencePercentage >= 80) {
			return 1;
		}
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

	@Transactional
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
				completeCurrentDay(activeProgrammeScore, data);
				entityManager.flush();
				entityManager.clear();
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
					if (data.getPlannedMainWorkoutDuration() != null && data.getPlannedMainWorkoutDuration() > 0) {
						log.info("completed main workout duration from complete current day method {}",
								data.getCompletedMainWorkoutDuration());
						double adherence = calculateEffortAdjustedAdherence(data.getPlannedMainWorkoutDuration(),
								data.getCompletedMainWorkoutDuration(), data.getAvgSpeed(), data.getAvgIncline());
						dayData.getTimeSlotData().forEach(ts -> {
							ts.setWorkoutHistoryId(data.getWorkoutHistoryId());
							ts.setAdherencePercentage(adherence);
						});
					} else {
						log.info("Skipping adherence calculation in updateWorkoutPosition as duration data is missing");
						dayData.getTimeSlotData().forEach(ts -> {
							ts.setWorkoutHistoryId(data.getWorkoutHistoryId());
						});
					}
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
				BigDecimal avgWRS = calculateAvgWRS(userTrainingProgrammeData);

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
				}
				log.info("session completion new duration : {} {}", newSession, newDuration);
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
		if (lastWeekDuration == recommendedCap.getMaxDuration() && lastWeekSession == recommendedCap.getMaxSession()) {
			return true;
		}
		return false;
	}

	private BigDecimal calculateAvgWRS(UserTrainingProgrammeData userTrainingProgrammeData) {
		Long userTrainingProgrammeId = userTrainingProgrammeData.getId();
		BigDecimal feedbackScore = BigDecimal.valueOf(userTrainingProgrammeData.getAvgScore());
		if (feedbackScore == null) {
			feedbackScore = BigDecimal.ZERO;
		}
		int adherenceScore = adherenceScore(userTrainingProgrammeId);
		BigDecimal adherenceBD = BigDecimal.valueOf(adherenceScore);
		log.info("session completion calculateAvgWRS:{} {}", adherenceBD, feedbackScore);
		return adherenceBD.multiply(BigDecimal.valueOf(0.7)) // 70% weight
				.add(feedbackScore.multiply(BigDecimal.valueOf(0.3))) // 30% weight
				.setScale(2, RoundingMode.HALF_UP);
	}

	@Transactional(readOnly = true)
	private int adherenceScore(Long userTrainingProgrammeId) {
		BigDecimal avgAdherencePercentage = timeSlotDataRepository.getAvgAdherencePercentage(userTrainingProgrammeId);
		log.info("session completion adherence percentage:{}", avgAdherencePercentage);
		return calculateAdherenceScore(avgAdherencePercentage.doubleValue());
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
		weekDataRepository.save(userWeekData);
		timeSlotDataRepository.flush();
	}

	@Transactional
	private void completeCurrentDay(ActiveProgrammeWithScoreDTO activeProgrammeDTO,
			WorkoutSessionCompletedEventData data) {

		Long historyId = data.getWorkoutHistoryId();

		UserTrainingProgrammeScheduleDayData userActiveDayData = dayDataRepository
				.findById(activeProgrammeDTO.getUserActiveDayId())
				.orElseThrow(() -> new IllegalArgumentException("Day data not found"));

		log.info("session completion current day:{}, current-week:{}, historyId:{}", userActiveDayData.getId(),
				userActiveDayData.getWeekData().getId(), historyId);

		userActiveDayData.setStatus("COMPLETED");

		if (data.getPlannedMainWorkoutDuration() != null && data.getPlannedMainWorkoutDuration() > 0) {
			double adherence = calculateEffortAdjustedAdherence(data.getPlannedMainWorkoutDuration(),
					data.getCompletedMainWorkoutDuration(), data.getAvgSpeed(), data.getAvgIncline());

			userActiveDayData.getTimeSlotData().forEach(ts -> {
				ts.setStatus("COMPLETED");
				ts.setWorkoutHistoryId(historyId);
				ts.setAdherencePercentage(adherence);
			});
		} else {
			log.info("Skipping adherence calculation in completeCurrentDay as duration data is missing");
			userActiveDayData.getTimeSlotData().forEach(ts -> {
				ts.setStatus("COMPLETED");
				ts.setWorkoutHistoryId(historyId);
			});
		}

		List<UserTrainingProgrammeScheduleTimeSlotData> savedSlots = timeSlotDataRepository
				.saveAll(userActiveDayData.getTimeSlotData());
		log.info("Saved {} time slots", savedSlots.size());
		savedSlots.forEach(ts -> log.info("Saved ts id:{} adherence:{}", ts.getId(), ts.getAdherencePercentage()));
		userActiveDayData = dayDataRepository.save(userActiveDayData);

		log.info("session completion current day:{}, current-week:{}, latest status:{}", userActiveDayData.getId(),
				userActiveDayData.getWeekData().getId(), userActiveDayData.getStatus());
		UserTrainingProgrammeScheduleDayData finalUserActiveDayData = userActiveDayData;
		UserTrainingProgrammeData programmeData = finalUserActiveDayData.getTimeSlotData().get(0).getDayData().getWeekData()
				.getUserTrainingProgrammeData();
		Long userId = programmeData.getUser().getId();

		try {
			notificationUtil.deleteUsualTimeNotificationJob(programmeData);
			log.info("Deleted usual time reminder notification for user: {}", userId);
		} catch (HttpClientErrorException.NotFound e) {
			log.debug("already deleted usual time reminder notification for user {}", userId);
		} catch (Exception e) {
			log.error("Failed to delete usual time reminder for user: {}", userId, e);
		}

		try {
			notificationUtil.delete48HourInactivityReminder(programmeData);
			log.info("Deleted 48h inactivity notification for user: {}", userId);
		} catch (HttpClientErrorException.NotFound e) {
			log.debug("already deleted 48h inactivity notification for user {}", userId);
		} catch (Exception e) {
			log.error("Failed to delete 48h reminder for user: {}", userId, e);
		}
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
				UserTrainingProgrammeData programmeData = dayData.getWeekData().getUserTrainingProgrammeData();
				String authToken = AuthUtil.getAuthToken();
				try {
					notificationUtil.scheduleUsualTimeReminder(programmeData);
					log.info("Usual time reminder scheduled for user: {}", userId);
				} catch (HttpClientErrorException.NotFound e) {
					log.debug("already deleted usual time reminder notification for user {}", userId);
				} catch (Exception e) {
					log.error("Failed to schedule usual time reminder for user: {}", userId, e);
				}

				try {
					notificationUtil.schedule48HourInactivityReminder(programmeData);
					log.info("48-hour inactivity reminder scheduled for user: {}", userId);
				} catch (HttpClientErrorException.NotFound e) {
					log.debug("already deleted 48h inactivity notification for user {}", userId);
				} catch (Exception e) {
					log.error("Failed to schedule 48-hour inactivity reminder for user: {}", userId, e);
				}
				break;
			}
			weekDataRepository.save(userWeekData);
		}
	}

	public double calculateEffortAdjustedAdherence(Long plannedMainWorkoutDuration, Long completedMainWorkoutDuration,
			Double speedKmh, Double inclinePercent) {

		// Handle nulls by defaulting to 0.0
		double planned = plannedMainWorkoutDuration == null ? 0.0 : plannedMainWorkoutDuration;
		log.info("Completed Main Workout duration:{}", completedMainWorkoutDuration);
		double completed = completedMainWorkoutDuration == null ? 0.0 : completedMainWorkoutDuration;
		double speed = speedKmh == null ? 0.0 : speedKmh;
		double incline = inclinePercent == null ? 0.0 : inclinePercent;

		log.info("Adherence calculation inputs - planned: {}, completed: {}, speed: {}, incline: {}", planned, completed,
				speed, incline);

		// Device without Inclination support (incline is exactly 0)
		if (incline == 0) {
			log.info("Device without incline support (incline=0), using time-based adherence");
			return calculateTimeBasedAdherence(planned, completed);
		}

		// Device with Inclination support - calculate effort-adjusted adherence
		log.info("Device with incline support, calculating effort-adjusted adherence");

		// speed_m_per_min = speed_kmh * 1000 / 60
		double speedMPerMin = speed * 1000.0 / 60.0;

		// grade = incline_percent / 100
		double grade = incline / 100.0;

		// VO2 = (0.1 * speed_m_per_min) + (1.8 * speed_m_per_min * grade) + 3.5
		double vo2AtIncline = (0.1 * speedMPerMin) + (1.8 * speedMPerMin * grade) + 3.5;
		// MET = VO2 / 3.5
		double metAtIncline = vo2AtIncline / 3.5;

		// EffortFactor = MET(Actual_Speed, Actual_Incline) / MET(Actual_Speed, 0)
		double vo2AtFlat = (0.1 * speedMPerMin) + 3.5;
		double metAtFlat = vo2AtFlat / 3.5;

		double effortFactor = metAtIncline / metAtFlat;

		log.info("Effort calculation - metAtIncline: {}, metAtFlat: {}, effortFactor: {}", metAtIncline, metAtFlat,
				effortFactor);

		// Adherence % = (SUM(EAM_Completed) / SUM(EAM_Planned)) * 100
		// EAM = Main_Workout_Minutes * EffortFactor
		// Since the plan has no prescribed incline/intensity, EAM_Planned = planned *
		// 1.0 (standard effort)
		double eamCompleted = completed * effortFactor;
		double eamPlanned = planned * effortFactor;

		if (eamPlanned == 0) {
			log.warn("Planned workout duration is 0, returning 0% adherence");
			return 0.0;
		}

		double adherencePercentage = (eamCompleted / eamPlanned) * 100;
		log.info("Final adherence calculation - eamCompleted: {}, eamPlanned: {}, adherence: {}%", eamCompleted, eamPlanned,
				adherencePercentage);

		return adherencePercentage;
	}

	private double calculateTimeBasedAdherence(double plannedMainWorkoutDuration, double completedMainWorkoutDuration) {
		if (plannedMainWorkoutDuration == 0) {
			return 0.0;
		}
		return (completedMainWorkoutDuration / plannedMainWorkoutDuration) * 100.0;
	}

}
