# Stage 1: Build JAR (runs tests and packages application)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src ./src
COPY gitops/config ./gitops/config
RUN ./mvnw clean package -B

# Stage 2: Lightweight runtime image
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar
COPY --from=build /app/gitops/config ./gitops/config

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
