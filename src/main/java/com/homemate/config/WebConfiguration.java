package com.homemate.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * All HomeMate REST controllers are served under /api/v1 (architecture section 5); actuator stays at /actuator.
 */
@Configuration(proxyBeanMethods = false)
class WebConfiguration implements WebMvcConfigurer {

	static final String API_PREFIX = "/api/v1";

	@Override
	public void configurePathMatch(PathMatchConfigurer configurer) {
		configurer.addPathPrefix(API_PREFIX, type -> type.isAnnotationPresent(RestController.class)
				&& type.getPackageName().startsWith("com.homemate."));
	}
}
