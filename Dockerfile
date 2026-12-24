FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY --chmod=755 mvnw ./
COPY pom.xml LICENSE ./
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp package

FROM eclipse-temurin:25-jre
ENV TZ=Asia/Seoul HW_SENCE_CONTAINER=true
WORKDIR /app
COPY --from=build /app/target/hw-sence.jar ./
EXPOSE 18029
ENTRYPOINT ["java", "-Duser.language=en", "-jar", "hw-sence.jar"]
