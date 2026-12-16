FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package && find target -maxdepth 1 -name '*.jar' ! -name 'original-*' -exec cp {} /app/app.jar \;
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/app.jar app.jar
ENTRYPOINT ["java","-jar","app.jar"]
