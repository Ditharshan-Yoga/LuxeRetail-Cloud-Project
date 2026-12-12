
# Build stage
FROM eclipse-temurin:17-jdk AS build

WORKDIR /app

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src ./src

RUN ./mvnw -B clean package -DskipTests


# Runtime stage
FROM eclipse-temurin:17-jre

WORKDIR /app

# Update OS packages to fix known security vulnerabilities
RUN apt-get update \
    && apt-get upgrade -y \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/*

# Create a non-root user
RUN addgroup --system spring \
    && adduser --system --ingroup spring spring

# Copy application JAR
COPY --from=build /app/target/*.jar app.jar

# Run as non-root user
USER spring

EXPOSE 8081

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
