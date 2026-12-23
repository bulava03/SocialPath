# The administrators' server. Built from the root of the repository, for the
# code style rules shared with the site:
#   docker build -f admin/Dockerfile .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY checkstyle.xml ./
COPY .mvn/maven.config .mvn/
COPY admin/pom.xml admin/
RUN mvn -q -f admin/pom.xml dependency:go-offline
COPY admin/src admin/src
RUN mvn -q -f admin/pom.xml package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home appuser
USER appuser
COPY --from=build /app/admin/target/*.jar app.jar
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "app.jar"]
