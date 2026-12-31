FROM maven:3.9.11-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN groupadd --system sentinel && useradd --system --gid sentinel --no-create-home sentinel
COPY --from=build --chown=sentinel:sentinel /app/target/demo-0.0.1-SNAPSHOT.jar /app/app.jar
USER sentinel
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65"
EXPOSE 10000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
