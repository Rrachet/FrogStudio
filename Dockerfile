# Frog Studios platform: Spring Boot API + the website, in one container.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY backend/pom.xml backend/pom.xml
RUN mvn -B -q -f backend/pom.xml dependency:go-offline
COPY backend backend
COPY *.html favicon.ico favicon.png froggy-redesign.css ./
COPY assets assets
RUN mvn -B -q -f backend/pom.xml package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 frog
WORKDIR /app
COPY --from=build /src/backend/target/frog-platform.jar app.jar
COPY images /app/images
ENV FROG_IMAGES_DIR=/app/images/ \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
USER frog
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
