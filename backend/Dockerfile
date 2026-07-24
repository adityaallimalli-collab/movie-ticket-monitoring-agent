# Stage 1: Build the application
FROM maven:3.9.6-eclipse-temurin-21-jammy AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Create the runtime image with Playwright pre-installed
FROM mcr.microsoft.com/playwright/java:v1.45.1-jammy
WORKDIR /app
COPY --from=build /app/target/movie-ticket-monitoring-agent-0.0.1-SNAPSHOT.jar app.jar

# Expose port
EXPOSE 8080

# Configure JVM memory limits for 512MB RAM free tier
ENV JAVA_OPTS="-Xmx192m -Xms192m -XX:+UseSerialGC"

# Run the app
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
