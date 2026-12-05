FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /workspace
COPY backend/ backend/
COPY frontend/ frontend/
WORKDIR /workspace/backend
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw --batch-mode package

FROM eclipse-temurin:25-jre-noble
WORKDIR /app
COPY --from=build /workspace/backend/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
