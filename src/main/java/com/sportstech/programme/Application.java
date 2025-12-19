package com.sportstech.programme;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.ApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.sportstech.config.endpointscanner.EndpointScanner;
import com.sportstech.config.util.KafkaUtil;

@EnableFeignClients
@SpringBootApplication(exclude = { RedisAutoConfiguration.class })
@EntityScan(basePackages = { "com.sportstech.model", "com.sportstech.util" })
public class Application {

	public static void main(String[] args) {
		ApplicationContext context = SpringApplication.run(Application.class, args);
		initializeEndpointScanner(context);
	}

	private static void initializeEndpointScanner(ApplicationContext context) {
		EndpointScanner scanner = new EndpointScanner();

		RequestMappingHandlerMapping handlerMapping = context.getBean("requestMappingHandlerMapping",
				RequestMappingHandlerMapping.class);
		KafkaUtil kafkaUtil = context.getBean(KafkaUtil.class);

		String topic = context.getEnvironment().getProperty("kafka.topic.access.info");
		String serviceName = context.getEnvironment().getProperty("spring.application.name");
		String urlServiceName = context.getEnvironment().getProperty("spring.application.name");
		String contextPath = context.getEnvironment().getProperty("server.servlet.context-path", "");

		scanner.scanAndPublish(handlerMapping, kafkaUtil, topic, serviceName, contextPath, urlServiceName);
	}

}
