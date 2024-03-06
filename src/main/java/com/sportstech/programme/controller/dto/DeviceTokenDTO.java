package com.sportstech.programme.controller.dto;

import java.time.Instant;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.sportstech.config.serializer.InstantMillisecondDeserializer;
import com.sportstech.config.serializer.InstantMillisecondSerializer;

public interface DeviceTokenDTO {

	String getClient();

	Long getUserActivityId();

	Long getFirebaseTokenId();

	String getToken();

	@JsonSerialize(using = InstantMillisecondSerializer.class)
	@JsonDeserialize(using = InstantMillisecondDeserializer.class)
	Instant getCreatedDate();

}
