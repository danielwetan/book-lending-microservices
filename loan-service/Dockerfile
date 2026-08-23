FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY common/pom.xml common/pom.xml
COPY common/src common/src
RUN mvn -q -B -f common/pom.xml install -DskipTests
COPY loan-service/pom.xml loan-service/pom.xml
RUN mvn -q -B -f loan-service/pom.xml dependency:go-offline
COPY loan-service/src loan-service/src
RUN mvn -q -B -f loan-service/pom.xml clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build /build/loan-service/target/loan-service-*.jar app.jar
USER app
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
