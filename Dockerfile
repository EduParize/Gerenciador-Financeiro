FROM maven:3.9-eclipse-temurin-17 AS deps
WORKDIR /app

COPY pom.xml ./
RUN mvn -B dependency:go-offline

FROM deps AS development
WORKDIR /app
COPY . .
EXPOSE 3000
CMD ["mvn", "-B", "spring-boot:run"]

FROM deps AS build
WORKDIR /app

COPY src ./src
RUN mvn -B package -DskipTests

FROM eclipse-temurin:17-jre-alpine AS production
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring

COPY --from=build --chown=spring:spring /app/target/*.jar app.jar

USER spring
EXPOSE 3000

CMD ["java", "-jar", "app.jar"]
