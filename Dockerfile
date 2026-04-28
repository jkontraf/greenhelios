FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn package -DskipTests -q

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
RUN mkdir -p /var/app/uploads/profile-photos /var/log/greenhelios \
    && chown -R appuser:appgroup /var/app /var/log/greenhelios

COPY --from=build /app/target/test02-0.0.1-SNAPSHOT.jar app.jar
RUN chown appuser:appgroup app.jar

USER appuser
EXPOSE 8080

ENTRYPOINT ["java", "-Dspring.profiles.active=prod", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
