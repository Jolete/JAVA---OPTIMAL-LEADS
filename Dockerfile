FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
ENV MAVEN_OPTS="-Xmx512m -XX:ActiveProcessorCount=2"
COPY pom.xml ./
COPY core/pom.xml core/pom.xml
COPY chat/pom.xml chat/pom.xml
COPY leads/pom.xml leads/pom.xml
COPY analytics/pom.xml analytics/pom.xml
COPY saga/pom.xml saga/pom.xml
COPY core/src core/src
COPY chat/src chat/src
COPY leads/src leads/src
COPY analytics/src analytics/src
COPY saga/src saga/src
ARG SERVICE
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -pl "${SERVICE}" -am package -DskipTests

FROM eclipse-temurin:25-jre
ARG SERVICE
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && apt-get clean \
    && useradd --system --uid 10001 --no-create-home appuser
COPY --from=build /workspace/${SERVICE}/target/${SERVICE}-0.1.0-SNAPSHOT.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
