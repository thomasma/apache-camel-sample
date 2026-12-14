# Build the jar first: mvn -DskipTests package
FROM eclipse-temurin:25-jre

RUN useradd --system --uid 10001 app
WORKDIR /app
COPY --chown=app target/apache-camel-sample-*-SNAPSHOT.jar app.jar
RUN mkdir -p /data && chown app /data

USER app
ENV SPRING_PROFILES_ACTIVE=prod \
    APP_OUTPUT_DIR=/data \
    JAVA_TOOL_OPTIONS="-XX:+UseCompactObjectHeaders --enable-native-access=ALL-UNNAMED"

VOLUME /data
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
