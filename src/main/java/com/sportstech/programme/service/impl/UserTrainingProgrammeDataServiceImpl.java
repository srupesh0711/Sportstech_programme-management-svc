package com.sportstech.programme.service.impl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import com.sportstech.programme.service.util.*;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.RestTemplate;

import com.sportstech.config.exception.SportstechException;
import com.sportstech.config.language.SystemMessageHandler;
import com.sportstech.config.language.util.SystemMessageCodeConstants;
import com.sportstech.config.language.util.SystemMessageScopeConstants;
import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.config.response.StandardResponseData;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.common.dto.FilterDTO;
import com.sportstech.model.common.dto.FilterDetails;
import com.sportstech.model.equipment.view.EquipmentSubCategoryView;
import com.sportstech.model.programme.FeedbackType;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleDayData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleTimeSlotData;
import com.sportstech.model.programme.data.UserTrainingProgrammeScheduleWeekData;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.model.user.User;
import com.sportstech.programme.controller.dto.FeedbackDTO;
import com.sportstech.programme.controller.dto.ProgrammeCancellationFeedback;
import com.sportstech.programme.controller.dto.ProgrammeCompletionFeedback;
import com.sportstech.programme.controller.dto.TrainingProgrammeListMobileDTO;
import com.sportstech.programme.controller.dto.UpdateWeekDaysOrderDTO;
import com.sportstech.programme.controller.dto.WeekCompletionFeedback;
import com.sportstech.programme.controller.dto.WeekResponseDTO;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleDayDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleTimeSlotDataRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeScheduleWeekDataRepository;
import com.sportstech.programme.jpa.repository.dto.UserTimeSlotDataDTO;
import com.sportstech.programme.jpa.repository.view.UserTrainingProgrammeViewRepository;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;
import com.sportstech.programme.service.util.dto.MoveCapConfiguration;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class UserTrainingProgrammeDataServiceImpl implements UserTrainingProgrammeDataService {

	@Autowired
	private UserTrainingProgrammeDataRepository programmeDataRepository;

	@Autowired
	private UserTrainingProgrammeScheduleWeekDataRepository weekDataRepository;

	@Autowired
	private UserTrainingProgrammeScheduleDayDataRepository dayDataRepository;

	@Autowired
	private UserTrainingProgrammeScheduleTimeSlotDataRepository timeSlotDataRepository;

	@Autowired
	private TrainingProgrammeRepository trainingProgrammeRepository;

	@Autowired
	private UserTrainingProgrammeViewRepository trainingProgrammeViewRepository;

	@Autowired
	private RestTemplate restTemplate;

	@Autowired
	private NotificationUtil notificationUtil;

	@Autowired
	private AuthUtil authUtil;

	@Autowired
	private TrainingProgrammeUtil trainingProgrammeUtil;

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private MoveCapConfig moveCapConfig;

	@Autowired
	private com.sportstech.programme.service.util.ProgrammeDataMapper programmeDataMapper;

	@Value("${equipment.svc.url}")
	private String equipmentManagementServiceUrl;

	@Autowired
	private TrainingPlanReminderNotificationHelper reminderHelper;

	@Autowired
	private InactivityNotificationHelper inactivityNotificationHelper;

	@Value("${kafka.topic.notification.schedule.trigger}")
	private String trainingProgrammeNotificationScheduleTriggerTopic;

	final private String ACTIVE = "ACTIVE";

	final private String COMPLETED = "COMPLETED";

	final private String CANCELLED = "CANCELLED";

	final private String WORKOUT = "WORKOUT";

	@Override
	public UserTrainingProgramme joinProgramme(Long programmeId) {

		Long userId = AuthUtil.getUserPrincipal().getUserId();

		TrainingProgramme trainingProgramme = trainingProgrammeRepository.findById(programmeId).orElseThrow(() -> {
			throw new ResourceNotFoundException("Training Programme not found");
		});

		if (!trainingProgramme.isPublished()) {
			throw new IllegalArgumentException("Cannot join unpublished training programme.");
		}

		String programmeType = trainingProgramme.getType();
		boolean isSmoveProgram = "MOVE_RECOMMENDED".equals(programmeType) || "MOVE_NORMAL".equals(programmeType);

		if (!isSmoveProgram) {
			if (programmeDataRepository.userHasActiveNonMoveProgram(userId)) {
				throw new IllegalArgumentException("User already has an active training programme.");
			}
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

		String language = AuthUtil.getUserPrincipal().getLanguage();
		inactivityNotificationHelper.scheduleInactivityNotification(userId, language);

		// TODO: Start User Inactive Schedule
		notificationUtil.scheduleUserInactiveNotification(userTrainingProgrammeData);

		try {
			notificationUtil.sendProgramStartedNotification(userTrainingProgrammeData.getId());
		} catch (Exception e) {
			log.error("Could not send programme started notification for user training programme",
					userTrainingProgrammeData.getId());
		}
		try {
			reminderHelper.cancelReminder(userId);
			log.info("Cancelled Training Plan Reminder for user {}", userId);
		} catch (Exception e) {
			log.error("Error confirming cancellation of training plan reminder", e);
		}

		return getOne(userTrainingProgrammeData.getId());
	}

	@Override
	public UserTrainingProgramme cancelProgramme(Long userProgrammeDataId) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		UserTrainingProgrammeData userTrainingProgrammeData = programmeDataRepository.findById(userProgrammeDataId)
				.orElseThrow(() -> new ResourceNotFoundException("User Training Programme Data not found"));
		if (!userTrainingProgrammeData.getUser().getId().equals(userId)) {
			throw new IllegalArgumentException("Invalid User Training Program Data Id");
		}
		if (!ACTIVE.equals(userTrainingProgrammeData.getStatus())) {
			throw new IllegalArgumentException("Programme is not active");
		}

		userTrainingProgrammeData.setStatus(CANCELLED);

		userTrainingProgrammeData = programmeDataRepository.save(userTrainingProgrammeData);

		TrainingProgramme trainingProgramme = trainingProgrammeRepository
				.findById(userTrainingProgrammeData.getProgramme().getId()).orElseThrow(() -> {
					throw new ResourceNotFoundException("Training Programme not found");
				});
		trainingProgramme.getAnalytics().setCancelledCount(trainingProgramme.getAnalytics().getCancelledCount() + 1);
		trainingProgrammeRepository.save(trainingProgramme);
		inactivityNotificationHelper.cancelInactivityNotification(userId);
		// TODO: Delete User Inactive Schedule
		notificationUtil.deleteInactiveNotificationSchedule(userTrainingProgrammeData);
		// TODO: if the type = AI-RECOMMENDED, invoke add training programme method
		String type = userTrainingProgrammeData.getProgramme().getType();
		if (type.equalsIgnoreCase("AI-RECOMMENDED")) {
			try {
				trainingProgrammeUtil.processAndSaveTrainingPrograms();
			} catch (Exception e) {
				log.error("Exception during add/update of training programmes", e);
				throw new RuntimeException("Error processing training programmes", e);
			}
		} else {
			log.info("skipping generation");
		}
		return getOne(userTrainingProgrammeData.getId());
	}

	private UserTrainingProgrammeData getActiveTrainingProgrammeData() {
		return programmeDataRepository.findActiveProgram(AuthUtil.getUserPrincipal().getUserId()).orElseThrow(() -> {
			throw new ResourceNotFoundException("Active Programme Not Found");
		});
	}

	private UserTrainingProgrammeData getUserTrainingProgrammeData(Long id) {
		return programmeDataRepository.findById(id).orElseThrow(() -> {
			throw new ResourceNotFoundException(String.format("Unable to find user training programme data %s", id));
		});
	}

	private void setNextActiveTimeslot() {

		Long userId = AuthUtil.getUserPrincipal().getUserId();

		Optional<UserTimeSlotDataDTO> nextLockedTimeSlot = programmeDataRepository.findNextLockedTimeslotData(userId);

		if (nextLockedTimeSlot.isPresent()) {
			UserTrainingProgrammeScheduleTimeSlotData timeSlotData = timeSlotDataRepository
					.findById(nextLockedTimeSlot.get().getId()).orElseThrow(() -> {
						throw new ResourceNotFoundException("Timeslot not found");
					});

			Optional<UserTimeSlotDataDTO> lastCompletedTimeSlot = programmeDataRepository
					.findLastCompletedTimeslotData(userId);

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

	@Override
	public UserTrainingProgramme getOne(Long userProgrammeDataId) {
		UserTrainingProgramme trainingProgramme = trainingProgrammeViewRepository.findById(userProgrammeDataId)
				.orElseThrow(() -> {
					throw new ResourceNotFoundException("Training Programme Data Not Found");
				});

		populateStats(trainingProgramme);

		return trainingProgramme;
	}

	@Override
	@SuppressWarnings("unchecked")
	public TrainingProgrammeListMobileDTO ListTrainingProgrammes(SptRsqlArgs args) {

		Long userId = AuthUtil.getUserPrincipal().getUserId();
		Page<TrainingProgramme> trainingProgramme = null;

		UserTrainingProgramme activeTrainingProgramme = trainingProgrammeViewRepository.findActiveProgram(userId)
				.orElse(null);

		Page<TrainingProgramme> aiTrainingProgramme = null;

		// Combine Specifications
		Specification<TrainingProgramme> isPublished = (root, query, builder) -> builder.equal(root.get("published"), true);
		Specification<TrainingProgramme> typeIsAi = (root, query, builder) -> builder.equal(root.get("type"),
				"AI-RECOMMENDED");
		Specification<TrainingProgramme> typeIsNormal = (root, query, builder) -> builder.equal(root.get("type"), "NORMAL");
		Specification<TrainingProgramme> forUserId = (root, query, builder) -> builder.equal(root.get("userId"), userId);

		if (Objects.nonNull(activeTrainingProgramme)) {
			populateStats(activeTrainingProgramme);
			Specification<TrainingProgramme> withoutActive = (root, query, builder) -> builder.notEqual(root.get("id"),
					activeTrainingProgramme.getTrainingProgrammeId());

			if (StringUtils.isNotBlank(args.getSearch())) {
				trainingProgramme = trainingProgrammeRepository.findAll(
						isPublished.and(withoutActive).and(typeIsNormal).and((Specification<TrainingProgramme>) args.getSpec()),
						args.getPageable());

				aiTrainingProgramme = trainingProgrammeRepository.findAll(isPublished.and(withoutActive).and(typeIsAi)
						.and(forUserId).and((Specification<TrainingProgramme>) args.getSpec()), args.getPageable());
			} else {
				trainingProgramme = trainingProgrammeRepository.findAll(isPublished.and(withoutActive).and(typeIsNormal),
						args.getPageable());

				aiTrainingProgramme = trainingProgrammeRepository
						.findAll(isPublished.and(withoutActive).and(typeIsAi).and(forUserId), args.getPageable());
			}
		} else {
			if (StringUtils.isNotBlank(args.getSearch())) {
				trainingProgramme = trainingProgrammeRepository.findAll(
						isPublished.and(typeIsNormal).and((Specification<TrainingProgramme>) args.getSpec()), args.getPageable());

				aiTrainingProgramme = trainingProgrammeRepository.findAll(
						isPublished.and(typeIsAi).and(forUserId).and((Specification<TrainingProgramme>) args.getSpec()),
						args.getPageable());
			} else {
				trainingProgramme = trainingProgrammeRepository.findAll(isPublished.and(typeIsNormal), args.getPageable());

				aiTrainingProgramme = trainingProgrammeRepository.findAll(isPublished.and(typeIsAi).and(forUserId),
						args.getPageable());
			}
		}

		return TrainingProgrammeListMobileDTO.builder().activeProgramme(activeTrainingProgramme)
				.trainingProgrammes(trainingProgramme).aiTrainingProgrammes(aiTrainingProgramme).build();
	}

	@Override
	public UserTrainingProgramme getActive() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();

		UserTrainingProgramme trainingProgramme = trainingProgrammeViewRepository.findActiveProgram(userId)
				.orElseThrow(() -> {
					throw new ResourceNotFoundException("No Active Training Programme.");
				});

		populateStats(trainingProgramme);

		return trainingProgramme;
	}

	@Override
	public UserTrainingProgramme getSmoveActiveTrainingProgram() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();

		UserTrainingProgramme trainingProgramme = trainingProgrammeViewRepository.findActiveSmoveProgram(userId)
				.orElseThrow(() -> {
					throw new ResourceNotFoundException("No Active Training Programme.");
				});

		populateStats(trainingProgramme);

		return trainingProgramme;
	}

	@Override
	public UserTrainingProgramme getOneUserTrainingProgramme(Long userProgrammeId) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();

		UserTrainingProgramme trainingProgramme = trainingProgrammeViewRepository
				.findUserTrainingProgrammeById(userId, userProgrammeId).orElseThrow(() -> {
					throw new ResourceNotFoundException("No Active Training Programme.");
				});

		populateStats(trainingProgramme);

		return trainingProgramme;
	}

	@Override
	public FilterDTO getFilterValues() {
		String lang = authUtil.getLanguage();
		String weekString = " weeks";
		String firstWeekString = " week";
		String enLang = "English";
		String deLang = "German";
		String esLang = "Spanish";
		String itLang = "Italian";
		String frLang = "French";
		log.info("language : {}", lang);
		switch (lang) {
			case "en": {
				weekString = " weeks";
				firstWeekString = " week";
				break;
			}
			case "de": {
				weekString = " Wochen";
				firstWeekString = " Woche";
				enLang = "Englisch";
				deLang = "Deutsch";
				esLang = "Spanisch";
				itLang = "Italienisch";
				frLang = "Französisch";
				break;
			}
			default:
				weekString = " weeks";
				firstWeekString = " week";
				break;
		}

		List<FilterDetails> weekFilters = new ArrayList<>();
		for (

				int i = 1; i < 7; i++) {
			FilterDetails weekFilter = new FilterDetails();
			weekFilter.setDisplayName(i + (i == 1 ? firstWeekString : weekString));
			weekFilter.setValue(String.valueOf(i));
			weekFilters.add(weekFilter);
		}

		List<FilterDetails> equipmentFilters = new ArrayList<>();

		List<EquipmentSubCategoryView> equipmentSubCategories = getEquipmentSubCategories();
		equipmentSubCategories.stream().filter(Objects::nonNull).forEach(subCategory -> {
			FilterDetails categoryFilter = new FilterDetails();
			categoryFilter.setDisplayName(subCategory.getName());
			categoryFilter.setValue(subCategory.getName());
			categoryFilter.setId(subCategory.getSubCategoryId());
			equipmentFilters.add(categoryFilter);
		});

		List<FilterDetails> languageFilters = new ArrayList<>();

		List<String> languageValues = new ArrayList<>(List.of("en", "de", "es", "it", "fr"));
		for (

		String value : languageValues) {
			FilterDetails languageFilter = new FilterDetails();
			if (value == "en") {
				languageFilter.setDisplayName(enLang);
				languageFilter.setValue(value);
			} else if (value == "de") {
				languageFilter.setDisplayName(deLang);
				languageFilter.setValue(value);
			} else if (value == "es") {
				languageFilter.setDisplayName(esLang);
				languageFilter.setValue(value);
			} else if (value == "it") {
				languageFilter.setDisplayName(itLang);
				languageFilter.setValue(value);
			} else {
				languageFilter.setDisplayName(frLang);
				languageFilter.setValue(value);
			}
			languageFilters.add(languageFilter);
		}

		Map<String, List<FilterDetails>> filters = new HashMap<>();
		filters.put("schedule", weekFilters);
		filters.put("subCategory", equipmentFilters);
		filters.put("supportedLanguage", languageFilters);

		return FilterDTO.builder().filters(filters).build();
	}

	@Override
	public void createFeedback(Long userTrainingProgrammeId, FeedbackDTO feedbackData) {
		if (FeedbackType.CANCELLATION.toString().equals(feedbackData.getType())) {
			cancellationFeedback(userTrainingProgrammeId, feedbackData.getProgrammeCancellationFeedback());
		} else if (FeedbackType.WEEKLY_COMPLETION.toString().equals(feedbackData.getType())) {
			weekCompletionFeedback(userTrainingProgrammeId, feedbackData.getWeekCompletionFeedback());
		} else if (FeedbackType.COMPLETION.toString().equals(feedbackData.getType())) {
			programmeCompletionFeedback(userTrainingProgrammeId, feedbackData.getProgrammeCompletionFeedback());
		} else {
			throw new IllegalArgumentException("Please send relevant feedback type");
		}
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

	private List<EquipmentSubCategoryView> getEquipmentSubCategories() {
		String url = (new StringBuilder().append(equipmentManagementServiceUrl).append("/equipment/subcategory/view"))
				.toString();
		List<EquipmentSubCategoryView> equipmentSubCategoreis = new ArrayList<>();
		try {
			String jwtToken = AuthUtil.getAuthToken();
			HttpHeaders headers = new HttpHeaders();
			headers.setAccept(Arrays.asList(MediaType.APPLICATION_JSON));
			headers.add("authorization", "Bearer ".concat(jwtToken));
			HttpEntity<Object> reqEntity = new HttpEntity<>(null, headers);
			ResponseEntity<StandardResponseData<List<EquipmentSubCategoryView>>> response = restTemplate.exchange(url,
					HttpMethod.GET, reqEntity,
					new ParameterizedTypeReference<StandardResponseData<List<EquipmentSubCategoryView>>>() {});
			if (response.getStatusCode().is2xxSuccessful()) {
				log.info("RESPONSE: {}", response.getBody().getData());
				equipmentSubCategoreis = response.getBody().getData();
			}
		} catch (Exception e) {
			throw e;
		}
		return equipmentSubCategoreis;
	}

	private void cancellationFeedback(Long userProgrammeDataId, ProgrammeCancellationFeedback feedbackData) {
		UserTrainingProgrammeData userTrainingProgrammeData = getUserTrainingProgrammeData(userProgrammeDataId);

		String cancellationReason = feedbackData.getReason();
		String cancellationFeedback = feedbackData.getFeedback();

		if (CANCELLED.equals(userTrainingProgrammeData.getStatus())) {
			if (Objects.nonNull(cancellationReason)) {
				userTrainingProgrammeData.setCancellationReason(cancellationReason);
				userTrainingProgrammeData.setCancellationFeedback(cancellationFeedback);
				programmeDataRepository.save(userTrainingProgrammeData);
			} else {
				throw new IllegalArgumentException("Cancellation reason is not selected.");
			}
		} else {
			throw new IllegalArgumentException("You have not cancelled your program yet.");
		}
	}

	private void weekCompletionFeedback(Long userTrainingProgrammeId, WeekCompletionFeedback feedbackData) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		UserTrainingProgrammeData userTrainingProgrammeData = programmeDataRepository.findById(userTrainingProgrammeId)
				.orElseThrow(() -> new ResourceNotFoundException("User Training Programme Data not found"));

		if (!userTrainingProgrammeData.getUser().getId().equals(userId)) {
			throw new IllegalArgumentException("Invalid User Training Program Data Id");
		}

		Optional<UserTrainingProgrammeScheduleWeekData> weekData = userTrainingProgrammeData.getWeekData().stream()
				.filter(week -> week.getId() == feedbackData.getWeekDataId() && COMPLETED.equals(week.getStatus())).findFirst();

		if (weekData.isPresent()) {
			weekData.get().setFeedbackExperience(feedbackData.getExperience());
			weekData.get().setFeedbackMotivation(feedbackData.getMotivation());
			weekData.get().setFeedbackIntensity(feedbackData.getIntensity());
			weekDataRepository.save(weekData.get());
		}
	}

	private void programmeCompletionFeedback(Long userProgrammeDataId, ProgrammeCompletionFeedback feedbackData) {
		UserTrainingProgrammeData userTrainingProgrammeData = getUserTrainingProgrammeData(userProgrammeDataId);
		String experienceFeedback = feedbackData.getExperience();
		String intensityFeedback = feedbackData.getIntensity();
		String motivationFeedback = feedbackData.getMotivation();

		if (COMPLETED.equals(userTrainingProgrammeData.getStatus())) {
			if (Objects.nonNull(experienceFeedback)) {
				userTrainingProgrammeData.setFeedbackExperience(experienceFeedback);
			}
			if (Objects.nonNull(intensityFeedback)) {
				userTrainingProgrammeData.setFeedbackIntensity(intensityFeedback);
			}
			if (Objects.nonNull(motivationFeedback)) {
				userTrainingProgrammeData.setFeedbackMotivation(motivationFeedback);
			}
			programmeDataRepository.save(userTrainingProgrammeData);
		} else {
			throw new IllegalArgumentException("You have not completed your current programme yet.");
		}

	}

	@SuppressWarnings("unchecked")
	@Override
	public Page<UserTrainingProgramme> find(SptRsqlArgs args) {
		Page<UserTrainingProgramme> userTrainingProgramme = null;
		Specification<UserTrainingProgramme> published = (root, query, builder) -> builder.equal(root.get("published"),
				true);
		if (StringUtils.isNotBlank(args.getSearch())) {
			userTrainingProgramme = trainingProgrammeViewRepository
					.findAll(published.and((Specification<UserTrainingProgramme>) args.getSpec()), args.getPageable());
		} else {
			userTrainingProgramme = trainingProgrammeViewRepository.findAll(published, args.getPageable());
		}
		// trainingProgrammeViewRepository.findAll(args)
		return userTrainingProgramme;
	}

	@Override
	public UserTrainingProgramme findById(Long id) {
		UserTrainingProgramme userTrainingProgramme = trainingProgrammeViewRepository.findById(id).orElseThrow(() -> {
			throw new SportstechException(HttpStatus.NOT_FOUND, systemMessageHandler
					.getSystemMessage(SystemMessageCodeConstants.FAILURE, SystemMessageScopeConstants.GLOBAL).getBody());
		});

		return userTrainingProgramme;
	}

	@Override
	@Transactional
	public void updateWeekDaysOrder(UpdateWeekDaysOrderDTO request) {
		List<Long> dayDataIds = request.getDayDataIds();

		if (CollectionUtils.isEmpty(dayDataIds)) {
			throw new IllegalArgumentException("Day data IDs cannot be empty");
		}

		List<UserTrainingProgrammeScheduleDayData> dayDataList = dayDataRepository.findAllById(dayDataIds);

		if (dayDataList.size() != dayDataIds.size()) {
			throw new IllegalArgumentException("Some day data IDs not found");
		}

		Map<Long, UserTrainingProgrammeScheduleDayData> dayDataMap = dayDataList.stream()
				.collect(Collectors.toMap(UserTrainingProgrammeScheduleDayData::getId, d -> d));

		boolean hasChanges = false;
		for (int i = 0; i < dayDataIds.size(); i++) {
			UserTrainingProgrammeScheduleDayData dayData = dayDataMap.get(dayDataIds.get(i));
			if (dayData == null) {
				throw new ResourceNotFoundException("Day data not found for ID: " + dayDataIds.get(i));
			}

			Long newDayOrder = (long) (i + 1);
			if (!newDayOrder.equals(dayData.getDay().getDay())) {
				dayData.getDay().setDay(newDayOrder);
				hasChanges = true;
			}
		}
		log.info("updateWeekDaysOrder hasChanges:{}", hasChanges);
		if (hasChanges) {
			dayDataList = dayDataRepository.saveAll(dayDataList);
		}

		activateWeek(dayDataList);
	}

	@Override
	public WeekResponseDTO getUserTrainingProgrammeByWeekId(Long weekId) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();

		UserTrainingProgrammeScheduleWeekData weekData = weekDataRepository.findById(weekId).orElseThrow(() -> {
			throw new ResourceNotFoundException("Week data not found");
		});

		UserTrainingProgrammeData userProgrammeData = weekData.getUserTrainingProgrammeData();
		/*
		 * if (userProgrammeData == null ||
		 * !userProgrammeData.getUser().getId().equals(userId)) {
		 * throw new IllegalArgumentException("Invalid week ID or unauthorized access");
		 * }
		 */

		// Calculate total rest and workout days
		long totalRestDay = weekData.getDayData().stream().filter(
				dayData -> dayData.getDay() != null && dayData.getDay().getRestDay() != null && dayData.getDay().getRestDay())
				.count();

		long totalWorkoutDay = weekData.getDayData().stream().filter(dayData -> dayData.getDay() != null
				&& (dayData.getDay().getRestDay() == null || !dayData.getDay().getRestDay())).count();

		Long totalMoveDuration = weekData.getDayData().stream().filter(dayData -> dayData.getDay() != null)
				.filter(dayData -> !Boolean.TRUE.equals(dayData.getDay().getRestDay()))
				.flatMap(dayData -> dayData.getDay().getTimeSlots().stream()).filter(ts -> WORKOUT.equals(ts.getActivityType()))
				.map(ts -> ts.getMoveWorkoutConfig()).filter(Objects::nonNull).mapToLong(cfg -> cfg.getTotalDurationMin())
				.sum();
		// Get week number and status
		Long weekNumber = weekData.getWeek() != null ? weekData.getWeek().getWeek() : null;
		String weekStatus = weekData.getStatus();

		// Get cap configuration using existing MoveCapConfig
		String level = userProgrammeData.getProgramme().getLevel();
		MoveCapConfiguration capConfig = moveCapConfig.getByLevel(level);

		String userProfilePic = null;
		if (userProgrammeData != null && userProgrammeData.getUser() != null) {
			userProfilePic = userProgrammeData.getUser().getProfilePic();
		}

		return WeekResponseDTO.builder().weekData(programmeDataMapper.toWeekDataDTO(weekData))
				.totalRestDay((int) totalRestDay).totalWorkoutDay((int) totalWorkoutDay).weekNumber(weekNumber)
				.weekStatus(weekStatus).userProfilePic(userProfilePic).capConfig(capConfig).totalMoveDuration(totalMoveDuration)
				.build();
	}

	private void activateWeek(List<UserTrainingProgrammeScheduleDayData> userDaysData) {
		userDaysData.sort(Comparator.comparing(d -> d.getDay().getDay()));
		boolean activeDayAssigned = false;
		for (UserTrainingProgrammeScheduleDayData day : userDaysData) {
			String status;
			log.info("day order id:{} order:{}", day.getId(), day.getDay());
			if (!activeDayAssigned) {
				if (day.getDay().getRestDay()) {
					status = "COMPLETED";
				} else {
					status = "ACTIVE";
					activeDayAssigned = true;
				}
			} else {
				status = "LOCKED";
			}
			day.setStatus(status);
			if (day.getTimeSlotData() != null) {
				for (UserTrainingProgrammeScheduleTimeSlotData slot : day.getTimeSlotData()) {
					slot.setStatus(status);
				}
			}
		}
		dayDataRepository.saveAll(userDaysData);
	}

}
