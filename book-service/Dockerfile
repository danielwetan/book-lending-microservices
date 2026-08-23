FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY common/pom.xml common/pom.xml
COPY common/src common/src
RUN mvn -q -B -f common/pom.xml install -DskipTests
COPY book-service/pom.xml book-service/pom.xml
RUN mvn -q -B -f book-service/pom.xml dependency:go-offline
COPY book-service/src book-service/src
RUN mvn -q -B -f book-service/pom.xml clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build /build/book-service/target/book-service-*.jar app.jar
USER app
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
