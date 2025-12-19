package com.sportstech.programme.service.util;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.stereotype.Component;

import com.sportstech.config.model.Event;
import com.sportstech.config.model.SchedulerEventData;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.common.SchedulerJobInfo;
import com.sportstech.model.common.dto.UpdateSchedulerDTO;
import com.sportstech.model.communication.dto.SendEmailRequestDTO;
import com.sportstech.model.communication.dto.SendPushNotificationRequestDTO;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.model.user.User;
import com.sportstech.programme.jpa.repository.view.UserTrainingProgrammeViewRepository;
import com.sportstech.util.communication.CommunicationUtils;
import com.sportstech.util.scheduler.SchedulerUtils;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class NotificationUtil {

	@Value("${nofitication.email.programme.started.en}")
	private String programStartedEmailTemplateKeyEnglish;

	@Value("${nofitication.email.programme.started.de}")
	private String programStartedEmailTemplateKeyGerman;

	@Value("${nofitication.email.programme.started.fr}")
	private String programStartedEmailTemplateKeyFrench;

	@Value("${nofitication.email.programme.week.completed.en}")
	private String programWeekCompletedEmailTemplateKeyEnglish;

	@Value("${nofitication.email.programme.week.completed.de}")
	private String programWeekCompletedEmailTemplateKeyGerman;

	@Value("${nofitication.email.programme.week.completed.fr}")
	private String programWeekCompletedEmailTemplateKeyFrench;

	@Value("${nofitication.email.programme.completed.en}")
	private String programCompletedEmailTemplateKeyEnglish;

	@Value("${nofitication.email.programme.completed.de}")
	private String programCompletedEmailTemplateKeyGerman;

	@Value("${nofitication.email.programme.completed.fr}")
	private String programCompletedEmailTemplateKeyFrench;

	@Value("${url.api.base}${url.api.deeplink.trainingprogramme}")
	private String deeplinkTrainingProgramme;

	@Value("${url.api.base}${url.api.deeplink.workout}")
	private String deeplinkWorkouts;

	@Value("${url.api.base}${url.api.deeplink.recipe}")
	private String deeplinkRecipe;

	// Push Notification

	@Value("${kafka.topic.notification.schedule.trigger}")
	private String trainingProgrammeNotificationScheduleTriggerTopic;

	@Value("${notification.push.programme.week1.rest.de}")
	private String week1RestDayTemplateKeyDe;

	@Value("${notification.push.programme.week1.rest.en}")
	private String week1RestDayTemplateKeyEn;

	@Value("${notification.push.programme.week1.rest.fr}")
	private String week1RestDayTemplateKeyFr;

	@Value("${notification.push.programme.week2.rest.de}")
	private String week2RestDayTemplateKeyDe;

	@Value("${notification.push.programme.week2.rest.en}")
	private String week2RestDayTemplateKeyEn;

	@Value("${notification.push.programme.week2.rest.fr}")
	private String week2RestDayTemplateKeyFr;

	@Value("${notification.push.programme.user.inactive.de}")
	private String userInactiveTemplateKeyDe;

	@Value("${notification.push.programme.user.inactive.en}")
	private String userInactiveTemplateKeyEn;

	@Value("${notification.push.programme.user.inactive.fr}")
	private String userInactiveTemplateKeyFr;

	@Value("${training.program.user.inactive.schedule.days}")
	private Long inactiveScheduleDays;

	@Value("${notification.push.programme.missed.session.de}")
	private String missedSessionNotificationTemplateKeyDe;

	@Value("${notification.push.programme.missed.session.en}")
	private String missedSessionNotificationTemplateKeyEn;

	@Value("${notification.push.programme.missed.session.fr}")
	private String missedSessionNotificationTemplateKeyFr;

	@Value("${notification.missed-session.delay-minutes}")
	private int missedSessionNotificationDelayMinutes;

	@Autowired
	private AuthUtil authUtil;

	@Autowired
	private CommunicationUtils communicationUtils;

	@Autowired
	private SchedulerUtils schedulerUtils;

	@Autowired
	private UserTrainingProgrammeViewRepository trainingProgrammeViewRepository;

	public void sendProgramStartedNotification(Long userTrainingProgrammeId) {
		if (!emailDoesNotExist()) {
			Map<String, String> templateKeys = Map.of("en", programStartedEmailTemplateKeyEnglish, "de",
					programStartedEmailTemplateKeyGerman, "fr", programStartedEmailTemplateKeyFrench);
			sendEmail(userTrainingProgrammeId, templateKeys);
		}
	}

	public void sendProgramCompletedNotification(Long userTrainingProgrammeId) {
		if (!emailDoesNotExist()) {
			Map<String, String> templateKeys = Map.of("en", programCompletedEmailTemplateKeyEnglish, "de",
					programCompletedEmailTemplateKeyGerman, "fr", programCompletedEmailTemplateKeyFrench);
			sendEmail(userTrainingProgrammeId, templateKeys);
		}
	}

	public void sendProgramWeekCompletedNotification(Long userTrainingProgrammeId) {
		if (!emailDoesNotExist()) {
			Map<String, String> templateKeys = Map.of("en", programWeekCompletedEmailTemplateKeyEnglish, "de",
					programWeekCompletedEmailTemplateKeyGerman, "fr", programWeekCompletedEmailTemplateKeyFrench);
			sendEmail(userTrainingProgrammeId, templateKeys);
		}
	}

	private void sendEmail(Long userTrainingProgrammeId, Map<String, String> templateKeysByLang) {
		UserTrainingProgramme trainingProgramme = trainingProgrammeViewRepository.findById(userTrainingProgrammeId)
				.orElseThrow(() -> {
					throw new ResourceNotFoundException("Training Programme Data Not Found");
				});

		User user = trainingProgramme.getUser();
		boolean isSubscribedToNewsletter = Objects.nonNull(user.getPersonaDetails())
				&& Objects.nonNull(user.getPersonaDetails().getCustomer())
				&& Objects.nonNull(user.getPersonaDetails().getCustomer().getNewsLetter())
				&& user.getPersonaDetails().getCustomer().getNewsLetter();
		if (isSubscribedToNewsletter) {
			String firstName = "";

			Optional<String> splitName = Arrays.<String>asList(user.getName().split(" ")).stream().findFirst();
			if (splitName.isPresent()) {
				firstName = splitName.get();
			} else {
				splitName = Arrays.<String>asList(user.getEmail().split("@")).stream().findFirst();
				firstName = splitName.get();
			}

			Map<String, Object> subjectTokenMap = new HashMap<>();
			subjectTokenMap.put("userName", firstName);

			Map<String, Object> bodyTokenMap = new HashMap<>();
			bodyTokenMap.put("userName", firstName);
			bodyTokenMap.put("email", user.getEmail());
			bodyTokenMap.put("deeplinkWorkouts", deeplinkWorkouts);
			bodyTokenMap.put("deeplinkRecipe", deeplinkRecipe);
			bodyTokenMap.put("deeplinkTraingprogramme", deeplinkTrainingProgramme);

			String result = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeysByLang);
			SendEmailRequestDTO request = SendEmailRequestDTO.builder().emailAddress(user.getEmail()).templateKey(result)
					.subjectTokenMap(subjectTokenMap).bodyTokenMap(bodyTokenMap).build();

			communicationUtils.sendEmail(request);
		}
	}

	public void scheduleUserInactiveNotification(UserTrainingProgrammeData programmeData) {

		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Long repeatTime = Long.valueOf(1000 * 60 * 60 * 24 * 7);
			Instant startTime = Instant.now().plus(inactiveScheduleDays, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17)
					.withMinute(0).withSecond(0).withNano(0).toInstant();

			String jobName = String.format("tpinactive-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "training-programme-user-inactive";

			Map<String, String> templateKeys = Map.of("en", userInactiveTemplateKeyEn, "de", userInactiveTemplateKeyDe, "fr",
					userInactiveTemplateKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeys);

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().templateKey(templateKey)
					.deviceTokens(deviceTokens).build();

			jobData.getData().put("type", "active_training_plan");

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-user-inactive-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for inactive users").startTime(startTime).repeatCount(-1)
					.repeatTime(repeatTime).cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic)
					.jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
		}

	}

	public void deleteInactiveNotificationSchedule(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("tpinactive-%d-%d", programmeData.getProgramme().getId(),
				programmeData.getUser().getId());
		String jobGroup = "training-programme-user-inactive";
		try {
			schedulerUtils.deleteJob(jobName, jobGroup);
		} catch (Exception e) {
			log.info("No Jobs to delete.");
		}
	}

	public void updateInactiveNotificationSchedule(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("tpinactive-%d-%d", programmeData.getProgramme().getId(),
				programmeData.getUser().getId());
		String jobGroup = "training-programme-user-inactive";
		Long repeatTime = Long.valueOf(1000 * 60 * 60 * 24 * 7);
		Instant startTime = Instant.now().plus(inactiveScheduleDays, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17)
				.withMinute(0).withSecond(0).withNano(0).toInstant();

		UpdateSchedulerDTO jobInfo = UpdateSchedulerDTO.builder().jobName(jobName).jobGroup(jobGroup).startTime(startTime)
				.repeatCount(-1).repeatTime(repeatTime).build();

		schedulerUtils.rescheduleJob(jobInfo);
	}

	public void scheduleWeek1RestDayNotification(UserTrainingProgrammeData programmeData) {

		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Instant startTime = Instant.now().plus(1l, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17).withMinute(0)
					.withSecond(0).withNano(0).toInstant();

			String jobName = String.format("rd1-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "training-programme-week1-rest-day";
			Map<String, String> templateKeys = Map.of("en", week1RestDayTemplateKeyEn, "de", week1RestDayTemplateKeyDe, "fr",
					week1RestDayTemplateKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeys);

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().templateKey(templateKey)
					.deviceTokens(deviceTokens).build();

			jobData.getData().put("type", "recipe");

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-rest-day-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for rest day").startTime(startTime).repeatCount(0).repeatTime(1l)
					.cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
		}

	}

	public void scheduleWeek2RestDayNotification(UserTrainingProgrammeData programmeData) {

		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Instant startTime = Instant.now().plus(1l, ChronoUnit.DAYS).atZone(ZoneOffset.UTC).withHour(17).withMinute(0)
					.withSecond(0).withNano(0).toInstant();

			String jobName = String.format("rd2-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "training-programme-week2-rest-day";
			Map<String, String> templateKeys = Map.of("en", week1RestDayTemplateKeyEn, "de", week1RestDayTemplateKeyDe, "fr",
					week1RestDayTemplateKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeys);

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().templateKey(templateKey)
					.deviceTokens(deviceTokens).build();

			jobData.getData().put("type", "Yoga");

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-rest-day-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for rest day").startTime(startTime).repeatCount(0).repeatTime(1l)
					.cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
		}
	}

	public void scheduleMissedMoveSessionNotification(UserTrainingProgrammeData programmeData) {
		List<String> deviceTokens = trainingProgrammeViewRepository.getDeviceTokenDetails(programmeData.getUser().getId())
				.stream().filter(Objects::nonNull).map(dto -> dto.getToken()).collect(Collectors.toList());

		if (CollectionUtils.isNotEmpty(deviceTokens)) {
			Instant startTime = Instant.now().plus(missedSessionNotificationDelayMinutes, ChronoUnit.MINUTES);

			String jobName = String.format("mtp-%d-%d", programmeData.getProgramme().getId(),
					programmeData.getUser().getId());
			String jobGroup = "move-training-programme-session-missed";
			Map<String, String> templateKeyMap = Map.of("en", missedSessionNotificationTemplateKeyEn, "de",
					missedSessionNotificationTemplateKeyDe, "fr", missedSessionNotificationTemplateKeyFr);
			String templateKey = communicationUtils.pickTemplateByLang(authUtil.getLanguage(), templateKeyMap);
			List<String> templateKeys = new ArrayList<>(templateKeyMap.values());

			Map<String, String> programeData = new HashMap<>();
			programeData.put("userProgrammeId", programmeData.getId().toString());
			programeData.put("type", "MOVE_TRAINING_PROGRAMME");

			Map<String, Object> actionData = new HashMap<>();
			actionData.put("type", "MOVE_TRAINING_PROGRAMME");
			programeData.put("userProgrammeId", programmeData.getId().toString());

			SendPushNotificationRequestDTO jobData = SendPushNotificationRequestDTO.builder().deviceTokens(deviceTokens)
					.user(User.builder().id(programmeData.getUser().getId()).build()).silent(false).data(programeData)
					.templateKey(templateKey).actionType("INTERNAL_REDIRECTION").actionData(actionData).templateKeys(templateKeys)
					.build();

			SchedulerEventData<SendPushNotificationRequestDTO> data = SchedulerEventData
					.<SendPushNotificationRequestDTO>builder().jobName(jobName).jobGroup(jobGroup).jobData(jobData).build();

			Event<SchedulerEventData<?>> event = Event.<SchedulerEventData<?>>builder()
					.name("training-programme-session-missed-notification").token(AuthUtil.getAuthToken()).data(data).build();

			SchedulerJobInfo jobInfo = SchedulerJobInfo.builder().jobName(jobName).jobGroup(jobGroup)
					.description("Schedule Notification for missed session").startTime(startTime).repeatCount(0).repeatTime(1l)
					.cronJob(false).triggerTopic(trainingProgrammeNotificationScheduleTriggerTopic).jobDataMap(event).build();

			schedulerUtils.scheduleJob(jobInfo);
		}

	}

	public void deleteMissedSessionNotificationSchedule(UserTrainingProgrammeData programmeData) {
		String jobName = String.format("mtp-%d-%d", programmeData.getProgramme().getId(), programmeData.getUser().getId());
		String jobGroup = "move-training-programme-session-missed";
		try {
			schedulerUtils.deleteJob(jobName, jobGroup);
		} catch (Exception e) {
			log.info("No Jobs to delete.");
		}

	}

	private boolean emailDoesNotExist() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		return trainingProgrammeViewRepository.checkIfEmailDoesNotExist(userId);
	}

}
