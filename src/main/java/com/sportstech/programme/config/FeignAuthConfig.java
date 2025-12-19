package com.sportstech.programme.config;

import com.sportstech.config.model.UserActivityEventData;
import com.sportstech.config.util.AuthUtil;
import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;

public class FeignAuthConfig {

	@Bean
	RequestInterceptor securityContextTokenInjector() {
		return template -> {

			if (AuthUtil.getUserPrincipal() != null && AuthUtil.getUserPrincipal().getJwtToken() != null) {
				String token = AuthUtil.getUserPrincipal().getJwtToken();
				UserActivityEventData activityData = AuthUtil.getUserPrincipal().getUserActivityData();
				template.header("Authorization", "Bearer " + token);
				template.header("x-stl-client", activityData.getClient());
				template.header("x-stl-appversion", activityData.getAppVersion());
				template.header("x-stl-os", activityData.getOperatingSystem());
				template.header("x-stl-osversion", activityData.getOperatingSystemVersion());
				template.header("x-stl-devicemodel", activityData.getDeviceModel());
				template.header("x-stl-firebasetoken", activityData.getFirebaseToken());
				template.header("X-Forwarded-For", activityData.getIpAddress());
			}
		};
	}

}
