FROM gradle:jdk-25-and-27-alpine AS GRADLE_TOOL_CHAIN
#FROM eclipse-temurin:23-jdk-alpine AS GRADLE_TOOL_CHAIN

WORKDIR /
COPY . .

RUN ./gradlew bootJar --no-daemon


FROM eclipse-temurin:25-jdk-alpine

WORKDIR /app

COPY --from=GRADLE_TOOL_CHAIN build/libs/*.jar app.jar

EXPOSE 8761

ENTRYPOINT ["java", "-jar", "app.jar"]
