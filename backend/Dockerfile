FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml mvnw ./
COPY .mvn .mvn
RUN chmod +x mvnw
COPY src src
RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S nexerp && adduser -S nexerp -G nexerp
COPY --from=build /app/target/*.jar app.jar
USER nexerp
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
