FROM eclipse-temurin:17-jdk-focal

VOLUME /tmp
ENV PROFILE=dev

ARG GIT_COMMIT_HASH=unknown
ENV GIT_COMMIT_HASH=${GIT_COMMIT_HASH}
ENV OTEL_RESOURCE_ATTRIBUTES="git.commit.hash=${GIT_COMMIT_HASH}"
# Copy OpenTelemetry agent from your project
COPY opentelemetry-javaagent.jar /opentelemetry-javaagent.jar
RUN chmod 755 /opentelemetry-javaagent.jar

# Copy your app
COPY target/springbootApp.jar springbootApp.jar

ENTRYPOINT ["java", "-jar", "-Dspring.profiles.active=${PROFILE}", "-Dserver.port=8080", "/springbootApp.jar"]