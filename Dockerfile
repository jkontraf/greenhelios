FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn package -DskipTests -q

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
RUN mkdir -p /var/app/uploads/profile-photos \
    && chown -R appuser:appgroup /var/app

COPY --from=build /app/target/test02-0.0.1-SNAPSHOT.jar app.jar
RUN chown appuser:appgroup app.jar

USER appuser
# Railway sets PORT; default 8080 matches server.port in application-prod.properties
EXPOSE 8080

# Activate prod with SPRING_PROFILES_ACTIVE=prod (set in Railway service variables).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
