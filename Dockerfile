# Build the jar first: mvn -DskipTests package
FROM eclipse-temurin:25-jre

# curl is used by the HEALTHCHECK below
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10001 app
WORKDIR /app
COPY --chown=app target/apache-camel-sample-*.jar app.jar
RUN mkdir -p /data && chown app /data

USER app
ENV SPRING_PROFILES_ACTIVE=prod \
    APP_OUTPUT_DIR=/data \
    JAVA_TOOL_OPTIONS="-XX:+UseCompactObjectHeaders --enable-native-access=ALL-UNNAMED"

VOLUME /data
EXPOSE 8080 8081
# Healthy once /actuator/health on the management port reports UP (curl -f fails on 503).
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD curl -fsS "http://localhost:${APP_MANAGEMENT_PORT:-8081}/actuator/health" || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
