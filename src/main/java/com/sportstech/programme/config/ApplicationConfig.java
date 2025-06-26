package com.sportstech.programme.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@ComponentScan(basePackages = { "com.sportstech.config", "com.sportstech.util.communication",
		"com.sportstech.util.scheduler" })
@EnableJpaRepositories(basePackages = { "com.sportstech.programme.jpa.repository" })
public class ApplicationConfig {}
